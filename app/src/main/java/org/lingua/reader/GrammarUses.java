package org.lingua.reader;

import org.json.JSONObject;
import java.util.*;

/** The prefix travels in the existing sense-level Grammar column. */
final class GrammarUses {
    static final String RULES="Compulsory analysis for every supplied word, including Quick. For each proposed sense test the base alone and substitute different neighbours in authentic contexts. Separate lexical meanings, productive grammatical patterns and independently established expressions. If the same function works with changing partners, keep it on the base and prefix its grammar field with [Function: short label] followed by a useful explanation of the pattern. Replace short label with e.g. Permission or Intended result. Use this for grammatical functions only, never for ordinary lexical senses. Include the grammatical equivalent and a short qualifier where useful. Preserve real independent senses. Research all established compounds, fixed expressions and idioms evidenced in this pass as separate complete entries using the phraseOf rules, even when several arise from one word. No one-for-one quota. Never invent combinations to meet a number or recursively expand. Compare identical English equivalents across the batch and permitted dictionary matches. Choose distinct natural equivalents only when the evidence supports the distinction. Otherwise retain the shared wording and clarify the difference in qualifiers. Move a misassigned sense only after verifying the full expression and a surviving base result. Recheck all examples with the final equivalent.";
    private static final String START="[Function: ";
    static String label(String grammar){
        if(!grammar.startsWith(START))return "";
        int end=grammar.indexOf(']');
        if(end<=START.length()||end>START.length()+55)return "";
        String label=grammar.substring(START.length(),end).trim();
        return label.contains("\n")||label.contains("[")?"":label;
    }
    static String prose(String grammar){
        return label(grammar).isEmpty()?grammar:grammar.substring(grammar.indexOf(']')+1).trim();
    }
    static String function(JSONObject entry,String meaning){
        return label(ResearchFile.detail(entry,meaning).optString("grammar"));
    }
    static List<String> uses(JSONObject entry){
        List<String> uses=new ArrayList<>();
        for(String meaning:ResearchFile.senses(entry))if(!function(entry,meaning).isEmpty())uses.add(meaning);
        return uses;
    }
    static List<String> main(JSONObject entry){
        List<String> senses=ResearchFile.senses(entry);
        List<String> lexical=new ArrayList<>();
        for(String meaning:senses)if(function(entry,meaning).isEmpty())lexical.add(meaning);
        return lexical.isEmpty()?senses:lexical;
    }
    static String display(String key,String value){
        if("usage".equals(key))return UsageLabels.strip(value,null);
        return "grammar".equals(key)?prose(value):value;
    }
}
