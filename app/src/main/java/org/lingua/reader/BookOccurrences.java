package org.lingua.reader;

import java.util.*;

/** Offsets always refer to the source paragraph, even with display-only Thai spacing. */
final class BookOccurrences {
    final int paragraph,start,end;
    BookOccurrences(int paragraph,int start,int end){
        this.paragraph=paragraph;this.start=start;this.end=end;
    }
    static void collect(List<BookOccurrences> hits,int paragraph,String source,String word,List<int[]> tokens){
        if(word.isEmpty())return;
        BitSet ends=new BitSet();
        for(int[] r:tokens)ends.set(r[1]);
        for(int[] r:tokens){
            int end=r[0]+word.length();
            if(ends.get(end)&&source.startsWith(word,r[0]))hits.add(new BookOccurrences(paragraph,r[0],end));
        }
    }
    int[] window(String source){
        int a=Math.max(0,start-55),b=Math.min(source.length(),end+55);
        while(a>0&&continuation(source.charAt(a)))a--;
        while(b<source.length()&&continuation(source.charAt(b)))b++;
        return new int[]{a,b};
    }
    private static boolean continuation(char c){
        return Character.isLowSurrogate(c)||Character.getType(c)==Character.NON_SPACING_MARK||
                Character.getType(c)==Character.COMBINING_SPACING_MARK;
    }
}
