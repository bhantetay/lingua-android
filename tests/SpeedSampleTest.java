package org.lingua.reader;

public class SpeedSampleTest {
    public static void main(String[] args){
        for(String provider:new String[]{"Gemini","Groq","OpenRouter",TranslationPolicy.DEVICE}){
            boolean direct=provider.equals("Gemini")||provider.equals("Groq");
            assert TranslationPolicy.free(provider,SpeedSample.model(provider))==!direct;
        }
        try{SpeedSample.model("DeepSeek");throw new AssertionError();}
        catch(IllegalArgumentException expected){}
        assert SpeedSample.elapsed(783).equals("783 ms");
        assert SpeedSample.elapsed(1234).equals("1.23 s");
    }
}
