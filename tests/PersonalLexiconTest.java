package org.lingua.reader;

import java.util.*;
public class PersonalLexiconTest {
    static int checks=0;
    static void check(boolean value){checks++;if(!value)throw new AssertionError("check "+checks);}
    public static void main(String[] args){
        check(PersonalLexicon.identity("th-TH","en"," เรียน ").equals(PersonalLexicon.identity("th","en","เรียน")));
        check(PersonalLexicon.identity("fr","en","cafe\u0301").equals(PersonalLexicon.identity("fr","en","café")));
        check(!PersonalLexicon.identity("th","en","เรียน").equals(PersonalLexicon.identity("en","th","เรียน")));
        check(!PersonalLexicon.identity("de","en","Morgen").equals(PersonalLexicon.identity("de","en","morgen")));
        check(!PersonalLexicon.identity("zh-Hans","en","字").equals(PersonalLexicon.identity("zh-Hant","en","字")));
        check(PersonalLexicon.preferred("inform\nlearn\nlearn", "learn").equals("learn"));
        check(PersonalLexicon.preferred("inform\nlearn", "missing").equals("inform"));
        check(PersonalLexicon.preferred("", "").isEmpty());
        check(PersonalLexicon.promote("inform\nlearn\nlearn", "learn").equals("learn\ninform"));
        check(PersonalLexicon.promote("inform\nlearn", "study").equals("study\ninform\nlearn"));
        check(PersonalLexicon.replace("inform\nlearn\ngreet", "inform", "study").equals("study\nlearn\ngreet"));
        check(PersonalLexicon.replace("inform\nlearn", "inform", "learn").equals("learn"));
        check(PersonalLexicon.validMeaning("to practise"));
        for(String bad:new String[]{"", " ","a\nb","a\rb","a\u2028b","https://example.com","a".repeat(181)})check(!PersonalLexicon.validMeaning(bad));
        for(String model:new String[]{"openrouter/free","vendor/model:free","vendor/model.1-2:free"})check(PersonalLexicon.freeRoute("OpenRouter",model));
        for(String model:new String[]{"openrouter/auto","vendor/model","vendor/model:free,other/model","vendor/model:free?","vendor/model:FREE"," vendor/model:free","vendor/model:free/paid",""})check(!PersonalLexicon.freeRoute("OpenRouter",model));
        for(String provider:new String[]{"OpenAI","Gemini","Groq","NVIDIA","DeepSeek","Claude","Unknown"})check(!PersonalLexicon.freeRoute(provider,"openrouter/free"));
        for(int n=1;n<=100;n++){List<String> senses=new ArrayList<>();for(int i=0;i<n;i++)senses.add("sense "+i);String original=String.join("\n",senses);for(String chosen:senses){String promoted=PersonalLexicon.promote(original,chosen);check(PersonalLexicon.preferred(promoted,"").equals(chosen));check(new HashSet<>(PersonalLexicon.meanings(promoted)).equals(new HashSet<>(senses)));String replacement=PersonalLexicon.replace(original,chosen,"new sense");check(PersonalLexicon.meanings(replacement).size()==n);check(!PersonalLexicon.meanings(replacement).contains(chosen));}}
        System.out.println(checks+" personal lexicon and free-policy checks passed");
    }
}
