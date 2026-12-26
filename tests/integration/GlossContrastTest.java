package org.lingua.reader;

import java.util.*;
import org.json.*;

public class GlossContrastTest {
    static JSONObject word(String name,String meaning)throws Exception{
        return new JSONObject().put("word",name).put("source","Thai").put("target","English").put("meaning",meaning);
    }
    public static void main(String[] args)throws Exception{
        GlossContrast c=new GlossContrast();
        c.add("th","ทางไกล","Long-distance","often travel");
        assert c.match("th","ระยะไกล","long distance","").equals("ทางไกล");
        assert c.match("th","ระยะไกล","long‑distance","[Often travel]").equals("ทางไกล");
        assert c.match("th","ระยะไกล","long-distance","distance or range").isEmpty();
        assert c.match("si","other","long-distance","").isEmpty();
        assert c.match("th","ทางไกล","long-distance","").isEmpty();
        JSONObject a=word("ทางไกล","long-distance\nremote"),b=word("ระยะไกล","remote");
        JSONArray entries=new JSONArray().put(a).put(b);
        ResearchFile.Proposal p=new ResearchFile.Proposal(0,a,a);
        GlossContrast.compare(entries,Collections.singletonList(p));
        assert p.shared.size()==1&&p.shared.get("remote").equals("ระยะไกล");
        ResearchFile.Proposal q=new ResearchFile.Proposal(1,b,word("ระยะไกล","distant"));
        GlossContrast.compare(entries,Collections.singletonList(q));
        assert q.shared.isEmpty();
        a.put("researchId","a");b.put("researchId","b");
        JSONArray table=DictionarySync.rows(entries,new JSONArray().put("a").put("b"));
        SheetReview review=new SheetReview(table,table,new JSONArray().put(new JSONArray().put("W1-1").put("").put("remote").put(18)));
        assert review.words.get("ระยะไกล").get(0).shared.equals("ทางไกล");
        for(ResearchLevel level:ResearchLevel.values()){
            String prompt=level.instructions(ResearchStandard.withQualifiers("Custom"),"");
            assert prompt.contains("directly in EACH meaning's qualifier field");
            assert prompt.contains("Never invent a difference");
            assert prompt.contains("Reject circular labels")&&prompt.contains("Name a shared use");
        }
    }
}
