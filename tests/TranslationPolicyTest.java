package org.lingua.reader;

public class TranslationPolicyTest {
    public static void main(String[] args) {
        assert TranslationPolicy.parent("automatic").equals("paragraph");
        assert TranslationPolicy.parent("translator").equals("word");
        assert TranslationPolicy.parent("research").equals("research");
        assert TranslationPolicy.free("Google ML Kit","On device");
        assert !TranslationPolicy.free("Google ML Kit","unknown");
        assert TranslationPolicy.free("OpenRouter","openrouter/free");
        assert !TranslationPolicy.free("OpenAI","On device");
        assert !TranslationPolicy.free("Gemini","gemini-2.5-flash");
        assert TranslationPolicy.supports("Translation");
        for(String task:new String[]{"custom:Translation","Definition","Explanation","Transcription","Grammar"})
            assert !TranslationPolicy.supports(task);
        System.out.println("Device translation routing, actions and free policy passed");
    }
}
