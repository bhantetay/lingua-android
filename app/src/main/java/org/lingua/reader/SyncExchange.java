package org.lingua.reader;

import org.json.*;
import java.util.*;
import static org.lingua.reader.ReviewQueue.*;

/** Three-way comparison by stable sense ID. No network access or writes to the caller's vocabulary. */
final class SyncExchange {
    final JSONArray entries,ids,base,remote,undo=new JSONArray(),append=new JSONArray();
    final ReviewQueue review=new ReviewQueue();
    final JSONObject skipped=new JSONObject(),writes;
    final JSONArray beforeWrite,afterWrite;
    final Set<String> blocked=new HashSet<>();
    final StudyProfile pair;
    final String book;
    final boolean receive;
    int downloaded,sent,ignored,decided,stale;
    // Persist before transfer. If a response is lost we can still recognise the
    // re-keyed physical row, revalidate its contents and resume the same review.
    final JSONObject moves=new JSONObject(),outstanding=new JSONObject();
    private final Map<String,String> recovered=new HashMap<>(),splitKeys=new HashMap<>();
    boolean newWords,held;
    int removed;
    private final SheetSlots slots;
    private final Set<Integer> deleted=new TreeSet<>(Collections.reverseOrder());
    private final Map<String,JSONArray> server=new LinkedHashMap<>(),local=new LinkedHashMap<>(),original=new LinkedHashMap<>();
    private final Map<String,Integer> index=new HashMap<>();
    private final Set<String> names=new HashSet<>();
    private final JSONObject draft,previousSkips;
    private static String prefix(String key){return key.substring(0,key.indexOf('-'));}
    private static int slot(String key){return Integer.parseInt(prefix(key).substring(1));}
    private static JSONArray copy(JSONArray a)throws JSONException{return new JSONArray(a.toString());}
    private static JSONArray table(JSONArray rows,JSONArray row)throws JSONException{return new JSONArray().put(rows.getJSONArray(0)).put(row);}
    private static void map(JSONArray rows,Map<String,JSONArray> out)throws Exception{
        for(int i=1;i<rows.length();i++){
            JSONArray r=rows.getJSONArray(i);
            if(r.length()!=LAST+1||out.put(r.getString(LAST),r)!=null)throw new DictionarySync.Conflict();
        }
    }
    SyncExchange(String book,StudyProfile pair,boolean full,boolean receive,String vocabulary,JSONArray priorIds,
                 JSONArray baseline,JSONArray remote,JSONObject skips,JSONObject decisions)throws Exception{
        this(book,pair,full,receive,vocabulary,priorIds,baseline,remote,skips,decisions,new JSONObject());
    }
    SyncExchange(String book,StudyProfile pair,boolean full,boolean receive,String vocabulary,JSONArray priorIds,
                 JSONArray baseline,JSONArray remote,JSONObject skips,JSONObject decisions,JSONObject pending)throws Exception{
        this(book,pair,full,receive,vocabulary,priorIds,baseline,remote,skips,decisions,pending,null);
    }
    private final RemovalReasons.Source archive;
    private final List<Change> reviewedNotes=new ArrayList<>();
    SyncExchange(String book,StudyProfile pair,boolean full,boolean receive,String vocabulary,JSONArray priorIds,
                 JSONArray baseline,JSONArray remote,JSONObject skips,JSONObject decisions,JSONObject pending,
                 RemovalReasons.Source archive)throws Exception{
        this.archive=archive;
        RemovalReasons reasons=null;
        this.book=book;this.pair=pair;this.remote=remote;this.receive=receive;
        draft=decisions;previousSkips=skips;
        entries=new JSONArray(vocabulary);
        for(int i=0;i<entries.length();i++){
            JSONObject e=entries.getJSONObject(i);
            String localId=e.optString("researchId");
            if(!localId.isEmpty()&&index.put(localId,i)!=null)throw new DictionarySync.Conflict();
            if(pair.includes(e))names.add(PersonalLexicon.spelling(e.getString("word")));
        }
        if(baseline.length()<1||remote==null||remote.length()>1501||remote.length()<1||
           !baseline.getJSONArray(0).toString().equals(remote.getJSONArray(0).toString()))
            throw new DictionarySync.Conflict("Check the column headings in Dictionary.");
        slots=new SheetSlots(baseline);
        remote=slots.present(remote);
        if(pending.length()>0){
            Map<String,JSONArray> seen=new HashMap<>();map(remote,seen);
            remote=copy(remote);
            for(int i=1;i<remote.length();i++){
                JSONArray row=remote.getJSONArray(i);
                String key=row.optString(LAST),old=pending.optString(key);
                if(old.isEmpty()||seen.containsKey(old))continue;
                if(!old.matches("W[0-9]{1,3}-(?:[2-9]|[1-9][0-9]{1,3})")||!key.matches("W[0-9]{1,3}-1")||slot(key)>=DictionarySync.WORD_SLOTS)
                    throw new DictionarySync.Conflict();
                recovered.put(old,key);row.put(LAST,old);
            }
        }
        slots.includeMissing(baseline,remote);
        SheetSenses incoming=new SheetSenses(baseline,remote);
        map(remote,server);map(baseline,original);
        JSONArray reserved=copy(priorIds);
        for(String key:recovered.values())while(reserved.length()<=slot(key))reserved.put("reserved:"+reserved.length());
        JSONArray initial=linkedIds(reserved,full);
        JSONArray rows=DictionarySync.aligned(baseline,DictionarySync.rows(entries,initial,pair),priorIds.length());
        map(rows,local);
        // An append can have succeeded before a network interruption. Claim only identical
        // rows. Reserve genuinely new remote slots before assigning unsent phone words.
        for(int i=0;i<incoming.added.length();i++){
            JSONArray r=incoming.added.getJSONArray(i);
            String key=r.getString(LAST);
            int n=slot(key);
            if(n>=DictionarySync.WORD_SLOTS||!prefix(key).equals("W"+n))throw new DictionarySync.Conflict("Check word numbers in Dictionary.");
            if(n<priorIds.length())continue;
            while(reserved.length()<=n)reserved.put("reserved:"+reserved.length());
            if(key.endsWith("-1")&&local.containsKey(key)&&r.toString().equals(local.get(key).toString()))
                reserved.put(n,initial.getString(n));
        }
        ids=linkedIds(reserved,full);
        if(!ids.toString().equals(initial.toString())){
            local.clear();
            rows=DictionarySync.aligned(baseline,DictionarySync.rows(entries,ids,pair),priorIds.length());
            map(rows,local);
        }
        // Translate the surviving physical IDs back to dense local indices.
        slots.order(rows);
        Map<Integer,List<Change>> groups=new LinkedHashMap<>();
        // If the last word vanished locally, or the other copy changed, never infer
        // permission to empty a sheet. Keep the complete word available for review.
        Set<Integer> checkPhone=new HashSet<>();
        boolean empty=DictionarySync.wordCount(ids)==0;
        for(String key:server.keySet()){
            JSONArray old=original.get(key),phone=local.get(key),sheet=server.get(key);
            if(old!=null&&phone!=null&&SheetSlots.cleared(phone)&&!SheetSlots.cleared(sheet)
                    &&(empty||!old.toString().equals(sheet.toString())))checkPhone.add(slot(key));
        }
        for(Map.Entry<String,JSONArray> record:server.entrySet()){
            String key=record.getKey();JSONArray sheet=record.getValue(),phone=local.get(key),old=original.get(key);
            if(old!=null&&!old.optString(LAST-1).equals(sheet.optString(LAST-1)))
                throw new DictionarySync.Conflict("Check the family for "+key+" in Dictionary.");
            if(phone!=null&&sheet.toString().equals(phone.toString())){
                if(old==null)original.put(key,sheet); // verified retry
                continue;
            }
            boolean phoneGone=old!=null&&SheetSlots.cleared(phone)&&checkPhone.contains(slot(key));
            if(!phoneGone&&old!=null&&sheet.toString().equals(old.toString()))continue;
            if(!receive){blocked.add(key);held=true;continue;}
            int row=slots.line.getOrDefault(recovered.getOrDefault(key,key),0);
            if(phoneGone||old!=null&&!SheetSlots.cleared(old)&&SheetSlots.cleared(sheet)){
                Integer at=index.get(ids.optString(slot(key)));
                String context=at==null?"":entries.getJSONObject(at).toString();
                if(!phoneGone&&archive!=null&&reasons==null)reasons=archive.load();
                Change item=new Change(book,pair.id,phone,sheet,new JSONArray(),phoneGone?!old.toString().equals(sheet.toString()):
                        !old.toString().equals(phone.toString()),row,true,context,
                        phoneGone||reasons==null?"":reasons.explanation(phone));
                if(!phoneGone&&reasons!=null&&(USE.equals(item.choice(draft))||KEEP.equals(item.choice(draft))))
                    reviewedNotes.add(item);
                groups.computeIfAbsent(slot(key),x->new ArrayList<>()).add(item);
                continue;
            }
            JSONArray fields=new JSONArray();
            boolean collision=old==null&&phone!=null,conflict=collision;
            if(old==null&&phone!=null){
                // Both copies assigned a different meaning to the same new slot.
                old=phone;
            }
            for(int c=0;c<DictionarySync.FIELDS.length;c++){
                if(old==null){if(!sheet.optString(c).isEmpty())fields.put(c);continue;}
                String value=sheet.optString(c);
                if(phone.optString(c).equals(value)||(!collision&&old.optString(c).equals(value)))continue;
                fields.put(c);
                if(!old.optString(c).equals(phone.optString(c))||!old.optString(0).equals(phone.optString(0))||
                   !old.optString(2).equals(phone.optString(2))||((c==0||c==2)&&!old.toString().equals(phone.toString())))conflict=true;
            }
            if(fields.length()==0)continue;
            Change item=new Change(book,pair.id,phone==null?new JSONArray():phone,sheet,fields,conflict,row,false,"");
            groups.computeIfAbsent(slot(key),x->new ArrayList<>()).add(item);
        }
        for(Map.Entry<Integer,List<Change>> group:groups.entrySet())process(group.getKey(),group.getValue());
        for(int at:deleted)entries.remove(at);
        stale=draft.length();
        for(List<Change> group:groups.values())for(Change c:group)if(draft.has(c.version))stale--;
        stale=Math.max(0,stale);
        // Rebuild from the accepted data. The shadow table preserves physical row order,
        // including unaccepted additions, so sorting Sheets never shifts write addresses.
        JSONArray accepted=new JSONArray().put(baseline.getJSONArray(0));
        for(JSONArray r:original.values()){
            String moved=splitKeys.get(r.optString(LAST));
            accepted.put(moved==null?r:copy(r).put(LAST,moved));
        }
        JSONArray merged=downloaded==0?rows:DictionarySync.aligned(accepted,DictionarySync.rows(entries,ids,pair),priorIds.length());
        Map<String,JSONArray> output=new LinkedHashMap<>();map(merged,output);
        base=new JSONArray().put(baseline.getJSONArray(0));
        beforeWrite=new JSONArray().put(remote.getJSONArray(0));
        afterWrite=new JSONArray().put(remote.getJSONArray(0));
        JSONArray keyWrites=new JSONArray();
        for(Map.Entry<String,JSONArray> record:server.entrySet()){
            String old=record.getKey(),key=splitKeys.getOrDefault(old,old);
            if(slots.missing.contains(old))continue;
            String onSheet=recovered.getOrDefault(old,old);
            if(blocked.contains(old)&&recovered.containsKey(old)){
                key=onSheet;moves.put(key,old);outstanding.put(key,old);
            }
            JSONArray actual=record.getValue(),next=output.get(key);
            if(!old.equals(key))actual=copy(actual).put(LAST,key);
            // The values batch changes only this identifier in the physical row.
            // Keep the family, row order and the read-back check intact.
            if(!key.equals(onSheet)){
                keyWrites.put(new JSONObject().put("range","Dictionary!AL"+(slots.address(beforeWrite.length())+1))
                    .put("values",new JSONArray().put(new JSONArray().put(key))));
                if(!key.equals(old))moves.put(key,old);
            }
            if(next==null||blocked.contains(old))next=actual;
            if(!key.equals(onSheet)||!next.toString().equals(actual.toString()))sent++;
            beforeWrite.put(actual);afterWrite.put(next);
        }
        for(Map.Entry<String,JSONArray> record:output.entrySet()){
            String key=record.getKey();
            if(blocked.contains(key)){
                if(original.containsKey(key))base.put(original.get(key));
                continue;
            }
            if((!server.containsKey(key)||slots.missing.contains(key))&&!SheetSlots.cleared(record.getValue())&&!splitKeys.containsValue(key)){append.put(record.getValue());sent++;}
            base.put(record.getValue());
        }
        slots.restoreGaps(beforeWrite,afterWrite,this.remote);
        if(this.remote.length()+append.length()>1501||base.length()>1501)throw new DictionarySync.Conflict("The Dictionary tab is full.");
        writes=DictionarySync.changes(beforeWrite,afterWrite,beforeWrite);
        for(int i=0;i<keyWrites.length();i++)writes.getJSONArray("data").put(keyWrites.get(i));
        DictionarySync.checkNewReadings(appendWithHeader(),1);
    }
    private JSONArray linkedIds(JSONArray saved,boolean full)throws Exception{
        if(full)return DictionarySync.extend(saved,entries,pair,true);
        // Pilot workbooks must not absorb unrelated new words.
        JSONArray result=copy(saved);
        for(int i=0;i<result.length();i++){
            String id=result.getString(i);
            if(!index.containsKey(id)&&!id.equals("reserved:"+i))result.put(i,"retired:"+i);
        }
        return result;
    }
    JSONArray appendWithHeader()throws JSONException{
        JSONArray rows=new JSONArray().put(remote.getJSONArray(0));
        for(int i=0;i<append.length();i++)rows.put(append.getJSONArray(i));
        return rows;
    }
    private void process(int n,List<Change> group)throws Exception{
        group.sort(Comparator.comparingInt(c->Integer.parseInt(c.key().split("-")[1])));
        if(group.stream().anyMatch(c->c.removal)){
            removals(n,group);
            return;
        }
        boolean linked=false,needsChoice=false;
        for(Change c:group){
            if(!c.added())for(int i=0;i<c.fields.length();i++)
                if(DictionarySync.shared(c.fields.optInt(i))&&(c.fields.optInt(i)!=1||c.key().endsWith("-1")))linked=true;
            if(c.sensitive()||draft.has(c.version))needsChoice=true;
        }
        String sharedChoice=null;
        if(linked&&needsChoice)for(Change c:group){
            String choice=c.choice(draft);
            if(sharedChoice==null)sharedChoice=choice;
            else if(!choice.equals(sharedChoice))sharedChoice="";
        }
        // A secondary row can be a compound which the editor renamed in place.
        // Never apply its spelling or sources to the whole parent word.
        String primary=slots.physical("W"+n+"-1");
        JSONArray parent=server.get(primary);
        if(parent!=null&&!KEEP.equals(sharedChoice)){
            for(Change c:group)if(separate(c)&&!c.key().equals(primary)&&!c.word().equals(parent.optString(0))){
                String error="";
                if(USE.equals(sharedChoice))try{
                    split(n,c,group,parent);return;
                }catch(DictionarySync.Conflict ex){error=ex.getMessage();}
                for(Change item:group){
                    item.error=error;review.add(item);blocked.add(item.key());
                    if(LATER.equals(item.choice(draft)))decided++;
                }
                return;
            }
        }
        // Different histories and regional notes deserve review together. On approval
        // each stays with its meaning. A conflicting headword still needs resolution.
        if(linked&&group.size()>1&&!KEEP.equals(sharedChoice)){
            Map<Integer,String> shared=new HashMap<>();
            for(Change c:group)if(!c.added()){
                for(int i=0;i<c.fields.length();i++){
                    int col=c.fields.optInt(i);
                    if(col==1||!DictionarySync.shared(col))continue;
                    String value=c.sheet.optString(col),prior=shared.put(col,value);
                    if(prior!=null&&!prior.equals(value)){
                        boolean separateEvidence=DictionarySync.evidence(col);
                        if(separateEvidence&&USE.equals(sharedChoice))continue;
                        for(Change item:group){
                            if(!separateEvidence)item.error="The meanings disagree on "+DictionarySync.HEADER[col]+". Check this word in Sheets.";
                            review.add(item);blocked.add(item.key());
                        }
                        return;
                    }
                }
            }
        }
        boolean parentPending=false;
        for(Change c:group){
            String choice=c.choice(draft);
            if(c.added()&&previousSkips.optBoolean(c.version))choice=SKIP;
            if(c.added()&&SKIP.equals(choice)){
                skipped.put(c.version,true);blocked.add(c.key());ignored++;
                if(draft.has(c.version))decided++;
                parentPending=true;continue;
            }
            if(sharedChoice!=null&&sharedChoice.isEmpty())choice="";
            if((parentPending&&c.added())||(!USE.equals(choice)&&!EDIT.equals(choice)&&!KEEP.equals(choice)
                    &&(c.sensitive()||linked&&needsChoice))){
                if(LATER.equals(choice))decided++;
                review.add(c);blocked.add(c.key());parentPending|=c.added();continue;
            }
            if(KEEP.equals(choice)&&!c.added()){
                decided++;continue;
            }
            try{
                apply(n,c);
                downloaded++;
                if(draft.has(c.version))decided++;
            }catch(Exception invalid){
                c.error=invalid instanceof DictionarySync.Conflict?invalid.getMessage().replaceFirst("^Row [0-9]+",c.where()):"Check "+c.where()+" in Sheets.";
                review.add(c);blocked.add(c.key());parentPending|=c.added();
            }
        }
    }
    private void hold(Change c,String error){
        c.error=error;
        review.add(c);blocked.add(c.key());
        if(LATER.equals(c.choice(draft)))decided++;
    }
    private void removals(int n,List<Change> group)throws Exception{
        // Resolve structural changes before dependent edits. They are compared
        // again using the surviving IDs rather than the old meaning offsets.
        List<Change> removals=new ArrayList<>();
        for(Change c:group){
            if(c.removal)removals.add(c);
            else hold(c,"Resolve the removal for this word first.");
        }
        if(!removals.get(0).fromSheet()){
            String choice=removals.get(0).choice(draft);
            for(Change c:removals)if(!choice.equals(c.choice(draft)))choice="";
            if(KEEP.equals(choice)){decided+=removals.size();return;}
            String error="";
            if(USE.equals(choice))try{
                restoreWord(n,removals);
                decided+=removals.size();downloaded+=removals.size();newWords=true;return;
            }catch(DictionarySync.Conflict invalid){error=invalid.getMessage();}
            for(Change c:removals)hold(c,error);
            return;
        }
        Integer at=index.get(ids.optString(n));
        List<Change> approved=new ArrayList<>();
        for(Change c:removals){
            if(KEEP.equals(c.choice(draft))){decided++;continue;}
            if(!USE.equals(c.choice(draft))){hold(c,"");continue;}
            if(at==null||!c.fromSheet()||SheetSlots.cleared(c.phone)){
                hold(c,"Check this entry on the phone first.");continue;
            }
            approved.add(c);
        }
        if(approved.isEmpty())return;
        JSONObject entry=entries.getJSONObject(at);
        List<String> meanings=PersonalLexicon.meanings(entry.getString("meaning"));
        for(int i=approved.size()-1;i>=0;i--){
            Change c=approved.get(i);
            String sense=meanings.remove(SheetSlots.number(slots.logical(c.key()))-1);
            if(entry.has("senseDetails"))entry.getJSONObject("senseDetails").remove(sense);
            original.put(c.key(),SheetSlots.blank(original.get(c.key())));
        }
        if(meanings.isEmpty()){
            deleted.add(at);
            ids.put(n,"retired:"+n);
        }else{
            JSONArray done=new JSONArray();
            for(String m:meanings)if(ResearchProgress.done(entry,m))done.put(m);
            entry.put("meaning",String.join("\n",meanings)).put("researchedSenses",done);
            if(!meanings.contains(entry.optString("preferredMeaning")))entry.put("preferredMeaning",meanings.get(0));
            if(done.length()==0)entry.put("researchStatus","Needs research");
            else if(!entry.optString("researchStatus").equals("Reviewed"))entry.put("researchStatus","Research received");
        }
        removed+=approved.size();downloaded+=approved.size();decided+=approved.size();
    }
    private void restoreWord(int n,List<Change> group)throws Exception{
        if(!ids.optString(n).equals("retired:"+n)||names.contains(PersonalLexicon.spelling(group.get(0).word())))
            throw new DictionarySync.Conflict("This entry already exists. Compare the remaining meanings first.");
        JSONArray trial=new JSONArray(),known=new JSONArray().put(remote.getJSONArray(0)),incoming=copy(known);
        JSONArray trialIds=copy(ids).put(n,"reserved:"+n);
        int ordinal=0;
        for(Change c:group)incoming.put(copy(c.sheet).put(LAST,"W"+n+"-"+(++ordinal)));
        new SheetSenses(known,incoming).append(trial,trialIds,known,new JSONArray());
        String id=trialIds.getString(n);
        for(Change c:group)original.put(c.key(),c.sheet);
        ids.put(n,id);index.put(id,entries.length());entries.put(trial.getJSONObject(0));
        names.add(PersonalLexicon.spelling(group.get(0).word()));
    }
    private void split(int n,Change child,List<Change> group,JSONArray parent)throws Exception{
        String id=ids.getString(n);
        if(!index.containsKey(id)||child.phone.optString(0).isEmpty())
            throw new DictionarySync.Conflict("This meaning was removed on the phone. Check the original entry.");
        JSONObject existing=entries.getJSONObject(index.get(id));
        List<String> meanings=PersonalLexicon.meanings(existing.getString("meaning"));
        int count=meanings.size();
        if(count<2||!child.key().equals(slots.physical("W"+n+"-"+count))||!parent.optString(0).equals(existing.optString("word"))
                ||group.stream().anyMatch(c->c!=child&&!c.key().equals(slots.physical("W"+n+"-1"))))
            throw new DictionarySync.Conflict("Separate the renamed meaning in Sheets first. Keep the original word on its other rows.");
        if(names.contains(PersonalLexicon.spelling(child.word())))
            throw new DictionarySync.Conflict("This headword already exists. Check the two entries before combining them.");
        int next=recovered.containsKey(child.key())?slot(recovered.get(child.key())):ids.length();
        if(next>=DictionarySync.WORD_SLOTS)throw new DictionarySync.Conflict("No free word numbers. The spreadsheet is unchanged.");
        String key="W"+next+"-1";
        JSONArray row=child.target(draft).put(LAST,key);
        JSONArray known=new JSONArray().put(remote.getJSONArray(0)),trialIds=copy(ids),fresh=new JSONArray();
        new SheetSenses(known,copy(known).put(row)).append(fresh,trialIds,known,new JSONArray());
        JSONObject created=fresh.getJSONObject(0);
        JSONObject kept=new JSONObject(existing.toString());
        JSONArray trial=new JSONArray().put(kept),updates=new JSONArray();
        for(Change c:group)if(c!=child){
            JSONArray before=table(remote,c.phone);
            updates=DictionarySync.notes(before,before,table(remote,c.target(draft)));
            for(int i=0;i<updates.length();i++)updates.getJSONArray(i).put(0,slots.logical(c.key()));
            DictionarySync.applyNotes(trial,ids,updates,false);
        }
        meanings=PersonalLexicon.meanings(kept.getString("meaning"));
        String removed=meanings.remove(count-1);
        JSONArray done=new JSONArray();
        for(String m:meanings)if(ResearchProgress.done(kept,m))done.put(m);
        if(kept.has("senseDetails"))kept.getJSONObject("senseDetails").remove(removed);
        kept.put("meaning",String.join("\n",meanings)).put("researchedSenses",done);
        if(meanings.size()==1){
            JSONObject detail=ResearchFile.detail(kept,meanings.get(0));
            for(String field:new String[]{"references","originSource"})if(detail.has(field))kept.put(field,detail.remove(field));
        }
        if(removed.equals(kept.optString("preferredMeaning")))kept.put("preferredMeaning",meanings.get(0));
        // Commit the two trial entries together only after both validated.
        entries.put(index.get(id),kept);
        ids.put(next,trialIds.getString(next));index.put(trialIds.getString(next),entries.length());
        entries.put(created);names.add(PersonalLexicon.spelling(child.word()));
        splitKeys.put(child.key(),key);newWords=true;
        decided+=group.size();downloaded+=group.size();
    }
    private void apply(int n,Change c)throws Exception{
        JSONArray target=c.target(draft);
        String id=ids.optString(n);
        Integer at=index.get(id);
        JSONArray trial=new JSONArray(),updates=new JSONArray();
        if(at!=null)trial.put(new JSONObject(entries.getJSONObject(at).toString()));
        if(!c.added()){
            if(at==null||c.phone.optString(0).isEmpty())throw new DictionarySync.Conflict("This meaning was removed on the phone.");
            JSONArray before=table(remote,c.phone);
            updates=DictionarySync.notes(before,before,table(remote,target));
            for(int i=0;i<updates.length();i++)updates.getJSONArray(i).put(0,slots.logical(c.key()));
            DictionarySync.applyNotes(trial,ids,updates,false);
            if(!c.phone.optString(0).equals(target.optString(0))&&names.contains(PersonalLexicon.spelling(target.getString(0))))
                throw new DictionarySync.Conflict("That headword already exists.");
        }else{
            boolean fresh=c.key().endsWith("-1");
            if(fresh&&names.contains(PersonalLexicon.spelling(target.optString(0))))throw new DictionarySync.Conflict("That headword already exists.");
            JSONArray known=new JSONArray().put(remote.getJSONArray(0));
            if(!fresh){
                JSONArray parent=original.get(slots.physical(c.group()+"-1"));
                if(parent==null)throw new DictionarySync.Conflict("Add the first meaning first.");
                known.put(copy(parent).put(LAST,c.group()+"-1"));
                target.put(LAST,slots.logical(c.key()));
            }
            JSONArray trialIds=copy(ids);
            new SheetSenses(known,copy(known).put(target)).append(trial,trialIds,known,updates);
            if(fresh){
                if(at!=null||trial.length()!=1)throw new DictionarySync.Conflict();
                id=trialIds.getString(n);ids.put(n,id);at=entries.length();index.put(id,at);newWords=true;
            }
            original.put(c.key(),c.sheet);
        }
        JSONObject changed=trial.getJSONObject(0);
        names.add(PersonalLexicon.spelling(changed.optString("word")));
        entries.put(at,changed);
        for(int i=0;i<updates.length();i++)undo.put(updates.getJSONArray(i));
    }
    String problem(){
        for(Change item:review.changes)if(!item.error.isEmpty())return item.error;
        return "";
    }
    boolean hasWrites(){return sent>0;}
    boolean agreement(){return !held&&blocked.isEmpty()&&stale==0;}
    interface Transport {
        JSONArray read()throws Exception;
        void archive(JSONArray rows)throws Exception;
        void send(JSONObject values)throws Exception;
        void append(JSONArray rows)throws Exception;
        void check()throws Exception;
    }
    // Never submit a plan made for a different physical order or a newer remote revision.
    void transfer(Transport wire)throws Exception{
        if(!hasWrites()&&decided==0&&downloaded==0)return;
        if(!reviewedNotes.isEmpty()){
            wire.check();
            RemovalReasons fresh=archive.load();
            for(Change c:reviewedNotes)if(!fresh.explanation(c.phone).equals(c.reason))throw new Changed();
        }
        JSONArray retired=DictionarySync.retired(beforeWrite,afterWrite);
        if(retired.length()>1){
            wire.check();
            if(!remote.toString().equals(wire.read().toString()))throw new Changed();
            wire.check();wire.archive(retired);
        }
        wire.check();
        if(!remote.toString().equals(wire.read().toString()))throw new Changed();
        if(!hasWrites())return;
        if(writes.getJSONArray("data").length()>0){wire.check();wire.send(writes);}
        JSONArray expected=copy(afterWrite);
        if(append.length()>0){
            if(writes.getJSONArray("data").length()>0&&!expected.toString().equals(wire.read().toString()))throw new Changed();
            wire.check();wire.append(appendWithHeader());
            for(int i=0;i<append.length();i++)expected.put(append.getJSONArray(i));
        }
        wire.check();
        if(!expected.toString().equals(wire.read().toString()))throw new Changed();
    }
    static final class Changed extends java.io.IOException {}
}
