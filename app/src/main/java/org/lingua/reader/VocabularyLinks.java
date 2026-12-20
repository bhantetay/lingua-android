package org.lingua.reader;

import java.io.IOException;
import java.util.*;

final class VocabularyLinks {
    static final String[] KEYS={"family","distinction","antonyms"};
    static final String[] LABELS={"Family","Similar","Opposites"};
    static final class Field {
        final String owner,meaning,raw;
        final int group;
        Field(String owner,String meaning,int group,String raw){
            this.owner=owner;this.meaning=meaning;this.group=group;this.raw=raw;
        }
    }
    final Field field;
    final WordRelations relation;
    final boolean incoming;
    VocabularyLinks(Field field,WordRelations relation,boolean incoming){
        this.field=field;this.relation=relation;this.incoming=incoming;
    }
    // Callers supply only the current ordered language pair. Never infer a synonym from a shared gloss.
    static List<VocabularyLinks> collect(String word,List<Field> fields){
        String focus=PersonalLexicon.spelling(word);
        List<VocabularyLinks> links=new ArrayList<>();
        for(Field f:fields){
            if(Thread.currentThread().isInterrupted())break;
            boolean incoming=!PersonalLexicon.spelling(f.owner).equals(focus);
            if(f.raw.trim().isEmpty()||f.raw.trim().equals("-"))continue;
            try{
                for(WordRelations r:WordRelations.parse(KEYS[f.group],f.raw)){
                    boolean self=PersonalLexicon.spelling(r.word).equals(focus);
                    if(incoming==self)links.add(new VocabularyLinks(f,r,incoming));
                }
            }catch(IOException legacy){
                if(!incoming)links.add(new VocabularyLinks(f,null,false));
                else if(f.raw.contains(focus))for(String[] row:new RelatedNotes(f.raw).rows){
                    if(focus.equals(row[0])){links.add(new VocabularyLinks(f,null,true));break;}
                }
            }
        }
        return links;
    }
}
