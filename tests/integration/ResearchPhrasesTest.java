package org.lingua.reader;

import java.util.*;
import org.json.*;

public class ResearchPhrasesTest {
    static JSONObject phrase(JSONObject parent)throws Exception{
        JSONObject result=ResearchJsonTest.word(parent).put("word","อ่านออก").put("entryType","Expression").put("phraseOf","อ่าน");
        JSONObject sense=result.getJSONArray("meanings").getJSONObject(0);
        sense.put("status","Ready").put("reading","àan àwk").put("meaning","decipher");
        for(int i=0;i<3;i++)sense.getJSONArray("examples").getJSONObject(i)
            .put("original","อ่านออก "+i).put("translation","decipher "+i);
        return result;
    }
    static String reply(JSONObject... words)throws Exception{
        return new JSONObject().put("words",new JSONArray(Arrays.asList(words))).toString();
    }
    public static void main(String[] args)throws Exception{
        JSONObject entry=new JSONObject().put("word","อ่าน").put("source","th").put("target","en").put("researchId","primary").put("meaning","study");
        JSONObject base=ResearchJsonTest.word(entry),phrase=phrase(entry);
        JSONArray data=new JSONArray().put(entry);
        String snapshot=data.toString(),raw=reply(base,phrase);
        ResearchBatch.Result result=ResearchBatch.review(raw,data);
        assert result.issues.isEmpty():result.issues.get(0).reason;
        assert result.changes.size()==2&&snapshot.equals(data.toString());
        JSONArray saved=new JSONArray();
        for(ResearchFile.Proposal p:result.changes){
            p.after.put("researchStatus","Research received");
            result.remember(p.index,p.after);saved.put(p.after);
        }
        JSONObject fresh=saved.getJSONObject(1);
        assert fresh.getString("word").equals("อ่านออก")&&fresh.getString("phraseOf").equals("อ่าน");
        assert fresh.getString("entryType").equals("Expression")&&ResearchProgress.done(fresh,"decipher");
        assert ResearchFile.detail(fresh,"decipher").getString("example3").equals("อ่านออก 2");
        assert DictionarySync.all(saved).length()==2;
        ResearchBatch.Result replay=ResearchBatch.review(raw,saved);
        assert replay.changes.isEmpty()&&replay.imported.size()==2;
        ResearchBatch.Result partial=ResearchBatch.review(raw,new JSONArray().put(saved.getJSONObject(0)));
        assert partial.changes.size()==1&&partial.imported.size()==1&&partial.issues.isEmpty();
        assert partial.changes.get(0).after.getString("word").equals("อ่านออก");
        fresh.remove("researchReceipt");
        assert ResearchBatch.review(reply(phrase),new JSONArray().put(entry).put(fresh)).issues.size()==1;
        String key=base.getJSONArray("meanings").getJSONObject(0).getString("key");
        JSONObject event=new JSONObject().put("delivery","sample").put("level","T").put("keys",new JSONArray().put("L"+key.substring(1)));
        JSONArray rows=new JSONArray().put(new JSONArray(Arrays.asList(ResearchDelivery.HEADER)))
            .put(new JSONArray().put("sample").put("อ่านออก").put(reply(phrase)));
        assert ResearchDelivery.collect(rows,event).isEmpty();
        rows.put(new JSONArray().put("sample").put("อ่าน").put(reply(base)));
        assert ResearchBatch.review(ResearchDelivery.collect(rows,event),data).changes.size()==2;
        JSONObject malformed=phrase(entry);
        malformed.getJSONArray("meanings").getJSONObject(0).getJSONArray("examples").remove(1);
        ResearchBatch.Result mixed=ResearchBatch.review(reply(base,malformed),data);
        assert mixed.changes.size()==1&&mixed.issues.size()==1;
        assert ResearchBatch.review(reply(phrase(entry).put("to","si")),data).changes.isEmpty();
        assert ResearchBatch.review(reply(phrase(entry).put("word","ผิด")),data).changes.isEmpty();
        phrase.put("expandBase",true);
        assert ResearchBatch.review(reply(phrase),data).changes.isEmpty();
        phrase.getJSONArray("meanings").getJSONObject(0).put("status","Replace").put("researchNotes","Confirmed https://example.org/1");
        ResearchBatch.Result expansion=ResearchBatch.review(reply(phrase),data);
        assert expansion.changes.size()==1&&expansion.changes.get(0).before==entry;
        assert expansion.changes.get(0).after.getString("word").equals("อ่านออก")&&data.toString().equals(snapshot);
        List<Integer> bounds=Arrays.asList(0,4,7,10);
        Set<String> known=new HashSet<>(Arrays.asList("อ่านออก","อ่านออกเลย"));
        List<int[]> spans=ResearchPhrases.merge("อ่านออกเลย",bounds,ReadingIntelligence.merge("อ่านออกเลย",bounds,Collections.emptyList()),known);
        assert spans.size()==1&&spans.get(0)[1]==10;
        System.out.println("Phrase creation, import, expansion, duplicate, replay and selection checks passed");
    }
}
