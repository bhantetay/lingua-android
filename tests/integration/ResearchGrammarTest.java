package org.lingua.reader;

import org.json.*;
import java.util.*;

public class ResearchGrammarTest {
    public static void main(String[] args)throws Exception{
        JSONObject e=new JSONObject().put("source","Thai").put("target","English").put("researchId","base")
            .put("word","ให้").put("meaning","give\nlet\nfor").put("preferredMeaning","let");
        JSONObject details=new JSONObject();
        e.put("senseDetails",details);
        details.put("let",new JSONObject().put("grammar","[Function: Permission] Before the action."));
        details.put("for",new JSONObject().put("grammar","[Function: Beneficiary] After the verb."));
        assert GrammarUses.main(e).equals(Collections.singletonList("give"));
        assert GrammarUses.uses(e).equals(Arrays.asList("let","for"));
        assert GrammarUses.prose("[Function: Permission] Before the action.").equals("Before the action.");
        assert GrammarUses.prose("[Other] Note").equals("[Other] Note");
        assert GrammarUses.label("[Function: ]").isEmpty();
        JSONArray a=new JSONArray().put(e);
        JSONArray rows=DictionarySync.rows(a,DictionarySync.all(a));
        assert rows.getJSONArray(3).getString(5).startsWith("[Function: Beneficiary]");
        e.put("meaning","let\nfor");
        assert GrammarUses.main(e).size()==2;
        for(ResearchLevel level:ResearchLevel.values()){
            String prompt=level.instructions("Old prompt","");
            assert prompt.contains(GrammarUses.RULES)&&prompt.contains("phraseOf");
        }
        System.out.println("Grammar groups, all-function entries and sync passed");
    }
}
