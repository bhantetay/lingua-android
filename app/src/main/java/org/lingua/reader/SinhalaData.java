package org.lingua.reader;

import com.google.gson.stream.JsonReader;
import com.google.gson.stream.JsonToken;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.regex.Pattern;

final class SinhalaData {
    static final String OPEN="https://raw.githubusercontent.com/ipmanlk/OSDB/65ddf649724d6f70817b492dc150f4a28c90c264/db/sn2en.json";
    static final String PAIRS="https://raw.githubusercontent.com/kasunw22/sinhala-para-dict/35dcfb18a555d7b496ce19b3b9ec05430eb53a10/V2/En-Si-dict-filtered-V2.tsv";
    static final String PROJECT="https://github.com/ipmanlk/OSDB-Project";
    static final String DATASET="https://github.com/kasunw22/sinhala-para-dict";

    static void verify(File raw,boolean pairs)throws Exception{
        String expected=pairs?"8208e61c0d551d322df71a1a2360e3cfc768215f16bcc9e29d88f4353a58a9b1":
                "e077fd004550595f4c9d2f50eef063ab1db26acac947c049b20bacc267aa15e2";
        MessageDigest digest=MessageDigest.getInstance("SHA-256");
        try(InputStream in=new FileInputStream(raw)){
            byte[] bytes=new byte[32768];
            for(int n;(n=in.read(bytes))!=-1;)digest.update(bytes,0,n);
        }
        StringBuilder hex=new StringBuilder();
        for(byte b:digest.digest())hex.append(Integer.toHexString(256+(b&255)).substring(1));
        if(!hex.toString().equals(expected))throw new IOException("Incomplete or unexpected Sinhala dictionary");
    }

    static void open(InputStream in,DictionaryFormats.Sink sink)throws Exception{
        JsonReader reader=new JsonReader(new InputStreamReader(in,StandardCharsets.UTF_8));
        reader.beginArray();
        while(reader.hasNext()){
            String word="";
            List<String> meanings=new ArrayList<>();
            reader.beginObject();
            while(reader.hasNext()){
                switch(reader.nextName()){
                    case "word":word=reader.nextString();break;
                    case "definitions":
                        reader.beginArray();
                        while(reader.hasNext()){
                            if(meanings.size()>=64)throw new IOException("Too many definitions");
                            meanings.add(reader.nextString());
                        }
                        reader.endArray();break;
                    default:reader.skipValue();
                }
            }
            reader.endObject();
            for(String gloss:meanings)DictionaryFormats.emit(sink,word,gloss,"","");
        }
        reader.endArray();
        if(reader.peek()!=JsonToken.END_DOCUMENT)throw new IOException("Unexpected dictionary data");
    }

    // Reverse the English-first alignment file. Exclude obvious fragments, mixed
    // scripts and casing artefacts. SQLite removes duplicates after case folding.
    private static final Pattern EN=Pattern.compile("[a-zA-Z]+(?:[-' ][a-zA-Z]+)*");
    private static final Pattern SI=Pattern.compile("[අ-ෆ][\u0D81-\u0DDF\u0DF2\u0DF3\u200D ]*");
    static void pairs(InputStream in,DictionaryFormats.Sink sink)throws Exception{
        BufferedReader reader=new BufferedReader(new InputStreamReader(in,StandardCharsets.UTF_8));
        for(String line;(line=reader.readLine())!=null;){
            int tab=line.indexOf('\t');
            if(tab<2||tab>64||line.length()>220)continue;
            String english=line.substring(0,tab).trim(),word=line.substring(tab+1).trim();
            if(!EN.matcher(english).matches()||!SI.matcher(word).matches())continue;
            String lower=english.toLowerCase(Locale.ROOT);
            if(!english.equals(lower)&&!english.equals(english.toUpperCase(Locale.ROOT))&&
                    !english.substring(1).equals(lower.substring(1)))continue;
            DictionaryFormats.emit(sink,word,lower,"","Possible translation from paired words. Check the meaning in context.");
        }
    }
}
