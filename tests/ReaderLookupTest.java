package org.lingua.reader;
import java.util.*;

public class ReaderLookupTest {
    public static void main(String[] args){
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
