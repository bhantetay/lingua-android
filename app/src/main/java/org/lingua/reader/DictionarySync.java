package org.lingua.reader;

import java.io.IOException;
import java.util.*;
import org.json.*;

/** Bounded single-dictionary sync. Private fields never leave the phone. */
final class DictionarySync {
    // W0 through W999 fit the existing three-digit ID format. Gaps are reserved.
    static final int WORD_SLOTS=1000;
    static final String[] HEADER={"Thai","Romanization","English","Usage notes","Definition","Grammar",
        "Example","Example reading","Example translation","Example source","Word family","Literal meaning",
        "Distinctions","Antonyms","Etymology","Region","Research",
        "Part of speech","Qualifier","Regional usage","Central Thai","References","Origin source",
        "Example 2","Reading 2","Translation 2","Source 2","Example 3","Reading 3","Translation 3","Source 3",
        "Equivalence","Breakdown","Related entries","Usage distinctions","Research notes","Family ID","Sense ID"};
    static final String[] FIELDS={"word","pronunciation","meaning","usage","definition","grammar","example",
        "exampleReading","exampleTranslation","exampleSource","family","literalMeaning","distinction","antonyms",
        "etymology","region","research","role","qualifier","regionalUsage","centralThai","references","originSource",
        "example2","reading2","translation2","source2","example3","reading3","translation3","source3","equivalence","breakdown","relatedEntries","usageDistinction","researchNotes"};
    static JSONArray upgrade(JSONArray rows)throws Exception{
        if(rows.length()==0||rows.getJSONArray(0).length()!=35)return rows;
        JSONArray upgraded=new JSONArray().put(new JSONArray(Arrays.asList(HEADER)));
        for(int i=0;i<rows.length();i++){
            JSONArray old=rows.getJSONArray(i),row=new JSONArray();
            if(old.length()!=35)throw new Conflict();
            for(int c=0;c<35;c++){
                if(i==0&&!old.getString(c).equals(HEADER[c<33?c:c+3]))throw new Conflict();
                if(c==33)row.put("").put("").put("");
                row.put(old.getString(c));
            }
            if(i>0)upgraded.put(row);
        }
        return upgraded;
    }
    private static boolean manual(JSONObject e){
        return e.optString("word").equals(e.optString("thaiReadingWord"))&&!e.optString("thaiReading").trim().isEmpty();
    }
    // A family can contain many six-part records with full citations.
    static int limit(int column){return column==10?12000:4000;}
    static String textRule(int column){return " needs plain text up to "+(column==10?"12,000":"4,000")+" characters.";}
    // Keep sibling review choices linked, but store evidence on the meaning it describes.
    static boolean evidence(int c){return c==14||c==15||c>=19&&c<=22;}
    static boolean shared(int c){return c<2||c==14||c==15||c==19||c==20;}
    static JSONArray all(JSONArray entries)throws Exception{return all(entries,StudyProfile.THAI);}
    static JSONArray all(JSONArray entries,StudyProfile pair)throws Exception{
        JSONArray ids=new JSONArray();
        for(int i=0;i<entries.length();i++){
            JSONObject e=entries.getJSONObject(i);
            if(pair.includes(e))ids.put(e.getString("researchId"));
        }
        return ids;
    }
    static final class Conflict extends IOException {
        Conflict(){super("Check for duplicate words or invalid dictionary rows.");}
        Conflict(String reason){super(reason);}
    }
    static JSONArray choose(JSONArray vocab)throws Exception{
        List<JSONObject> eligible=new ArrayList<>();
        Set<String> words=new HashSet<>(),duplicates=new HashSet<>();
        for(int i=0;i<vocab.length();i++){
            JSONObject e=vocab.optJSONObject(i);
            if(e==null||!thaiEnglish(e))continue;
            String word=PersonalLexicon.spelling(e.optString("word"));
            if(!words.add(word))duplicates.add(word);
            if(!word.isEmpty()&&!e.optString("researchId").isEmpty()&&!ResearchFile.senses(e).isEmpty())eligible.add(e);
        }
        // Include a multi-sense test case and favour entries with research.
        eligible.sort(Comparator.comparingInt(e->{
            List<String> senses=ResearchFile.senses(e);
            return (senses.size()>1?0:2)+(ResearchProgress.done(e,senses.get(0))?0:1);
        }));
        JSONArray ids=new JSONArray();
        for(JSONObject e:eligible){
            if(!duplicates.contains(PersonalLexicon.spelling(e.getString("word"))))ids.put(e.getString("researchId"));
            if(ids.length()==5)break;
        }
        return ids;
    }
    static boolean thaiEnglish(JSONObject e){
        return e.optString("source").matches("(?i)thai|th(-TH)?")&&e.optString("target").matches("(?i)english|en(-[A-Z]{2})?");
    }
    // Only join explicit Thai relatives, never similar English glosses or substrings.
    private static Set<String> relatives(JSONObject e){
        Set<String> names=new HashSet<>();
        for(String m:ResearchFile.senses(e)){
            String family=ResearchFile.detail(e,m).optString("family");
            if(TranslationPolicy.modelLanguage(e.optString("source")).equals("th"))Collections.addAll(names,family.split("[^ก-๛]+"));
            else for(String item:family.split("[|]+")){
                String[] parts=item.split("~");
                if(parts.length==6)names.add(PersonalLexicon.spelling(parts[1]));
            }
        }
        return names;
    }
    static String[] header(StudyProfile pair){
        String[] header=HEADER.clone();
        header[0]=pair.source;header[2]=pair.target;
        if(!pair.thai())header[20]="Standard equivalent";
        return header;
    }
    static JSONArray rows(JSONArray vocab,JSONArray ids)throws Exception{return rows(vocab,ids,StudyProfile.THAI);}
    static JSONArray rows(JSONArray vocab,JSONArray ids,StudyProfile pair)throws Exception{
        if(ids.length()<1)throw new Conflict();
        if(ids.length()>WORD_SLOTS)throw new Conflict("The dictionary has no free word numbers. The sheet is unchanged.");
        Map<String,JSONObject> selected=new LinkedHashMap<>();
        for(int i=0;i<ids.length();i++)selected.put(ids.getString(i),null);
        if(selected.size()!=ids.length())throw new Conflict();
        for(int i=0;i<vocab.length();i++){
            JSONObject e=vocab.optJSONObject(i);
            if(e==null)continue;
            String id=e.optString("researchId");
            if(selected.containsKey(id)&&(selected.put(id,e)!=null||!pair.includes(e)))throw new Conflict();
        }
        String[] header=header(pair);
        JSONArray out=new JSONArray().put(new JSONArray(Arrays.asList(header)));
        List<JSONObject> entries=new ArrayList<>(selected.values());
        for(int i=0;i<ids.length();i++)if(vacant(ids,i))entries.set(i,new JSONObject());
        if(entries.contains(null))throw new Conflict("A linked word is missing on this phone. The spreadsheet has been preserved.");
        int[] group=new int[ids.length()];for(int i=0;i<group.length;i++)group[i]=i;
        List<Set<String>> names=new ArrayList<>();
        for(JSONObject e:entries)names.add(relatives(e));
        if(ids.length()<=100)for(int i=0;i<ids.length();i++)for(int j=i+1;j<ids.length();j++){
            JSONObject a=entries.get(i),b=entries.get(j);
            if(names.get(i).contains(PersonalLexicon.spelling(b.optString("word")))||names.get(j).contains(PersonalLexicon.spelling(a.optString("word")))){
                int from=group[j],to=group[i];
                for(int k=0;k<ids.length();k++)if(group[k]==from)group[k]=to;
            }
        }
        Set<String> words=new HashSet<>();
        for(int g=0;g<ids.length();g++)for(int n=0;n<ids.length();n++){
            if(group[n]!=g||vacant(ids,n))continue;
            JSONObject e=entries.get(n);
            if(e==null||ResearchFile.senses(e).isEmpty())throw new Conflict();
            String w=PersonalLexicon.spelling(e.getString("word"));
            if(w.isEmpty()||!words.add(w))throw new Conflict();
            String sound=e.optString("pronunciation");
            if(manual(e))sound=e.optString("thaiReading");
            int slot=0;
            for(String m:PersonalLexicon.meanings(e.optString("meaning"))){
                JSONObject d=ResearchFile.detail(e,m);

                JSONArray row=new JSONArray().put(w).put(d.optString("senseReading",LearnerReading.display(w,sound))).put(m)
                    .put(d.optString("usage")).put(d.optString("definition")).put(d.optString("grammar"))
                    .put(d.optString("example")).put(LearnerReading.display(d.optString("example"),d.optString("exampleReading")))
                    .put(d.optString("exampleTranslation")).put(d.optString("exampleSource")).put(d.optString("family"))
                    .put(d.optString("literalMeaning")).put(d.optString("distinction")).put(d.optString("antonyms"))
                    .put(d.optString("etymology",e.optString("etymology"))).put(d.optString("region",e.optString("region"))).put(ResearchProgress.done(e,m)?"Researched":"Not researched");
                for(int c=17;c<FIELDS.length;c++)row.put(c==17?ResearchFile.role(e,m):evidence(c)?d.optString(FIELDS[c],e.optString(FIELDS[c])):(shared(c)?e:d).optString(FIELDS[c]));
                if(d.has("sheetGloss")&&m.equals(d.optString("sheetGloss")+" ["+d.optString("sheetQualifier")+"]"))
                    row.put(2,d.getString("sheetGloss")).put(18,d.getString("sheetQualifier"));
                row
                    .put("F"+g).put("W"+n+"-"+(++slot));
                if(out.length()>1500||row.toString().length()>30000)throw new Conflict();
                out.put(row);
            }
        }
        return out;
    }
    // Slot numbers identify words in this workbook. Never renumber them when
    // the user changes sort order or a new word joins an existing family.
    static JSONArray extend(JSONArray saved,JSONArray entries)throws Exception{return extend(saved,entries,StudyProfile.THAI);}
    static JSONArray extend(JSONArray saved,JSONArray entries,StudyProfile pair)throws Exception{
        return extend(saved,entries,pair,false);
    }
    static JSONArray extend(JSONArray saved,JSONArray entries,StudyProfile pair,boolean allowEmpty)throws Exception{
        JSONArray ids=new JSONArray(saved.toString());
        Set<String> known=new HashSet<>();
        for(int i=0;i<ids.length();i++)known.add(ids.getString(i));
        // A previously linked ID with a different direction is a conflict, not a deletion.
        for(int i=0;i<entries.length();i++){
            JSONObject e=entries.getJSONObject(i);
            if(known.contains(e.optString("researchId"))&&!pair.includes(e))throw new Conflict();
        }
        JSONArray current=all(entries,pair);
        if(current.length()==0&&!allowEmpty)throw new Conflict("No matching entries found. The spreadsheet has been preserved.");
        Set<String> active=new HashSet<>();
        for(int i=0;i<current.length();i++){
            String id=current.getString(i);
            active.add(id);
            if(known.add(id))ids.put(id);
        }
        // Never reuse a deleted word's key for a different entry, even with the same spelling.
        for(int i=0;i<saved.length();i++)if(!active.contains(ids.getString(i))&&!vacant(ids,i))ids.put(i,"retired:"+i);
        return ids;
    }
    static JSONArray aligned(JSONArray base,JSONArray local,int oldCount)throws Exception{
        if(base.length()==0)return local;
        int last=HEADER.length-1;
        SheetSlots slots=new SheetSlots(base);
        slots.matchSurvivors(base,local);
        Map<String,JSONArray> existing=new LinkedHashMap<>();
        Map<String,String> families=new HashMap<>();
        JSONArray ordered=new JSONArray().put(local.getJSONArray(0));
        for(int i=1;i<local.length();i++){
            JSONArray r=local.getJSONArray(i);
            String stable=slots.physical(r.getString(last));
            if(!stable.equals(r.getString(last)))r=new JSONArray(r.toString()).put(last,stable);
            if(existing.put(stable,r)!=null)throw new Conflict();
        }
        for(int i=1;i<base.length();i++){
            JSONArray before=base.getJSONArray(i);
            String key=before.getString(last),word=key.substring(0,key.indexOf('-'));
            String family=before.getString(last-1);
            families.put(word,family);
            JSONArray r=existing.remove(key);
            if(r==null){
                // A retired word or sense keeps its private slot for a future expansion.
                // changes() still requires the remote row to match the last verified copy.
                r=new JSONArray();
                for(int c=0;c<FIELDS.length;c++)r.put("");
                r.put(family).put(key);
            }
            ordered.put(r.put(last-1,family));
        }
        for(Map.Entry<String,JSONArray> item:existing.entrySet()){
            String key=item.getKey(),word=key.substring(0,key.indexOf('-'));
            JSONArray row=item.getValue();
            if(Integer.parseInt(word.substring(1))<oldCount){
                if(!families.containsKey(word))throw new Conflict();
                row.put(last-1,families.get(word));
            }
            ordered.put(row);
        }
        return ordered;
    }
    static JSONArray retired(JSONArray base,JSONArray rows)throws JSONException{
        JSONArray archive=new JSONArray().put(base.getJSONArray(0));
        for(int i=1;i<base.length();i++){
            if(!base.getJSONArray(i).optString(0).isEmpty()&&rows.getJSONArray(i).optString(0).isEmpty())
                archive.put(base.getJSONArray(i));
        }
        return archive;
    }
    private static boolean vacant(JSONArray ids,int i){return ids.optString(i).equals("retired:"+i)||ids.optString(i).equals("reserved:"+i);}
    static int wordCount(JSONArray ids)throws JSONException{
        int count=0;
        for(int i=0;i<ids.length();i++)if(!vacant(ids,i))count++;
        return count;
    }
    static int meaningCount(JSONArray rows)throws JSONException{
        int count=0;
        for(int i=1;i<rows.length();i++)if(!rows.getJSONArray(i).optString(0).isEmpty())count++;
        return count;
    }
    // Verify a prior write after a lost response. Never accept unrelated rows.
    static JSONArray expandedBase(JSONArray base,JSONArray rows,JSONArray remote)throws Exception{
        if(remote==null||remote.length()<base.length())throw new Conflict();
        int last=HEADER.length-1;
        Map<String,JSONArray> seen=new HashMap<>();
        for(int i=1;i<remote.length();i++){
            JSONArray r=remote.getJSONArray(i);
            if(seen.put(r.optString(last),r)!=null)throw new Conflict();
        }
        if(!remote.getJSONArray(0).toString().equals(base.getJSONArray(0).toString()))throw new Conflict();
        JSONArray result=new JSONArray(base.toString());
        for(int i=1;i<base.length();i++)if(seen.remove(base.getJSONArray(i).getString(last))==null)throw new Conflict();
        for(int i=base.length();i<rows.length();i++){
            JSONArray next=rows.getJSONArray(i);
            if(i<remote.length()){
                JSONArray actual=seen.remove(next.getString(last));
                if(actual==null||!actual.toString().equals(next.toString()))throw new Conflict();
            }
            result.put(next);
        }
        if(!seen.isEmpty())throw new Conflict();
        return result;
    }
    static JSONArray formatted(JSONArray rows,int start)throws Exception{
        JSONArray data=new JSONArray();
        JSONObject heading=new JSONObject("{\"backgroundColor\":{\"red\":0.12,\"green\":0.22,\"blue\":0.33},\"textFormat\":{\"bold\":true,\"foregroundColor\":{\"red\":1,\"green\":1,\"blue\":1}}}");
        JSONObject body=new JSONObject().put("wrapStrategy","WRAP").put("verticalAlignment","TOP");
        JSONObject grey=new JSONObject(body.toString()).put("backgroundColor",new JSONObject()
            .put("red",0.943).put("green",0.947).put("blue",0.953));
        boolean shaded=false;
        for(int r=0;r<rows.length();r++){
            int family=HEADER.length-2;
            if(r>0&&!rows.getJSONArray(r).getString(family).equals(rows.getJSONArray(r-1).getString(family)))shaded=!shaded;
            if(r<start)continue;
            JSONArray cells=new JSONArray();
            for(int c=0;c<HEADER.length;c++)cells.put(new JSONObject()
                .put("userEnteredValue",new JSONObject().put("stringValue",rows.getJSONArray(r).getString(c)))
                .put("userEnteredFormat",r==0?heading:shaded?grey:body));
            data.put(new JSONObject().put("values",cells));
        }
        return data;
    }
    // Check at the write boundary so a malformed legacy row can still receive a repair.
    private static void checkEvidence(String language,JSONArray before,JSONArray row,String where)throws Conflict{
        try{ResearchEvidence.sheet(language,before,row);}
        catch(IOException invalid){throw new Conflict(where+" · "+invalid.getMessage());}
    }
    private static void checkReading(String language,JSONArray row,int c)throws Exception{
        if((c==1||c==7||c==24||c==28)&&ReadingQuality.invalid(language,row.optString(0),row.optString(c)))
            throw new Conflict("Invalid pronunciation. Check the reading in the dictionary or spreadsheet.");
    }
    static void checkNewReadings(JSONArray rows,int start)throws Exception{
        if(rows.length()==0)return;
        String language=StudyProfile.code(rows.getJSONArray(0).optString(0));
        for(int i=Math.max(1,start);i<rows.length();i++){
            JSONArray row=rows.getJSONArray(i);
            checkEvidence(language,new JSONArray(),row,"Row "+(i+1));
            for(int c:new int[]{1,7,24,28})checkReading(language,row,c);
        }
    }
    static JSONObject create(JSONArray rows)throws Exception{
        checkNewReadings(rows,1);
        JSONArray columns=new JSONArray();
        for(int i=0;i<HEADER.length;i++)columns.put(new JSONObject().put("pixelSize",i<2?155:i==2?210:305)
            .put("hiddenByUser",i>=HEADER.length-2));
        JSONArray data=formatted(rows,0);
        JSONObject grid=new JSONObject().put("columnCount",HEADER.length).put("rowCount",1501).put("frozenRowCount",1).put("frozenColumnCount",1);
        JSONObject sheet=new JSONObject().put("properties",new JSONObject().put("title","Dictionary").put("gridProperties",grid))
            .put("data",new JSONArray().put(new JSONObject().put("columnMetadata",columns).put("rowData",data)));
        return new JSONObject().put("properties",new JSONObject().put("title","SerenReader · "+rows.getJSONArray(0).getString(0)+" dictionary "+(rows.length()<=14&&"Thai".equals(rows.getJSONArray(0).optString(0))?"preview":"sync")+""))
            .put("sheets",new JSONArray().put(sheet));
    }
    // Work on a copy. Validate every row before the caller applies any notes.
    static JSONArray notes(JSONArray base,JSONArray local,JSONArray remote)throws Exception{
        if(remote==null||remote.length()!=base.length()||local.length()!=base.length())
            throw new Conflict("The dictionary row count changed. Check added or deleted rows and their Sense IDs.");
        if(!remote.getJSONArray(0).toString().equals(base.getJSONArray(0).toString()))
            throw new Conflict("The Dictionary column headings changed. Check row 1.");
        String language=StudyProfile.code(base.getJSONArray(0).optString(0));
        JSONArray observed=new JSONArray(base.toString()),updates=new JSONArray();
        Map<String,JSONArray> byKey=new HashMap<>();
        Map<String,Integer> line=new HashMap<>();
        int last=HEADER.length-1;
        for(int i=1;i<remote.length();i++){
            JSONArray r=remote.getJSONArray(i);
            if(r.optString(last).isEmpty()||byKey.put(r.optString(last),r)!=null)
                throw new Conflict("Check the missing or duplicate Sense ID in row "+(i+1)+".");
            line.put(r.optString(last),i+1);
        }
        for(int i=1;i<base.length();i++){
            JSONArray before=base.getJSONArray(i),phone=local.getJSONArray(i);
            String key=before.getString(last);
            JSONArray sheet=byKey.get(key);
            if(sheet==null)throw new Conflict("Missing Sense ID "+key+" in the Dictionary tab.");
            if(sheet.length()!=HEADER.length||!sheet.optString(last-1).equals(before.optString(last-1)))
                throw new Conflict("Check the Family ID and columns in row "+line.get(key)+".");
            JSONArray merged=ResearchEvidence.supported(language)?new JSONArray(phone.toString()):null;
            for(int c=0;c<FIELDS.length;c++){
                String value=sheet.optString(c),old=before.getString(c);
                if(old.equals(value))continue;
                observed.getJSONArray(i).put(c,value);
                if(phone.getString(c).equals(value))continue;
                String where="Row "+line.get(key)+" · "+base.getJSONArray(0).getString(c);
                // A change to another field is compatible unless it changes which
                // word or sense this field describes. Keep true conflicts intact.
                if(before.optString(0).isEmpty()||phone.optString(0).isEmpty())
                    throw new Conflict(where+" belongs to a retired meaning. Check the original entry.");
                if(!old.equals(phone.optString(c))||!before.optString(0).equals(phone.optString(0))||
                        !before.optString(2).equals(phone.optString(2))||
                        ((c==0||c==2)&&!before.toString().equals(phone.toString())))
                    throw new Conflict(where+" changed on both sides. Compare this entry before syncing.");
                if(value.trim().startsWith("=")||value.length()>limit(c)||!(sheet.get(c) instanceof String))
                    throw new Conflict(where+textRule(c));
                if(merged!=null)merged.put(c,value);
                try{checkReading(language,sheet,c);}catch(Conflict bad){throw new Conflict(where+" has an incomplete pronunciation.");}
                if(c==2&&!PersonalLexicon.validMeaning(value))throw new Conflict(where+" needs a single meaning.");
                if(c==0&&(value.trim().isEmpty()||("Thai".equals(base.getJSONArray(0).optString(0))&&!ThaiReading.thai(value))||value.length()>180))
                    throw new Conflict(where+" needs a valid headword.");
                if(c==16&&!value.matches("Researched|Not researched"))throw new Conflict(where+" needs a research status.");
                if(!value.isEmpty()&&FIELDS[c].toLowerCase(Locale.ROOT).contains("source")&&!value.startsWith("https://"))
                    throw new Conflict(where+" needs a secure source link.");
                updates.put(new JSONArray().put(key).put(old).put(value).put(c));
            }
            if(merged!=null)checkEvidence(language,phone,merged,"Row "+line.get(key));
        }
        if(updates.length()>0&&changes(base,observed,remote).getJSONArray("data").length()!=0)throw new Conflict();
        return updates;
    }
    private static void renameSense(JSONObject e,int slot,Map<Integer,String> fields,String key)throws Exception{
        List<String> meanings=PersonalLexicon.meanings(e.getString("meaning"));
        String old=meanings.get(slot);
        JSONObject d=ResearchFile.detail(e,old),details=e.optJSONObject("senseDetails");
        boolean packed=d.has("sheetGloss")&&old.equals(d.optString("sheetGloss")+" ["+d.optString("sheetQualifier")+"]");
        String gloss=fields.getOrDefault(2,packed?d.getString("sheetGloss"):old);
        String q=fields.getOrDefault(18,d.optString(packed?"sheetQualifier":"qualifier"));
        boolean repeated=!old.equals(gloss)&&meanings.contains(gloss);
        String next=gloss;
        if(repeated||(packed&&!q.isEmpty())){
            if(q.isEmpty()||!q.equals(EntryText.qualifier(q))||!PersonalLexicon.validMeaning(q))
                throw new Conflict("Give "+key+" a short, distinct qualifier in Sheets.");
            next+=" ["+q+"]";
        }
        if(!PersonalLexicon.validMeaning(next)||!gloss.equals(PersonalLexicon.spelling(gloss))||
                (!next.equals(old)&&(meanings.contains(next)||(details!=null&&details.has(next)))))
            throw new Conflict("Check the translation and qualifier for "+key+" in Sheets. Each meaning needs a distinct label.");
        if(details==null){details=new JSONObject();e.put("senseDetails",details);}
        if(!old.equals(next)){
            JSONArray done=e.optJSONArray("researchedSenses");
            if(done!=null)for(int j=0;j<done.length();j++)if(old.equals(done.optString(j)))done.put(j,next);
            if(old.equals(e.optString("preferredMeaning")))e.put("preferredMeaning",next);
            meanings.set(slot,next);
            e.put("meaning",String.join("\n",meanings));
            details.remove(old);
        }
        if(!next.equals(gloss)){
            d.put("sheetGloss",gloss).put("sheetQualifier",q);
            d.remove("qualifier");
        }else{
            d.remove("sheetGloss");d.remove("sheetQualifier");
            if(fields.containsKey(18))d.put("qualifier",q);
        }
        if(d.length()>0)details.put(next,d);
    }
    static void applyNotes(JSONArray entries,JSONArray ids,JSONArray updates,boolean undo)throws Exception{
        Map<String,JSONObject> index=new HashMap<>();
        for(int i=0;i<entries.length();i++){
            JSONObject e=entries.getJSONObject(i);
            if(index.put(e.getString("researchId"),e)!=null)throw new Conflict();
        }
        if(undo)for(int i=updates.length()-1;i>=0;i--){
            JSONArray edit=updates.getJSONArray(i);
            if(edit.getInt(3)==-1)SheetSenses.undo(index.get(ids.getString(Integer.parseInt(edit.getString(0).substring(1).split("-")[0]))),edit);
        }
        // A repeated gloss uses a qualified local key. Resolve both columns together,
        // including on undo, so an intermediate key cannot collide with another sense.
        Map<String,Map<Integer,String>> fields=new LinkedHashMap<>();
        for(int i=0;i<updates.length();i++){
            JSONArray edit=updates.getJSONArray(i);
            int c=edit.getInt(3);
            if(c==2||c==18)fields.computeIfAbsent(edit.getString(0),k->new HashMap<>()).put(c,edit.getString(undo?1:2));
        }
        for(Map.Entry<String,Map<Integer,String>> item:fields.entrySet()){
            String key=item.getKey();
            String[] parts=key.substring(1).split("-");
            JSONObject entry=index.get(ids.getString(Integer.parseInt(parts[0])));
            renameSense(entry,Integer.parseInt(parts[1])-1,item.getValue(),key);
        }
        Map<String,String> sharedValues=new HashMap<>();
        for(int i=0;i<updates.length();i++){
            JSONArray edit=updates.getJSONArray(i);
            String[] key=edit.getString(0).substring(1).split("-");
            String id=ids.getString(Integer.parseInt(key[0]));
            JSONObject e=index.get(id);
            int slot=Integer.parseInt(key[1])-1,c=edit.getInt(3);
            if(c==-1)continue;
            String value=edit.getString(undo?1:2);
            List<String> meanings=PersonalLexicon.meanings(e.getString("meaning"));
            String sense=meanings.get(slot);
            if(c==1&&slot>0){
                JSONObject detail=ResearchFile.detail(e,sense);
                if(e.optJSONObject("senseDetails")==null)e.put("senseDetails",new JSONObject());
                if(value.isEmpty())detail.remove("senseReading");
                else detail.put("senseReading",value);
                e.getJSONObject("senseDetails").put(sense,detail);
                continue;
            }
            if(evidence(c)&&meanings.size()==1){
                // Old entries store their common bibliography on the word.
                ResearchFile.detail(e,sense).remove(FIELDS[c]);
                e.put(FIELDS[c],value);continue;
            }
            if(shared(c)&&!evidence(c)){
                String prior=sharedValues.put(id+":"+c,value);
                if(prior!=null&&!prior.equals(value))throw new Conflict("Different "+HEADER[c]+" values for the same word. Check Sense ID "+edit.getString(0)+".");
                if(c==1&&manual(e))throw new Conflict("A saved manual reading differs from Sheets. Check the pronunciation before syncing.");
                e.put(FIELDS[c],value);continue;
            }
            if(c==2||c==18)continue;
            if(c==16){
                Set<String> researched=new LinkedHashSet<>();
                for(String m:meanings)if(ResearchProgress.done(e,m))researched.add(m);
                if(value.equals("Researched"))researched.add(sense);else researched.remove(sense);
                e.put("researchedSenses",new JSONArray(researched)).put("researchStatus",researched.isEmpty()?"Needs research":"Research received");
                continue;
            }
            JSONObject d=ResearchFile.detail(e,sense);
            if(e.optJSONObject("senseDetails")==null)e.put("senseDetails",new JSONObject());
            e.getJSONObject("senseDetails").put(sense,d.put(FIELDS[c],value));
        }
    }
    static JSONObject changes(JSONArray base,JSONArray local,JSONArray remote)throws Exception{
        if(remote==null||remote.length()!=base.length()||local.length()!=base.length()
            ||!remote.getJSONArray(0).toString().equals(local.getJSONArray(0).toString()))throw new Conflict();
        Map<String,Integer> positions=new HashMap<>();
        for(int i=1;i<remote.length();i++){
            if(SheetSlots.gap(remote.getJSONArray(i)))continue;
            String key=remote.getJSONArray(i).optString(HEADER.length-1);
            if(positions.put(key,i)!=null)throw new Conflict();
        }
        JSONArray edits=new JSONArray();
        for(int i=1;i<base.length();i++){
            JSONArray old=base.getJSONArray(i),next=local.getJSONArray(i);
            if(SheetSlots.gap(old)&&old.toString().equals(next.toString()))continue;
            String key=old.getString(HEADER.length-1);
            Integer index=positions.remove(key);
            if(index==null||!key.equals(next.getString(HEADER.length-1))||!old.getString(HEADER.length-2).equals(next.getString(HEADER.length-2)))throw new Conflict();
            JSONArray actual=remote.getJSONArray(index);
            if(actual.toString().equals(next.toString()))continue;
            if(!actual.toString().equals(old.toString()))throw new Conflict("Row "+(index+1)+" differs in Sheets. Enable Receive edits from Sheets or review this row.");
            String language=StudyProfile.code(base.getJSONArray(0).optString(0));
            checkEvidence(language,old,next,"Row "+(index+1));
            for(int c=0;c<HEADER.length-1;c++)if(!next.getString(c).equals(old.getString(c))){
                checkReading(language,next,c);
                edits.put(new JSONObject().put("range","Dictionary!"+(c<26?"":"A")+(char)('A'+c%26)+(index+1))
                    .put("values",new JSONArray().put(new JSONArray().put(next.getString(c)))));
            }
        }
        return new JSONObject().put("valueInputOption","RAW").put("data",edits);
    }
}
