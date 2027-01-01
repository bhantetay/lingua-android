package org.lingua.reader;

import java.util.*;
import org.json.*;

/** Presentation groups never discard underlying corrections or combine dictionary records. */
final class ResearchInbox {
    static List<List<ResearchBatch.Issue>> groups(List<ResearchBatch.Issue> issues){
        Map<String,List<ResearchBatch.Issue>> byWord=new LinkedHashMap<>();
        for(ResearchBatch.Issue issue:issues)
            byWord.computeIfAbsent(PersonalLexicon.spelling(issue.word),k->new ArrayList<>()).add(issue);
        return new ArrayList<>(byWord.values());
    }
    static boolean close(JSONArray history,String batch)throws JSONException{
        if(batch.isEmpty())return false;
        boolean changed=false;
        for(int i=0;i<history.length();i++){
            JSONObject e=history.optJSONObject(i);
            if(e!=null&&batch.equals(e.optString("delivery"))&&!e.optBoolean("closed")){
                e.put("closed",true);changed=true;
            }
        }
        return changed;
    }
    static void applied(JSONArray history,Set<String> keys)throws JSONException{
        for(int i=0;i<history.length();i++){
            JSONObject event=history.optJSONObject(i);
            if(event==null||event.optBoolean("closed"))continue;
            JSONArray batch=event.optJSONArray("keys");
            if(batch==null)continue;
            JSONObject applied=event.optJSONObject("applied");
            if(applied==null)applied=new JSONObject();
            for(int j=0;j<batch.length();j++){
                String key=batch.optString(j);
                if(keys.contains(key))applied.put(key,true);
            }
            if(applied.length()>0)event.put("applied",applied);
            if(batch.length()>0&&applied.length()==batch.length())event.put("imported",true);
        }
    }
    static String state(JSONObject event,Set<String> active,Set<String> receipts){
        JSONArray keys=event.optJSONArray("keys");
        if(keys==null)return event.optBoolean("partial")?"Partially imported":"Imported";
        int matched=0;
        JSONObject applied=event.optJSONObject("applied");
        for(int i=0;i<keys.length();i++){
            String key=keys.optString(i);
            if((applied!=null&&applied.has(key))||(!active.contains(key)&&receipts.contains(key)))matched++;
        }
        if(event.optBoolean("reviewOpen")&&!event.optBoolean("closed")&&!event.optBoolean("imported"))return "Partially imported";
        if(event.optBoolean("imported")||matched>0&&matched==keys.length())return "Imported";
        if(event.optBoolean("closed"))return "Closed";
        if(matched>0)return "Partially imported";
        if(event.optBoolean("received"))return "Ready to review";
        if(active(event,active).isEmpty())return "Closed";
        return event.optString("action").equals("Share opened")?"Prepared":"Awaiting results";
    }
    static List<String> active(JSONObject event,Set<String> pending){
        List<String> keys=new ArrayList<>();
        JSONArray items=event.optJSONArray("keys");
        JSONObject applied=event.optJSONObject("applied");
        if(items!=null&&!event.optBoolean("closed")&&!event.optBoolean("imported"))
            for(int i=0;i<items.length();i++)if(pending.contains(items.optString(i))&&(applied==null||!applied.has(items.optString(i))))keys.add(items.optString(i));
        return keys;
    }
    static String rebuild(JSONArray entries,List<String> keys,StudyProfile pair,ResearchLevel level,String standard)throws Exception{
        Map<String,String> rows=new HashMap<>();
        Set<String> wanted=new HashSet<>(keys);
        for(int i=0;i<entries.length();i++){
            JSONObject entry=entries.optJSONObject(i);
            if(entry==null||!pair.includes(entry)||!entry.has("researchId"))continue;
            String table=ResearchBatch.table(Collections.singletonList(entry),false,ResearchProgress.WAITING,wanted);
            for(String row:table.split("\n")){
                if(row.equals(ResearchBatch.HEADER))continue;
                String key=row.split("\t",2)[0];
                if(wanted.contains(key))rows.put(key,row);
            }
        }
        StringBuilder out=new StringBuilder(ResearchBatch.HEADER);
        for(String key:keys){
            if(!rows.containsKey(key))throw new IllegalArgumentException();
            out.append('\n').append(rows.get(key));
            if(out.length()>ResearchBatch.SHARE_LIMIT)throw new IllegalArgumentException();
        }
        String rules=level.instructions(standard,"",pair)+"\nSaved meanings are withheld. Research independently. Return JSON here. Do not edit a spreadsheet.";
        return level.prompt(rules,ResearchLevel.withoutTranslations(out.toString()),pair);
    }
}
