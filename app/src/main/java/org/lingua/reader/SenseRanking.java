package org.lingua.reader;
import java.util.*;
/** Transparent, local lexical overlap, not semantic disambiguation. Stable within each source. */
final class SenseRanking {
    private static final Set<String> STOP=new HashSet<>(Arrays.asList("a","an","the","of","to","and","or","in","on","for","be","is","as","it","with","by","at","from","one"));
    static Set<String> tokens(String s){Set<String> out=new HashSet<>();for(String w:s.toLowerCase(Locale.ROOT).split("[^a-z]+")){if(w.length()<3||STOP.contains(w))continue;out.add(stem(w));}return out;}
    static String stem(String w){if(w.length()>5&&w.endsWith("ing"))return w.substring(0,w.length()-3);if(w.length()>4&&w.endsWith("ed"))return w.substring(0,w.length()-2);if(w.length()>3&&w.endsWith("s"))return w.substring(0,w.length()-1);return w;}
    static int score(WordSenses.Sense s,Set<String> context){int n=0;for(String w:tokens(s.meaning))if(context.contains(w))n++;return n;}
    static List<WordSenses.Sense> rank(List<WordSenses.Sense> input,String translation){Set<String> ctx=tokens(translation);Map<String,List<WordSenses.Sense>> groups=new LinkedHashMap<>();for(WordSenses.Sense s:input)groups.computeIfAbsent(s.source,k->new ArrayList<>()).add(s);List<WordSenses.Sense> out=new ArrayList<>();for(List<WordSenses.Sense> g:groups.values()){g.sort((a,b)->Integer.compare(score(b,ctx),score(a,ctx)));out.addAll(g);}return out;}
}
