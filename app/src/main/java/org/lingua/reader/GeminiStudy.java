package org.lingua.reader;

import java.io.IOException;
import java.util.LinkedHashSet;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/** One validated reply for the three built-in word tabs. */
final class GeminiStudy {
    static final String LEGACY_PROMPT="Translate the selected expression as used here (up to six words). Explain its use to a beginner in one short sentence. "
        +"For phrase, copy a short exact phrase containing the expression from the context. Give its natural translation in phraseMeaning. "
        +"If unavailable leave both phrase fields empty. Give 1 to 3 distinct dictionary senses, best match first. Each sense has a short equivalent and a definition of at most 16 words. "
        +"Use the target language except for the copied phrase. No Markdown, labels, numbering or commentary.";
    static final String PROMPT=LEGACY_PROMPT+" Also give partOfSpeech in English for this use, and pronunciation in IPA for the expression only, with Thai tones if applicable. Use an empty string when unsure.";
    // Every combined word lookup needs the same schema, including language-specific instructions.
    static boolean structured(String instruction){
        return instruction!=null&&instruction.startsWith(LEGACY_PROMPT);
    }
    static String section(String provider,String action,String targetCode){
        if(!"Gemini".equals(provider))return "";
        switch(action){
            case "Translation":case "Explanation":case "Definitions":return action;
            case "Explanation (en)":return "en".equals(targetCode)?"Explanation":"";
            case "Definitions (en)":return "en".equals(targetCode)?"Definitions":"";
            default:return "";
        }
    }
    private static JSONObject fields(String... names)throws JSONException{
        JSONObject properties=new JSONObject();
        JSONArray required=new JSONArray();
        for(String name:names){
            required.put(name);
            properties.put(name,new JSONObject().put("type","string"));
        }
        return new JSONObject().put("type","object").put("required",required).put("properties",properties);
    }
    static JSONObject schema()throws JSONException{
        JSONObject root=fields("translation","explanation","phrase","phraseMeaning","partOfSpeech","pronunciation");
        root.getJSONArray("required").put("definitions");
        root.getJSONObject("properties").put("definitions",new JSONObject().put("type","array")
            .put("minItems",1).put("maxItems",3).put("items",fields("equivalent","definition")));
        return root;
    }
    private final String translation,explanation,definitions;
    final String pos,pronunciation;
    private GeminiStudy(String gloss,String prose,String senses,JSONObject data){
        pos=VocabularyDetails.part(data.optString("partOfSpeech",""));
        String sound=data.optString("pronunciation","").trim();
        pronunciation=sound.length()>160||sound.contains("\n")?"":QuickLookup.clean(sound);
        translation=gloss;explanation=prose;definitions=senses;
    }
    String answer(String section){
        switch(section){
            case "Translation":return translation;
            case "Explanation":return explanation;
            case "Definitions":return definitions;
            default:throw new IllegalArgumentException("Unknown study section");
        }
    }
    private static String field(JSONObject obj,String name)throws JSONException{
        Object raw=obj.get(name);
        if(!(raw instanceof String)||((String)raw).length()>900)throw new JSONException("Invalid field");
        String value=StudyAnswer.clean((String)raw).replace('\n',' ');
        if(value.isEmpty())throw new JSONException("Empty field");
        return value;
    }
    static GeminiStudy parse(String raw,String word,String passage)throws IOException{
        try{
            if(raw==null||raw.length()>16000)throw new JSONException("Invalid size");
            JSONObject data=new JSONObject(raw);
            String gloss=field(data,"translation");
            if(!PersonalLexicon.validMeaning(gloss))throw new JSONException("Invalid meaning");
            String explanation=gloss+"\n"+field(data,"explanation");
            String phrase=data.optString("phrase","").trim();
            if(!phrase.isEmpty()&&phrase.length()<=240&&phrase.contains(word)&&passage.contains(phrase)
                    &&phrase.indexOf('\n')<0&&phrase.indexOf('\r')<0&&!data.optString("phraseMeaning","").isEmpty())
                explanation+="\n"+phrase+" — "+field(data,"phraseMeaning");
            JSONArray senses=data.getJSONArray("definitions");
            if(senses.length()<1||senses.length()>3)throw new JSONException("Invalid count");
            LinkedHashSet<String> lines=new LinkedHashSet<>();
            for(int i=0;i<senses.length();i++){
                JSONObject sense=senses.getJSONObject(i);
                lines.add(field(sense,"equivalent")+" — "+field(sense,"definition"));
            }
            return new GeminiStudy(gloss,explanation,String.join("\n",lines),data);
        }catch(JSONException invalid){
            throw new IOException("Gemini returned an incomplete answer. Please try again.");
        }
    }
}
