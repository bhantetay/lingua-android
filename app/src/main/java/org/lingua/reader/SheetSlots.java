package org.lingua.reader;

import java.util.*;
import org.json.*;
import static org.lingua.reader.ReviewQueue.LAST;

/** Keep physical row numbers, stable Sheets keys and dense phone meaning indices distinct. */
final class SheetSlots {
    private final Map<String,List<Integer>> active=new HashMap<>();
    final Map<String,Integer> line=new HashMap<>();
    final Set<String> missing=new HashSet<>();
    private final List<Integer> gaps=new ArrayList<>();

    SheetSlots(JSONArray base)throws JSONException{
        order(base);
    }
    void order(JSONArray base)throws JSONException{
        active.clear();
        for(int i=1;i<base.length();i++){
            JSONArray row=base.getJSONArray(i);
            if(cleared(row))continue;
            String key=row.getString(LAST);
            active.computeIfAbsent(word(key),k->new ArrayList<>()).add(number(key));
        }
        for(List<Integer> slots:active.values())Collections.sort(slots);
    }
    // Removing a middle meaning in the phone editor should retire that slot,
    // never overwrite it with the next meaning. Only match an unambiguous subset.
    void matchSurvivors(JSONArray base,JSONArray local)throws JSONException{
        Map<String,List<Integer>> remaining=new HashMap<>();
        Map<String,Map<String,Integer>> prior=new HashMap<>();
        for(int i=1;i<base.length();i++){
            JSONArray r=base.getJSONArray(i);
            String key=r.getString(LAST),w=word(key);
            if(cleared(r)||active.get(w).size()<2)continue;
            String gloss=gloss(r);
            Map<String,Integer> matches=prior.computeIfAbsent(w,k->new HashMap<>());
            matches.put(gloss,matches.containsKey(gloss)?-1:number(key));
        }
        if(prior.isEmpty())return;
        for(int i=1;i<local.length();i++){
            JSONArray row=local.getJSONArray(i);
            String w=word(row.getString(LAST));
            if(prior.containsKey(w))remaining.computeIfAbsent(w,k->new ArrayList<>()).add(prior.get(w).getOrDefault(gloss(row),-1));
        }
        for(Map.Entry<String,List<Integer>> group:remaining.entrySet()){
            List<Integer> kept=group.getValue();
            if(kept.size()>=active.get(group.getKey()).size())continue;
            int previous=0;
            for(int n:kept){if(n<=previous){previous=-1;break;}previous=n;}
            if(previous>0)active.put(group.getKey(),kept);
        }
    }
    private static String gloss(JSONArray row){
        return row.optString(0)+"\u0000"+row.optString(2)+"\u0000"+row.optString(18);
    }
    static String word(String key){return key.substring(0,key.indexOf('-'));}
    static int number(String key){return Integer.parseInt(key.substring(key.indexOf('-')+1));}
    // A blank cell, a formula, a number or a missing headword alone is never a deletion.
    static boolean cleared(JSONArray row){
        for(int j=0;j<Math.min(row.length(),LAST-1);j++)if(!"".equals(row.opt(j)))return false;
        return true;
    }
    static boolean gap(JSONArray row){
        return row.length()<=LAST+1&&cleared(row)&&row.optString(LAST-1).isEmpty()&&row.optString(LAST).isEmpty();
    }
    static JSONArray blank(JSONArray row)throws JSONException{
        JSONArray empty=new JSONArray();
        for(int j=0;j<LAST-1;j++)empty.put("");
        return empty.put(row.getString(LAST-1)).put(row.getString(LAST));
    }
    String physical(String key){
        String w=word(key);
        List<Integer> slots=active.get(w);
        int n=number(key);
        if(slots==null)return key;
        return w+"-"+(n<=slots.size()?slots.get(n-1):slots.get(slots.size()-1)+n-slots.size());
    }
    String logical(String key){
        String w=word(key);
        List<Integer> slots=active.get(w);
        if(slots==null)return key;
        int n=number(key),i=slots.indexOf(n);
        if(i>=0)return w+"-"+(i+1);
        return w+"-"+(slots.size()+n-slots.get(slots.size()-1));
    }
    // Keep gaps out of ID validation but put them back for exact write addresses and read-back.
    JSONArray present(JSONArray remote)throws Exception{
        JSONArray result=new JSONArray().put(remote.getJSONArray(0));
        for(int i=1;i<remote.length();i++){
            JSONArray row=remote.getJSONArray(i);
            if(gap(row)){
                gaps.add(i);continue;
            }
            String id=row.optString(LAST);
            if(row.length()!=LAST+1||!id.matches("W(?:0|[1-9][0-9]{0,2})-[1-9][0-9]{0,3}")||line.put(id,i+1)!=null)
                throw new DictionarySync.Conflict("Check the columns and missing or duplicate Sense ID in row "+(i+1)+".");
            result.put(row);
        }
        return result;
    }
    void includeMissing(JSONArray base,JSONArray rows)throws Exception{
        Set<String> seen=new HashSet<>();
        for(int i=1;i<rows.length();i++){
            String key=rows.getJSONArray(i).getString(LAST);
            if(!seen.add(key))throw new DictionarySync.Conflict();
        }
        for(int i=1;i<base.length();i++){
            JSONArray old=base.getJSONArray(i);
            if(!seen.contains(old.getString(LAST))){
                missing.add(old.getString(LAST));
                rows.put(blank(old));
            }
        }
    }
    int address(int position){
        for(int gap:gaps)if(gap<=position)position++;
        return position;
    }
    void restoreGaps(JSONArray before,JSONArray after,JSONArray raw)throws Exception{
        if(gaps.isEmpty())return;
        int source=before.length()-1;
        for(int i=raw.length()-1;i>=1;i--){
            if(Collections.binarySearch(gaps,i)>=0){
                before.put(i,raw.getJSONArray(i));after.put(i,raw.getJSONArray(i));
            }else{
                before.put(i,before.getJSONArray(source));after.put(i,after.getJSONArray(source--));
            }
        }
    }
}
