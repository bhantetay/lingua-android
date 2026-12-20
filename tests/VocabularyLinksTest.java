package org.lingua.reader;
import java.util.*;

public class VocabularyLinksTest {
    public static void main(String[] args){
        String row="Noun ~ ความสุข ~ khwaam-sùk ~ happiness ~ noun ~ https://example.org";
        List<VocabularyLinks.Field> fields=Arrays.asList(
            new VocabularyLinks.Field("สุข","happy",0,row),
            new VocabularyLinks.Field("สุข","happy",1,"older note"),
            new VocabularyLinks.Field("other","happy",1,"-"));
        List<VocabularyLinks> direct=VocabularyLinks.collect("สุข",fields);
        assert direct.size()==2&&!direct.get(0).incoming&&direct.get(1).relation==null;
        List<VocabularyLinks> back=VocabularyLinks.collect("ความสุข",fields);
        assert back.size()==1&&back.get(0).incoming&&back.get(0).field.owner.equals("สุข");
        String note="การฟอก (kaan-fâwk) bleaching (n.); ฟอกขาว (fâwk khǎao) bleach (v.). https://example.org/page#part";
        RelatedNotes notes=new RelatedNotes(note);
        assert notes.rows.size()==2&&notes.sources.contains("https://example.org/page#part");
        assert notes.rows.get(1)[0].equals("ฟอกขาว")&&notes.rows.get(1)[2].equals("bleach (v.).");
        List<VocabularyLinks.Field> legacy=Collections.singletonList(new VocabularyLinks.Field("ฟอก","bleach",0,note));
        assert VocabularyLinks.collect("ฟอกขาว",legacy).get(0).incoming;
        assert VocabularyLinks.collect("ขาว",legacy).isEmpty();
        assert VocabularyLinks.collect("happy",fields).isEmpty();
        assert VocabularyLinks.collect("ความ",fields).isEmpty();
    }
}
