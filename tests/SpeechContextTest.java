package org.lingua.reader;

import java.util.*;
import java.util.zip.GZIPInputStream;
import java.io.*;

public class SpeechContextTest {
    public static void main(String[] args)throws Exception{
        Map<String,List<ThaiReading.Reading>> lex;
        try(Reader r=new InputStreamReader(new GZIPInputStream(new FileInputStream("app/src/main/assets/readings/th.gzip")),"UTF-8")){
            lex=ThaiReading.parse(r);
        }
        String text="สระน้ำ สระอะ";
        List<int[]> ranges=Arrays.asList(new int[]{0,3},new int[]{3,6},new int[]{7,10},new int[]{10,12});
        assert ThaiTone.contextual(text,0,"สระ",ranges,lex).manual.equals("sa:L");
        assert ThaiTone.contextual(text,7,"สระ",ranges,lex).manual.equals("sa:L ra:L");
        assert ThaiTone.contextual("สระ",0,"สระ",ranges.subList(0,1),lex)==null;
        String passage="น้ำ ".repeat(120);
        List<int[]> words=new ArrayList<>();
        for(int i=0;i<passage.length();i+=4)words.add(new int[]{i,i+3});
        ToneFlow f=new ToneFlow(passage,words,w->null);
        for(float speed:new float[]{.25f,.4f,1f,2f}){
            int i=0;
            while(i<passage.length()){
                int end=f.chunkEnd(i,speed,i==0);
                assert end>i&&end%4==0&&end<=passage.length();
                if(i==0&&speed==.4f)assert end<=24;
                f.begin(0,speed,i,end);
                assert (int)f.position(0)==i/4;
                assert (int)f.position(100000)==end/4-1;
                i=end;
            }
        }
    }
}
