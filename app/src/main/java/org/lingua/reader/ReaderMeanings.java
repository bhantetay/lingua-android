package org.lingua.reader;

import java.util.*;
import org.json.*;

final class ReaderMeanings {
    final JSONObject entry;
    final String meaning;
    final int score;
    ReaderMeanings(JSONObject e,String m,Set<String> context){
        entry=e;meaning=m;
        score=SenseRanking.score(new WordSenses.Sense("",m,"",""),context);
    }
    static List<ReaderMeanings> ranked(List<JSONObject> records,String translation){
        List<ReaderMeanings> list=new ArrayList<>();
        Set<String> context=SenseRanking.tokens(translation);
        for(JSONObject e:records){
            List<String> meanings=ResearchFile.senses(e);
            for(String m:meanings)list.add(new ReaderMeanings(e,m,context));
        }
        list.sort((a,b)->Integer.compare(b.score,a.score));
        return list;
    }
}
