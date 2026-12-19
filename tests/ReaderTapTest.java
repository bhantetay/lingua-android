package org.lingua.reader;

public class ReaderTapTest {
    public static void main(String[] args){
        ReaderTap touch=new ReaderTap(8,500);
        assert !touch.finish(0,0,50);
        touch.begin(20,40,100);
        assert touch.finish(21,45,210);
        assert !touch.finish(21,45,211);
        touch.begin(20,40,100);
        touch.move(20,60);
        assert !touch.finish(20,40,210);
        touch.begin(20,40,100);
        assert !touch.finish(29,40,200);
        touch.begin(20,40,100);
        assert !touch.finish(20,40,600);
        touch.begin(20,40,100);
        touch.cancel();
        assert !touch.finish(20,40,200);
    }
}
