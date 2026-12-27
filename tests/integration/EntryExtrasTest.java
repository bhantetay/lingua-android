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
        System.out.println("Deferred dictionary details and shared contexts passed");
    }
}
