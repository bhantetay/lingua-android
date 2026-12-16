package org.lingua.reader;

final class VocabularyDetails {
    static final String[] PARTS={"Noun","Verb","Adjective","Adverb","Pronoun","Particle","Conjunction",
        "Preposition","Determiner","Numeral","Classifier","Interjection","Proper noun","Phrase","Idiom","Other"};
    static String part(String raw){
        String value=raw.trim();
        for(String part:PARTS)if(part.equalsIgnoreCase(value))return part;
        return value.length()>64||value.contains("\n")?"":QuickLookup.clean(value);
    }

    // Show the occurrence tapped in the book without truncating the stored passage.
    static String excerpt(String passage,String word,int offset){
        if(word.isEmpty())return "";
        int at=offset>=0&&passage.startsWith(word,offset)?offset:passage.indexOf(word);
        if(at<0)return "";
        String snippet=QuickLookup.window(passage,at,at+word.length(),36);
        return (passage.startsWith(snippet)?"":"…")+snippet+(passage.endsWith(snippet)?"":"…");
    }
}
