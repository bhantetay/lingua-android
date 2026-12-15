package org.lingua.reader;
public class LookupBrandTest {
    public static void main(String[] args){
        for(String name:LookupBrand.FREE){
            String model=LookupBrand.route(name);
            assert PersonalLexicon.freeRoute("OpenRouter",model);
            assert name.equals(LookupBrand.maker(model));
        }
        assert LookupBrand.maker("deepseek/deepseek-x").equals("DeepSeek");
        assert LookupBrand.maker("unknown/nvidia/test").equals("OpenRouter");
        assert LookupBrand.route("DeepSeek").isEmpty();
        assert LookupBrand.maker("google/gemini-3").equals("Gemini");
    }
}
