package org.lingua.reader;

import org.json.*;
import static org.lingua.reader.SyncExchangeTest.*;
import static org.lingua.reader.ReviewQueue.*;

public class RemovalReasonsTest {
    static RemovalReasons archive(JSONArray row,String note,boolean duplicate)throws Exception{
        JSONArray ranges=new JSONArray();
        for(int col:new int[]{37,2,36,0,18}){
            JSONObject cell=new JSONObject().put("userEnteredValue",new JSONObject().put("stringValue",row.getString(col)));
            if(col==37)cell.put("note",note);
            JSONObject value=new JSONObject().put("values",new JSONArray().put(cell));
            JSONArray values=new JSONArray().put(new JSONObject()).put(value);
            if(duplicate)values.put(value);
            JSONObject range=new JSONObject().put("startRow",1).put("rowData",values);
            if(col!=0)range.put("startColumn",col);
            ranges.put(range);
        }
        return RemovalReasons.read(new JSONObject().put("sheets",new JSONArray().put(new JSONObject().put("data",ranges))));
    }
    static SyncExchange plan(Fixture f,JSONObject draft,RemovalReasons.Source source)throws Exception{
        return new SyncExchange("sample",pair,true,true,f.entries.toString(),f.ids,f.base,f.remote,f.skip,draft,new JSONObject(),source);
    }
    public static void main(String[] args)throws Exception{
        Fixture f=SheetRemovalTest.trio();
        JSONArray old=f.base.getJSONArray(2);
        String why="Duplicate of house. See W0-1 https://example.org/entry";
        String note="Unrelated note\nRemoval reason: "+why+"\nOther note";
        RemovalReasons recorded=archive(old,note,false), revised=archive(old,note.replace("house","dwelling"),false);
        assert recorded.explanation(old).endsWith(why);
        for(int col:new int[]{0,2,18,36,37}){
            JSONArray wrong=new JSONArray(old.toString()).put(col,"different");
            assert !recorded.explanation(wrong).contains(why);
        }
        assert !archive(old,note,true).explanation(old).contains(why);
        assert !archive(old,note+"\n"+note,false).explanation(old).contains(why);
        assert archive(old,"Other note",false).explanation(old).contains("No reason");
        assert RemovalReasons.unavailable().explanation(old).contains("could not be checked");
        plan(f,new JSONObject(),()->{throw new AssertionError("Routine sync read archive");});
        SheetRemovalTest.erase(f,2);
        SyncExchange waiting=plan(f,new JSONObject(),()->recorded);
        assert waiting.removed==0&&waiting.review.changes.size()==1;
        Change item=ReviewQueue.read(waiting.review.encode("sample",pair.id),"sample",pair.id).changes.get(0);
        assert item.removalEvent().contains("Cleared")&&item.explanation().contains(why);
        assert item.removalGloss().equals(old.getString(2));
        JSONObject draft=SheetRemovalTest.chooseAll(waiting,USE);
        assert item.deletes(draft)&&!item.deletes(SheetRemovalTest.chooseAll(waiting,KEEP));
        SyncExchange changed=plan(f,draft,()->revised);
        assert changed.removed==0&&changed.review.changes.size()==1;
        int[] reads={0};
        SyncExchange approved=plan(f,draft,()->reads[0]++==0?recorded:revised);
        assert approved.removed==1;
        try{
            approved.transfer(new SyncExchange.Transport(){
                public JSONArray read(){return f.remote;}
                public void check(){}
                public void archive(JSONArray rows){throw new AssertionError();}
                public void send(JSONObject data){throw new AssertionError();}
                public void append(JSONArray rows){throw new AssertionError();}
            });
            throw new AssertionError("Used an outdated reason");
        }catch(SyncExchange.Changed expected){}
        f.remote.remove(2);
        Change missing=plan(f,draft,()->recorded).review.changes.get(0);
        assert missing.removalEvent().contains("missing")&&missing.explanation().endsWith(why);
    }
}
