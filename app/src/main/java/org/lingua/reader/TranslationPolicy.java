package org.lingua.reader;

final class TranslationPolicy {
    static final String DEVICE = "Google ML Kit";
    static final String MODEL = "On device";
    private TranslationPolicy() {}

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
