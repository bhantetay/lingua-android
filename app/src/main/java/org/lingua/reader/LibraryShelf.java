package org.lingua.reader;

import java.util.Comparator;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import java.util.function.ToLongFunction;

/** Library layout and progress rules shared by the shelf, resume and progress views. */
final class LibraryShelf {
    private LibraryShelf(){}
    static final String[] SORT={"Library order","Recently opened","Title","Author","Reading progress"};

    // A missing last ID (including a retired built-in title) is not a
    // reason to open another book. Choose a fallback for previews and Read.
    static <T> T current(java.util.List<T> books,String last,Function<T,String> id,ToLongFunction<T> opened){
        T latest=null;
        long time=Long.MIN_VALUE;
        for(T book:books){
            if(id.apply(book).equals(last))return book;
            long when=opened.applyAsLong(book);
            if(latest==null||when>time){latest=book;time=when;}
        }
        return latest;
    }
    static int coverPixels(boolean large,int height){
        return large?Math.max(192,Math.min(720,height)):192;
    }
    static int columns(int available,int size,float scale){
        int minimum=Math.round(82*Math.max(1,scale/1.15f));
        return Math.max(1,Math.min(Practice.columns(available,size),(available+16)/(minimum+16)));
    }
    static int width(int available,int columns){
        return Math.min(240,Math.max(1,(available-16*(columns-1))/columns));
    }
    static int paragraph(int saved,int page,int pageSize,int total){
        long anchor=saved>=0?saved:(long)Math.max(0,page)*pageSize;
        return (int)Math.min(anchor,Math.max(0,total-1));
    }
    // Sample evenly across the remaining paragraphs. Never scan a whole large book on the UI thread.
    static int minutes(java.util.List<String> paragraphs,int anchor,String language){
        int left=paragraphs.size()-Math.max(0,anchor);
        if(left<=0)return 0;
        int samples=Math.min(left,80);
        long units=0;
        for(int i=0;i<samples;i++)units+=paragraphs.get(Math.max(0,anchor)+(int)((long)i*left/samples)).length();
        int perMinute=language.matches("Thai|Sinhala|Pāli")?320:language.matches("Chinese|Japanese|Korean")?220:700;
        return Math.max(1,(int)Math.ceil(units*(double)left/samples/perMinute));
    }
    // Position is the start of the anchored paragraph. Visits are separate evidence.
    static int progress(int anchor,int total,boolean finished){
        if(finished)return 100;
        if(total<=1||anchor<=0)return 0;
        return (int)Math.min(99,100L*anchor/total);
    }
    static <T> Comparator<T> order(int sort,Function<T,String> title,Function<T,String> author,
                                   ToLongFunction<T> opened,ToIntFunction<T> progress){
        Comparator<T> byTitle=Comparator.comparing(title,String.CASE_INSENSITIVE_ORDER);
        return switch(sort){
            case 1 -> Comparator.comparingLong(opened).reversed();
            case 2 -> byTitle;
            case 3 -> Comparator.<T,Boolean>comparing(t->author.apply(t).isEmpty())
                    .thenComparing(author,String.CASE_INSENSITIVE_ORDER).thenComparing(byTitle);
            case 4 -> Comparator.comparingInt(progress).reversed().thenComparing(byTitle);
            default -> (a,b)->0;
        };
    }
}
