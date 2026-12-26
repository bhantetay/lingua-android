package org.lingua.reader;
import java.util.*;

public class PracticeTest {
    public static void main(String[] args){
        assert VoiceStyle.correction(.25f,1000,4000)==1f;
        assert VoiceStyle.correction(.25f,1000,2000)==.5f;
        assert VoiceStyle.correction(.25f,1000,1000)==.25f;
        assert VoiceStyle.correction(.25f,0,1000)==1f;
        assert VoiceStyle.speech("","a<b").equals("a<b");
        assert VoiceStyle.speech(VoiceStyle.MALE,"<test> &").equals("<speak><voice gender=\"male\">&lt;test&gt; &amp;</voice></speak>");
        assert VoiceStyle.speech(VoiceStyle.FEMALE,"අ").contains("female");
        assert VoiceStyle.label("si-LK-Female-1").equals("Female");
        assert VoiceStyle.label("Thai (MALE)").equals("Male");
        assert VoiceStyle.label("th-th-x-tha-local").equals("Voice");
        assert VoiceStyle.label("Somale").equals("Voice");
        assert Practice.streak(300,300,5)==5;
        assert Practice.streak(301,300,5)==6;
        assert Practice.streak(302,300,5)==1;
        assert Practice.streak(299,300,5)==1;
        assert Practice.columns(320,0)==3&&Practice.columns(320,1)==2&&Practice.columns(320,2)==1;
        assert Practice.gap("ฉันอ่านหนังสือ","อ่าน",true).equals("ฉัน____หนังสือ");
        assert Practice.gap("මේ පොත මගේ","පොත",false).equals("මේ ____ මගේ");
        assert Practice.gap("office","of",false).isEmpty();
        assert Practice.gap("of of","of",false).isEmpty();
        assert Practice.gap("කා","ක",true).isEmpty();
        List<Practice.Item> items=new ArrayList<>();
        for(String s:new String[]{"A/a","a/b","C/A","D/d"})items.add(new Practice.Item(s.substring(0,1),s.substring(2),"","","",false));
        assert Practice.distinct(items,4).size()==2&&Practice.distinct(items,1).size()==1;
    }
}
