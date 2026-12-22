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
    static List<String> active(JSONObject event,Set<String> pending){
        List<String> keys=new ArrayList<>();
        JSONArray items=event.optJSONArray("keys");
        if(items!=null&&!event.optBoolean("closed"))
            for(int i=0;i<items.length();i++)if(pending.contains(items.optString(i)))keys.add(items.optString(i));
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
