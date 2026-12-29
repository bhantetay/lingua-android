package org.lingua.reader;

import org.json.JSONArray;
import org.json.JSONObject;
import java.util.LinkedHashSet;
import java.util.Set;

/** Decide which disclosures have content without building every example and link. */
final class EntryExtras {
    private EntryExtras(){}
    static boolean present(JSONObject data,String key){
        String value=data.optString(key).trim();
        return !value.isEmpty()&&!value.equals("-");
    }
    // History and geography are shared by the word. Sheets can also supply
    // separate origin citations for individual meanings.
    static String evidence(JSONObject data,String key){
        return data.isNull(key)?"":clean(data.optString(key));
    }
    private static String clean(String raw){
        String value=raw.trim();
        return value.equals("-")||value.equals("—")||value.equals("–")?"":value;
    }
    static boolean origin(JSONObject entry){
        for(String key:new String[]{"etymology","region","regionalUsage","centralThai"})
            if(!evidence(entry,key).isEmpty())return true;
        if(!entry.has("originSource")&&!entry.has("senseDetails"))return false;
        for(String sense:ResearchFile.senses(entry))
            if(!senseSources(entry,sense).isEmpty())return true;
        return false;
    }
    static int trailingSource(String line){
        int at=line.lastIndexOf("https://");
        if(at<0||at>0&&!Character.isWhitespace(line.charAt(at-1)))return -1;
        return ReviewFields.sourceHost(line.substring(at)).isEmpty()?-1:at;
    }
    static Set<String> senseSources(JSONObject entry,String sense){
        JSONObject detail=ResearchFile.detail(entry,sense);
        JSONObject data=detail.has("originSource")?detail:entry;
        Set<String> lines=new LinkedHashSet<>();
        if(data.isNull("originSource"))return lines;
        for(String line:data.optString("originSource").split("\\r?\\n",21)){
            String source=clean(line);
            if(!source.isEmpty())lines.add(source);
        }
        return lines;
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
