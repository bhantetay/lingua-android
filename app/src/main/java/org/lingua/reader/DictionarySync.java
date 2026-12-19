package org.lingua.reader;

import java.io.IOException;
import java.util.*;
import org.json.*;

/** Five fixed entries. Only usage notes can return from the sheet. */
final class DictionarySync {
    static final String[] HEADER={"Thai","Romanization","English","Usage notes","Definition","Grammar",
        "Example","Example reading","Example translation","Example source","Word family","Literal meaning",
        "Distinctions","Antonyms","Etymology","Region","Research","Family ID","Sense ID"};
    static final class Conflict extends IOException {}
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
    private static boolean thaiEnglish(JSONObject e){
        return e.optString("source").matches("(?i)thai|th(-TH)?")&&e.optString("target").matches("(?i)english|en(-[A-Z]{2})?");
    }
    // Only join explicit Thai relatives, never similar English glosses or substrings.
    private static boolean mentions(JSONObject e,JSONObject other){
        String term=PersonalLexicon.spelling(other.optString("word"));
        if(term.isEmpty())return false;
        for(String m:ResearchFile.senses(e)){
            String family=ResearchFile.detail(e,m).optString("family");
            for(String token:family.split("[^ก-๛]+"))if(term.equals(token))return true;
        }
        return false;
    }
    static JSONArray rows(JSONArray vocab,JSONArray ids)throws Exception{
        if(ids.length()!=5)throw new Conflict();
        Map<String,JSONObject> selected=new LinkedHashMap<>();
        for(int i=0;i<5;i++)selected.put(ids.getString(i),null);
        if(selected.size()!=5)throw new Conflict();
        for(int i=0;i<vocab.length();i++){
            JSONObject e=vocab.optJSONObject(i);
            if(e==null)continue;
            String id=e.optString("researchId");
            if(selected.containsKey(id)&&(selected.put(id,e)!=null||!thaiEnglish(e)))throw new Conflict();
        }
        JSONArray out=new JSONArray().put(new JSONArray(Arrays.asList(HEADER)));
        List<JSONObject> entries=new ArrayList<>(selected.values());
        if(entries.contains(null))throw new Conflict();
        int[] group={0,1,2,3,4};
        for(int i=0;i<5;i++)for(int j=i+1;j<5;j++){
            JSONObject a=entries.get(i),b=entries.get(j);
            if(mentions(a,b)||mentions(b,a)){
                int from=group[j],to=group[i];
                for(int k=0;k<5;k++)if(group[k]==from)group[k]=to;
            }
        }
        Set<String> words=new HashSet<>();
        for(int g=0;g<5;g++)for(int n=0;n<5;n++){
            if(group[n]!=g)continue;
            JSONObject e=entries.get(n);
            if(e==null||ResearchFile.senses(e).isEmpty())throw new Conflict();
            String w=PersonalLexicon.spelling(e.getString("word"));
            if(w.isEmpty()||!words.add(w))throw new Conflict();
            String sound=e.optString("pronunciation");
            if(w.equals(e.optString("thaiReadingWord"))&&!e.optString("thaiReading").isEmpty())sound=e.optString("thaiReading");
            int slot=0;
            for(String m:PersonalLexicon.meanings(e.optString("meaning"))){
                JSONObject d=ResearchFile.detail(e,m);
                String gloss=(m+" "+EntryText.marker(ResearchFile.role(e,m))).trim()+EntryText.suffix(d.optString("qualifier"));
                JSONArray row=new JSONArray().put(w).put(LearnerReading.display(w,sound)).put(gloss)
                    .put(d.optString("usage")).put(d.optString("definition")).put(d.optString("grammar"))
                    .put(d.optString("example")).put(LearnerReading.display(d.optString("example"),d.optString("exampleReading")))
                    .put(d.optString("exampleTranslation")).put(d.optString("exampleSource")).put(d.optString("family"))
                    .put(d.optString("literalMeaning")).put(d.optString("distinction")).put(d.optString("antonyms"))
                    .put(e.optString("etymology")).put(e.optString("region")).put(ResearchProgress.done(e,m)?"Researched":"")
                    .put("F"+g).put("W"+n+"-"+(++slot));
                if(out.length()>100||row.toString().length()>30000)throw new Conflict();
                out.put(row);
            }
        }
        return out;
    }
    static JSONObject create(JSONArray rows)throws Exception{
        JSONArray columns=new JSONArray(),data=new JSONArray();
        for(int i=0;i<HEADER.length;i++)columns.put(new JSONObject().put("pixelSize",i<2?155:i==2?210:305)
            .put("hiddenByUser",i>=HEADER.length-2));
        JSONObject heading=new JSONObject("{\"backgroundColor\":{\"red\":0.12,\"green\":0.22,\"blue\":0.33},\"textFormat\":{\"bold\":true,\"foregroundColor\":{\"red\":1,\"green\":1,\"blue\":1}}}");
        JSONObject body=new JSONObject().put("wrapStrategy","WRAP").put("verticalAlignment","TOP");
        JSONObject grey=new JSONObject(body.toString()).put("backgroundColor",new JSONObject()
            .put("red",0.943).put("green",0.947).put("blue",0.953));
        boolean shaded=false;
        for(int r=0;r<rows.length();r++){
            int family=HEADER.length-2;
            if(r>0&&!rows.getJSONArray(r).getString(family).equals(rows.getJSONArray(r-1).getString(family)))shaded=!shaded;
            JSONArray cells=new JSONArray();
            for(int c=0;c<HEADER.length;c++)cells.put(new JSONObject()
                .put("userEnteredValue",new JSONObject().put("stringValue",rows.getJSONArray(r).getString(c)))
                .put("userEnteredFormat",r==0?heading:shaded?grey:body));
            data.put(new JSONObject().put("values",cells));
        }
        JSONObject grid=new JSONObject().put("columnCount",26).put("rowCount",101).put("frozenRowCount",1).put("frozenColumnCount",1);
        JSONObject sheet=new JSONObject().put("properties",new JSONObject().put("title","Dictionary").put("gridProperties",grid))
            .put("data",new JSONArray().put(new JSONObject().put("columnMetadata",columns).put("rowData",data)));
        return new JSONObject().put("properties",new JSONObject().put("title","Lingua · Dictionary sync test"))
            .put("sheets",new JSONArray().put(sheet));
    }
    // Work on a copy. Validate every row before the caller applies any notes.
    static JSONArray notes(JSONArray base,JSONArray local,JSONArray remote)throws Exception{
        if(remote==null||remote.length()!=base.length()||local.length()!=base.length())throw new Conflict();
        JSONArray merged=new JSONArray(local.toString()),updates=new JSONArray();
        Map<String,JSONArray> byKey=new HashMap<>();
        int last=HEADER.length-1;
        for(int i=1;i<remote.length();i++){
            JSONArray r=remote.getJSONArray(i);
            if(byKey.put(r.optString(last),r)!=null)throw new Conflict();
        }
        for(int i=1;i<base.length();i++){
            JSONArray before=base.getJSONArray(i),phone=merged.getJSONArray(i);
            String key=before.getString(last);
            JSONArray sheet=byKey.get(key);
            if(sheet==null)throw new Conflict();
            String value=sheet.optString(3),old=before.getString(3);
            if(old.equals(value)||phone.getString(3).equals(value))continue;
            if(!old.equals(phone.getString(3))||value.trim().isEmpty()||value.trim().startsWith("=")
                ||value.length()>4000||!(sheet.get(3) instanceof String))throw new Conflict();
            for(int c:new int[]{0,2,last})if(!before.getString(c).equals(phone.getString(c)))throw new Conflict();
            phone.put(3,value);
            updates.put(new JSONArray().put(key).put(old).put(value));
        }
        if(updates.length()>0&&changes(base,merged,remote).getJSONArray("data").length()!=0)throw new Conflict();
        return updates;
    }
    static void applyNotes(JSONArray entries,JSONArray ids,JSONArray updates,boolean undo)throws Exception{
        List<JSONObject> targets=new ArrayList<>();
        for(int i=0;i<updates.length();i++){
            JSONArray edit=updates.getJSONArray(i);
            String[] key=edit.getString(0).substring(1).split("-");
            String id=ids.getString(Integer.parseInt(key[0]));
            JSONObject entry=null;
            for(int k=0;k<entries.length();k++){
                JSONObject e=entries.optJSONObject(k);
                if(e!=null&&id.equals(e.optString("researchId"))){
                    if(entry!=null)throw new Conflict();
                    entry=e;
                }
            }
            if(entry==null)throw new Conflict();
            String sense=PersonalLexicon.meanings(entry.getString("meaning")).get(Integer.parseInt(key[1])-1);
            JSONObject d=ResearchFile.detail(entry,sense);
            if(!d.optString("usage").equals(edit.getString(undo?2:1)))throw new Conflict();
            if(entry.optJSONObject("senseDetails")==null)entry.put("senseDetails",new JSONObject());
            entry.getJSONObject("senseDetails").put(sense,d);
            targets.add(d);
        }
        for(int i=0;i<targets.size();i++)targets.get(i).put("usage",updates.getJSONArray(i).getString(undo?1:2));
    }
    static JSONObject changes(JSONArray base,JSONArray local,JSONArray remote)throws Exception{
        if(remote==null||remote.length()!=base.length()||local.length()!=base.length()
            ||!remote.getJSONArray(0).toString().equals(local.getJSONArray(0).toString()))throw new Conflict();
        Map<String,Integer> positions=new HashMap<>();
        for(int i=1;i<remote.length();i++){
            String key=remote.getJSONArray(i).optString(HEADER.length-1);
            if(positions.put(key,i)!=null)throw new Conflict();
        }
        JSONArray edits=new JSONArray();
        for(int i=1;i<base.length();i++){
            JSONArray old=base.getJSONArray(i),next=local.getJSONArray(i);
            String key=old.getString(HEADER.length-1);
            Integer index=positions.remove(key);
            if(index==null||!key.equals(next.getString(HEADER.length-1))||!old.getString(HEADER.length-2).equals(next.getString(HEADER.length-2)))throw new Conflict();
            JSONArray actual=remote.getJSONArray(index);
            if(actual.toString().equals(next.toString()))continue;
            if(!actual.toString().equals(old.toString()))throw new Conflict();
            for(int c=0;c<HEADER.length-1;c++)if(!next.getString(c).equals(old.getString(c)))
                edits.put(new JSONObject().put("range","Dictionary!"+(char)('A'+c)+(index+1))
                    .put("values",new JSONArray().put(new JSONArray().put(next.getString(c)))));
        }
        return new JSONObject().put("valueInputOption","RAW").put("data",edits);
    }
}
