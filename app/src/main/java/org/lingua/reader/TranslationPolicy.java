package org.lingua.reader;

import java.util.Locale;

final class TranslationPolicy {
    static final String DEVICE = "Google ML Kit";
    static final String MODEL = "On device";
    private TranslationPolicy() {}

    static Locale locale(String lang) {
        switch (lang.toLowerCase(Locale.ROOT)) {
            case "thai": return Locale.forLanguageTag("th-TH");
            case "english": return Locale.ENGLISH;
            case "pāli": case "pali": case "pi": return Locale.forLanguageTag("pi");
            case "sinhalese":
            case "sinhala": return Locale.forLanguageTag("si-LK");
            case "french": return Locale.FRENCH;
            case "german": return Locale.GERMAN;
            case "japanese": return Locale.JAPANESE;
            case "chinese": return Locale.CHINESE;
            case "spanish": return Locale.forLanguageTag("es");
            default:
                for (String code : Locale.getISOLanguages()) {
                    Locale l = Locale.forLanguageTag(code);
                    if (l.getDisplayLanguage(Locale.ENGLISH).equalsIgnoreCase(lang)) return l;
                }
                return Locale.forLanguageTag(lang);
        }
    }

    // ML Kit 17.0.3 accepts base codes. Keep full tags for speech, dictionaries and caches.
    static String modelLanguage(String language) {
        return locale(language.trim().replace('_','-')).getLanguage();
    }

    static String parent(String task) {
        if ("automatic".equals(task)) return "paragraph";
        if ("translator".equals(task)) return "word";
        return task;
    }

    static boolean supports(String action) {
        return "Translation".equals(action);
    }

    static boolean free(String provider, String model) {
        return DEVICE.equals(provider) ? MODEL.equals(model) : PersonalLexicon.freeRoute(provider, model);
    }
}
