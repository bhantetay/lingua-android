package org.lingua.reader;

public class ReadingQualityTest {
    public static void main(String[] args){
        for(String s:new String[]{"8","๘","s","s1","(t)","û","turn68680674search1","turn23view0","https://example.org","unknown","N/A","-","ให้","a"})assert ReadingQuality.invalid("ให้",s):s;
        for(String s:new String[]{"","hây","hâi","/hâj/","hai3"})assert !ReadingQuality.invalid("ให้",s):s;
        assert ReadingQuality.invalid("วาระ","e");
        assert ReadingQuality.invalid("เทศกาล","a");
        assert !ReadingQuality.invalid("อิ","i");
        assert !ReadingQuality.invalid("අ","a");
        assert ReadingQuality.ranges("pen hâi ngoen","hây").get(0)[0]==4;
        assert ReadingQuality.ranges("khít khâa khíta khit","khít").size()==1;
        assert ReadingQuality.ranges("khít khâa","khít-khâa").size()==1;
        assert ReadingQuality.type("take care","").equals("Expression");
        assert ReadingQuality.type("take care","Idiom").equals("Idiom");
        assert ReadingQuality.type("Give up!","").equals("Sentence");
        assert ReadingQuality.type("ให้","").equals("Word");
    }
}
