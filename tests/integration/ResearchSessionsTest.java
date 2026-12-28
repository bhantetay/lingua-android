package org.lingua.reader;

import java.util.*;
import org.json.*;

public class ResearchSessionsTest {
    static JSONObject entry(String word,String meaning)throws Exception{
        return new JSONObject().put("word",word).put("meaning",meaning).put("source","Thai")
            .put("target","English").put("researchId",UUID.randomUUID().toString());
    }
    static JSONObject sent(JSONObject... words)throws Exception{
        String table=ResearchBatch.table(Arrays.asList(words),false);
        return new JSONObject().put("keys",new JSONArray(ResearchProgress.keys(table))).put("level","T");
    }
    static List<ResearchSessions.Batch> resume(JSONArray entries,JSONArray history)throws Exception{
        ResearchIndex index=new ResearchIndex(entries.toString(),history.toString(),e->e.optString("word"),StudyProfile.THAI);
        return ResearchSessions.list(new JSONArray(index.events),index.activeWords,index.receipts,"linked","a"::equals);
    }
    public static void main(String[] args)throws Exception{
        JSONObject one=entry("ให้","give\nlet"),two=entry("น้ำ","water"),three=entry("จาน","plate");
        JSONArray entries=new JSONArray().put(one).put(two).put(three);
        JSONObject sheet=sent(one).put("workbook","linked").put("delivery","a");
        JSONObject manual=sent(two,three);
        JSONArray history=new JSONArray().put(sheet).put(manual);
        List<ResearchSessions.Batch> open=resume(entries,history);
        assert open.size()==2&&open.get(0).preview.equals("น้ำ  ·  จาน");
        assert open.get(0).headwords.equals(Arrays.asList("น้ำ","จาน"));
        assert open.get(1).words==1&&open.get(1).keys.size()==2&&!open.get(1).ready;
        String water=manual.getJSONArray("keys").getString(0);
        ResearchBatch.Result result=new ResearchBatch.Result();
        result.retryKeys.put(1,Collections.singletonList("T"+water.substring(1)));
        assert open.get(0).matches(result)&&!open.get(1).matches(result);
        sheet.put("received",true);
        assert !ResearchSessions.available(sheet,"other",id->true);
        assert !ResearchSessions.available(sheet,"linked",id->false);
        open=resume(entries,history);
        assert open.get(0).ready&&open.get(0).level.equals("Standard")&&open.get(0).preview.equals("ให้");
        ResearchInbox.applied(history,Collections.singleton(water));
        assert resume(entries,history).get(1).preview.equals("จาน");
        ResearchInbox.applied(history,new HashSet<>(open.get(0).keys));
        assert !ResearchSessions.available(sheet,"linked",id->true);
        assert resume(entries,history).size()==1;
        three.put("meaning","dish");
        assert resume(entries,history).isEmpty();
        history.put(sent(three).put("action","Google Sheets"));
        assert resume(entries,history).get(0).inbox;
        ResearchProgress.closeAll(history);
        assert resume(entries,history).isEmpty();

        JSONObject detail=new JSONObject().put("literalMeaning","enter + heart");
        JSONObject word=entry("เข้าใจ","understand").put("senseDetails",new JSONObject().put("understand",detail));
        JSONObject row=new JSONObject();
        for(String field:ResearchFile.COLUMNS)row.put(field,"");
        for(String key:new String[]{"word","source","target"})row.put(key,word.getString(key));
        row.put("revision",ResearchFile.revision(word)).put("literalMeaning","[lit. “…”]").put("definition","Grasp an idea");
        ResearchFile.validateRow(row);
        assert row.getString("literalMeaning").isEmpty();
        ResearchFile.Proposal proposal=ResearchFile.proposal(0,word,Collections.singletonMap(1,row));
        assert ResearchFile.detail(proposal.after,"understand").getString("literalMeaning").equals("enter + heart");
        detail.put("literalMeaning","—");
        row.put("literalMeaning","enter + heart");
        ResearchLevel.protect(word,"understand",row);
        assert row.getString("literalMeaning").equals("enter + heart");
        String rules=ResearchStandard.withQualifiers("Downloaded standard");
        assert rules.contains(ResearchStandard.LITERAL)&&ResearchStandard.withQualifiers(rules).equals(rules);
        System.out.println("Resumable batch and literal meaning checks passed");
    }
}
