package org.lingua.reader;

import java.util.*;
import org.json.*;

public class ResearchRepliesTest {
    static final String BOOK="synthetic_workbook_for_tests";
    static final StudyProfile PAIR=StudyProfile.THAI;
    final JSONArray entries=new JSONArray(),history=new JSONArray();
    final Map<String,String> cache=new LinkedHashMap<>();
    JSONObject entry(String word,String meanings)throws Exception{
        JSONObject e=ResearchDashboardTest.entry("th",word).put("meaning",meanings);
        entries.put(e);return e;
    }
    JSONObject deliver(JSONObject e,int slot,String id)throws Exception{
        String key="Q"+ResearchBatch.key(e,ResearchFile.revision(e),slot).substring(1);
        JSONObject m=new JSONObject().put("key",key).put("status","Ready").put("partOfSpeech","Verb")
            .put("meaning",ResearchFile.senses(e).get(slot)).put("reading","àan").put("definition","Evidence for sense "+slot);
        JSONObject w=new JSONObject().put("word",e.getString("word")).put("from","th").put("to","en")
            .put("meanings",new JSONArray().put(m));
        cache.put(id,new JSONObject().put("words",new JSONArray().put(w)).toString());
        JSONObject event=ScheduledResearch.delivery(BOOK,id,key).put("received",true);
        history.put(event);return event;
    }
    ResearchSessions.Queue queue()throws Exception{
        ResearchIndex index=new ResearchIndex(entries.toString(),history.toString(),e->e.optString("word"),PAIR);
        return new ResearchSessions.Queue(index,ResearchSessions.list(index.history,index.activeWords,index.receipts,BOOK,cache::containsKey));
    }
    ResearchReplies review()throws Exception{return new ResearchReplies(PAIR,BOOK,queue().replies,cache::get);}
    static String id(int n){return String.format(Locale.ROOT,"%016x",n);}
    void save(ResearchBatch.Result result,Set<Integer> selected)throws Exception{
        for(ResearchFile.Proposal p:result.changes)if(selected.contains(p.index)){
            p.after.put("researchStatus","Research received");
            result.remember(p.index,p.after);entries.put(p.index,p.after);
        }
        for(String d:result.replies.apply(history,result,selected))cache.remove(d);
    }
    void scheduled()throws Exception{
        int k=0;
        for(String word:new String[]{"อ่าน","ให้","ไป","มา","แล้ว"}){
            JSONObject e=entry(word,k<6?"read\nstudy":"read");
            for(int slot=0;slot<ResearchFile.senses(e).size();slot++)deliver(e,slot,id(++k));
        }
        assert queue().replies.size()==8&&queue().words()==5&&queue().waiting.isEmpty();
        ResearchReplies q=review();
        String original=history.toString()+entries;
        ResearchBatch.Result result=q.review(entries);
        assert result.issues.isEmpty():result.issues.get(0).reason;
        assert result.changes.size()==5&&result.retryKeys.get(0).size()==2;
        assert result.changes.get(4).after.getString("meaning").equals("read\nstudy");
        assert original.equals(history.toString()+entries);
        assert !q.current(PAIR,"different",history,cache::get);
        assert !q.current(new StudyProfile("si","en"),BOOK,history,cache::get);
        assert !q.current(PAIR,BOOK,history,x->"different");
        JSONObject late=deliver(entry("กิน","eat"),0,id(9));
        assert q.current(PAIR,BOOK,history,cache::get);
        save(result,Set.of(0,2,4));
        assert cache.keySet().equals(Set.of(id(3),id(4),id(7),id(9))):cache.keySet();
        assert !late.has("applied")&&!q.current(PAIR,BOOK,history,cache::get);
        assert queue().words()==3&&queue().replies.size()==4;
        result=review().review(entries);
        assert result.changes.size()==3&&result.issues.isEmpty();
        save(result,Set.of(1,3,5));
        assert cache.isEmpty()&&queue().replies.isEmpty();
    }
    void fullQueue()throws Exception{
        Set<Integer> chosen=new HashSet<>();
        for(int i=0;i<100;i++){
            deliver(entry("คำ"+i,"word"),0,id(i));
            if(i%2==0)chosen.add(i);
        }
        ResearchBatch.Result result=review().review(entries);
        assert result.changes.size()==100&&result.issues.isEmpty();
        save(result,chosen);ResearchReplies.recordImport(history,chosen.size(),true);
        assert history.length()==100&&queue().replies.size()==50&&cache.size()==50;
        assert cache.containsKey(id(1))&&cache.containsKey(id(99));
        assert review().review(entries).changes.size()==50;
    }
    void partial()throws Exception{
        JSONObject a=deliver(entry("อ่าน","read"),0,id(1));
        JSONObject b=deliver(entry("ให้","give"),0,id(2));
        a.getJSONArray("keys").put(b.getJSONArray("keys").getString(0));
        a.put("words",2).put("count",2).remove("scheduled");
        JSONObject raw=new JSONObject(cache.get(id(1)));
        raw.getJSONArray("words").put(new JSONObject(cache.remove(id(2))).getJSONArray("words").get(0));
        history.remove(1);cache.put(id(1),raw.toString());
        deliver(entry("ไป","go"),0,id(3));
        ResearchBatch.Result result=review().review(entries);
        assert result.changes.size()==3;
        save(result,Set.of(0,2));
        assert !a.optBoolean("imported")&&a.has("applied")&&cache.size()==1;
        assert queue().words()==1;
        result=review().review(entries);
        assert result.changes.size()==1&&result.changes.get(0).index==1&&result.imported.contains(0);
        save(result,Set.of(1));assert queue().replies.isEmpty();
    }
    void exceptions()throws Exception{
        JSONObject a=entry("อ่าน","read");
        deliver(a,0,id(1));deliver(a,0,id(2));
        deliver(entry("ให้","give"),0,id(3));cache.put(id(3),"broken");
        deliver(entry("มา","come"),0,id(4));
        deliver(entry("กิน","eat"),0,id(5)).put("workbook","other");
        deliver(entry("ไป","go"),0,id(6)).put("received",false);
        deliver(entry("นอน","sleep"),0,id(7)).put("closed",true);
        deliver(entry("ดู","look"),0,id(8)).put("imported",true);
        deliver(entry("น้ำ","water"),0,id(9));cache.put(id(9),cache.get(id(1)));
        deliver(entry("บ้าน","home"),0,id(10));entries.getJSONObject(8).put("meaning","house");
        ResearchBatch.Result result=review().review(entries);
        assert result.replies.count()==6;
        assert result.changes.size()==1&&result.changes.get(0).index==2;
        assert result.issues.size()==4:result.issues.size();
        save(result,Set.of(2));
        assert cache.size()==9&&!cache.containsKey(id(4));
        ResearchProgress.closeAll(history);
        assert queue().replies.size()==5;
        while(history.length()<100)history.put(new JSONObject().put("keys",new JSONArray().put("key")));
        String before=history.toString();
        ResearchReplies.recordImport(history,1,true);
        assert before.equals(history.toString());
    }
    public static void main(String[] args)throws Exception{
        new ResearchRepliesTest().scheduled();
        new ResearchRepliesTest().partial();
        new ResearchRepliesTest().fullQueue();
        new ResearchRepliesTest().exceptions();
        System.out.println("Combined scheduled, partial, overlapping, late and invalid replies passed");
    }
}
