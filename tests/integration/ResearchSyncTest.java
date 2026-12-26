package org.lingua.reader;

import org.json.*;

public class ResearchSyncTest {
    private static JSONObject entry(String word,String meaning)throws Exception{
        return new JSONObject().put("word",word).put("meaning",meaning).put("source","Thai").put("target","English")
            .put("researchId","local-"+word).put("context","private").put("notes","private").put("picture","private");
    }
    private static void reject(JSONArray base,JSONArray local,JSONArray remote)throws Exception{
        try{DictionarySync.changes(base,local,remote);throw new AssertionError();}
        catch(DictionarySync.Conflict expected){}
    }
    public static void main(String[] args)throws Exception{
        JSONObject parent=entry("ปล่อยวาง","let go");
        JSONObject detail=new JSONObject().put("role","verb").put("usage","=1+1").put("family","การปล่อยวาง (noun)");
        parent.put("senseDetails",new JSONObject().put("let go",detail));
        JSONArray entries=new JSONArray().put(parent).put(entry("น้ำ","water\njuice")).put(entry("ผ้า","cloth"))
            .put(entry("การปล่อยวาง","letting go")).put(entry("แต่","but")).put(entry("ยาก","difficult"));
        JSONArray ids=DictionarySync.choose(entries),base=DictionarySync.rows(entries,ids);
        for(int field:new int[]{1,7,24,28}){
            JSONArray bad=new JSONArray(base.toString());
            bad.getJSONArray(3).put(field,"8");
            try{DictionarySync.notes(base,base,bad);throw new AssertionError();}catch(DictionarySync.Conflict expected){}
        }
        assert ids.length()==5&&base.length()==7;
        assert base.getJSONArray(0).getString(3).equals("Usage notes");
        assert base.getJSONArray(3).getString(2).equals("let go");
        assert base.getJSONArray(4).getString(0).equals("การปล่อยวาง");
        JSONObject payload=DictionarySync.create(base);
        assert !payload.toString().contains("private")&&!payload.toString().contains("local-");
        JSONObject data=payload.getJSONArray("sheets").getJSONObject(0).getJSONArray("data").getJSONObject(0);
        JSONArray grid=data.getJSONArray("rowData");
        for(int i=1;i<7;i++){
            boolean grey=grid.getJSONObject(i).getJSONArray("values").getJSONObject(0).getJSONObject("userEnteredFormat").has("backgroundColor");
            assert grey==(i==1||i==2||i==5);
        }
        assert grid.getJSONObject(3).getJSONArray("values").getJSONObject(3).getJSONObject("userEnteredValue").getString("stringValue").equals("=1+1");
        JSONArray remote=new JSONArray(base.toString());
        remote.put(1,base.getJSONArray(3)).put(3,base.getJSONArray(1));
        detail.put("usage","=2+2");
        JSONArray local=DictionarySync.rows(entries,ids);
        JSONObject update=DictionarySync.changes(base,local,remote);
        assert update.getString("valueInputOption").equals("RAW");
        assert update.getJSONArray("data").length()==1;
        assert update.getJSONArray("data").getJSONObject(0).getString("range").equals("Dictionary!D2");
        assert DictionarySync.changes(base,local,local).getJSONArray("data").length()==0;
        remote.put(1,new JSONArray(base.getJSONArray(3).toString()).put(3,"a sheet edit"));
        reject(base,local,remote);
        JSONArray notes=DictionarySync.notes(base,base,remote);
        assert notes.length()==1;
        JSONArray other=new JSONArray(base.toString());
        other.getJSONArray(3).put(4,"New definition");
        assert DictionarySync.notes(base,other,remote).length()==1;
        JSONArray clear=new JSONArray(base.toString());
        clear.getJSONArray(3).put(3,"");
        assert DictionarySync.notes(base,base,clear).length()==1;
        clear.getJSONArray(3).put(2,"");
        try{DictionarySync.notes(base,base,clear);throw new AssertionError();}catch(DictionarySync.Conflict e){assert e.getMessage().contains("Row 4");}
        detail.put("usage","=1+1");
        DictionarySync.applyNotes(entries,ids,notes,false);
        assert detail.getString("usage").equals("a sheet edit");
        DictionarySync.applyNotes(entries,ids,notes,true);
        assert detail.getString("usage").equals("=1+1");
        try{DictionarySync.notes(base,local,remote);throw new AssertionError();}catch(DictionarySync.Conflict expected){}
        remote.getJSONArray(1).put(3,"=IMPORTDATA()");
        try{DictionarySync.notes(base,base,remote);throw new AssertionError();}catch(DictionarySync.Conflict expected){}
        remote.put(1,remote.getJSONArray(2));
        reject(base,local,remote);
        remote.remove(1);reject(base,local,remote);
        entries.getJSONObject(1).put("meaning","water");
        reject(base,DictionarySync.rows(entries,ids),base);
        JSONArray full=DictionarySync.all(entries);
        JSONArray original=DictionarySync.rows(entries,full),changed=new JSONArray(original.toString());
        changed.getJSONArray(1).put(4,"Changed definition").put(28,"Second reading").put(2,"new meaning");
        JSONArray copy=new JSONArray(entries.toString());
        DictionarySync.applyNotes(copy,full,DictionarySync.notes(original,original,changed),false);
        assert DictionarySync.rows(copy,full).toString().equals(changed.toString());
        assert DictionarySync.changes(original,changed,original).toString().contains("AC2");
        JSONArray added=new JSONArray(entries.toString());
        added.put(entry("ฝน","rain\nshower")).put(entry("book","book").put("source","English"));
        JSONArray more=DictionarySync.extend(full,added);
        assert more.length()==full.length()+1;
        assert DictionarySync.extend(more,added).toString().equals(more.toString());
        JSONArray expanded=DictionarySync.aligned(original,DictionarySync.rows(added,more),full.length());
        assert expanded.length()==original.length()+2;
        assert DictionarySync.formatted(expanded,original.length()).length()==2;
        JSONArray sorted=new JSONArray(original.toString()).put(1,original.getJSONArray(2)).put(2,original.getJSONArray(1));
        assert DictionarySync.expandedBase(original,expanded,sorted).toString().equals(expanded.toString());
        assert DictionarySync.expandedBase(original,expanded,expanded).toString().equals(expanded.toString());
        assert DictionarySync.changes(expanded,expanded,expanded).getJSONArray("data").length()==0;
        sorted.put(original.getJSONArray(1));
        try{DictionarySync.expandedBase(original,expanded,sorted);throw new AssertionError();}catch(DictionarySync.Conflict expected){}
        JSONArray revised=new JSONArray(entries.toString());
        revised.getJSONObject(1).put("meaning","water\nliquid");
        JSONArray grown=DictionarySync.aligned(original,DictionarySync.rows(revised,full),full.length());
        assert grown.length()==original.length()+1;
        JSONArray prior=DictionarySync.expandedBase(original,grown,original);
        assert DictionarySync.changes(prior,grown,grown).getJSONArray("data").length()==0;
        JSONArray reduced=DictionarySync.aligned(grown,original,full.length());
        assert DictionarySync.meaningCount(reduced)==original.length()-1;
        assert DictionarySync.aligned(reduced,DictionarySync.rows(revised,full),full.length()).toString().equals(grown.toString());
        JSONArray parallel=new JSONArray(original.toString());
        parallel.getJSONArray(2).put(3,"Updated usage");
        JSONArray outgoing=new JSONArray(original.toString());
        outgoing.getJSONArray(1).put(4,"New definition");
        assert DictionarySync.notes(original,outgoing,parallel).length()==1;
        String id="abcdefghijklmnopqrstuv";
        assert !ResearchStandard.comparison(false,id).contains(id);
        assert !ResearchStandard.comparison(true,"").contains("https");
        assert ResearchStandard.comparison(true,id).contains("/"+id+"/edit");
        for(ResearchLevel l:ResearchLevel.values())assert l.instructions(ResearchStandard.OFFLINE,"").contains(ResearchStandard.CHECK);
        JSONArray replaced=new JSONArray(entries.toString());
        replaced.remove(0);
        replaced.put(entry("ใหม่","new"));
        JSONArray slots=DictionarySync.extend(full,replaced);
        assert DictionarySync.wordCount(slots)==full.length();
        JSONArray projected=DictionarySync.aligned(original,DictionarySync.rows(replaced,slots),full.length());
        JSONArray archive=DictionarySync.retired(original,projected);
        assert archive.length()==2&&archive.getJSONArray(1).getString(0).equals("ปล่อยวาง");
        assert DictionarySync.retired(projected,projected).length()==1;
        assert DictionarySync.extend(slots,replaced).toString().equals(slots.toString());
        try{DictionarySync.extend(full,new JSONArray());throw new AssertionError();}catch(DictionarySync.Conflict expected){}
        entries.put(parent);
        try{DictionarySync.rows(entries,ids);throw new AssertionError();}catch(DictionarySync.Conflict expected){}
        System.out.println("Five-word dictionary sync tests passed");
    }
}
