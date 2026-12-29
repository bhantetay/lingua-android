package org.lingua.reader;

public class ReadingTourTest {
    public static void main(String[] args){
        assert ReadingTour.launch(true,true,Integer.MIN_VALUE)==0;
        assert ReadingTour.launch(false,true,Integer.MIN_VALUE)==-1;
        assert ReadingTour.launch(true,false,Integer.MIN_VALUE)==-1;
        assert ReadingTour.launch(true,true,-1)==-1;
        assert ReadingTour.launch(true,true,400)==-1;
        for(int sample=0;sample<ReadingTour.SAMPLES.length;sample++){
            ReadingTour t=new ReadingTour(0);t.choose(sample);
            ReadingTour.Passage p=t.passage();
            assert p.sentence.contains(p.word)&&p.word.length()>0;
            assert !t.back();
            for(int i=0;i<=ReadingTour.END;i++){
                assert ReadingTour.launch(false,false,t.progress())==-1;
                t=new ReadingTour(ReadingTour.launch(true,false,t.progress()));
                assert t.passage()==p&&t.page()==i&&t.chapter()>=1&&t.chapter()<=6;
                if(i>0){t.choose((sample+1)%4);assert t.passage()==p;}
                boolean advanced=t.next();assert advanced==(i<ReadingTour.END);
            }
            for(int i=9;i>0;i--){assert t.back();assert t.page()==i-1;}
            t.choose(0);assert t.passage()==ReadingTour.SAMPLES[0];
        }
        System.out.println("Tutorial fresh launch, upgrade, skip, external intents, four passages, back and resume passed");
    }
}
