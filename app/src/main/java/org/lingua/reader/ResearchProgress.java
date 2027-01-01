package org.lingua.reader;

import java.util.*;
import org.json.*;

/** Local-only sense completion. Never change a submitted revision by preparing a batch. */
final class ResearchProgress {
    private ResearchProgress(){}
    static final int NEW=0,DONE=1,ALL=2,WAITING=3;
    static final String[] FILTERS={"Not researched","Researched","All","Awaiting results"};
    static String label(String status){
        return status.equals("Research received")?"Researched":status;
    }
    static String stored(String label){
        return label.equals("Researched")?"Research received":label;
    }
    static boolean done(JSONObject entry,String meaning){
        String status=entry.optString("researchStatus");
        if(status.equals("Reviewed"))return true;
        JSONArray list=entry.optJSONArray("researchedSenses");
        if(list!=null){
            for(int i=0;i<list.length();i++)if(meaning.equals(list.optString(i)))return true;
            return false;
        }
        if(!status.equals("Research received"))return false;
        // Older versions stored one flag, even for partially returned words.
        if(ResearchFile.senses(entry).size()==1)return true;
        return ResearchFile.detail(entry,meaning).length()>0;
    }
    static void complete(JSONObject before,JSONObject after,Set<Integer> slots)throws JSONException{
        List<String> prior=ResearchFile.senses(before),now=ResearchFile.senses(after);
        JSONArray list=new JSONArray();
        for(int i=0;i<now.size();i++){
            String meaning=now.get(i);
            if(slots.contains(i+1)||(prior.contains(meaning)&&done(before,meaning)))list.put(meaning);
        }
        after.put("researchedSenses",list);
    }
    static void mark(JSONObject entry,String status)throws JSONException{
        if(status.equals("Research received"))entry.put("researchedSenses",new JSONArray(ResearchFile.senses(entry)));
        else entry.remove("researchedSenses");
    }
    static void edited(JSONObject before,JSONObject after)throws JSONException{
        if(!before.optString("researchStatus").equals("Research received"))return;
        JSONArray kept=new JSONArray();
        Set<String> original=new HashSet<>(ResearchFile.senses(before));
        for(String meaning:ResearchFile.senses(after)){
            if(original.contains(meaning)&&done(before,meaning)
                    &&before.optString("word").equals(after.optString("word"))
                    &&ResearchFile.role(before,meaning).equals(ResearchFile.role(after,meaning))
                    &&unchanged(ResearchFile.detail(before,meaning),ResearchFile.detail(after,meaning)))kept.put(meaning);
        }
        after.put("researchedSenses",kept);
        if(kept.length()==0)after.put("researchStatus","Needs research");
    }
    private static boolean unchanged(JSONObject old,JSONObject edited){
        if(old.length()!=edited.length())return false;
        for(Iterator<String> keys=old.keys();keys.hasNext();){
            String key=keys.next();
            if(!old.optString(key).equals(edited.optString(key)))return false;
        }
        return true;
    }
    static final int PARTIAL=4;
    // A single Saved row can contain several records, each with several meanings.
    static final class Word {
        final List<Integer> records=new ArrayList<>();
        int senses,completed;
        boolean waiting;
        void add(int index,boolean done,boolean pending){
            if(records.isEmpty()||records.get(records.size()-1)!=index)records.add(index);
            senses++;
            if(done)completed++;
            waiting|=pending;
        }
        int status(){
            if(waiting)return WAITING;
            if(completed==0)return NEW;
            return completed==senses?DONE:PARTIAL;
        }
    }
    static boolean eligible(int scope,boolean done,boolean pending){
        switch(scope){
            case NEW:return !done&&!pending;
            case DONE:return done&&!pending;
            case WAITING:return pending;
            default:return true;
        }
    }
    static void closeAll(JSONArray history)throws JSONException{
        for(int i=0;i<history.length();i++){
            JSONObject event=history.optJSONObject(i);
            if(event!=null&&!event.optBoolean("received")&&event.optJSONArray("keys")!=null)event.put("closed",true);
        }
    }
    static Set<String> pending(JSONArray history){
        Set<String> result=new HashSet<>();
        for(int i=0;i<history.length();i++){
            JSONObject batch=history.optJSONObject(i);
            if(batch==null||batch.optBoolean("closed")||batch.optBoolean("imported"))continue;
            JSONObject applied=batch.optJSONObject("applied");
            JSONArray keys=batch.optJSONArray("keys");
            if(keys!=null)for(int k=0;k<keys.length();k++)if(applied==null||!applied.has(keys.optString(k)))result.add(keys.optString(k));
        }
        return result;
    }
    static List<String> keys(String table){
        List<String> keys=new ArrayList<>();
        for(String line:table.split("\n"))if(line.startsWith("L")&&line.indexOf('\t')==21)keys.add(line.substring(0,21));
        return keys;
    }
}
