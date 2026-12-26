package org.lingua.reader;
import java.util.*;

public class ReaderLookupTest {
    public static void main(String[] args){
        assert ReaderLookup.headword("Headword: dhamma\nRoot: √dhar").equals("dhamma");
        assert ReaderLookup.headword("Headword: bhikkhū").equals("bhikkhū");
        assert ReaderLookup.headword("Grammar: noun").isEmpty();
        WordSenses.Sense letter=new WordSenses.Sense("DPD","message; letter","nt","Headword: sāsana\nGrammar: nt");
        WordSenses.Sense teaching=new WordSenses.Sense("DPD","teaching; instruction","nt",letter.detail);
        java.util.List<WordSenses.Sense> options=java.util.Arrays.asList(letter,teaching);
        SenseRanking.pali(options,"etaṃ buddhāna sāsanaṃ.","","");assert options.get(0)==teaching;
        SenseRanking.pali(options,"sāsanaṃ","letter","teaching instruction");assert options.get(0)==letter;
        SenseRanking.pali(options,"sāsanaṃ","instruction","");assert options.get(0)==teaching;

        assert ReaderLookup.snap(100,180,360,540)==-1;
        assert ReaderLookup.snap(180,180,360,540)==0;
        assert ReaderLookup.snap(269,180,360,540)==0;
        assert ReaderLookup.snap(270,180,360,540)==1;
        assert ReaderLookup.snap(449,180,360,540)==1;
        assert ReaderLookup.snap(450,180,360,540)==2;
        assert ReaderLookup.snap(330,180,330,330)==2;
        for(String action:Arrays.asList("Translation","Explanation","Definitions","Etymology","Grammar")){
            assert ReaderLookup.askOnOpen(true,"Gemini",action,false,false);
            assert !ReaderLookup.askOnOpen(true,"Gemini",action,false,true);
            assert !ReaderLookup.askOnOpen(true,"Gemini",action,true,false);
            assert !ReaderLookup.askOnOpen(false,"Gemini",action,false,false);
            assert !ReaderLookup.askOnOpen(true,"OpenAI",action,false,false);
        }
        assert !ReaderLookup.askOnOpen(true,"Gemini","custom:1",false,false);
        assert ReaderLookup.askOnOpen(false,TranslationPolicy.DEVICE,"Translation",false,false);
        assert !ReaderLookup.askOnOpen(true,TranslationPolicy.DEVICE,"Translation",false,true);
        assert !ReaderLookup.askOnOpen(true,TranslationPolicy.DEVICE,"Definitions",false,false);
        assert !ReaderLookup.askOnOpen(true,TranslationPolicy.DEVICE,"custom:Translation",false,false);
        String th=ReaderLookup.preference("th-TH","en");
        assert th.equals(ReaderLookup.preference("th","en"));
        assert !th.equals(ReaderLookup.preference("en","th"));
        assert !th.equals(ReaderLookup.preference("th","ru"));
        assert !ReaderLookup.preference("zh-Hant","en").equals(ReaderLookup.preference("zh-Hans","en"));
        assert ReaderLookup.resolve("lex",Arrays.asList("wiki","lex")).equals("lex");
        assert ReaderLookup.resolve("removed",Collections.singletonList("wiki")).isEmpty();
        assert ReaderLookup.resolve("",Collections.singletonList("lex")).isEmpty();
        WordSenses.Sense own=new WordSenses.Sense("My Dictionary","read","verb",""),
            a=new WordSenses.Sense("A","read aloud","verb",""), b=new WordSenses.Sense("B","read","verb","");
        List<WordSenses.Sense> r=ReaderLookup.results(own,Arrays.asList(a,b,a),"read","",true);
        assert r.size()==3&&r.get(0)==own&&r.get(1)==a&&r.get(2)==b;
        assert !ReaderLookup.quickSave(r,false,true);
        assert ReaderLookup.results(null,Collections.emptyList(),"","read",false).isEmpty();
        assert ReaderLookup.results(own,Collections.emptyList(),"","read",true).size()==1;
        r=ReaderLookup.results(null,Collections.emptyList(),"","read",true);
        assert r.get(0).source.equals("Sample glossary");
        assert ReaderLookup.quickSave(r,false,true);
        assert !ReaderLookup.quickSave(r,true,true)&&!ReaderLookup.quickSave(r,false,false);
        assert !ReaderLookup.quickSave(Collections.emptyList(),false,true);
        System.out.println("Reader source preferences, ranking, fallback and save decisions passed");
    }
}
