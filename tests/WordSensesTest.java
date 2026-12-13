package org.lingua.reader;
import java.util.*;
public class WordSensesTest {
    private static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args){
        WordSenses.Sense a=new WordSenses.Sense("LEXiTRON","inform","V","Thai definition: บอก"),b=new WordSenses.Sense("LEXiTRON","learn","V","Example: เรียน"),c=new WordSenses.Sense("Wiktionary","learn","verb","other detail");
        List<WordSenses.Sense> rows=WordSenses.unique(Arrays.asList(a,b,a,c));check(rows.size()==3);check(rows.get(1)==b);check(!b.key().equals(c.key()));
        WordSenses.Selection sel=WordSenses.choose(rows,Collections.singleton(b.key()));check(sel.meanings.equals("learn"));check(sel.sources.equals("LEXiTRON"));check(sel.pos.equals("V"));check(!sel.meanings.contains("Example"));
        sel=WordSenses.choose(rows,new HashSet<>(Arrays.asList(b.key(),c.key())));check(sel.meanings.equals("learn"));check(sel.sources.equals("LEXiTRON; Wiktionary"));check(sel.pos.isEmpty());
        check(WordSenses.choose(rows,Collections.emptySet()).meanings.isEmpty());check(WordSenses.merge("study\nlearn","learn\ninform").equals("study\nlearn\ninform"));check(WordSenses.mergeSources("LEXiTRON","LEXiTRON; Wiktionary").equals("LEXiTRON; Wiktionary"));check(WordSenses.lines("AI","\nlearn\nlearn\n study\r\n").size()==2);System.out.println("14 word-sense checks passed");
    }
}
