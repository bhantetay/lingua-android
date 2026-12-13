package org.lingua.reader;
import java.io.*;
import java.util.*;
public class ThaiReadingTest {
  static void check(boolean ok){if(!ok)throw new AssertionError();}
  public static void main(String[] args)throws Exception{
    ThaiReading.Reading a=ThaiReading.ipa("kʰ a w ˥˩ . t͡ɕ a j ˧");check(a!=null&&a.roman.equals("khâw · jāy")&&a.tones.contains("Falling")&&a.tones.contains("Mid"));
    ThaiReading.Reading b=ThaiReading.ipa("pʰ aː ˧ . s aː ˩˩˦ . tʰ a j ˧");check(b!=null&&b.roman.equals("phāa · sǎa · thāy")&&b.manual.equals("phaa:M saa:R thay:M"));
    for(String tone:new String[]{"˧","˨˩","˥˩","˦˥","˩˩˦"}){ThaiReading.Reading r=ThaiReading.ipa("k aː "+tone);check(r!=null&&ThaiReading.manual(r.manual).roman.equals(r.roman));}
    check(ThaiReading.ipa("k a") == null);check(ThaiReading.ipa("k a ˩") == null);check(ThaiReading.ipa("k a ˧ . p a")==null);check(ThaiReading.ipa("unrecognized a ˧")==null);check(ThaiReading.manual("khao jai")==null);check(ThaiReading.manual("khao:X")==null);check(ThaiReading.manual("khw:M")==null);
    String data="เมรุ\tm eː n ˧\nเมรุ\tm eː n ˧ .\nเมรุ\tm eː ˧ . r u ˦˥ .\nภาษาไทย\tpʰ aː ˧ . s aː ˩˩˦ . tʰ a j ˧\ninvalid\ta ˧\nก\tk a\n";
    Map<String,List<ThaiReading.Reading>> map=ThaiReading.parse(new StringReader(data));check(map.size()==2);check(map.get("เมรุ").size()==2);check(map.get("ภาษาไทย").size()==1);check(ThaiReading.starter("เข้าใจ")!=null);check(ThaiReading.starter("สมมุติศัพท์ที่ไม่มี") == null);
    System.out.println("Thai reading: five-tone conversion, vowel length, ambiguous entries, malformed data and unknown word checks passed");
  }
}
