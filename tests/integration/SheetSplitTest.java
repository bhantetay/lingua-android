package org.lingua.reader;

import java.util.*;
import org.json.*;
import static org.lingua.reader.SyncExchangeTest.*;

public class SheetSplitTest {
    static Fixture fixture()throws Exception{
        Fixture f=new Fixture();
        f.entries.getJSONObject(0).put("meaning","house\nold meaning").put("preferredMeaning","old meaning")
            .put("references","legacy").put("senseDetails",new JSONObject().put("old meaning",new JSONObject().put("usage","old usage")));
        f.base=DictionarySync.rows(f.entries,f.ids);
        f.remote=SyncExchangeTest.clone(f.base);
        f.remote.getJSONArray(1).put(21,"first sources").put(16,"Researched");
        f.remote.getJSONArray(2).put(0,"บ้านพัก").put(1,"bâan-phák").put(2,"residence").put(21,"second sources")
            .put(22,"https://example.com/second").put(16,"Researched");
        return f;
    }
    static SyncExchange retry(Fixture f,JSONObject draft,JSONObject moves)throws Exception{
        return new SyncExchange("sample",pair,true,true,f.entries.toString(),f.ids,f.base,f.remote,f.skip,draft,moves);
    }
    public static void main(String[] args)throws Exception{
        Fixture f=fixture();
        SyncExchange initial=f.plan(new JSONObject());
        assert initial.review.changes.size()==2&&initial.review.words.size()==2&&initial.downloaded==0;
        ReviewQueue q=ReviewQueue.read(initial.review.encode("sample",pair.id),"sample",pair.id);
        assert q.splits(q.changes.get(1))&&!q.splits(q.changes.get(0));
        JSONObject choices=new JSONObject();
        q.choose(q.changes.get(1),choices,ReviewQueue.USE,null);
        SyncExchange result=f.plan(choices);
        assert result.review.changes.isEmpty():result.problem();
        assert result.decided==2&&result.newWords&&result.append.length()==0&&result.sent==1;
        assert result.writes.getJSONArray("data").length()==1:result.writes;
        assert result.writes.getJSONArray("data").getJSONObject(0).getString("range").equals("Dictionary!AL3");
        assert result.afterWrite.getJSONArray(2).getString(37).equals("W5-1");
        assert result.afterWrite.getJSONArray(2).getString(36).equals("F0");
        JSONObject first=result.entries.getJSONObject(0),child=result.entries.getJSONObject(5);
        assert first.getString("word").equals("บ้าน")&&first.getString("meaning").equals("house");
        assert first.getString("preferredMeaning").equals("house")&&first.getString("notes").equals("PRIVATE");
        assert child.getString("word").equals("บ้านพัก")&&!child.has("notes");
        assert ResearchProgress.done(first,"house")&&ResearchProgress.done(child,"residence");
        JSONArray fixtureRows=f.remote;
        result.transfer(new SyncExchange.Transport(){
            JSONArray sheet=SyncExchangeTest.clone(fixtureRows);
            public JSONArray read(){return sheet;}
            public void check(){}
            public void archive(JSONArray a){throw new AssertionError();}
            public void append(JSONArray a){throw new AssertionError();}
            public void send(JSONObject patch)throws Exception{
                String key=patch.getJSONArray("data").getJSONObject(0).getJSONArray("values").getJSONArray(0).getString(0);
                sheet.getJSONArray(2).put(37,key);
            }
        });
        // Lost network response between the ID write and the local commit.
        f.remote=SyncExchangeTest.clone(result.afterWrite);
        SyncExchange wait=retry(f,new JSONObject(),result.moves);
        assert !wait.hasWrites()&&wait.review.changes.size()==2&&wait.outstanding.length()==1;
        f.accept(wait);
        SyncExchange recovered=retry(f,choices,wait.outstanding);
        assert !recovered.hasWrites()&&recovered.review.changes.isEmpty()&&recovered.outstanding.length()==0;
        f.accept(recovered);
        assert f.plan(new JSONObject()).agreement()&&!f.plan(new JSONObject()).hasWrites();
        f.remote.getJSONArray(2).put(3,"updated usage");
        assert f.plan(new JSONObject()).downloaded==1;
        f=fixture();f.entries.put(word("another","บ้านพัก","residence"));
        SyncExchange collision=f.plan(choices);
        assert collision.review.changes.size()==2&&collision.downloaded==0&&collision.problem().contains("already exists");
        assert collision.entries.getJSONObject(0).getString("meaning").contains("old meaning");
        f=fixture();f.remote.getJSONArray(1).put(21,"new first sources");
        SyncExchange stale=f.plan(choices);
        assert stale.stale==1&&stale.downloaded==0&&!stale.hasWrites();
        f=fixture();q.choose(q.changes.get(0),choices,ReviewQueue.KEEP,null);
        assert f.plan(choices).sent==2&&!f.plan(choices).newWords;
        f=fixture();choices=new JSONObject();
        q.choose(q.changes.get(0),choices,ReviewQueue.USE,null);
        for(int i=5;i<500;i++)f.ids.put("retired:"+i);
        SyncExchange larger=f.plan(choices);
        assert larger.agreement()&&larger.ids.length()==501;
        assert larger.afterWrite.getJSONArray(2).getString(37).equals("W500-1");
        for(int i=500;i<1000;i++)f.ids.put("retired:"+i);
        SyncExchange full=f.plan(choices);
        assert !full.hasWrites()&&full.downloaded==0&&full.problem().contains("free word numbers");
        // Distinct sources for legitimate meanings of the same headword.
        f=fixture();f.remote.getJSONArray(2).put(0,"บ้าน").put(1,"").put(2,"old meaning");
        SyncExchange sources=f.plan(new JSONObject());
        assert sources.review.changes.isEmpty()&&!sources.hasWrites()&&sources.downloaded==2;
        assert sources.base.getJSONArray(1).optString(21).equals("first sources");
        assert sources.base.getJSONArray(2).optString(21).equals("second sources");
        DictionarySync.applyNotes(sources.entries,sources.ids,sources.undo,true);
        assert DictionarySync.rows(sources.entries,sources.ids).toString().equals(f.base.toString());
    }
}
