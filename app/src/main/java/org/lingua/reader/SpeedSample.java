package org.lingua.reader;

/** Fixed, public sample. No reader text or personal language settings. */
final class SpeedSample {
    private SpeedSample(){}
    static final String WORD="อ่าน", SENTENCE="ฉันอ่านหนังสือ";
    static final String GEMINI="gemini-3.1-flash-lite", GROQ="openai/gpt-oss-20b";
    static String[] words(String code){
        switch(code){
            case "th":return new String[]{WORD,SENTENCE};
            case "si":return new String[]{"පොත","මම පොත කියවනවා."};
            case "pi":return new String[]{"dhammaṃ","Dhammaṃ suṇāti."};
            case "en":return new String[]{"book","I read a book."};
            case "es":return new String[]{"libro","Leo un libro."};
            case "de":return new String[]{"Buch","Ich lese ein Buch."};
            case "fr":return new String[]{"livre","Je lis un livre."};
            case "ja":return new String[]{"本","本を読みます。"};
            default:
                java.util.Locale language=java.util.Locale.forLanguageTag(code);
                String name=language.getDisplayLanguage(language);
                return new String[]{name,name};
        }
    }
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
