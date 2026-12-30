package org.lingua.reader;

import java.util.*;
import org.json.*;

public class ResearchDashboardTest {
    static JSONObject entry(String lang,String word)throws Exception{
        return new JSONObject().put("word",word).put("meaning","read").put("source",lang).put("target","en")
            .put("researchId",UUID.randomUUID().toString()).put("context","PRIVATE BOOK EXCERPT");
    }
    public static void main(String[] args)throws Exception{
        JSONArray all=new JSONArray().put(entry("th","อ่าน")).put(entry("si","කියවන්න")).put(entry("pi","dhamma"))
            .put(entry("es","leer").put("researchStatus","Reviewed")).put(entry("si","කියවන්න"))
            .put(entry("si","කියවන්න").put("target","fr"));
        Set<String> saved=new TreeSet<>(Arrays.asList("si:en","pi:en","ja:en","it:en","de:en","th:en","fr:es"));
        String key=ResearchBatch.key(all.getJSONObject(0),ResearchFile.revision(all.getJSONObject(0)),0);
        ResearchDashboard.State th=new ResearchDashboard.State();
        th.book="linked";th.history=new JSONArray().put(new JSONObject().put("keys",new JSONArray().put(key)).put("delivery","b")
            .put("workbook","linked").put("received",true)).toString();th.replies.add("b");th.decisions=2;
        String before=all.toString();
        List<ResearchDashboard.Card> cards=ResearchDashboard.load(before,saved,StudyProfile.THAI,p->p.original()?th:new ResearchDashboard.State(),e->e.optString("word"));
        assert cards.size()==9:cards.size();
        for(int i=0;i<cards.size();i++){
            ResearchDashboard.Card c=cards.get(i);
            assert c.work()==(i<4):c.pair.id;
            assert !c.unreadable;
            if(c.pair.original())assert c.ready==1&&c.waiting==1&&c.pending==0&&c.progress().contains("2 changes");
            if(c.pair.sinhala())assert c.pending==1&&c.total==1;
            if(c.pair.from.equals("es"))assert c.progress().equals("All researched");
            if(c.pair.from.equals("ja"))assert c.progress().equals("No words yet");
        }
        assert before.equals(all.toString());
        th.book="other";
        assert ResearchDashboard.load(before,saved,new StudyProfile("ja","en"),p->p.original()?th:new ResearchDashboard.State(),e->e.optString("word"))
            .stream().noneMatch(c->c.ready>0);
        Set<String> many=new HashSet<>();
        for(String code:"ar bg el et he sv uk id ve sk no de nl ru pt tr hi ko fi lv la ur vi da zh".split(" "))many.add(code+":en");
        List<ResearchDashboard.Card> roster=ResearchDashboard.load(before,many,StudyProfile.THAI,p->new ResearchDashboard.State(),e->e.optString("word"));
        assert roster.size()==many.size()+5;
        assert roster.get(0).pair.pali()&&roster.get(1).pair.sinhala()&&roster.get(2).pair.sinhala();
        assert roster.get(3).pair.thai()&&!roster.get(4).work();
        th.history="broken";
        assert ResearchDashboard.load("[]",saved,StudyProfile.THAI,p->p.original()?th:new ResearchDashboard.State(),e->"").get(0).unreadable;
    }
}
