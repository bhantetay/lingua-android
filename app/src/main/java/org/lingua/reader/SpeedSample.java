package org.lingua.reader;

/** Fixed, public sample. No reader text or personal language settings. */
final class SpeedSample {
    private SpeedSample(){}
    static final String WORD="อ่าน", SENTENCE="ฉันอ่านหนังสือ";
    static final String GEMINI="gemini-3.1-flash-lite", GROQ="openai/gpt-oss-20b";
    static String model(String provider){
        switch(provider){
            case TranslationPolicy.DEVICE:return TranslationPolicy.MODEL;
            case "Gemini":return GEMINI;
            case "Groq":return GROQ;
            case "OpenRouter":return QuickLookup.ROUTER;
            default:throw new IllegalArgumentException("Unsupported sample provider");
        }
    }
    static String elapsed(long millis){
        return millis<1000?millis+" ms":String.format(java.util.Locale.ROOT,"%.2f s",millis/1000.0);
    }
}
