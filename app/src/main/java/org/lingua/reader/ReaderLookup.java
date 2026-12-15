package org.lingua.reader;

import java.util.*;

/** Source selection and presentation rules for a single reader lookup. */
final class ReaderLookup {
    private ReaderLookup(){}
    static String preference(String source,String target){
        return "settings:readerSource:"+PersonalLexicon.languageKey(source)+":"+PersonalLexicon.languageKey(target);
    }
    static String resolve(String preferred, Collection<String> installed){
        return installed.contains(preferred)?preferred:"";
    }
    static boolean quickSave(List<WordSenses.Sense> senses,boolean existing,boolean dictionary){
        return dictionary&&!existing&&senses.size()==1&&!senses.get(0).meaning.trim().isEmpty();
    }
    static List<WordSenses.Sense> results(WordSenses.Sense personal,List<WordSenses.Sense> external,
                                        String translation,String glossary,boolean combined){
        List<WordSenses.Sense> out=new ArrayList<>();
        if(personal!=null&&!personal.meaning.isEmpty())out.add(personal);
        out.addAll(SenseRanking.rank(WordSenses.unique(external),translation));
        if(combined&&external.isEmpty()&&!glossary.isEmpty())
            for(WordSenses.Sense s:WordSenses.lines("Sample glossary",glossary))
                if(personal==null||!s.meaning.equals(personal.meaning))out.add(s);
        return out;
    }
}
