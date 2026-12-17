package org.lingua.reader;
public class ReaderWindowTest {
    public static void main(String[] args){
        assert ReaderWindow.needsMore(720,480,9,3);
        assert ReaderWindow.needsMore(720,720,12,3);
        assert !ReaderWindow.needsMore(720,721,9,3);
        assert !ReaderWindow.needsMore(720,400,24,3);
        assert !ReaderWindow.needsMore(0,0,3,3);
        int cases=0;for(int count=1;count<=180;count++){for(int i=0;i<count;i++){for(boolean continuous:new boolean[]{false,true}){int size=3;int first=ReaderWindow.initialStart(i,size,continuous),end=ReaderWindow.initialEnd(first,count,size,continuous);if(first<0||first>i||end<=i||end>count||end-first>(continuous?9:3))throw new AssertionError("initial window");int lo=first,hi=end-1;while(hi<count-1){hi=ReaderWindow.followingEnd(hi,count,size);lo=Math.max(lo,hi-ReaderWindow.maxRows(size)+1);if(hi-lo+1>24||lo<0||hi>=count)throw new AssertionError("forward");}while(lo>0){lo=ReaderWindow.precedingStart(lo,size);hi=Math.min(hi,lo+ReaderWindow.maxRows(size)-1);if(hi-lo+1>24||lo<0||hi>=count)throw new AssertionError("backward");}cases++;}}}System.out.println("Reader window bounds: "+cases+" cases passed");}
}
