package org.lingua.reader;

import java.util.*;
import java.io.IOException;
import java.net.URI;

/** Repeated, sourced records inside one existing research cell, scoped to one sense. */
final class WordRelations {
    static final String RULES="""
        Word forms and contrasts — these rules override earlier field formatting.
        Research each sense equally thoroughly using independent, real source-language usage. Open each citation and verify the exact form in this sense and its role. No dictionaries, invented examples, guessed derivations, machine lists or search result links. Use direct HTTPS links. Keep all relations inside this sense's cells, never extra rows.
        Word family: exhaustively check every applicable grammatical category, inflection, noun or action noun, verb, adjective, adverb, derivative, established compound and useful conventional combination. Return every distinct attested form for this sense. Respect the source language. For Thai include nominalisations, genuine modifier patterns, relevant classifiers and attested aspect constructions where useful. Never invent plurals or conjugations or list mere topical associations. Label constructions as such. For inflecting languages check singular, plural and verb forms as appropriate.
        Synonym distinctions: seek three distinct close source-language synonyms, each with its own precise English equivalent and a short explanation of when substitution changes the meaning or register.
        Antonyms: seek both a conventional negated counterpart (Negative, e.g. unhappy) and an independent opposite (Opposite, e.g. sad). Never manufacture a negative, repeat the same form or force an opposite.
        Within each of those three fields use exactly six parts per item separated by ~ in this order: type ~ original form ~ learner reading ~ English equivalent ~ short usage distinction ~ direct https URL. Separate items with ||. No line breaks, tabs or delimiters inside parts. Type is the grammatical role for family, Synonym for synonyms, Negative or Opposite for antonyms. Use familiar tone-marked romanisation for Thai. Return fewer items when the evidence requires it. Use a single dash if none are verified. A dash is allowed for unsupported relations even for Ready results. Keep Source grammar. Put a dash in How the words fit if present.
        """;
    final String role,word,reading,english,note,url;
    private WordRelations(String[] fields){
        role=fields[0];word=fields[1];reading=fields[2];english=fields[3];note=fields[4];url=fields[5];
    }
    static List<WordRelations> parse(String key,String text)throws IOException{
        List<WordRelations> rows=new ArrayList<>();
        if(text.isEmpty()||text.equals("-"))return rows;
        Set<String> seen=new HashSet<>(),roles=new HashSet<>();
        for(String record:text.split("\\|\\|",-1)){
            String[] fields=record.split("~",-1);
            if(fields.length!=6)throw new IOException("Each related word needs six fields and a source.");
            for(int i=0;i<6;i++){
                fields[i]=fields[i].trim();
                if(fields[i].isEmpty()||fields[i].equals("-"))throw new IOException("Missing information for a related word.");
            }
            WordRelations item=new WordRelations(fields);
            try{
                URI u=URI.create(item.url);
                if(!"https".equals(u.getScheme())||u.getHost()==null||u.getUserInfo()!=null)throw new IllegalArgumentException();
            }catch(IllegalArgumentException e){throw new IOException("Include a direct HTTPS source for each related word.");}
            if(!seen.add(PersonalLexicon.spelling(item.word)+("family".equals(key)?item.role:"")))
                throw new IOException("Repeated related word.");
            if(key.equals("distinction")&&(!item.role.equals("Synonym")||rows.size()>=3))
                throw new IOException("Include up to three distinct synonyms.");
            if(key.equals("antonyms")&&(!roles.add(item.role)||!(item.role.equals("Negative")||item.role.equals("Opposite"))))
                throw new IOException("Check the two types of opposite.");
            rows.add(item);
        }
        return rows;
    }
    static String enrich(String key,String saved,String incoming)throws IOException{
        List<WordRelations> current=parse(key,saved);
        String merged=saved;
        for(String record:incoming.split("\\|\\|")){
            WordRelations item=parse(key,record).get(0);
            if(current.stream().anyMatch(r->r.word.equals(item.word)&&(!key.equals("family")||r.role.equals(item.role))))continue;
            if(key.equals("distinction")&&current.size()>=3)break;
            if(key.equals("antonyms")&&current.stream().anyMatch(r->r.role.equals(item.role)))continue;
            merged+=" || "+record.trim();
            current.add(item);
        }
        return merged;
    }
    static boolean field(String key){
        return key.equals("family")||key.equals("distinction")||key.equals("antonyms");
    }
}
