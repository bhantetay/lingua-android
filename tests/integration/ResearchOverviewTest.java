package org.lingua.reader;

import java.util.*;

public class ResearchOverviewTest {
    public static void main(String[] args)throws Exception{
        String row="{\"word\":\"test\",\"meaning\":\"example\",\"researchId\":\"abc\"}";
        String snapshot="["+row+","+row+"]";
        ResearchIndex index=new ResearchIndex(snapshot,"[]",e->e.optString("word"));
        assert index.total==1&&index.matches(snapshot,"[]");
        assert !index.matches("[]","[]")&&!index.matches(snapshot,"[{}]");
        assert index.groups.get(ResearchProgress.NEW).get(0).records.equals(Arrays.asList(0,1));
        org.json.JSONObject item=new org.json.JSONObject(row);
        String key=ResearchBatch.key(item,ResearchFile.revision(item),0);
        String events="[{\"keys\":[\""+key+"\"]}]";
        ResearchIndex waiting=new ResearchIndex(snapshot,events,e->e.optString("word"));
        assert waiting.active.contains(key)&&waiting.byScope.get(ResearchProgress.WAITING).size()==2;
        assert waiting.groups.get(ResearchProgress.WAITING).size()==1;
        assert index.active.isEmpty();
        // 41 headwords, 53 meanings. The first 12 have one complete and one outstanding.
        List<ResearchProgress.Word> words=new ArrayList<>();
        for(int n=0;n<41;n++){
            ResearchProgress.Word word=new ResearchProgress.Word();
            word.add(n,false,false);
            if(n<12)word.add(n,true,false);
            assert word.records.equals(Collections.singletonList(n));
            words.add(word);
        }
        int[] totals=new int[5];
        for(ResearchProgress.Word word:words)totals[word.status()]++;
        assert totals[ResearchProgress.PARTIAL]==12;
        assert totals[ResearchProgress.NEW]==29;
        assert Arrays.stream(totals).sum()==41;
        ResearchProgress.Word grouped=new ResearchProgress.Word();
        grouped.add(0,true,false);
        grouped.add(0,true,false);
        assert grouped.status()==ResearchProgress.DONE;
        grouped.add(4,false,false);
        assert grouped.records.equals(Arrays.asList(0,4));
        assert grouped.status()==ResearchProgress.PARTIAL;
        grouped.add(4,false,true);
        assert grouped.status()==ResearchProgress.WAITING;
        grouped.add(6,true,false);
        assert grouped.status()==ResearchProgress.WAITING;
        assert grouped.records.equals(Arrays.asList(0,4,6));
        System.out.println("Exclusive word counts, grouped records and pending priority passed");
    }
}
