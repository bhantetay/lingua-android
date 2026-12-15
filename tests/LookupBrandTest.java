package org.lingua.reader;
public class LookupBrandTest {
    public static void main(String[] args){
        assert java.util.Arrays.equals(LookupBrand.shortcuts(true),new String[]{"Google ML Kit","Gemini"});
        assert java.util.Arrays.equals(LookupBrand.shortcuts(false),new String[]{"Gemini"});
        assert LookupBrand.maker("deepseek/deepseek-x").equals("DeepSeek");
        assert LookupBrand.maker("unknown/nvidia/test").equals("OpenRouter");
        assert LookupBrand.maker("google/gemini-3").equals("Gemini");
    }
}
