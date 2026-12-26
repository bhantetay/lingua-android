package org.lingua.reader;

import org.json.*;

public class SheetSensesTest {
    public static void main(String[] args)throws Exception{
        JSONArray entries=new JSONArray().put(new JSONObject().put("researchId","a").put("source","Thai")
            .put("target","English").put("word","จาน").put("meaning","plate").put("notes","private"));
        JSONArray ids=new JSONArray().put("a"),base=DictionarySync.rows(entries,ids);
        JSONArray second=new JSONArray(base.getJSONArray(1).toString()).put(2,"dish").put(18,"serving").put(37,"W0-2");
        JSONArray third=new JSONArray(second.toString()).put(18,"antenna").put(37,"W0-3");
        JSONArray remote=new JSONArray().put(base.getJSONArray(0)).put(third).put(base.getJSONArray(1)).put(second);
        SheetSenses incoming=new SheetSenses(base,remote);
        JSONArray edits=DictionarySync.notes(base,base,incoming.existing);
        JSONArray observed=new JSONArray(base.toString());
        incoming.append(entries,ids,observed,edits);
        assert entries.getJSONObject(0).getString("meaning").equals("plate\ndish\ndish [antenna]");
        assert entries.getJSONObject(0).getString("notes").equals("private");
        SheetReview review=new SheetReview(base,observed,edits);
        assert review.approval&&review.words.size()==1&&review.additions==2&&review.changes==0;
        JSONArray merged=DictionarySync.aligned(observed,DictionarySync.rows(entries,ids),1);
        assert DictionarySync.changes(observed,merged,remote).getJSONArray("data").length()==0;
        assert new SheetSenses(observed,remote).added.length()==0;
        DictionarySync.applyNotes(entries,ids,edits,true);
        assert DictionarySync.rows(entries,ids).toString().equals(base.toString());
        try{new SheetSenses(base,new JSONArray(remote.toString()).put(second));throw new AssertionError();}
        catch(DictionarySync.Conflict expected){}
        third.put(37,"W0-4");
        try{new SheetSenses(base,remote).append(new JSONArray(entries.toString()),ids,new JSONArray(base.toString()),new JSONArray());throw new AssertionError();}
        catch(DictionarySync.Conflict expected){}
    }
}
