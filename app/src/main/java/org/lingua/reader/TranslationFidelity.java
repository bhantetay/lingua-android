package org.lingua.reader;

/** Shared guidance for cloud translations and external research. */
final class TranslationFidelity {
    private TranslationFidelity(){}
    static final String PRINCIPLE="When translating, put fidelity to the original first. Preserve what the speaker actually says, how they frame it and what they leave open. Keep agency, negation, time, repetition, degree, emphasis, register and imagery wherever the context supports them. Do not add motives, certainty or details just to make the translation smoother. Prefer the closest natural wording over a loose paraphrase or forced word-for-word rendering.";
    static final String THAI="For Thai, attend to particles, forms of address, politeness, implied subjects and aspect. Preserve their effect in context. Do not guess gender, number, tense or intent when Thai leaves them open. Translate a fixed expression as a unit.";
    static final String RESEARCH="Apply this to every sense, headword and example. Test the equivalent against the original wording. What would a learner miss, and what would they wrongly infer? Choose one word when equally faithful, otherwise use a short phrase. Use a brief qualifier for helpful nuance without narrowing the sense. Explain unavoidable differences in usage notes when requested.";
    static String guidance(String source){
        return PRINCIPLE+("th".equals(StudyProfile.code(source))?" "+THAI:"");
    }
}
