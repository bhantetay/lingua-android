package org.lingua.reader;

import org.json.*;
import java.util.*;
import java.io.IOException;

/** Synthetic transport fixtures, not claims about a Sinhala word. */
public class SinhalaResearchTest {
    public static void main(String[] args)throws Exception{
        StudyProfile si=new StudyProfile("si-LK","en"),th=StudyProfile.THAI;
        String custom="Keep Thai and English in this private instruction.";
        for(StudyProfile pair:new StudyProfile[]{th,si,th,new StudyProfile("Sinhala","French")}){
            for(ResearchLevel level:ResearchLevel.values()){
                String rules=level.instructions(pair.editorial(pair.standard()),"",pair);
                assert rules.contains("Sinhala evidence")==pair.sinhala();
                assert rules.contains("spoken and literary Sinhala")==pair.sinhala();
                if(level!=ResearchLevel.QUICK)assert rules.contains("Isan")==pair.thai();
                assert rules.contains("originSource")&&rules.contains("regionalUsage");
                if(level!=ResearchLevel.QUICK)assert rules.contains(ResearchGuide.HISTORY);
                if(pair.sinhala()){
                    assert rules.contains("Keep labels in English")&&rules.contains("counterpartSource");
                    assert rules.contains("\"from\":\"si\",\"to\":\""+pair.to+"\"");
                    assert !rules.contains("Thai")&&!rules.contains("tone-marked");
                    assert rules.indexOf("Sinhala evidence")==rules.lastIndexOf("Sinhala evidence");
                }
            }
        }
        for(int i=0;i<ResearchFile.TITLES.length;i++){
            String file=si.filePrompt(i,si.standard());
            assert file.contains(SinhalaUsage.FILE)&&file.contains(ResearchFile.FILE_FORMAT);
            assert !file.contains("Isan")&&!file.contains("tone-marked")&&!file.contains("phraseOf");
        }
        assert ResearchLevel.STANDARD.instructions(si.editorial(custom),custom,si).contains(custom);
        String repair=new ResearchBatch.Result().repair(si);
        assert repair.contains("counterpartSource")&&!repair.contains("Thai");
        JSONObject e=new JSONObject().put("source","Sinhala").put("target","English").put("researchId","test")
            .put("word","ගෙදර").put("meaning","home");
        JSONArray entries=new JSONArray().put(e);
        JSONObject word=ResearchJsonTest.word(e).put("from","si");
        JSONObject m=word.getJSONArray("meanings").getJSONObject(0);
        JSONObject siInfo=new JSONObject().put("variety","spoken").put("note","Example setting")
            .put("source","https://example.org/a").put("counterpart","නිවස").put("reading","sample")
            .put("contrast","Contrast").put("counterpartSource","https://example.org/b");
        m.put("meaning","home").put("usage","[Formal] A note.").put("sinhala",siInfo)
            .put("etymology","Sample history").put("originSource","https://example.org/history")
            .put("standardEquivalent","sample").put("region","sample location").put("regionalUsage","Sample claim https://example.org/place");
        for(int n=0;n<3;n++)m.getJSONArray("examples").getJSONObject(n).put("original","ගෙදර "+n)
            .put("translation","home "+n);
        JSONObject json=new JSONObject().put("words",new JSONArray().put(word));
        ResearchBatch.Result result=ResearchBatch.review(json.toString(),entries);
        assert result.changes.size()==1:result.issues.get(0).reason;
        JSONObject after=result.changes.get(0).after;
        String usage=ResearchFile.detail(after,"home").getString("usage");
        SinhalaUsage data=SinhalaUsage.read(after,usage);
        assert data.label.equals("Usually spoken")&&data.prose.equals("[Formal] A note.")&&data.other.equals("In writing");
        assert data.link.equals("https://example.org/b")&&data.form.equals("නිවස");
        assert SinhalaUsage.read(new JSONObject().put("source","pi"),usage)==null;
        assert SinhalaUsage.read(e,"[Literary] Printed text.")==null;
        assert SinhalaUsage.read(e,"Legacy note.\nSinhala · ")==null;
        assert SinhalaUsage.read(e,"Sinhala · both | missing proof | http://example.org")==null;
        JSONArray edited=new JSONArray().put(after);
        JSONArray rows=DictionarySync.rows(edited,DictionarySync.all(edited,si),si);
        assert rows.getJSONArray(1).getString(3).equals(usage);
        assert rows.getJSONArray(1).getString(14).equals("Sample history");
        assert rows.getJSONArray(1).getString(20).equals("sample");
        for(boolean csv:new boolean[]{true,false}){
            String export=ResearchFile.write(Collections.singletonList(after),csv);
            assert export.contains("Sinhala · spoken")&&!export.contains("counterpartSource");
            assert ResearchFile.parse(export,edited).isEmpty();
        }
        siInfo.put("counterpartSource","http://example.org/b");
        assert ResearchBatch.review(json.toString(),entries).issues.size()==1;
        for(String key:new String[]{"counterpartSource","reading","counterpart","contrast"})siInfo.remove(key);
        siInfo.put("variety","both");
        assert SinhalaUsage.read(e,SinhalaUsage.attach("Note",siInfo)).form.isEmpty();
        siInfo.put("variety","written");
        assert SinhalaUsage.read(e,SinhalaUsage.attach("Note",siInfo)).label.equals("Usually written");
        siInfo.put("variety","guessed");
        try{SinhalaUsage.attach("Note",siInfo);throw new AssertionError();}catch(IOException expected){}
        m.remove("sinhala");
        m.put("key","D"+m.getString("key").substring(1));
        m.getJSONArray("examples").remove(2);
        assert ResearchBatch.review(json.toString(),entries).issues.size()==1;
        assert ResearchFile.detail(e,"home").length()==0;
        System.out.println("Sinhala prompts, evidence, review, sheet cells and legacy file round trips passed");
    }
}
