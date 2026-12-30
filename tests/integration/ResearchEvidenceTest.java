package org.lingua.reader;

import java.io.IOException;
import java.util.*;
import org.json.*;

/** Regression fixtures use invented citations. They test alignment, not linguistic accuracy. */
public class ResearchEvidenceTest {
    interface Check {void run()throws Exception;}
    static void blocked(Check test)throws Exception{
        try{test.run();throw new AssertionError("Invalid evidence accepted");}
        catch(IOException expected){}
    }
    static ResearchBatch.Result review(JSONObject w,JSONObject e)throws Exception{
        return ResearchBatch.review(new JSONObject().put("words",new JSONArray().put(w)).toString(),new JSONArray().put(e));
    }
    static JSONObject one(JSONObject w,JSONObject e)throws Exception{
        ResearchBatch.Result r=review(w,e);
        assert r.changes.size()==1:r.issues.isEmpty()?"missing proposal":r.issues.get(0).reason;
        return r.changes.get(0).after;
    }
    static void reject(JSONObject w,JSONObject e)throws Exception{
        ResearchBatch.Result r=review(w,e);
        assert r.changes.isEmpty()&&!r.issues.isEmpty();
    }
    static void test(boolean pi)throws Exception{
        String src=pi?"pi":"si",word=pi?"bhikkhū":"යනවා",meaning=pi?"monks":"go",reading=pi?"bhikkhū":"yanavā";
        StudyProfile pair=new StudyProfile(src,"en");
        assert pair.standard().contains("third example must teach");
        assert pair.standard().contains(pi?"metrical line":"written agreement");
        assert pair.standard().length()<ResearchStandard.LIMIT;
        JSONObject e=new JSONObject().put("source",src).put("target","en").put("word",word).put("meaning",meaning).put("researchId","test");
        JSONObject w=ResearchJsonTest.word(e).put("from",src);
        JSONObject m=w.getJSONArray("meanings").getJSONObject(0);
        JSONObject info=new JSONObject().put("variety","spoken").put("note","Nonpast").put("source","https://example.org/test");
        if(pi)m=PaliResearchTest.item(m.getString("key"),meaning);
        else m.put("meaning",meaning).put("reading",reading).put("sinhala",info);
        w.put("meanings",new JSONArray().put(m));
        JSONArray ex=m.getJSONArray("examples");
        for(int i=0;i<3;i++)ex.getJSONObject(i).put("original",word+" "+i).put("translation",meaning+" "+i).put("reading",reading+" "+i);
        m.put("region","Region");reject(w,e);
        for(String bad:new String[]{"Unverified","Missing http://example.org","https://example.org"}){
            m.put("regionalUsage",bad);reject(w,e);
        }
        m.put("regionalUsage","Verified https://example.org/place");
        JSONObject after=one(w,e), d=ResearchFile.detail(after,meaning);
        JSONObject first=ex.getJSONObject(0);
        for(String value:new String[]{"unknown","https://example.org","123","turn42search6","යනවා"}){
            m.put("reading",value);reject(w,e);m.put("reading",reading);
            first.put("reading",value);reject(w,e);first.put("reading",reading);
        }
        for(String bad:new String[]{pi?"abhikkhū":"කියනවා",word+"ද",word+"\u200dම"}){
            first.put("original",bad);reject(w,e);
        }
        first.put("original","“"+word+"!”");one(w,e);
        first.put("original",word+" 0");
        JSONArray entries=new JSONArray().put(after);
        for(boolean csv:new boolean[]{false,true}){
            String file=ResearchFile.write(List.of(after),csv);
            assert ResearchFile.parse(file,entries).isEmpty();
            String bad=pi?file.replace("https://example.org/text#1","https://example.org/new")
                .replace("paragraph 1 | https://example.org/new","paragraph 1 | https://example.org/text#1")
                :file.replace("https://example.org/test","http://example.org/test");
            blocked(()->ResearchFile.parse(bad,entries));
            blocked(()->ResearchFile.parse(file.replace("Verified https://example.org/place","Unsupported"),entries));
        }
        JSONArray rows=DictionarySync.rows(entries,DictionarySync.all(entries,pair),pair);
        for(int column:new int[]{1,7,24,28,19,pi?9:3,6}){
            JSONArray remote=new JSONArray(rows.toString());
            remote.getJSONArray(1).put(column,column==9?"https://example.org/different":column==3?
                d.getString("usage").replace("https://","http://"):column==6?(pi?"Another bhikkhū":"කියනවා"):"123");
            blocked(()->DictionarySync.notes(rows,rows,remote));
            blocked(()->DictionarySync.changes(rows,remote,rows));
            if(column!=6||!pi)blocked(()->DictionarySync.checkNewReadings(remote,1));
        }
        // A legacy note must still allow an unrelated correction and a subsequent repair.
        JSONArray legacy=new JSONArray(rows.toString());
        legacy.getJSONArray(1).put(19,"Legacy note");
        JSONArray correction=new JSONArray(legacy.toString());
        correction.getJSONArray(1).put(4,"Edited definition");
        assert DictionarySync.notes(legacy,legacy,correction).length()==1;
        assert DictionarySync.notes(legacy,legacy,rows).length()==1;
        m.put("status","Ready").put("literalMeaning","New field");
        if(pi){
            String retained=d.getString("usage");
            first.put("original","Other "+word);
            m.getJSONObject("pali").put("root",new JSONObject().put("note","Only for a different occurrence").put("source","https://example.org/other"));
            m.put("key","D"+ResearchBatch.key(after,ResearchFile.revision(after),0).substring(1));
            assert retained.equals(ResearchFile.detail(one(w,after),meaning).getString("usage"));
            m.getJSONObject("pali").remove("root");
            d.put("usage","Personal prose.");
            first.put("original","B "+word);
            m.put("key","D"+ResearchBatch.key(after,ResearchFile.revision(after),0).substring(1));
            reject(w,after); // even if two different quotations have the same URL
            first.put("source","https://example.org/other");
            m.getJSONObject("pali").put("source","https://example.org/other");
            reject(w,after);
            m.put("status","Replace");
            JSONObject changed=ResearchFile.detail(one(w,after),meaning);
            assert changed.getString("example").equals("B "+word);
            assert changed.getString("exampleSource").equals(PaliUsage.read(after,changed.getString("usage")).source);
        }else{
            d.put("family","Personal old family note");
            info.put("counterpart","මම යමි").put("reading","mama yami").put("counterpartSource","https://example.org/test2")
                .put("contrast","First person singular.");
            m.put("family",new JSONArray().put(new JSONObject().put("type","Verb").put("original","යමි").put("reading","yami")
                .put("english","go").put("distinction","test").put("source","https://example.org/test")));
            m.put("key","D"+ResearchBatch.key(after,ResearchFile.revision(after),0).substring(1));
            JSONObject next=one(w,after);
            SinhalaUsage data=SinhalaUsage.read(next,ResearchFile.detail(next,meaning).getString("usage"));
            assert data!=null&&data.form.equals("මම යමි")&&data.prose.contains("Personal old family note");
            assert data.source.equals("https://example.org/test")&&data.link.endsWith("test2");
        }
    }
    public static void main(String[] args)throws Exception{
        test(true);test(false);
        assert !ReadingQuality.invalid("pi","na","na");
        assert !ReadingQuality.invalid("si","න","na");
        assert ReadingQuality.invalid("pi","na","N/A");
        System.out.println("Sinhala and Pāli evidence alignment, enrichment and boundaries passed");
    }
}
