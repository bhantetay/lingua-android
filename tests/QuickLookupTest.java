package org.lingua.reader;

import java.io.IOException;
import java.util.ArrayList;

public class QuickLookupTest {
    static String key(String word,String context,boolean wide){
        return QuickLookup.key("th-TH","en",word,"OpenRouter","openrouter/free","Translation",context,wide);
    }
    public static void main(String[] args)throws Exception {
        assert QuickLookup.thaiOnly("“อ่าน” 2");
        assert !QuickLookup.thaiOnly("อ่าน means ‘read’.");
        assert !QuickLookup.thaiOnly("read");
        assert !QuickLookup.thaiOnly("…");
        assert key("อ่าน","A",false).equals(key(" อ่าน ","A",false));
        assert !key("อ่าน","A",false).equals(key("อ่าน","B",false));
        assert !key("อ่าน","A",false).equals(key("อ่าน","A",true));
        assert !key("อ่าน","A",false).equals(QuickLookup.key("th","en","อ่าน","OpenRouter","openrouter/free","Definitions","A",false));
        assert !key("อ่าน","A",false).equals(QuickLookup.key("en","th","อ่าน","OpenRouter","openrouter/free","Translation","A",false));
        assert QuickLookup.window("a🌙b🌙c",3,4,1).equals("🌙b🌙");
        for(String s:new String[]{"","null"," NULL ","**null**","The JSON provided","[Nearby] foo","<think>abc","undefined"})
            assert QuickLookup.clean(s).isEmpty();
        assert QuickLookup.clean("**to read**").equals("to read");
        ArrayList<String> calls=new ArrayList<>();
        String answer=QuickLookup.fetch("OpenRouter","openrouter/free",m->{
            calls.add(m);
            assert PersonalLexicon.freeRoute("OpenRouter",m);
            if(calls.size()==1)throw new QuickLookup.Retry();
            return "read";
        });
        assert answer.equals("read")&&calls.size()==2&&!calls.get(0).equals(calls.get(1));
        calls.clear();
        try{QuickLookup.fetch("OpenRouter","vendor/model:free",m->{calls.add(m);throw new QuickLookup.Retry();});throw new AssertionError();}
        catch(QuickLookup.Retry ok){assert calls.size()==2;}
        for(String route:new String[]{"openrouter/auto","openrouter/free","paid/model"}){
            calls.clear();
            try{QuickLookup.fetch("OpenRouter",route,m->{calls.add(m);throw new IOException("auth");});throw new AssertionError();}
            catch(IOException ok){assert calls.size()==1;}
        }
        assert QuickLookup.backup("Gemini","openrouter/free").isEmpty();
        assert QuickLookup.backup("OpenRouter","paid/model").isEmpty();
        System.out.println("Lookup scope, output cleanup, retry boundaries and cache isolation passed");
    }
}
