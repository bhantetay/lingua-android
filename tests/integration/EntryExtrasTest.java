package org.lingua.reader;

import org.json.JSONObject;
import org.json.JSONArray;

public class EntryExtrasTest {
    public static void main(String[] args)throws Exception{
        JSONObject base=new JSONObject(),sense=new JSONObject().put("example","Visible in the main entry");
        assert !EntryExtras.usage(base,sense,true);
        for(int n=1;n<ReviewFields.EXAMPLES.length;n++){
            for(String field:ReviewFields.EXAMPLES[n]){
                assert EntryExtras.usage(base,new JSONObject().put(field,"sample"),false);
            }
        }
        assert EntryExtras.usage(base,new JSONObject().put("usageDistinction","Use for staying in touch"),false);
        assert EntryExtras.usage(base,new JSONObject().put("relatedEntries","linked word"),false);
        assert !EntryExtras.usage(base,new JSONObject().put("grammar","[Function: Permission]"),false);
        assert EntryExtras.usage(base,new JSONObject().put("grammar","[Function: Permission] Before the action."),false);
        assert !EntryExtras.present(new JSONObject().put("family"," - "),"family");
        base.put("additionalContexts",new JSONArray().put("a saved passage"));
        assert EntryExtras.usage(base,sense,true);
        assert !EntryExtras.usage(base,sense,false);
        JSONObject thai=new JSONObject().put("source","Thai").put("word","เรา")
            .put("meaning","I\nwe").put("references","https://example.org/general");
        assert !EntryExtras.origin(thai);
        for(String key:new String[]{"etymology","region","regionalUsage","centralThai","originSource"}){
            for(Object blank:new Object[]{""," - ","—","–",JSONObject.NULL}){
                thai.put(key,blank);
                assert !EntryExtras.origin(thai):key;
            }
            thai.put(key," saved note ");
            assert EntryExtras.origin(thai)&&EntryExtras.evidence(thai,key).equals("saved note");
            thai.remove(key);
        }
        JSONObject second=new JSONObject().put("originSource","https://example.org/a#page=5\r\n-\nhttps://example.org/a#page=5\nPrint edition");
        thai.put("senseDetails",new JSONObject().put("we",second));
        String before=thai.toString();
        assert EntryExtras.origin(thai);
        assert EntryExtras.senseSources(thai,"I").isEmpty();
        assert EntryExtras.senseSources(thai,"we").size()==2;
        assert EntryExtras.senseSources(thai,"we").contains("https://example.org/a#page=5");
        assert EntryExtras.senseSources(thai,"we").contains("Print edition");
        assert before.equals(thai.toString());
        thai.put("originSource","https://example.org/shared");
        assert EntryExtras.senseSources(thai,"I").contains("https://example.org/shared");
        assert !EntryExtras.senseSources(thai,"we").contains("https://example.org/shared");
        second.put("originSource","");
        assert EntryExtras.senseSources(thai,"we").isEmpty();
        thai.getJSONObject("senseDetails").put("I",new JSONObject().put("originSource",""));
        assert !EntryExtras.origin(thai);
        assert EntryExtras.trailingSource("เฮา https://example.org/a#page=8")==4;
        assert EntryExtras.trailingSource("https://example.org/")==0;
        assert EntryExtras.trailingSource("https://example.org/ in context")==-1;
        assert EntryExtras.trailingSource("https://user@example.org/a")==-1;
        assert EntryExtras.trailingSource("No verified source")==-1;
        System.out.println("Deferred dictionary details and shared contexts passed");
    }
}
