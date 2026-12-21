package org.lingua.reader;

import java.util.*;
import org.json.*;

public class ResearchDeliveryTest {
    public static void main(String[] args)throws Exception{
        String id="abcdefghijklmnopqrstuv",batch="0123456789abcdef";
        for(boolean check:new boolean[]{true,false})for(boolean direct:new boolean[]{true,false}){
            String rules=ResearchDelivery.options(check,direct,id,batch);
            assert rules.contains(id)==(check||direct);
            assert rules.contains(batch)==direct;
            assert rules.contains("Dictionary check enabled")==check;
        }
        JSONObject old=new JSONObject().put("word","อ่าน").put("source","th").put("target","en").put("researchId","1").put("meaning","study");
        JSONObject word=ResearchJsonTest.word(old);
        JSONObject m=word.getJSONArray("meanings").getJSONObject(0);
        m.put("relatedEntries","เรียน").put("usageDistinction","contrast").put("researchNotes","evidence");
        String key=m.getString("key");
        JSONObject request=new JSONObject().put("delivery",batch).put("level","T").put("keys",new JSONArray().put("L"+key.substring(1)));
        JSONArray rows=new JSONArray().put(new JSONArray(Arrays.asList(ResearchDelivery.HEADER)));
        assert ResearchDelivery.collect(rows,request).isEmpty();
        JSONObject raw=new JSONObject().put("words",new JSONArray().put(word));
        rows.put(new JSONArray().put(batch).put("อ่าน").put(raw.toString()));
        JSONArray entries=new JSONArray().put(old);
        ResearchBatch.Result result=ResearchBatch.review(ResearchDelivery.collect(rows,request),entries);
        assert result.changes.size()==1&&result.clarified.contains(0);
        JSONObject changed=result.changes.get(0).after;
        assert ResearchFile.detail(changed,"read").getString("relatedEntries").equals("เรียน");
        JSONArray full=DictionarySync.rows(new JSONArray().put(changed),new JSONArray().put("1"));
        assert full.getJSONArray(1).getString(34).equals("contrast");
        JSONArray legacy=new JSONArray(full.toString());
        for(int i=0;i<2;i++)for(int j=0;j<3;j++)legacy.getJSONArray(i).remove(33);
        JSONArray migrated=DictionarySync.upgrade(legacy);
        assert migrated.getJSONArray(1).getString(37).equals("W0-1");
        assert DictionarySync.changes(migrated,full,migrated).getJSONArray("data").length()==3;
        m.put("key","Related").put("previousMeaning","study").put("researchNotes","Source https://example.org/a");
        rows.getJSONArray(1).put(2,raw.toString());
        try{ResearchDelivery.collect(rows,request);throw new AssertionError();}catch(java.io.IOException expected){}
        result=ResearchBatch.review(raw.toString(),entries);
        assert result.related.contains(0)&&result.changes.size()==1;
        m.put("previousMeaning","missing");
        assert ResearchBatch.review(raw.toString(),entries).changes.isEmpty();
        System.out.println("Sheet deliveries, switches, reciprocal updates and migration passed");
    }
}
