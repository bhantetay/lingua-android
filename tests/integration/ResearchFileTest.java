package org.lingua.reader;

import java.io.IOException;
import java.util.*;
import org.json.*;

public class ResearchFileTest {
    static void reject(String file,JSONArray entries)throws Exception{
        try{ResearchFile.parse(file,entries);throw new AssertionError("Accepted invalid research");}
        catch(IOException expected){}
    }
    public static void main(String[] args)throws Exception{
        JSONObject e=new JSONObject().put("word","เลือก").put("source","th").put("target","en")
            .put("meaning","choose, pick\nelect").put("preferredMeaning","elect")
            .put("researchId",UUID.randomUUID().toString()).put("notes","private")
            .put("context","=example, \"quoted\"\nsecond line").put("thaiReading","manual")
            .put("senseDetails",new JSONObject().put("elect",new JSONObject().put("definition","Decide by voting.")));
        JSONArray entries=new JSONArray().put(e);
        String original=e.toString();
        String csv=ResearchFile.write(Collections.singletonList(e),true);
        assert csv.contains("'=example")&&!csv.contains("private");
        assert ResearchFile.parse(csv,entries).isEmpty();
        JSONObject edit=ResearchFile.parse(csv.replace("choose, pick","choose"),entries).get(0).after;
        assert edit.getString("meaning").equals("elect\nchoose");
        assert ResearchFile.detail(edit,"elect").getString("definition").equals("Decide by voting.");
        String json=ResearchFile.write(Collections.singletonList(e),false);
        assert ResearchFile.parse(json,entries).isEmpty();
        JSONObject file=new JSONObject(json);
        JSONArray rows=file.getJSONArray("rows");
        JSONObject first=rows.getJSONObject(0);
        assert first.getString("translation").equals("elect");
        assert ResearchFile.review(json,entries).unchanged.equals(Collections.singletonList(0));
        JSONObject fresh=new JSONObject(first.toString()).put("entry","NEW").put("revision","")
            .put("source","Thai").put("target","English");
        JSONArray additions=new JSONArray().put(fresh).put(new JSONObject(fresh.toString()).put("word","ใหม่").put("translation","new"));
        ResearchBatch.Result reviewed=ResearchFile.review(new JSONObject().put("format","lingua-research-1").put("rows",additions).toString(),entries);
        assert reviewed.issues.size()==1&&reviewed.changes.size()==1;
        assert reviewed.changes.get(0).index>=entries.length();
        assert reviewed.changes.get(0).after.getString("word").equals("ใหม่");
        assert entries.length()==1;
        first.put("translation","vote for").put("definition","").put("notes","attack");
        rows.put(new JSONObject(first.toString()).put("sense","S3").put("translation","select").put("definition","Test sense"));
        JSONObject after=ResearchFile.parse(file.toString(),entries).get(0).after;
        assert after.getString("meaning").equals("vote for\nchoose, pick\nselect");
        assert ResearchFile.detail(after,"vote for").has("definition");
        assert ResearchFile.detail(after,"select").getString("definition").equals("Test sense");
        assert after.getString("notes").equals("private")&&after.getString("thaiReading").equals("manual");
        assert e.toString().equals(original);
        reject(json.replace("elect","choose, pick"),entries);
        reject(json.replace("S2","S1"),entries);
        reject(json.replace("เลือก","other"),entries);
        reject(json,new JSONArray().put(e).put(e));
        reject("{[[[[[]]]]]}",entries);
        e.put("context","edited");
        reject(json,entries);
        entries.put(new JSONObject(e.toString()).put("word","other"));
        assert ResearchFile.overlaps(entries).contains("other");
        entries.getJSONObject(1).put("source","fr");
        assert !ResearchFile.overlaps(entries).contains("other");
        System.out.println("Research file checks passed");
    }
}
