package org.lingua.reader;

/** Pure window geometry for the continuous reader, independent of Android views. */
final class ReaderWindow {
    static final int INITIAL_PAGES=3, MAX_PAGES=8;
    private ReaderWindow() {}
    static int initialStart(int paragraph,int pageSize,boolean continuous){
        return Math.max(0,paragraph/pageSize*pageSize-(continuous?pageSize:0));
    }
    static int initialEnd(int start,int count,int pageSize,boolean continuous){
        return Math.min(count,start+pageSize*(continuous?INITIAL_PAGES:1));
    }
    static int precedingStart(int first,int pageSize){return Math.max(0,first-pageSize);}
    static int followingEnd(int last,int count,int pageSize){return Math.min(count-1,last+pageSize);}
    static boolean needsMore(int viewport,int remaining,int mounted,int pageSize){
        return viewport>0 && remaining<=viewport && mounted<maxRows(pageSize);
    }
    static int maxRows(int pageSize){return MAX_PAGES*pageSize;}
}
