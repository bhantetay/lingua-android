package org.lingua.reader;

import org.json.*;
import static org.lingua.reader.SyncExchangeTest.*;
import static org.lingua.reader.ReviewQueue.*;

public class SheetRemovalTest {
    static JSONObject chooseAll(SyncExchange ex,String decision)throws Exception{
        ReviewQueue saved=ReviewQueue.read(ex.review.encode("sample",pair.id),"sample",pair.id);
        JSONObject draft=new JSONObject();
        for(Change c:saved.changes){
            assert c.removal&&!c.word().isEmpty();
            saved.choose(c,draft,decision,null);
        }
        return draft;
    }
    static Fixture trio()throws Exception{
        Fixture f=new Fixture();
        f.entries.getJSONObject(0).put("meaning","house\nhome\ndwelling").put("preferredMeaning","home")
            .put("researchedSenses",new JSONArray().put("dwelling"))
            .put("senseDetails",new JSONObject().put("home",new JSONObject().put("usage","lost"))
                .put("dwelling",new JSONObject().put("usage","retained")));
        f.base=DictionarySync.rows(f.entries,f.ids);
        f.remote=new JSONArray(f.base.toString());
        return f;
    }
    static void erase(Fixture f,int row)throws Exception{f.remote.put(row,SheetSlots.blank(f.remote.getJSONArray(row)));}
    public static void main(String[] args)throws Exception{
        Fixture f=new Fixture();
        erase(f,2);
        f.remote.remove(4);
        f.remote.put(1,new JSONArray());
        f.remote.getJSONArray(3).put(10,"a".repeat(4836));
        f.entries.getJSONObject(4).put("region","South");
        SyncExchange first=f.plan(new JSONObject());
        assert first.review.changes.size()==3&&first.downloaded==1&&first.sent==1;
        assert first.review.changes.get(0).row==3;
        assert first.writes.getJSONArray("data").getJSONObject(0).getString("range").equals("Dictionary!P5");
        assert first.afterWrite.getJSONArray(1).length()==0;
        f.accept(first);
        SyncExchange wait=f.plan(new JSONObject());
        assert wait.sent==0&&wait.downloaded==0&&wait.review.changes.size()==3;
        JSONObject use=chooseAll(wait,USE);
        SyncExchange restored=f.plan(chooseAll(wait,KEEP));
        assert restored.append.length()==2&&restored.sent==3&&restored.downloaded==0;
        SyncExchange accepted=f.plan(use);
        assert accepted.removed==3&&accepted.sent==0&&accepted.entries.length()==2;
        assert accepted.entries.getJSONObject(0).getString("researchId").equals("c");
        assert ResearchFile.detail(accepted.entries.getJSONObject(0),"water").getString("family").length()==4836;
        assert !accepted.base.toString().contains("PRIVATE");
        f.accept(accepted);
        assert f.plan(new JSONObject()).agreement()&&!f.plan(new JSONObject()).hasWrites();
        f.accept(f.plan(new JSONObject()));
        assert DictionarySync.wordCount(f.ids)==2;

        Fixture local=trio();
        local.entries.getJSONObject(0).put("meaning","house\ndwelling");
        SyncExchange publish=local.plan(new JSONObject());
        assert SheetSlots.cleared(publish.afterWrite.getJSONArray(2));
        assert publish.afterWrite.getJSONArray(3).getString(2).equals("dwelling");
        assert DictionarySync.retired(publish.beforeWrite,publish.afterWrite).getJSONArray(1).getString(2).equals("home");
        local.accept(publish);
        assert local.plan(new JSONObject()).agreement()&&!local.plan(new JSONObject()).hasWrites();

        Fixture partial=trio();
        erase(partial,2);
        SyncExchange requested=partial.plan(new JSONObject());
        JSONObject choice=chooseAll(requested,USE);
        partial.entries.getJSONObject(0).put("notes","private change");
        assert partial.plan(choice).removed==0;
        partial.entries.getJSONObject(0).put("notes","PRIVATE");
        partial.accept(partial.plan(choice));
        JSONObject word=partial.entries.getJSONObject(0);
        assert word.optString("meaning").equals("house\ndwelling");
        assert !word.getJSONObject("senseDetails").has("home")&&ResearchProgress.done(word,"dwelling");
        assert word.optString("preferredMeaning").equals("house");
        assert partial.remote.getJSONArray(3).getString(37).equals("W0-3");
        assert partial.plan(new JSONObject()).agreement()&&!partial.plan(new JSONObject()).hasWrites();
        partial.remote.getJSONArray(3).put(3,"after");
        partial.accept(partial.plan(new JSONObject()));
        assert ResearchFile.detail(partial.entries.getJSONObject(0),"dwelling").optString("usage").equals("after");
        partial.remote.remove(1);
        partial.accept(partial.plan(chooseAll(partial.plan(new JSONObject()),USE)));
        assert partial.entries.getJSONObject(0).getString("meaning").equals("dwelling");
        assert partial.plan(new JSONObject()).agreement()&&!partial.plan(new JSONObject()).hasWrites();
        partial.remote.getJSONArray(2).put(3,"third");
        partial.accept(partial.plan(new JSONObject()));
        assert ResearchFile.detail(partial.entries.getJSONObject(0),"dwelling").optString("usage").equals("third");

        Fixture all=trio();
        all.remote=new JSONArray().put(all.base.getJSONArray(0));
        SyncExchange blank=all.plan(new JSONObject());
        assert blank.review.changes.size()==7&&!blank.hasWrites();
        assert !new SyncExchange("sample",pair,true,false,all.entries.toString(),all.ids,all.base,all.remote,
            new JSONObject(),new JSONObject()).hasWrites();
        all.accept(all.plan(chooseAll(blank,USE)));
        assert all.entries.length()==0&&all.plan(new JSONObject()).agreement();
        all.entries.put(word("new","บ้าน","another"));
        assert all.plan(new JSONObject()).append.getJSONArray(0).getString(37).equals("W5-1");

        Fixture last=new Fixture();
        last.entries=new JSONArray();
        SyncExchange guard=last.plan(new JSONObject());
        assert guard.review.changes.size()==5&&guard.sent==0;
        last.accept(guard);
        SyncExchange archived=last.plan(chooseAll(guard,KEEP));
        assert DictionarySync.retired(archived.beforeWrite,archived.afterWrite).length()==6;
        last.accept(archived);
        assert last.plan(new JSONObject()).agreement();

        Fixture conflict=trio();
        conflict.entries.remove(0);
        conflict.remote.getJSONArray(2).put(3,"changed");
        SyncExchange both=conflict.plan(new JSONObject());
        assert both.review.changes.size()==3&&!both.hasWrites();
        conflict.accept(both);
        conflict.accept(conflict.plan(chooseAll(both,USE)));
        assert conflict.entries.length()==5&&conflict.plan(new JSONObject()).agreement();

        Fixture broken=new Fixture();
        broken.remote.getJSONArray(4).put(0,"");
        broken.remote.getJSONArray(5).put(10,"=unsafe()");
        broken.remote.getJSONArray(3).put(10,"x".repeat(12001));
        SyncExchange problem=broken.plan(new JSONObject());
        JSONObject bad=new JSONObject();
        for(Change c:problem.review.changes){assert !c.removal;c.decide(bad,USE,null);}
        SyncExchange result=broken.plan(bad);
        assert result.review.changes.size()==3;
        for(Change c:result.review.changes)assert c.error.startsWith("Row "+c.row+" · "):c.error;
        broken.remote.getJSONArray(2).put(37,"");
        try{broken.plan(new JSONObject());throw new AssertionError();}catch(DictionarySync.Conflict ok){}
        System.out.println("Deletion review, gaps, stable meaning IDs, last word, restore, real row numbers and long families passed");
    }
}
