package org.lingua.reader;

public class SearchBarMotionTest {
    public static void main(String[] args){
        SearchBarMotion bar=new SearchBarMotion(58,20);
        assert bar.shown();
        assert !bar.move(70,true,false); // Keep space above the first row covered.
        assert !bar.move(35,false,false);
        assert !bar.move(-1,false,false);
        assert !bar.move(57,false,false);
        assert bar.move(1,false,false)&&!bar.shown();
        assert !bar.move(40,false,false);
        assert !bar.move(-19,false,false);
        assert !bar.move(0,false,false);
        assert bar.move(-1,false,false)&&bar.shown();
        for(int i=0;i<100;i++){
            assert !bar.move(12,false,false);
            assert !bar.move(-9,false,false);
        }
        assert bar.move(140,false,false)&&!bar.shown();
        assert bar.move(0,true,false)&&bar.shown(); // Jump to first result.
        assert bar.move(60,false,false);
        assert bar.reveal()&&bar.shown();
        assert !bar.move(150,false,true)&&bar.shown();
        assert !bar.move(50,false,false);
        bar.resetDistance();
        assert !bar.move(15,false,false);
        System.out.println("Dictionary search reversals, top edge, focus and flings passed");
    }
}
