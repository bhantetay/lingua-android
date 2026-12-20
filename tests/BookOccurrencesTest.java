package org.lingua.reader;
import java.util.*;

public class BookOccurrencesTest {
    public static void main(String[] args){
        List<BookOccurrences> found=new ArrayList<>();
        BookOccurrences.collect(found,3,"ไปไปไกล","ไป",ThaiSegmentation.correction("ไปไปไกล","ไป|ไป|ไกล"));
        assert found.size()==2&&found.get(1).start==2&&found.get(1).paragraph==3;
        found.clear();
        BookOccurrences.collect(found,1,"ใจเข้าใจ","ใจ",ThaiSegmentation.correction("ใจเข้าใจ","ใจ|เข้าใจ"));
        assert found.size()==1;
        found.clear();
        String s="a cat category a cat";
        List<int[]> ranges=ThaiSegmentation.correction(s,"a| |cat| |category| |a| |cat");
        BookOccurrences.collect(found,0,s,"a cat",ranges);
        assert found.size()==2&&found.get(1).end==s.length();
        found.clear();
        BookOccurrences.collect(found,0,s,"cat",ranges);
        assert found.size()==2;
        String longText="😀"+"a".repeat(55)+"x"+"b".repeat(54)+"😀";
        int[] bounds=new BookOccurrences(1,56,58).window(longText);
        assert bounds[0]==0&&bounds[1]==longText.length();
    }
}
