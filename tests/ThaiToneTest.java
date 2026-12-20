package org.lingua.reader;
import java.util.*;
public class ThaiToneTest {
    public static void main(String[] args){
        String[][] samples={{"มา","กิน","ดี"},{"ป่า","ขาด","ใหม่","ไก่"},{"ป้า","มาก","ค่า"},{"ม้า","รัก","นก","โต๊ะ"},{"หมา","ขา","สาย","จ๋า"}};
        for(int tone=0;tone<samples.length;tone++)for(String w:samples[tone])
            assert ThaiTone.regular(w)==tone:w;
        assert ThaiTone.regular("หนังสือ")==-1;
        assert ThaiTone.resolve("test",Collections.emptyList())==null;
        ThaiReading.Reading a=ThaiReading.manual("naa:F"),b=ThaiReading.manual("na:F");
        assert ThaiTone.resolve("หน้า",Arrays.asList(a,b)).tones.equals(a.tones);
        assert ThaiTone.resolve("หน้า",Arrays.asList(a,ThaiReading.manual("na:R")))==null;
        ToneFlow f=new ToneFlow("ง่ายๆ",Collections.singletonList(new int[]{0,5}),w->w.equals("ง่าย")?ThaiReading.manual("ngaay:F"):null);
        assert Arrays.equals(f.words.get(0).tones,new int[]{2,2});
    }
}
