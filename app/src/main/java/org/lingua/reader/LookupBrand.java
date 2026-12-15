package org.lingua.reader;

final class LookupBrand {
    private LookupBrand(){}
    static String[] shortcuts(boolean translationEnabled){
        return translationEnabled?new String[]{TranslationPolicy.DEVICE,"Gemini"}:new String[]{"Gemini"};
    }
    // Response metadata is display-only. Never use it as a dispatch model.
    static String maker(String model){
        if(model.startsWith("google/gemma-"))return "Gemma";
        if(model.startsWith("google/gemini-"))return "Gemini";
        if(model.startsWith("openai/"))return "OpenAI";
        if(model.startsWith("deepseek/"))return "DeepSeek";
        if(model.startsWith("anthropic/claude-"))return "Claude";
        if(model.startsWith("meta-llama/")||model.startsWith("meta/"))return "Meta";
        if(model.startsWith("nvidia/"))return "NVIDIA";
        if(model.startsWith("liquid/"))return "Liquid";
        if(model.startsWith("z-ai/"))return "Z.ai";
        return "OpenRouter";
    }
}
