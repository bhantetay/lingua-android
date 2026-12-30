package org.lingua.reader;

import java.util.*;
import org.json.*;

public class SyncExchangeTest {
    static final StudyProfile pair=StudyProfile.THAI;
    static JSONObject word(String id,String word,String meaning)throws Exception{
        return new JSONObject().put("source","Thai").put("target","English").put("word",word)
            .put("meaning",meaning).put("researchId",id).put("notes","PRIVATE");
    }
    static JSONArray clone(JSONArray a)throws Exception{return new JSONArray(a.toString());}
    static class Fixture {
        JSONArray entries,base,ids,remote;
        JSONObject skip=new JSONObject();
        Fixture()throws Exception{
            entries=new JSONArray().put(word("a","บ้าน","house")).put(word("b","จาน","plate"))
                .put(word("c","น้ำ","water")).put(word("d","ทาง","path")).put(word("e","นก","bird"));
            ids=DictionarySync.all(entries);
            base=DictionarySync.rows(entries,ids);
            remote=SyncExchangeTest.clone(base);
        }
        SyncExchange plan(JSONObject choices)throws Exception{
            return new SyncExchange("sample",pair,true,true,entries.toString(),ids,base,remote,skip,choices);
        }
        void accept(SyncExchange plan)throws Exception{
            entries=plan.entries;ids=plan.ids;base=plan.base;skip=plan.skipped;
            remote=SyncExchangeTest.clone(plan.afterWrite);
            for(int i=0;i<plan.append.length();i++)remote.put(plan.append.getJSONArray(i));
        }
        void phone()throws Exception{
            entries.getJSONObject(2).put("region","Central");
            entries.getJSONObject(3).put("region","North");
        }
        void sheet()throws Exception{
            remote.getJSONArray(1).put(2,"home");
            remote.getJSONArray(2).put(3,"For serving food").put(16,"Researched");
            remote.getJSONArray(3).put(3,"For drinking");
            remote.getJSONArray(4).put(15,"South");
            remote.getJSONArray(5).put(18,"animal");
        }
    }
    public static void main(String[] args)throws Exception{
        Fixture f=new Fixture();
        f.phone();f.sheet();
        JSONObject choices=new JSONObject();
        SyncExchange first=f.plan(choices);
        assert first.review.changes.size()==3;
        assert first.downloaded==2&&first.sent==1;
        assert first.entries.getJSONObject(0).getString("meaning").equals("house");
        assert first.entries.getJSONObject(2).getString("region").equals("Central");
        assert first.entries.getJSONObject(3).getString("region").equals("North");
        assert ResearchProgress.done(first.entries.getJSONObject(1),"plate");
        String saved=first.review.encode("sample",pair.id);
        assert !saved.contains("PRIVATE");
        assert ReviewQueue.read(saved,"other",pair.id).changes.isEmpty();
        assert ReviewQueue.read(saved,"sample","si:en").changes.isEmpty();
        ReviewQueue pending=ReviewQueue.read(saved,"sample",pair.id);
        pending.changes.get(0).decide(choices,ReviewQueue.USE,null);
        pending.changes.get(1).decide(choices,ReviewQueue.KEEP,null);
        pending.changes.get(2).decide(choices,ReviewQueue.EDIT,new JSONObject().put("18","winged animal"));
        f.accept(first);
        SyncExchange repeated=f.plan(new JSONObject());
        assert repeated.downloaded==0&&!repeated.hasWrites()&&repeated.review.changes.size()==3;
        f.remote.getJSONArray(1).put(2,"residence");
        SyncExchange newer=f.plan(choices);
        assert newer.stale==1&&newer.decided==2;
        assert newer.entries.getJSONObject(0).getString("meaning").equals("house");
        assert newer.afterWrite.getJSONArray(5).optString(18).equals("winged animal");
        assert newer.afterWrite.getJSONArray(4).optString(15).equals("North");
        f.accept(newer);
        assert f.plan(choices).review.changes.size()==1;
        choices=new JSONObject();
        newer.review.changes.get(0).decide(choices,ReviewQueue.USE,null);
        f.accept(f.plan(choices));
        assert f.entries.getJSONObject(0).optString("meaning").equals("residence");
        assert f.plan(new JSONObject()).agreement();
        Fixture more=new Fixture();
        JSONArray extra=clone(more.remote.getJSONArray(2)).put(2,"dish").put(37,"W1-2");
        JSONArray newWord=clone(extra).put(0,"แมว").put(2,"cat").put(36,"F5").put(37,"W5-1");
        more.remote.put(extra).put(newWord);
        more.entries.put(word("f","ปลา","fish"));
        SyncExchange mixed=more.plan(new JSONObject());
        assert mixed.append.length()==1&&mixed.append.getJSONArray(0).getString(37).equals("W6-1");
        assert mixed.review.additions==2;
        more.accept(mixed);
        choices=new JSONObject();
        mixed.review.changes.get(0).decide(choices,ReviewQueue.USE,null);
        mixed.review.changes.get(1).decide(choices,ReviewQueue.SKIP,null);
        more.accept(more.plan(choices));
        assert more.entries.getJSONObject(1).getString("meaning").equals("plate\ndish");
        assert more.plan(new JSONObject()).review.changes.isEmpty();
        more.remote.getJSONArray(7).put(3,"a pet");
        SyncExchange returned=more.plan(new JSONObject());
        assert returned.review.changes.size()==1;
        choices=new JSONObject();
        returned.review.changes.get(0).decide(choices,ReviewQueue.USE,null);
        more.accept(more.plan(choices));
        assert more.entries.length()==7&&more.plan(new JSONObject()).agreement();
        Fixture race=new Fixture();race.phone();
        boolean changed=false;
        try{
            race.plan(new JSONObject()).transfer(new SyncExchange.Transport(){
                public JSONArray read()throws Exception{race.sheet();return race.remote;}
                public void send(JSONObject o){throw new AssertionError();}
                public void archive(JSONArray a){throw new AssertionError();}
                public void check(){}
                public void append(JSONArray a){throw new AssertionError();}
            });
        }catch(SyncExchange.Changed expected){changed=true;}
        assert changed;
        // A phone append must coexist with a download, and a reordered sheet
        // must still send the right cell to its current physical row.
        Fixture both=new Fixture();
        both.entries.put(word("new","ปลา","fish"));
        both.entries.getJSONObject(0).put("region","Central");
        both.remote.getJSONArray(2).put(3,"A plate for food");
        JSONArray swap=both.remote.getJSONArray(1);
        both.remote.put(1,both.remote.getJSONArray(5)).put(5,swap);
        SyncExchange simultaneous=both.plan(new JSONObject());
        assert simultaneous.downloaded==1&&simultaneous.sent==2&&simultaneous.append.length()==1;
        assert simultaneous.writes.getJSONArray("data").getJSONObject(0).getString("range").equals("Dictionary!P6");
        both.accept(simultaneous);
        assert both.plan(new JSONObject()).agreement()&&!both.plan(new JSONObject()).hasWrites();

        Fixture isolated=new Fixture();
        isolated.remote.getJSONArray(1).put(1,"8");
        isolated.remote.getJSONArray(2).put(3,"For meals");
        isolated.entries.getJSONObject(2).put("region","Central");
        SyncExchange bad=isolated.plan(new JSONObject());
        assert bad.review.changes.size()==1&&!bad.review.changes.get(0).error.isEmpty();
        assert bad.sent==1&&bad.downloaded==1&&!bad.agreement();
        isolated.accept(bad);
        JSONObject keep=new JSONObject();
        bad.review.changes.get(0).decide(keep,ReviewQueue.KEEP,null);
        isolated.accept(isolated.plan(keep));
        assert isolated.plan(new JSONObject()).agreement();

        Fixture shared=new Fixture();
        shared.entries.getJSONObject(0).put("meaning","house\nhome");
        shared.base=DictionarySync.rows(shared.entries,shared.ids);
        shared.remote=clone(shared.base);
        shared.remote.getJSONArray(1).put(15,"Central");
        shared.remote.getJSONArray(2).put(15,"South");
        SyncExchange inconsistent=shared.plan(new JSONObject());
        assert inconsistent.review.changes.size()==2&&!inconsistent.agreement();
        assert !inconsistent.hasWrites()&&inconsistent.downloaded==0;
        assert inconsistent.review.linked(inconsistent.review.changes.get(0));
        JSONObject linked=new JSONObject();
        inconsistent.review.choose(inconsistent.review.changes.get(0),linked,ReviewQueue.KEEP,null);
        assert linked.length()==2;
        assert shared.plan(linked).sent==2;

        // Different histories used to be impossible to accept, even with both siblings selected.
        shared.remote.getJSONArray(1).put(14,"first history").put(22,"https://example.org/first");
        shared.remote.getJSONArray(2).put(14,"second history").put(22,"https://example.org/second")
            .put(19,"local note").put(20,"local equivalent");
        SyncExchange histories=shared.plan(new JSONObject());
        assert histories.review.changes.size()==2&&histories.problem().isEmpty();
        histories.review.changes.get(0).error="The meanings disagree on Etymology. Check this word in Sheets.";
        ReviewQueue restored=ReviewQueue.read(histories.review.encode("sample",pair.id),"sample",pair.id);
        assert restored.changes.get(0).error.isEmpty();
        JSONObject use=new JSONObject();
        restored.choose(restored.changes.get(0),use,ReviewQueue.USE,null);
        SyncExchange received=shared.plan(use);
        assert received.downloaded==2&&!received.hasWrites()&&received.problem().isEmpty();
        shared.accept(received);
        JSONObject house=shared.entries.getJSONObject(0);
        assert EntryExtras.separateOrigin(house);
        assert ResearchFile.evidence(house,"house","etymology").equals("first history");
        assert ResearchFile.evidence(house,"home","etymology").equals("second history");
        assert EntryExtras.senseSources(house,"home").contains("https://example.org/second");
        assert DictionarySync.rows(shared.entries,shared.ids).toString().equals(shared.remote.toString());
        assert shared.plan(new JSONObject()).agreement();
        DictionarySync.applyNotes(shared.entries,shared.ids,received.undo,true);
        assert DictionarySync.rows(shared.entries,shared.ids).toString().equals(histories.base.toString());

        Fixture pendingWord=new Fixture();
        pendingWord.remote.put(newWord).put(clone(newWord).put(2,"feline").put(37,"W5-2"));
        ReviewQueue two=pendingWord.plan(new JSONObject()).review;
        JSONObject together=new JSONObject();
        two.choose(two.changes.get(1),together,ReviewQueue.USE,null);
        assert together.length()==2;
        two.choose(two.changes.get(0),together,ReviewQueue.LATER,null);
        assert pendingWord.plan(together).review.changes.size()==2;
        two.choose(two.changes.get(1),together,ReviewQueue.USE,null);
        pendingWord.accept(pendingWord.plan(together));
        assert pendingWord.entries.getJSONObject(5).getString("meaning").equals("cat\nfeline");
        assert pendingWord.plan(new JSONObject()).agreement();

        Fixture deleted=new Fixture();
        deleted.entries.remove(1);
        SyncExchange removal=deleted.plan(new JSONObject());
        assert removal.sent==1&&DictionarySync.retired(removal.beforeWrite,removal.afterWrite).length()==2;
        deleted.accept(removal);
        assert !deleted.plan(new JSONObject()).hasWrites();
        Fixture pause=new Fixture();pause.sheet();pause.phone();
        SyncExchange paused=new SyncExchange("sample",pair,true,false,pause.entries.toString(),pause.ids,pause.base,pause.remote,new JSONObject(),new JSONObject());
        assert paused.held&&!paused.agreement()&&paused.downloaded==0&&paused.sent==0;
        Fixture five=new Fixture();
        for(int i=1;i<five.remote.length();i++)five.remote.getJSONArray(i).put(17,"noun");
        SyncExchange editsOnly=five.plan(new JSONObject());
        assert editsOnly.review.changes.size()==5&&editsOnly.review.words.size()==5;
        assert editsOnly.review.additions==0&&!editsOnly.hasWrites()&&editsOnly.downloaded==0;
        JSONObject partial=new JSONObject();
        editsOnly.review.changes.get(0).decide(partial,ReviewQueue.USE,null);
        editsOnly.review.changes.get(1).decide(partial,ReviewQueue.LATER,null);
        SyncExchange firstOnly=five.plan(partial);
        assert firstOnly.downloaded==1&&firstOnly.review.changes.size()==4;
        JSONArray reverted=clone(firstOnly.entries);
        DictionarySync.applyNotes(reverted,firstOnly.ids,firstOnly.undo,true);
        assert DictionarySync.rows(reverted,firstOnly.ids).toString().equals(five.base.toString());
        five.accept(firstOnly);
        assert five.plan(new JSONObject()).review.retain(partial).length()==1;

        Fixture large=new Fixture();
        for(int i=5;i<180;i++)large.entries.put(word("extra"+i,"ทดสอบ"+i,"item "+i));
        large.ids=DictionarySync.all(large.entries);large.base=DictionarySync.rows(large.entries,large.ids);
        large.remote=clone(large.base);
        for(int i=1;i<=180;i++){
            if(i%3==0)large.entries.getJSONObject(i-1).put("region","North");
            else if(i%3==1)large.remote.getJSONArray(i).put(3,"usage "+i);
            else large.remote.getJSONArray(i).put(18,"specific "+i);
        }
        SyncExchange big=large.plan(new JSONObject());
        assert big.downloaded==60&&big.sent==60&&big.review.changes.size()==60;
        large.accept(big);
        SyncExchange again=large.plan(new JSONObject());
        assert !again.hasWrites()&&again.downloaded==0&&again.review.changes.size()==60;
        // A request that succeeded just before a lost response must not append again.
        Fixture interrupted=new Fixture();
        interrupted.entries.put(word("local","ปลา","fish"));
        SyncExchange outbound=interrupted.plan(new JSONObject());
        interrupted.remote.put(outbound.append.getJSONArray(0));
        SyncExchange retry=interrupted.plan(new JSONObject());
        assert !retry.hasWrites()&&retry.agreement()&&retry.ids.length()==6;

        Fixture lost=new Fixture();lost.phone();
        boolean verifyFailed=false;
        try{
            lost.plan(new JSONObject()).transfer(new SyncExchange.Transport(){
                public JSONArray read(){return lost.remote;}
                public void send(JSONObject o){} // acknowledgement without an actual edit
                public void archive(JSONArray a){throw new AssertionError();}
                public void check(){}
                public void append(JSONArray a){throw new AssertionError();}
            });
        }catch(SyncExchange.Changed expected){verifyFailed=true;}
        assert verifyFailed;


        System.out.println("Mixed sync, field conflicts, versioned decisions, held additions and concurrent edits passed");
    }
}
