package org.lingua.reader;

import java.io.*;
import java.util.*;
import java.util.zip.GZIPInputStream;

public class ReadingDataTest {
    public static void main(String[] args)throws Exception{
        String dir="app/src/main/assets/readings/";
        EnglishReading en=new EnglishReading(new FileInputStream(dir+"en.gzip"));
        assert en.lookup("BOOK").equals("bʊk");
        assert en.lookup("read").contains("ɹɛd")&&en.lookup("read").contains("ɹid");
        assert en.lookup("unknownzzz").isEmpty();
        int rows=0,valid=0;
        try(BufferedReader in=new BufferedReader(new InputStreamReader(new GZIPInputStream(new FileInputStream(dir+"th.gzip")),"UTF-8"))){
            String line;
            while((line=in.readLine())!=null){
                rows++;
                String[] columns=line.split("\t");
                if(columns.length==2&&ThaiReading.ipa(columns[1])!=null)valid++;
            }
        }
        assert valid>15500;
        try(Reader in=new InputStreamReader(new GZIPInputStream(new FileInputStream(dir+"th.gzip")),"UTF-8")){
            Map<String,List<ThaiReading.Reading>> lex=ThaiReading.parse(in);
            ThaiReading.Reading ja=lex.get("จะ").get(0);
            assert ja.roman.equals("jà")&&ja.tones.contains("Low")&&ja.ipa.contains("aʔ");
            assert ThaiReading.starter("จะ").roman.equals("jà");
            assert ThaiReading.alternatives(lex.get("น้ำ")).contains(" / ");
            assert ThaiReading.compound("จะ อ่าน",lex).startsWith("jà");
            assert ThaiReading.compound("จะXYZ",lex).isEmpty();
            assert ThaiReading.ipa("kʰ aw ˥˩ . t͡ɕ aj ˧").roman.equals("khâw · jāy");
            assert ThaiReading.ipa("r ia̯ n ˧").roman.equals("rīan");
            assert ThaiReading.ipa("n aːj ˧").roman.equals("nāay");
            System.out.println("Thai rows parsed "+valid+"/"+rows+", distinct headwords "+lex.size()+", English variants passed");
        }
    }
}
