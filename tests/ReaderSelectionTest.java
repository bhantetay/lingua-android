package org.lingua.reader;

import java.util.*;

public class ReaderSelectionTest {
    public static void main(String[] args){
        String raw="ก่อน ฉันรักไทย หลัง";
        List<int[]> ranges=Arrays.asList(new int[]{5,8},new int[]{8,11},new int[]{11,14});
        for(String mode:WordSpacing.MODES){
            WordSpacing display=new WordSpacing(raw,ranges,mode,Collections.singletonMap(8," [private gloss]"));
            int a=display.source(display.start(5)),b=display.source(display.end(14));
            assert WordSpacing.selection(raw,a,b).equals("ฉันรักไทย");
            assert WordSpacing.selection(raw,display.source(display.end(8)),display.source(display.start(8))).isEmpty();
        }
        assert WordSpacing.selection("😀",0,1).isEmpty();
        assert WordSpacing.selection("😀",1,2).isEmpty();
        assert WordSpacing.selection("😀",0,2).equals("😀");
        assert WordSpacing.selection("abc",-1,4).isEmpty();
        String longText="passage ".repeat(80);
        assert WordSpacing.selection(longText,0,longText.length()).equals(longText);
    }
}
