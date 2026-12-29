package org.lingua.reader;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

public final class LibraryShelfTest {
    private record Item(String title,String author,long opened,int progress){}
    public static void main(String[] args){
        Item older=new Item("A quiet morning","",101,35),recent=new Item("North","",107,12);
        assert LibraryShelf.current(List.of(),"sample-thai",Item::title,Item::opened)==null;
        assert LibraryShelf.current(List.of(older,recent),"sample-thai",Item::title,Item::opened)==recent;
        assert LibraryShelf.current(List.of(older,recent),older.title(),Item::title,Item::opened)==older;
        assert LibraryShelf.current(List.of(older),"",Item::title,Item::opened)==older;
        assert LibraryShelf.coverPixels(true,480)==480;
        assert LibraryShelf.coverPixels(true,1280)==720;
        assert LibraryShelf.coverPixels(false,480)==192;
        assert LibraryShelf.minutes(List.of(),0,"English")==0;
        assert LibraryShelf.minutes(List.of("x".repeat(1400),"short"),0,"English")==3;
        assert LibraryShelf.minutes(List.of("x".repeat(1400),"short"),1,"English")==1;
        assert LibraryShelf.minutes(java.util.Collections.nCopies(1000,"ก".repeat(32)),0,"Thai")==100;
        assert LibraryShelf.minutes(java.util.Collections.nCopies(200,"ක".repeat(32)),100,"Sinhala")==10;
        assert LibraryShelf.columns(320,1,1.15f)==2;
        assert LibraryShelf.columns(320,0,1.15f)==3;
        assert LibraryShelf.columns(320,2,1f)==1;
        assert LibraryShelf.columns(320,0,1.65f)==2;
        for(int available=140;available<1500;available++)for(int size=0;size<=2;size++){
            int columns=LibraryShelf.columns(available,size,1f);
            int width=LibraryShelf.width(available,columns);
            assert columns>0&&columns<=6&&width<=240;
            assert columns*width+(columns-1)*16<=available;
        }
        assert LibraryShelf.paragraph(-1,2,3,18)==6;
        assert LibraryShelf.paragraph(7,0,3,18)==7;
        assert LibraryShelf.paragraph(-1,Integer.MAX_VALUE,3,9)==8;
        assert LibraryShelf.paragraph(9,0,3,0)==0;
        for(int total=1;total<400;total++){
            assert LibraryShelf.progress(0,total,false)==0;
            assert LibraryShelf.progress(0,total,true)==100;
            int last=0;
            for(int p=0;p<total;p++){
                int value=LibraryShelf.progress(p,total,false);
                assert value>=last&&value<100;
                last=value;
            }
        }
        assert LibraryShelf.progress(6,18,false)==33;
        assert LibraryShelf.progress(0,1,false)==0;
        assert LibraryShelf.progress(2,3,false)==66;
        assert LibraryShelf.progress(245,729,false)==33;
        Item a=new Item("a","Z",12,70),b=new Item("B","",1,100),c=new Item("c","A",13,70);
        List<Item> books=List.of(b,a,c);
        List<List<Item>> orders=List.of(books,List.of(c,a,b),List.of(a,b,c),List.of(c,a,b),List.of(b,a,c));
        for(int i=0;i<orders.size();i++){
            ArrayList<Item> copy=new ArrayList<>(books);
            Comparator<Item> order=LibraryShelf.order(i,Item::title,Item::author,Item::opened,Item::progress);
            copy.sort(order);
            assert copy.equals(orders.get(i));
        }
        System.out.println("Library layout, ordering and reading position passed");
    }
}
