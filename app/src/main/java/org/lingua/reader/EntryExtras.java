package org.lingua.reader;

import org.json.JSONArray;
import org.json.JSONObject;

/** Decide which disclosures have content without building every example and link. */
final class EntryExtras {
    private EntryExtras(){}
    static boolean present(JSONObject data,String key){
        String value=data.optString(key).trim();
        return !value.isEmpty()&&!value.equals("-");
    }
    static boolean usage(JSONObject entry,JSONObject detail,boolean shared){
        if(present(detail,"usageDistinction")||present(detail,"relatedEntries"))return true;
        for(String key:new String[]{"usage","grammar"})
            if(present(detail,key)&&!GrammarUses.display(key,detail.optString(key)).isEmpty())return true;
        for(int n=1;n<ReviewFields.EXAMPLES.length;n++)
            for(String field:ReviewFields.EXAMPLES[n])if(present(detail,field))return true;
        if(!shared)return false;
        JSONArray extra=entry.optJSONArray("additionalContexts");
        return present(entry,"context")||present(entry,"bookContext")||extra!=null&&extra.length()>0;
    }
}
