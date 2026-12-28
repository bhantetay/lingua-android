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
    boolean newWords,held;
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
        SheetSenses incoming=new SheetSenses(baseline,remote);
        map(remote,server);map(baseline,original);
        JSONArray reserved=copy(priorIds);
        JSONArray initial=full?DictionarySync.extend(reserved,entries,pair):reserved;
        JSONArray rows=DictionarySync.aligned(baseline,DictionarySync.rows(entries,initial,pair),priorIds.length());
        map(rows,local);
        // An append can have succeeded before a network interruption. Claim only identical
        // rows. Reserve genuinely new remote slots before assigning unsent phone words.
        for(int i=0;i<incoming.added.length();i++){
            JSONArray r=incoming.added.getJSONArray(i);
            String key=r.getString(LAST);
            int n=slot(key);
            if(n>=500||!prefix(key).equals("W"+n))throw new DictionarySync.Conflict("Check word numbers in Dictionary.");
            if(n<priorIds.length())continue;
            while(reserved.length()<=n)reserved.put("reserved:"+reserved.length());
            if(key.endsWith("-1")&&local.containsKey(key)&&r.toString().equals(local.get(key).toString()))
                reserved.put(n,initial.getString(n));
        }
        ids=full?DictionarySync.extend(reserved,entries,pair):reserved;
        if(!ids.toString().equals(initial.toString())){
            local.clear();
            rows=DictionarySync.aligned(baseline,DictionarySync.rows(entries,ids,pair),priorIds.length());
            map(rows,local);
        }
        Map<Integer,List<Change>> groups=new LinkedHashMap<>();
        for(Map.Entry<String,JSONArray> record:server.entrySet()){
            String key=record.getKey();JSONArray sheet=record.getValue(),phone=local.get(key),old=original.get(key);
            if(old!=null&&!old.optString(LAST-1).equals(sheet.optString(LAST-1)))
                throw new DictionarySync.Conflict("Check the family for "+key+" in Dictionary.");
            if(phone!=null&&sheet.toString().equals(phone.toString())){
                if(old==null)original.put(key,sheet); // verified retry
                continue;
            }
            if(old!=null&&sheet.toString().equals(old.toString()))continue;
            if(!receive){blocked.add(key);held=true;continue;}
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
            Change item=new Change(book,pair.id,phone==null?new JSONArray():phone,sheet,fields,conflict);
            groups.computeIfAbsent(slot(key),x->new ArrayList<>()).add(item);
        }
        for(Map.Entry<Integer,List<Change>> group:groups.entrySet())process(group.getKey(),group.getValue());
        stale=Math.max(0,draft.length()-decided);
        // Rebuild from the accepted data. The shadow table preserves physical row order,
        // including unaccepted additions, so sorting Sheets never shifts write addresses.
        JSONArray accepted=new JSONArray().put(baseline.getJSONArray(0));
        for(JSONArray r:original.values())accepted.put(r);
        JSONArray merged=downloaded==0?rows:DictionarySync.aligned(accepted,DictionarySync.rows(entries,ids,pair),priorIds.length());
        Map<String,JSONArray> output=new LinkedHashMap<>();map(merged,output);
        base=new JSONArray().put(baseline.getJSONArray(0));
        beforeWrite=new JSONArray().put(remote.getJSONArray(0));
        afterWrite=new JSONArray().put(remote.getJSONArray(0));
        for(Map.Entry<String,JSONArray> record:server.entrySet()){
            String key=record.getKey();
            JSONArray actual=record.getValue(),next=output.get(key);
            if(next==null||blocked.contains(key))next=actual;
            else if(!next.toString().equals(actual.toString()))sent++;
            beforeWrite.put(actual);afterWrite.put(next);
        }
        for(Map.Entry<String,JSONArray> record:output.entrySet()){
            String key=record.getKey();
            if(blocked.contains(key)){
                if(original.containsKey(key))base.put(original.get(key));
                continue;
            }
            if(!server.containsKey(key)){append.put(record.getValue());sent++;}
            base.put(record.getValue());
        }
        if(remote.length()+append.length()>1501)throw new DictionarySync.Conflict("The Dictionary tab is full.");
        writes=DictionarySync.changes(beforeWrite,afterWrite,beforeWrite);
        DictionarySync.checkNewReadings(appendWithHeader(),1);
    }
    JSONArray appendWithHeader()throws JSONException{
        JSONArray rows=new JSONArray().put(remote.getJSONArray(0));
        for(int i=0;i<append.length();i++)rows.put(append.getJSONArray(i));
        return rows;
    }
    private void process(int n,List<Change> group)throws Exception{
        group.sort(Comparator.comparingInt(c->Integer.parseInt(c.key().split("-")[1])));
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
        // A shared property belongs to the word. Conflicting values on sibling rows
        // cannot both be represented. Never let the last writer silently win.
        if(linked&&group.size()>1&&!KEEP.equals(sharedChoice)){
            Map<Integer,String> shared=new HashMap<>();
            for(Change c:group)if(!c.added()){
                for(int i=0;i<c.fields.length();i++){
                    int col=c.fields.optInt(i);
                    if(col==1||!DictionarySync.shared(col))continue;
                    String value=c.sheet.optString(col),prior=shared.put(col,value);
                    if(prior!=null&&!prior.equals(value)){
                        for(Change item:group){
                            item.error="The meanings disagree on "+DictionarySync.HEADER[col]+". Check this word in Sheets.";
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
                c.error=invalid instanceof DictionarySync.Conflict?invalid.getMessage():"Check this row in Sheets.";
                review.add(c);blocked.add(c.key());parentPending|=c.added();
            }
        }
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
            DictionarySync.applyNotes(trial,ids,updates,false);
            if(!c.phone.optString(0).equals(target.optString(0))&&names.contains(PersonalLexicon.spelling(target.getString(0))))
                throw new DictionarySync.Conflict("That headword already exists.");
        }else{
            boolean fresh=c.key().endsWith("-1");
            if(fresh&&names.contains(PersonalLexicon.spelling(target.optString(0))))throw new DictionarySync.Conflict("That headword already exists.");
            JSONArray known=new JSONArray().put(remote.getJSONArray(0));
            if(!fresh){
                JSONArray parent=original.get(c.group()+"-1");
                if(parent==null)throw new DictionarySync.Conflict("Add the first meaning first.");
                known.put(parent);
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
