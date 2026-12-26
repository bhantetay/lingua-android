package org.lingua.reader;

import java.io.IOException;
import org.json.*;

public class GeminiStudyTest {
    static final String WORD="อ่าน", SENTENCE="ฉันอ่านหนังสือ";
    static JSONObject sample() throws Exception {
        JSONObject sense=new JSONObject().put("equivalent","**Read**").put("definition","Understand written words.");
        return new JSONObject().put("translation","**read**").put("explanation","It describes reading a book.")
            .put("phrase","อ่านหนังสือ").put("phraseMeaning","read a book")
            .put("definitions",new JSONArray().put(sense).put(sense));
    }
    static void reject(String raw)throws Exception{
        try{GeminiStudy.parse(raw,WORD,SENTENCE);throw new AssertionError("Accepted incomplete answer");}
        catch(IOException expected){assert !expected.getMessage().contains(WORD);}
    }
    public static void main(String[] args)throws Exception{
        for(String code:new String[]{"si","th","pi","fr","ja"}){
            String prompt=new StudyProfile(code,"en").lookupPrompt();
            assert GeminiStudy.structured(prompt);
            if(!code.equals("th"))assert !prompt.contains("Thai tones");
            String[] words=SpeedSample.words(code);
            assert words[1].toLowerCase(java.util.Locale.ROOT).contains(words[0].toLowerCase(java.util.Locale.ROOT));
        }
        assert !GeminiStudy.structured("Translate a paragraph.");
        String[] si=SpeedSample.words("si");
        assert si[0].equals("පොත");
        assert GeminiStudy.parse(sample().put("translation","book").put("phrase",si[1]).toString(),si[0],si[1]).answer("Translation").equals("book");
        assert GeminiStudy.schema().getJSONArray("required").length()==7;
        assert GeminiStudy.schema().getJSONObject("properties").getJSONObject("definitions").getInt("maxItems")==3;
        for(String tab:new String[]{"Translation","Definitions","Explanation"}){
            assert GeminiStudy.section("Gemini",tab,"de").equals(tab);
            assert GeminiStudy.section("OpenRouter",tab,"en").isEmpty();
            assert GeminiStudy.section("Google ML Kit",tab,"en").isEmpty();
        }
        assert GeminiStudy.section("Gemini","Explanation (en)","en").equals("Explanation");
        assert GeminiStudy.section("Gemini","Definitions (en)","th").isEmpty();
        assert GeminiStudy.section("Gemini","custom:Translation","en").isEmpty();
        GeminiStudy result=GeminiStudy.parse(sample().toString(),WORD,SENTENCE);
        GeminiStudy rich=GeminiStudy.parse(sample().put("partOfSpeech","verb").put("pronunciation","/ʔàːn/").toString(),WORD,SENTENCE);
        assert rich.pos.equals("Verb")&&rich.pronunciation.equals("/ʔàːn/");
        assert result.pos.isEmpty()&&result.pronunciation.isEmpty();
        assert result.answer("Translation").equals("read");
        assert result.answer("Explanation").equals("read\nIt describes reading a book.\nอ่านหนังสือ — read a book");
        assert result.answer("Definitions").equals("Read — Understand written words.");
        assert !GeminiStudy.parse(sample().put("phrase","อ่านข่าว").toString(),WORD,SENTENCE).answer("Explanation").contains("ข่าว");
        reject("not json");reject(sample().put("translation","null").toString());
        reject(sample().put("definitions",new JSONArray()).toString());
        reject(sample().put("explanation",JSONObject.NULL).toString());
        reject(sample().put("translation",42).toString());
        reject(sample().put("definitions",new JSONArray().put(new JSONObject())).toString());
        System.out.println("Gemini combined replies, validation and routing passed");
    }
}
