package org.lingua.reader;

import org.json.*;
import static org.lingua.reader.ReviewQueue.*;
import static org.lingua.reader.SyncExchangeTest.*;

/** Drive the UI decisions into the real exchange planner, without an account or network. */
public class ReviewPlanTest {
    static ReviewPlan load(Fixture f)throws Exception{
        SyncExchange check=f.plan(new JSONObject());
        f.accept(check);
        String saved=check.review.encode("sample",pair.id);
        assert !saved.contains("PRIVATE");
        return new ReviewPlan(ReviewQueue.read(saved,"sample",pair.id),new JSONObject());
    }
    static Change extra(String key,String name,boolean shared)throws Exception{
        JSONArray sheet=new JSONArray();
        for(int i=0;i<=LAST;i++)sheet.put("");
        sheet.put(0,"dhamma").put(2,name).put(37,key);
        JSONArray prior=new JSONArray(),fields=new JSONArray().put(0).put(2);
        if(shared){
            prior=new JSONArray(sheet.toString());
            fields=new JSONArray().put(14);
            sheet.put(14,"Pāli");
        }
        return new Change("book","pi:en",prior,sheet,fields,false);
    }
    public static void main(String[] args)throws Exception{
        Fixture f=new Fixture();f.phone();f.sheet();
        ReviewPlan p=load(f);
        assert p.rows.size()==3&&p.edits==3&&p.added+p.removals==0;
        assert p.rows.get(1).conflict&&p.canEdit(p.rows.get(1));
        p.choose(p.rows.get(0),USE,null);
        p.choose(p.rows.get(1),KEEP,null);
        p.choose(p.rows.get(2),EDIT,new JSONObject().put("18","winged animal"));
        assert p.chosen==3&&p.phone==2&&p.sheets==2;
        assert p.filtered(ReviewPlan.Filter.CHOSEN).size()==3;
        f.remote.getJSONArray(1).put(2,"residence");
        SyncExchange newer=f.plan(p.draft);
        assert newer.stale==1&&newer.decided==2;
        assert newer.review.retain(p.draft).length()==0;
        assert newer.entries.getJSONObject(0).getString("meaning").equals("house");
        assert newer.entries.getJSONObject(0).optString("notes").equals("PRIVATE");

        Fixture split=SheetSplitTest.fixture();
        p=load(split);
        Change separate=p.rows.get(1);
        assert p.splits.contains(separate)&&!p.canEdit(separate);
        p.choose(separate,USE,null);
        assert p.phone==2&&p.sheets==1&&split.plan(p.draft).sent==1;
        p.choose(separate,KEEP,null);
        assert p.sheets==2&&p.phone==0;

        Fixture missing=SheetRemovalTest.trio();
        missing.remote=new JSONArray().put(missing.base.getJSONArray(0));
        p=load(missing);
        assert p.removals==7&&p.safeRemovals==7;
        p.selectEdits();assert p.chosen==0;
        p.choose(p.rows.get(0),LATER,null);
        p.choose(p.rows.get(1),KEEP,null);
        p.selectRemovals();assert p.removeHere==5&&p.sheets==1&&p.later==1&&p.chosen==7;
        p.selectEdits();assert p.removeHere==5;

        Fixture lost=SheetRemovalTest.trio();
        lost.entries.remove(0);lost.remote.getJSONArray(2).put(3,"changed");
        p=load(lost);
        p.choose(p.rows.get(1),KEEP,null);assert p.removeThere==3&&p.sheets==0;
        p.choose(p.rows.get(2),USE,null);assert p.phone==3&&p.removeThere==0;
        assert lost.plan(p.draft).downloaded==3;

        ReviewQueue q=new ReviewQueue();
        Change first=extra("W0-1","teaching",false),second=extra("W0-2","law",false);
        q.add(first);q.add(extra("W1-1","other",false));q.add(second);
        p=new ReviewPlan(q,new JSONObject());
        assert p.filtered(ReviewPlan.Filter.NEW).size()==3&&p.rows.get(1)==second;
        p.choose(second,USE,null);assert p.selected(first)&&p.phone==2;
        p.choose(first,SKIP,null);assert p.skipped==2&&p.phone==0;
        p.choose(first,LATER,null);assert p.later==2;
        q=new ReviewQueue();q.add(extra("W0-1","teaching",true));q.add(second);
        p=new ReviewPlan(q,new JSONObject());
        assert !p.canKeep(second)&&!p.canKeep(p.rows.get(0))&&!p.canEdit(p.rows.get(0));
        p.choose(second,LATER,null);assert p.later==2;
        p.selectEdits();assert p.phone==2&&p.allSelected();
        p.selectEdits();assert p.chosen==0;
    }
}
