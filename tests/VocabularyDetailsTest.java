package org.lingua.reader;
public class VocabularyDetailsTest {
    public static void main(String[] args){
        assert VocabularyDetails.part("  adJECTive ").equals("Adjective");
        assert VocabularyDetails.part("unknown\nparagraph").isEmpty();
        assert VocabularyDetails.part("").isEmpty();
        String passage="อ่าน"+"ก".repeat(90)+"ฉันอ่านหนังสือ";
        String snippet=VocabularyDetails.excerpt(passage,"อ่าน",passage.lastIndexOf("อ่าน"));
        assert snippet.startsWith("…")&&snippet.endsWith("ฉันอ่านหนังสือ");
        assert VocabularyDetails.excerpt("a word","word",-1).equals("a word");
        assert VocabularyDetails.excerpt("a word","missing",0).isEmpty();
        System.out.println("Vocabulary labels and original context excerpts passed");
    }
}
