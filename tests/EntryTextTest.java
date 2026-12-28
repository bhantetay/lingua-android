package org.lingua.reader;

public class EntryTextTest {
    public static void main(String[] args){
        for(String absent:new String[]{"","\u00a0\u200b","…","--","“”","[lit. “…”]","lit.","Literal meaning: N/A","N/A","not applicable","null"})
            assert EntryText.literal(absent).isEmpty():absent;
        assert EntryText.literal("[lit. “face + sour”]").equals("face + sour");
        assert EntryText.literal("  เข้า + ใจ\u200b").equals("เข้า + ใจ");
        assert EntryText.literal("අ\u200dබ").equals("අ\u200dබ");
        assert EntryText.researchValue("definition","unknown").equals("unknown");
        assert EntryText.suffix(" [of a substance] ").equals("  [of a substance]");
        assert EntryText.suffix("  ").isEmpty()&&EntryText.suffix("-").isEmpty();
        assert EntryText.gloss("far away","emphasises separation").equals("far away  [emphasises separation]");
        assert EntryText.gloss("far away","[very far, evocative]").equals("far away  [very far, evocative]");
        assert EntryText.gloss("far away","-").equals("far away");
        assert EntryText.gloss("","context").isEmpty();
        assert EntryText.marker("Adjective").equals("(adj.)");
        assert EntryText.marker("v.").equals("(v.)");
        assert EntryText.marker("").isEmpty();
        String example="She lets go, letting go, but never outlets go.";
        assert EntryText.ranges(example,"let go","verb").size()==2;
        assert EntryText.ranges("I was here","be","Verb").size()==1;
        assert EntryText.ranges("books booked book","book","noun").size()==2;
        assert EntryText.ranges("📚ฉันอ่านหนังสือ","อ่าน","").get(0)[0]==5;
        assert EntryText.ranges("ที่","ท","").isEmpty();
        assert EntryText.ranges("ปล่อยวาง ปล่อยวาง","ปล่อยวาง","").size()==2;
        System.out.println("Entry typography checks passed");
    }
}
