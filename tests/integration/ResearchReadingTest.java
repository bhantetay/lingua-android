package org.lingua.reader;
import org.json.*;

public class ResearchReadingTest {
    public static void main(String[] args)throws Exception{
        JSONObject e=new JSONObject().put("source","Thai").put("target","English").put("researchId","id")
            .put("word","อ่าน").put("meaning","read").put("pronunciation","8").put("thaiReadingWord","อ่าน").put("thaiReading","")
            .put("researchStatus","Research received").put("researchedSenses",new JSONArray().put("read"));
        JSONArray entries=new JSONArray().put(e),ids=DictionarySync.all(entries);
        JSONArray bad=DictionarySync.rows(entries,ids),good=new JSONArray(bad.toString());
        good.getJSONArray(1).put(1,"àan");
        try{DictionarySync.create(bad);throw new AssertionError();}catch(DictionarySync.Conflict expected){}
        try{DictionarySync.changes(good,bad,good);throw new AssertionError();}catch(DictionarySync.Conflict expected){}
        JSONArray changes=DictionarySync.notes(bad,bad,good);
        JSONArray copy=new JSONArray(entries.toString());
        DictionarySync.applyNotes(copy,ids,changes,false);
        assert DictionarySync.rows(copy,ids).toString().equals(good.toString());
        copy.getJSONObject(0).put("thaiReading","aan:L");
        try{DictionarySync.applyNotes(copy,ids,changes,false);throw new AssertionError();}catch(DictionarySync.Conflict expected){}
        JSONObject w=ResearchJsonTest.word(e);
        JSONObject sense=w.getJSONArray("meanings").getJSONObject(0).put("status","Ready");
        ResearchBatch.Result fixed=ResearchBatch.review(ResearchPhrasesTest.reply(w),entries);
        assert fixed.issues.isEmpty()&&fixed.changes.size()==1;
        assert fixed.changes.get(0).after.getString("pronunciation").equals("àan");
        for(String invalid:new String[]{"8","a","t","turn42search0"}){
            sense.put("reading",invalid);
            ResearchBatch.Result rejected=ResearchBatch.review(ResearchPhrasesTest.reply(w),entries);
            assert rejected.issues.size()==1&&rejected.changes.isEmpty();
        }
        System.out.println("Legacy reading repair, manual protection and outbound validation passed");
    }
}
