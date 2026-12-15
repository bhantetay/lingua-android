package org.lingua.reader;
import java.util.*;

public class DictionarySearchTest {
    public static void main(String[] args){
        String[][] data={{"เย็น","cool; cold"},{"หนาว","cold"}};
        assert DictionarySearch.starter(data,"en","th").get("cold").equals("เย็น\nหนาว");
        assert DictionarySearch.starter(data,"th","en").get("เย็น").equals("cool; cold");
        assert DictionarySearch.starter(data,"th","si").isEmpty();
        assert DictionarySearch.example("BOOK",true)[0].equals("หนังสือ");
        for(String[] e:DictionarySearch.EXAMPLES){
            assert DictionarySearch.example(e[0],false)==e;
            assert DictionarySearch.example(e[1],true)==e;
            assert e[2].contains(e[0]);
            assert !DictionarySearch.exampleReading(e[2]).isEmpty();
        }
        List<String> history=new ArrayList<>();
        for(int i=0;i<20;i++)history=DictionarySearch.remember(history,"w"+i);
        assert history.size()==8&&history.get(0).equals("w19");
        history=DictionarySearch.remember(history," w14 ");
        assert history.size()==8&&history.get(0).equals("w14")&&history.lastIndexOf("w14")==0;
        assert DictionarySearch.remember(history," ").equals(history);
        assert DictionarySearch.remember(Arrays.asList("é"),"e\u0301").size()==1;
        System.out.println("Dictionary language pairs, examples and history passed");
    }
}
