package org.lingua.reader;

import org.json.*;
import java.util.*;

public class ResearchProfileTest {
    private static JSONObject word(String source,String spelling)throws Exception{
        return new JSONObject().put("source",source).put("target","English").put("word",spelling)
            .put("meaning","test").put("researchId",UUID.randomUUID().toString());
    }
    public static void main(String[] args)throws Exception{
        StudyProfile th=StudyProfile.THAI,si=new StudyProfile("Sinhala","English"),pi=new StudyProfile("Pāli","en");
        assert th.matches("th-TH","en")&&si.matches("si-LK","English")&&si.matches("Sinhalese","en");
        assert pi.matches("Pali","English")&&pi.matches("pi","en")&&!pi.matches("pi","en-GB");
        assert th.key("fullDictionary").equals("fullDictionary");
        assert !si.key("batchHistory").equals(th.key("batchHistory"));
        assert !pi.key("fullDictionary").equals(si.key("fullDictionary"));
        assert th.suggested("si","").equals("Sinhala")&&th.suggested("","ආයුබෝවන්").equals("Sinhala");
        assert pi.suggested("","ආයුබෝවන්").equals("Pāli")&&si.suggested("","ภาษาไทย").equals("Thai");
        JSONArray all=new JSONArray().put(word("Thai","บ้าน")).put(word("Sinhala","ගෙදර"))
            .put(word("Pāli","dhamma")).put(word("pi","ගෙදර")).put(word("si","test").put("target","French"));
        String original=all.toString();
        for(StudyProfile p:new StudyProfile[]{th,si,pi}){
            int count=p==pi?2:1;
            ResearchIndex index=new ResearchIndex(original,"[]",e->e.optString("word"),p);
            assert index.total==count&&index.byScope.get(ResearchProgress.ALL).size()==count;
            for(int n:index.byScope.get(ResearchProgress.ALL).keySet())assert p.includes(all.getJSONObject(n));
            JSONArray ids=DictionarySync.all(all,p),rows=DictionarySync.rows(all,ids,p);
            assert ids.length()==count&&rows.length()==count+1;
            assert rows.getJSONArray(0).getString(0).equals(p.source);
            assert DictionarySync.extend(ids,all,p).length()==count;
            JSONArray remote=new JSONArray(rows.toString());
            remote.getJSONArray(1).put(3,"verified");
            JSONArray changes=DictionarySync.notes(rows,rows,remote);
            JSONArray copy=new JSONArray(original);
            DictionarySync.applyNotes(copy,ids,changes,false);
            assert DictionarySync.rows(copy,ids,p).toString().equals(remote.toString());
            for(int i=0;i<all.length();i++)if(!p.includes(all.getJSONObject(i)))
                assert copy.getJSONObject(i).toString().equals(all.getJSONObject(i).toString());
            for(ResearchLevel level:ResearchLevel.values()){
                String rules=level.instructions(ResearchStandard.withQualifiers(p.standard()),"",p);
                assert rules.contains(TranslationFidelity.PRINCIPLE);
                assert rules.contains(TranslationFidelity.RESEARCH);
                assert rules.contains(TranslationFidelity.THAI)==p.thai();
                assert TranslationFidelity.guidance(p.source).contains(TranslationFidelity.THAI)==p.thai();
                assert rules.contains(ResearchStandard.IMAGERY);
                assert rules.contains(ResearchStandard.IMAGE_EXAMPLE)==p.original();
                assert rules.contains("\"from\":\""+p.from+"\"");
                assert rules.contains("No writes unless");
                if(p!=th){
                    assert !rules.contains("For Thai")&&!rules.contains("tone-marked")&&!rules.contains("Isan");
                    assert rules.contains(p==pi?"niggahīta":"spoken and literary Sinhala");
                    if(p==si)assert rules.contains("citation form")&&rules.contains("colloquial pronunciation");
                    assert rules.contains("standardEquivalent")&&!rules.contains("Thai");
                }
            }
            JSONObject e=all.getJSONObject(p==th?0:p==si?1:2);
            JSONObject w=ResearchJsonTest.word(e).put("from",p.from);
            for(int i=0;i<3;i++)w.getJSONArray("meanings").getJSONObject(0).getJSONArray("examples")
                .getJSONObject(i).put("original",e.getString("word")+" "+i);
            if(p!=th){
                JSONObject deep=new JSONObject(w.toString());
                JSONObject m=deep.getJSONArray("meanings").getJSONObject(0);
                m.put("key","D"+m.getString("key").substring(1)).put("standardEquivalent","regional");
                String input=new JSONObject().put("words",new JSONArray().put(deep)).toString();
                assert ResearchJson.lines(input).get(0).split("\t",-1)[22].equals("regional");
            }
            ResearchBatch.Result result=ResearchBatch.review(new JSONObject().put("words",new JSONArray().put(w)).toString(),all);
            assert result.changes.size()==1:result.issues.isEmpty()?"missing change":result.issues.get(0).reason;
            assert p.includes(result.changes.get(0).after);
        }
        try{DictionarySync.rows(all,DictionarySync.all(all,si),th);throw new AssertionError();}
        catch(DictionarySync.Conflict expected){}
        try{DictionarySync.extend(DictionarySync.all(all,si),all,th);throw new AssertionError();}
        catch(DictionarySync.Conflict expected){}
        assert all.toString().equals(original);
        System.out.println("Language profiles, scoped research, JSON review and isolated sheet updates passed");
    }
}
