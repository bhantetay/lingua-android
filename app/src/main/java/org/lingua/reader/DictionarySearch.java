package org.lingua.reader;

import java.util.*;

final class DictionarySearch {
    private DictionarySearch() {}

    // Original examples for the small offline starter dictionary.
    static final String[][] EXAMPLES={
        {"หนังสือ","book","ฉันอ่านหนังสือทุกวัน","I read a book every day.","chan:R aan:L nang:R sʉʉ:R thuk:H wan:M"},
        {"น้ำ","water","ขอน้ำหนึ่งแก้ว","A glass of water, please.","khɔɔ:R naam:H nʉng:L kɛɛw:F"},
        {"บ้าน","home","ฉันเดินกลับบ้าน","I walk home.","chan:R dəən:M klap:L baan:F"},
        {"นก","bird","นกร้องในสวน","A bird sings in the garden.","nok:H rɔɔng:H nay:M suan:R"},
        {"สวน","garden","เราเดินเล่นในสวน","We take a walk in the garden.","raw:M dəən:M len:F nay:M suan:R"},
        {"หน้าต่าง","window","เปิดหน้าต่างหน่อย","Please open the window.","pəət:L naa:F taang:L nɔy:L"},
        {"อ่าน","read","ฉันชอบอ่านเรื่องสั้น","I like to read short stories.","chan:R chɔɔp:F aan:L rʉang:F san:F"},
        {"วันนี้","today","วันนี้อากาศดี","The weather is nice today.","wan:M nii:H aa:M kaat:L dii:M"},
        {"เรียน","learn","ฉันอยากเรียนภาษาไทย","I want to learn Thai.","chan:R yaak:L rian:M phaa:M saa:R thay:M"},
        {"เข้าใจ","understand","ฉันเข้าใจแล้ว","I understand now.","chan:R khaw:F jay:M lɛɛw:H"}
    };

    static String exampleReading(String sentence){
        for(String[] pair:EXAMPLES)if(pair[2].equals(sentence))return ThaiReading.manual(pair[4]).roman;
        return "";
    }

    static String[] example(String word, boolean reverse) {
        for(String[] e:EXAMPLES)
            if(DictionaryFormats.key(e[reverse?1:0]).equals(DictionaryFormats.key(word)))return e;
        return null;
    }

    static Map<String,String> starter(String[][] entries,String source,String target) {
        Map<String,String> result=new LinkedHashMap<>();
        for(String[] row:entries){
            if(source.equals("th")&&target.equals("en"))result.put(row[0],row[1]);
            if(source.equals("en")&&target.equals("th"))
                for(String meaning:row[1].split(";"))result.merge(meaning.trim(),row[0],WordSenses::merge);
        }
        return result;
    }

    static List<String> remember(List<String> previous,String query) {
        String word=PersonalLexicon.spelling(query);
        LinkedHashSet<String> all=new LinkedHashSet<>();
        if(!word.isEmpty()&&word.length()<=300)all.add(word);
        all.addAll(previous);
        return new ArrayList<>(all).subList(0,Math.min(8,all.size()));
    }
}
