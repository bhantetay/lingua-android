package org.lingua.reader;

final class LookupBrand {
    private LookupBrand(){}
    static final String[] FREE={"OpenRouter","Gemma","NVIDIA","Meta","Z.ai","Liquid"};
    static String route(String name){
        switch(name){
            case "OpenRouter":return QuickLookup.ROUTER;
            case "Gemma":return "google/gemma-4-26b-a4b-it:free";
            case "NVIDIA":return "nvidia/nemotron-3.5-lightning:free";
            case "Meta":return "meta/muse-ember-1.1:free";
            case "Z.ai":return "z-ai/glm-5.3:free";
            case "Liquid":return "liquid/lfm-3-1.7b:free";
            default:return "";
        }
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
