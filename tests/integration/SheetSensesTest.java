package org.lingua.reader;

import org.json.*;

public class SheetSensesTest {
    public static void main(String[] args)throws Exception{
        JSONArray entries=new JSONArray().put(new JSONObject().put("researchId","a").put("source","Thai")
            .put("target","English").put("word","จาน").put("meaning","plate").put("notes","private"));
        JSONArray ids=new JSONArray().put("a"),base=DictionarySync.rows(entries,ids);
        JSONArray second=new JSONArray(base.getJSONArray(1).toString()).put(2,"dish").put(18,"serving").put(37,"W0-2");
        JSONArray third=new JSONArray(second.toString()).put(18,"antenna").put(37,"W0-3");
        JSONArray remote=new JSONArray().put(base.getJSONArray(0)).put(third).put(base.getJSONArray(1)).put(second);
        SheetSenses incoming=new SheetSenses(base,remote);
        JSONArray edits=DictionarySync.notes(base,base,incoming.existing);
        JSONArray observed=new JSONArray(base.toString());
        incoming.append(entries,ids,observed,edits);
        assert entries.getJSONObject(0).getString("meaning").equals("plate\ndish\ndish [antenna]");
        assert entries.getJSONObject(0).getString("notes").equals("private");
        SheetReview review=new SheetReview(base,observed,edits);
        assert review.approval&&review.words.size()==1&&review.additions==2&&review.changes==0;
        JSONArray merged=DictionarySync.aligned(observed,DictionarySync.rows(entries,ids),1);
        assert DictionarySync.changes(observed,merged,remote).getJSONArray("data").length()==0;
        assert new SheetSenses(observed,remote).added.length()==0;
        for(String gloss:new String[]{"dish","receiver"}){
            JSONArray trial=new JSONArray(entries.toString());
            JSONObject word=trial.getJSONObject(0);
            word.put("preferredMeaning","dish [antenna]");
            ResearchProgress.mark(word,"Research received");
            JSONArray before=DictionarySync.rows(trial,ids);
            JSONArray change=new JSONArray(before.toString());
            change.getJSONArray(3).put(2,gloss).put(18,"satellite");
            JSONArray patch=DictionarySync.notes(before,before,change);
            DictionarySync.applyNotes(trial,ids,patch,false);
            assert word.getString("preferredMeaning").equals(gloss+" [satellite]");
            assert ResearchProgress.done(word,gloss+" [satellite]");
            assert DictionarySync.rows(trial,ids).toString().equals(change.toString());
            DictionarySync.applyNotes(trial,ids,patch,true);
            assert word.getString("preferredMeaning").equals("dish [antenna]");
            assert DictionarySync.rows(trial,ids).toString().equals(before.toString());
        }
        JSONArray missing=new JSONArray(observed.toString());
        missing.getJSONArray(3).put(18,"");
        try{
            DictionarySync.applyNotes(new JSONArray(entries.toString()),ids,DictionarySync.notes(observed,observed,missing),false);
            throw new AssertionError("Distinct meanings must never be merged");
        }catch(DictionarySync.Conflict expected){}
        JSONArray unique=new JSONArray(missing.toString());
        unique.getJSONArray(3).put(2,"receiver");
        JSONArray rename=DictionarySync.notes(observed,observed,unique);
        DictionarySync.applyNotes(entries,ids,rename,false);
        assert DictionarySync.rows(entries,ids).toString().equals(unique.toString());
        DictionarySync.applyNotes(entries,ids,rename,true);
        assert DictionarySync.rows(entries,ids).toString().equals(observed.toString());
        DictionarySync.applyNotes(entries,ids,edits,true);
        assert DictionarySync.rows(entries,ids).toString().equals(base.toString());
        try{new SheetSenses(base,new JSONArray(remote.toString()).put(second));throw new AssertionError();}
        catch(DictionarySync.Conflict expected){}
        JSONArray linked=new JSONArray(ids.toString()),both=new JSONArray(entries.toString());
        both.put(new JSONObject().put("word","น้ำ").put("source","Thai").put("target","English").put("meaning","water").put("researchId","b"));
        JSONArray fresh=new JSONArray(base.getJSONArray(1).toString()).put(0,"ทางไกล").put(16,"Researched").put(2,"long-distance").put(36,"F1").put(37,"W1-1");
        JSONArray extra=new JSONArray(fresh.toString()).put(2,"remote").put(37,"W1-2");
        JSONArray newRemote=new JSONArray(base.toString()).put(extra).put(fresh);
        JSONArray received=new JSONArray(base.toString()),updates=new JSONArray();
        new SheetSenses(base,newRemote).append(both,linked,received,updates);
        assert new SheetReview(base,received,updates).newWords==1;
        ResearchIndex updated=new ResearchIndex(both.toString(),"[]",e->e.optString("word"),StudyProfile.THAI);
        assert updated.groups.get(ResearchProgress.DONE).size()==1;
        assert updated.groups.get(ResearchProgress.NEW).size()==2;
        JSONArray verified=DictionarySync.aligned(received,DictionarySync.rows(both,linked),linked.length());
        assert DictionarySync.changes(received,verified,newRemote).getJSONArray("data").length()==0;
        JSONArray extended=DictionarySync.extend(linked,both);
        JSONArray outgoing=DictionarySync.aligned(received,DictionarySync.rows(both,extended),linked.length());
        assert outgoing.getJSONArray(4).getString(37).equals("W2-1");
        assert outgoing.getJSONArray(4).getString(0).equals("น้ำ");
        assert DictionarySync.expandedBase(received,outgoing,newRemote).length()==5;
        JSONArray spoken=new JSONArray(entries.toString());
        spoken.getJSONObject(0).put("pronunciation","first");
        JSONArray prior=DictionarySync.rows(spoken,ids);
        JSONArray alternative=new JSONArray(prior.getJSONArray(1).toString()).put(1,"variant").put(2,"dish").put(37,"W0-2");
        JSONArray pronunciation=new JSONArray(prior.toString()).put(alternative);
        JSONArray candidate=new JSONArray(prior.toString()),diff=new JSONArray();
        new SheetSenses(prior,pronunciation).append(spoken,ids,candidate,diff);
        assert spoken.getJSONObject(0).getString("pronunciation").equals("first");
        assert DictionarySync.rows(spoken,ids).toString().equals(pronunciation.toString());
        JSONArray revised=new JSONArray(pronunciation.toString());
        revised.getJSONArray(2).put(1,"new reading");
        JSONArray patch=DictionarySync.notes(pronunciation,candidate,revised);
        DictionarySync.applyNotes(spoken,ids,patch,false);
        assert DictionarySync.rows(spoken,ids).toString().equals(revised.toString());
        DictionarySync.applyNotes(spoken,ids,patch,true);
        assert DictionarySync.rows(spoken,ids).toString().equals(pronunciation.toString());
        DictionarySync.applyNotes(spoken,ids,diff,true);
        assert DictionarySync.rows(spoken,ids).toString().equals(prior.toString());
        // A sheet batch left gaps in its word numbers and added a second meaning
        // out of row order. No word can take a reserved ID on the next push.
        JSONArray sparse=new JSONArray(base.toString())
            .put(new JSONArray(extra.toString()).put(37,"W204-2"))
            .put(new JSONArray(fresh.toString()).put(37,"W204-1"));
        JSONArray copy=new JSONArray(entries.toString()),links=new JSONArray(ids.toString());
        JSONArray seen=new JSONArray(base.toString()),delta=new JSONArray();
        new SheetSenses(base,sparse).append(copy,links,seen,delta);
        assert links.length()==205&&links.getString(203).equals("retired:203");
        assert DictionarySync.wordCount(links)==2&&DictionarySync.meaningCount(seen)==3;
        JSONArray mapped=DictionarySync.aligned(seen,DictionarySync.rows(copy,links),links.length());
        assert DictionarySync.changes(seen,mapped,sparse).getJSONArray("data").length()==0;
        assert new SheetSenses(seen,sparse).added.length()==0;
        copy.put(both.getJSONObject(1));
        JSONArray next=DictionarySync.extend(links,copy);
        assert next.length()==206&&next.getString(205).equals("b");
        for(String key:new String[]{"W203-1","W1000-1","W206-2","W0206-1","W207-1"}){
            JSONArray invalid=new JSONArray(sparse.toString()).put(new JSONArray(fresh.toString())
                .put(0,key.equals("W207-1")?"ทางไกล":"ใหม่").put(37,key));
            try{new SheetSenses(seen,invalid).append(copy,links,seen,delta);throw new AssertionError(key);}
            catch(DictionarySync.Conflict expected){}
        }
        third.put(37,"W0-4");
        try{new SheetSenses(base,remote).append(new JSONArray(entries.toString()),ids,new JSONArray(base.toString()),new JSONArray());throw new AssertionError();}
        catch(DictionarySync.Conflict expected){}
    }
}
