package org.lingua.reader;
import org.json.*;
public class ResearchUsageTest {
    public static void main(String[] args)throws Exception{
        JSONObject entry=new JSONObject().put("word","อ่าน").put("source","th").put("target","en").put("researchId","primary").put("meaning","study");
        JSONObject phrase=ResearchPhrasesTest.phrase(entry);
        phrase.getJSONArray("meanings").getJSONObject(0).put("usage","[Formal] Test usage.");
        ResearchBatch.Result result=ResearchBatch.review(ResearchPhrasesTest.reply(ResearchJsonTest.word(entry),phrase),new JSONArray().put(entry));
        assert result.issues.isEmpty()&&result.changes.size()==2;
        for(ResearchFile.Proposal change:result.changes){
            if(change.after.getString("word").equals("อ่านออก"))
                assert ResearchFile.detail(change.after,"decipher").getString("usage").equals("[Formal] Test usage.");
        }
        for(ResearchLevel level:ResearchLevel.values()){
            String prompt=level.instructions(ResearchStandard.OFFLINE,"");
            assert prompt.contains(UsageLabels.RULES);
            assert prompt.indexOf(UsageLabels.RULES)==prompt.lastIndexOf(UsageLabels.RULES);
        }
    }
}
