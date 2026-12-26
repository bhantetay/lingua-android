package org.lingua.reader;

import java.util.*;

/** Source selection and presentation rules for a single reader lookup. */
final class ReaderLookup {
    private ReaderLookup(){}
    static String headword(String detail){
        String prefix="Headword: ";
        if(!detail.startsWith(prefix))return "";
        int end=detail.indexOf('\n');
        return detail.substring(prefix.length(),end<0?detail.length():end).trim();
    }
    // The smallest stop still needs room to distinguish a downward dismissal.
    static int snap(int height,int compact,int standard,int expanded){
        if(height<compact*2/3)return -1;
        if(height<(compact+standard)/2)return 0;
        return height<(standard+expanded)/2?1:2;
    }
    static String preference(String source,String target){
        return "settings:readerSource:"+PersonalLexicon.languageKey(source)+":"+PersonalLexicon.languageKey(target);
    }
    static String resolve(String preferred, Collection<String> installed){
        return installed.contains(preferred)?preferred:"";
    }
    // Wider passages and custom instructions always require explicit submission.
    static boolean askOnOpen(boolean enabled,String provider,String action,boolean wide,boolean cached){
        if(wide||cached)return false;
        if(TranslationPolicy.DEVICE.equals(provider))return TranslationPolicy.supports(action);
        return enabled&&"Gemini".equals(provider)&&!action.startsWith("custom:");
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
