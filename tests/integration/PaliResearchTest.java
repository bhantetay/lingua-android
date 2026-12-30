package org.lingua.reader;

import java.io.IOException;
import java.util.*;
import org.json.*;

/** Synthetic values exercise the transport, not the truth of a parse. */
public class PaliResearchTest {
    static final StudyProfile pi=new StudyProfile("Pāli","English");
    static final String passage="https://example.org/text#1";
    static JSONObject analysis()throws Exception{
        return new JSONObject().put("lemma","bhikkhu").put("parse","Nominative plural").put("role","Subject in this sample.")
            .put("layer","canon").put("reference","Test edition, paragraph 1").put("source",passage)
            .put("alternative",new JSONObject().put("note","A competing analysis.").put("source","https://example.org/grammar"));
    }
    static JSONObject item(String key,String meaning)throws Exception{
        JSONObject m=ResearchJsonTest.sense(key,meaning).put("usage","[Literary] Sample prose.").put("reading","bhikkhū")
            .put("partOfSpeech","Noun").put("pali",analysis());
        for(int n=0;n<3;n++)m.getJSONArray("examples").getJSONObject(n)
            .put("original","bhikkhū "+n).put("reading","bhikkhū "+n).put("source","https://example.org/text#"+(n+1));
        return m;
    }
    static void rejected(JSONObject json,JSONArray entries)throws Exception{
        ResearchBatch.Result bad=ResearchBatch.review(json.toString(),entries);
        assert !bad.issues.isEmpty()&&bad.changes.isEmpty();
    }
    public static void main(String[] args)throws Exception{
        for(StudyProfile p:new StudyProfile[]{pi,StudyProfile.THAI,new StudyProfile("si","en"),
                new StudyProfile("Pali","French"),new StudyProfile("English","Pāli"),new StudyProfile("pi","en")}){
            for(ResearchLevel level:ResearchLevel.values()){
                String prompt=level.instructions(p.editorial(p.standard()),"",p);
                assert prompt.contains("Pāli evidence")==p.pali();
                assert prompt.contains("Sinhala evidence")==p.sinhala();
                if(!p.pali())continue;
                assert prompt.contains("niggahīta")&&prompt.contains("sandhi")&&prompt.contains("Aṭṭhakathā");
                assert prompt.contains("\"from\":\"pi\",\"to\":\""+p.to+"\"");
                assert prompt.contains("first example")&&prompt.contains("three independent")== (level==ResearchLevel.STANDARD);
                assert !prompt.contains("native speakers")&&!prompt.contains("tone-marked")&&!prompt.contains("Isan");
                assert prompt.contains(PaliResearch.level(level));
                assert prompt.indexOf("Pāli evidence")==prompt.lastIndexOf("Pāli evidence");
            }
        }
        for(int i=0;i<ResearchFile.TITLES.length;i++){
            String prompt=pi.filePrompt(i,pi.standard());
            assert prompt.contains(PaliUsage.FILE)&&prompt.contains(ResearchFile.FILE_FORMAT);
            assert !prompt.contains("phraseOf")&&!prompt.contains("Isan");
        }
        assert pi.lookupPrompt().contains(PaliResearch.LOOKUP);
        assert pi.editorial("Private instruction").endsWith("Private instruction");
        assert new ResearchBatch.Result().repair(pi).contains(PaliUsage.JSON);
        JSONObject original=new JSONObject().put("researchId","test").put("source","Pāli").put("target","English")
            .put("word","bhikkhū").put("meaning","monks");
        JSONArray entries=new JSONArray().put(original);
        String key=ResearchBatch.key(original,ResearchFile.revision(original),0);
        assert ResearchInbox.rebuild(entries,List.of(key),pi,ResearchLevel.STANDARD,pi.standard()).contains("Pāli evidence");
        JSONObject m=item("T"+key.substring(1),"monks");
        JSONArray meanings=new JSONArray().put(m);
        JSONObject w=ResearchJsonTest.word(original).put("from","pi").put("meanings",meanings);
        JSONObject payload=new JSONObject().put("words",new JSONArray().put(w));
        ResearchBatch.Result result=ResearchBatch.review(payload.toString(),entries);
        assert result.changes.size()==1:result.issues.get(0).reason;
        JSONObject saved=result.changes.get(0).after;
        String usage=ResearchFile.detail(saved,"monks").getString("usage");
        PaliUsage info=PaliUsage.read(saved,usage);
        assert info!=null&&info.layer.equals("Canon")&&info.details.size()==1&&info.source.equals(passage);
        assert info.lemma.equals("bhikkhu")&&info.parse.equals("Nominative plural");
        assert EntryExtras.prose(saved,usage).equals("[Literary] Sample prose.");
        assert !EntryExtras.usage(saved,new JSONObject().put("usage",info.record),false);
        assert PaliUsage.read(new JSONObject().put("source","si"),usage)==null;
        assert PaliUsage.read(original,"ordinary prose")==null&&PaliUsage.read(original,"Pāli · ")==null;
        assert EntryExtras.prose(original,"Pāli · damaged").equals("Pāli · damaged");
        JSONArray edited=new JSONArray().put(saved);
        for(boolean csv:new boolean[]{true,false}){
            String export=ResearchFile.write(List.of(saved),csv);
            assert export.contains("Pāli · bhikkhu")&&ResearchFile.parse(export,edited).isEmpty();
        }
        JSONArray ids=DictionarySync.all(edited,pi),rows=DictionarySync.rows(edited,ids,pi);
        assert rows.getJSONArray(1).getString(3).equals(usage);
        JSONArray remote=new JSONArray(rows.toString());
        remote.getJSONArray(1).put(3,usage.replace("Sample prose.","New prose."));
        JSONArray edits=DictionarySync.notes(rows,rows,remote),copy=new JSONArray(edited.toString());
        DictionarySync.applyNotes(copy,ids,edits,false);
        assert DictionarySync.rows(copy,ids,pi).toString().equals(remote.toString());
        DictionarySync.applyNotes(copy,ids,edits,true);
        assert DictionarySync.rows(copy,ids,pi).toString().equals(rows.toString());
        remote.getJSONArray(1).put(3,usage.replace("https://","http://"));
        try{DictionarySync.notes(rows,rows,remote);throw new AssertionError();}catch(DictionarySync.Conflict expected){}
        JSONObject first=m.getJSONArray("examples").getJSONObject(0);
        first.put("original","abhikkhū 0");rejected(payload,entries);
        first.put("original","bhikkhū 0");
        JSONObject second=item(m.getString("key"),"others").put("status","Add");
        second.getJSONObject("pali").put("parse","Vocative plural").put("layer","later");
        meanings.put(second);
        JSONObject multiple=ResearchBatch.review(payload.toString(),entries).changes.get(0).after;
        assert PaliUsage.read(multiple,ResearchFile.detail(multiple,"others").getString("usage")).layer.equals("Later text");
        assert PaliUsage.read(multiple,ResearchFile.detail(multiple,"monks").getString("usage")).layer.equals("Canon");
        meanings.remove(1);
        m.put("pali",analysis().put("layer","unverified"));rejected(payload,entries);
        m.put("pali",analysis().put("source","https://example.org/other"));rejected(payload,entries);
        m.put("pali",analysis().put("role","bad|role"));rejected(payload,entries);
        m.put("pali",analysis().put("root",new JSONObject().put("note","guess")));rejected(payload,entries);
        m.put("pali",analysis().put("parse","x".repeat(125)));rejected(payload,entries);
        m.put("pali",analysis()).put("key","D"+key.substring(1));
        JSONArray examples=m.getJSONArray("examples");Object third=examples.remove(2);rejected(payload,entries);examples.put(third);
        m.put("status","Ready").put("key","D"+ResearchBatch.key(saved,ResearchFile.revision(saved),0).substring(1));
        m.put("pali",analysis().put("commentary",new JSONObject().put("note","Work, section and interpretation.").put("source","https://example.org/commentary")));
        ResearchBatch.Result deep=ResearchBatch.review(payload.toString(),edited);
        assert deep.changes.size()==1:deep.issues;
        String enriched=ResearchFile.detail(deep.changes.get(0).after,"monks").optString("usage");
        assert enriched.startsWith(usage)&&PaliUsage.read(saved,enriched).details.size()==2;
        JSONObject legacy=new JSONObject(saved.toString());
        ResearchFile.detail(legacy,"monks").put("usage","Existing personal usage.");
        m.put("key","D"+ResearchBatch.key(legacy,ResearchFile.revision(legacy),0).substring(1));
        JSONObject upgraded=ResearchBatch.review(payload.toString(),new JSONArray().put(legacy)).changes.get(0).after;
        assert PaliUsage.read(upgraded,ResearchFile.detail(upgraded,"monks").getString("usage")).prose.equals("[Literary] Existing personal usage.");
        assert ResearchFile.detail(original,"monks").length()==0;
        assert ResearchFile.detail(saved,"monks").getString("usage").equals(usage);
        System.out.println("Pāli prompts, per-sense links, enrichment, file export, sync and undo passed");
    }
}
