package org.lingua.reader;

import java.io.*;
import java.util.*;
import java.util.zip.GZIPInputStream;

/** Sorted, compressed CMUdict. Keep a compact table of lines instead of a map of phoneme objects. */
final class EnglishReading {
    private static final Map<String,String> IPA=new HashMap<>();
    static {
        String[] phones="AA ɑ AE æ AH ʌ AO ɔ AW aʊ AY aɪ B b CH tʃ D d DH ð EH ɛ ER ɝ EY eɪ F f G ɡ HH h IH ɪ IY i JH dʒ K k L l M m N n NG ŋ OW oʊ OY ɔɪ P p R ɹ S s SH ʃ T t TH θ UH ʊ UW u V v W w Y j Z z ZH ʒ".split(" ");
        for(int i=0;i<phones.length;i+=2)IPA.put(phones[i],phones[i+1]);
    }
    private final List<String> rows=new ArrayList<>();
    EnglishReading(InputStream stream)throws IOException{
        try(BufferedReader input=new BufferedReader(new InputStreamReader(new GZIPInputStream(stream),"US-ASCII"))){
            String line;
            while((line=input.readLine())!=null)rows.add(line);
        }
    }
    String lookup(String word){
        String key=word.trim().toLowerCase(Locale.ROOT).replace('’','\'')+"\t";
        int i=Collections.binarySearch(rows,key);
        if(i<0)i=-i-1;
        if(i>=rows.size()||!rows.get(i).startsWith(key))return "";
        Set<String> variants=new LinkedHashSet<>();
        for(String form:rows.get(i).substring(key.length()).split("[|]")){
            StringBuilder sound=new StringBuilder();
            for(String token:form.trim().split(" +")){
                String phone=token.replaceAll("[012]$","");
                String symbol=IPA.get(phone);
                if(symbol==null)return "";
                if(token.equals("AH0"))symbol="ə";
                if(token.equals("ER0"))symbol="ɚ";
                sound.append(symbol);
            }
            variants.add(sound.toString());
        }
        return String.join(" / ",variants);
    }
}
