package org.lingua.reader;

import org.json.*;
import java.util.*;

public class ResearchJsonTest {
    static JSONObject sense(String key,String meaning)throws Exception{
        JSONObject m=new JSONObject().put("key",key).put("meaning",meaning).put("partOfSpeech","Verb")
            .put("definition","Definition").put("status","Replace").put("usage","Usage").put("reading","àan");
        JSONArray examples=new JSONArray();
        for(int i=1;i<=3;i++)examples.put(new JSONObject().put("original","อ่าน "+i).put("translation","I "+meaning+" "+i)
            .put("reading","àan "+i).put("source","https://example.org/"+i));
        return m.put("examples",examples).put("comparison",new JSONObject().put("original","Thai").put("english","English").put("contrast","Difference"));
    }
    static JSONObject word(JSONObject entry)throws Exception{
        String key="T"+ResearchBatch.key(entry,ResearchFile.revision(entry),0).substring(1);
        return new JSONObject().put("word",entry.getString("word")).put("from","th").put("to","en")
            .put("meanings",new JSONArray().put(sense(key,"read")));
    }
    public static void main(String[] args)throws Exception{
        JSONObject old=new JSONObject().put("word","อ่าน").put("meaning","study").put("source","th").put("target","en").put("researchId","1");
        JSONObject other=new JSONObject(old.toString()).put("word","ทดสอบ").put("researchId","2");
        JSONArray entries=new JSONArray().put(old).put(other);
        JSONObject named=new JSONObject(old.toString()).put("source","Thai").put("target","English");
        JSONObject coded=word(named);
        JSONObject opposite=new JSONObject().put("type","Opposite").put("original","a").put("reading","a")
            .put("english","one").put("distinction","first").put("source","https://example.org/a");
        JSONArray opposites=new JSONArray().put(opposite).put(new JSONObject(opposite.toString()).put("original","b"));
        coded.getJSONArray("meanings").getJSONObject(0).put("antonyms",opposites);
        JSONObject reply=new JSONObject().put("words",new JSONArray().put(coded));
        JSONArray namedEntries=new JSONArray().put(named);
        assert ResearchBatch.review(reply.toString(),namedEntries).changes.size()==1;
        coded.put("from","fr");
        assert ResearchBatch.review(reply.toString(),namedEntries).changes.isEmpty();
        coded.put("from","th");
        opposites.put(opposite);
        assert ResearchBatch.review(reply.toString(),namedEntries).changes.isEmpty();
        JSONObject first=word(old),second=word(other);
        JSONArray meanings=first.getJSONArray("meanings");
        String key=meanings.getJSONObject(0).getString("key");
        meanings.put(sense(key,"interpret").put("status","Add"));
        second.getJSONArray("meanings").getJSONObject(0).getJSONArray("examples").remove(2);
        String raw="Reply\n```json\n"+new JSONObject().put("words",new JSONArray().put(first).put(second))+"\n```";
        ResearchBatch.Result r=ResearchBatch.review(raw.replace("]}\n", "],}\n"),entries);
        assert r.changes.size()==1&&r.issues.size()==1;
        assert r.repair().contains("ทดสอบ")&&!r.repair().contains(key);
        JSONObject after=r.changes.get(0).after;
        assert after.getString("meaning").equals("read\ninterpret");
        assert ResearchFile.detail(after,"read").getString("breakdown").equals("Thai ~ English ~ Difference");
        after.put("researchStatus","Research received");
        r.remember(0,after);
        entries.put(0,after);
        ResearchBatch.Result repeat=ResearchBatch.review(raw,entries);
        assert repeat.changes.isEmpty()&&repeat.imported.size()==1&&repeat.issues.size()==1;
        JSONObject reordered=word(after);
        String key2="T"+ResearchBatch.key(after,ResearchFile.revision(after),1).substring(1);
        JSONObject move=sense(key2,"interpret");
        JSONArray pair=reordered.getJSONArray("meanings");
        JSONObject read=pair.getJSONObject(0);
        pair.put(0,move);pair.put(read);
        JSONObject payload=new JSONObject().put("words",new JSONArray().put(reordered));
        ResearchBatch.Result sorted=ResearchBatch.review(payload.toString(),entries);
        assert sorted.changes.get(0).after.getString("preferredMeaning").equals("interpret");
        move.put("status","Remove").put("definition","Duplicate of read").put("researchNotes","Evidence https://example.org/read");
        ResearchFile.Proposal removal=ResearchBatch.review(payload.toString(),entries).changes.get(0);
        assert removal.after.getString("meaning").equals("read");
        assert removal.removals.get("interpret").equals("Duplicate of read\nEvidence https://example.org/read");
        move.put("status","Replace").getJSONArray("examples").remove(2);
        ResearchBatch.Result incomplete=ResearchBatch.review(payload.toString(),entries);
        assert incomplete.issues.get(0).reason.contains("interpret")&&incomplete.changes.isEmpty();
        after.put("meaning","manual");
        assert ResearchBatch.review(raw,entries).imported.isEmpty();
        assert ResearchLevel.STANDARD.instructions("","").contains(ResearchJson.RULES);
        System.out.println("JSON additions, mixed review, repairs, repeat and later edits passed");
    }
}
