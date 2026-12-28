package org.lingua.reader;

import java.util.*;

public class StudyPlanTest {
    static Practice.Item item(String word,String meaning,String sample){
        return new Practice.Item(word,meaning,sample,"Translation","",false);
    }
    public static void main(String[] args){
        StudyPlan p=new StudyPlan();
        assert p.goal()==0&&p.next()==0;
        p.add(new ReviewSchedule.State(1,2,0,10000),500,500,900);
        p.add(new ReviewSchedule.State(0,4,1,800),760,500,900);
        p.add(new ReviewSchedule.State(1,1,0,1000),499,500,900);
        assert p.reviewed==2&&p.next()==1&&p.goal()==2;
        for(int i=0;i<30;i++)p.add(new ReviewSchedule.State(0,0,0,0),0,500,900);
        assert p.goal()==20&&p.next()==20&&p.due==31;
        StudyPlan small=new StudyPlan(5);
        for(int i=0;i<9;i++)small.add(new ReviewSchedule.State(0,0,0,0),0,500,900);
        assert small.goal()==5&&small.next()==5&&small.due==9;
        assert StudyPlan.limit(1)==1&&StudyPlan.limit(100)==100;
        assert StudyPlan.limit(0)==20&&StudyPlan.limit(101)==20;
        assert StudyPlan.swipe(19,12,10)==0;
        assert StudyPlan.swipe(18,0,20)==0;
        assert StudyPlan.swipe(50,0,40)==-1;
        assert StudyPlan.swipe(-50,12,40)==1;
        StudyPlan.Results grades=new StudyPlan.Results();
        grades.mark(1,true);grades.mark(2,true);grades.mark(1,false);
        assert grades.retry(Arrays.asList("a","b","c")).equals(Collections.singletonList("c"));

        Practice.Round round=new Practice.Round("si:en",true,false);
        Practice.Item book=item("පොත","book","මේ පොත මගේ"),other=item("මගේ","mine","");
        round.add(book);round.add(other);round.start(false);
        assert round.questions.isEmpty(); // Every other candidate appears in the example.
        Practice.Item house=item("ගෙදර","house","");
        round.add(house);round.start(false);
        assert round.questions.size()==1&&round.options.size()==2;
        assert !round.options.contains(other);
        assert !round.answer(house)&&!round.answer(house)&&round.missed.size()==1;
        assert round.answer(book)&&round.revealed;
        round.start(true);
        assert round.questions.size()==1&&round.missed.isEmpty()&&!round.revealed;
        Practice.Round pairs=new Practice.Round("si:en",false,false);
        pairs.add(book);pairs.add(house);pairs.add(other);pairs.start(false);
        assert !pairs.options.equals(pairs.questions);
        assert !pairs.pair(book)&&pairs.position==0;
        pairs.chosen=book;assert !pairs.pair(house)&&pairs.pair(book);
        assert !pairs.pair(book)&&pairs.position==1;
        pairs.chosen=other;assert !pairs.pair(house)&&pairs.pair(other);
        pairs.chosen=house;assert pairs.pair(house)&&pairs.position==3;
        pairs.start(true);assert pairs.questions.size()==2&&!pairs.questions.contains(house);
        pairs.chosen=book;assert !pairs.pair(other)&&pairs.pair(book);
        pairs.chosen=other;assert pairs.pair(other);
        pairs.start(true);assert pairs.questions.size()==2&&pairs.questions.contains(book)&&pairs.missed.isEmpty();
        pairs.start(false);assert pairs.questions.size()==3;
        Practice.Round listening=new Practice.Round("si:en",true,true);
        listening.add(other);listening.add(house);listening.start(false);
        assert listening.questions.size()==2&&listening.options.size()==2;

        for(String code:new String[]{"th","si","pi"})for(int script=0;script<(code.equals("pi")?4:1);script++){
            Alphabet a=new Alphabet(code,script);int guides=0,comparisons=0;
            for(List<Alphabet.Card> group:a.groups.values())for(Alphabet.Card c:group){
                String[] paths=LetterGuides.strokes(c.glyph);
                if(paths.length>0)guides++;
                for(String path:paths)assert path.matches("M[0-9 LQC-]+"):path;
                List<Alphabet.Card> similar=LetterGuides.similar(c,group);
                for(Alphabet.Card otherCard:similar){
                    assert group.contains(otherCard)&&!otherCard.glyph.equals(c.glyph);
                    assert LetterGuides.similar(otherCard,group).contains(c);
                    comparisons++;
                }
            }
            assert comparisons>0;
            if(!code.equals("pi")||script==1||script==2)assert guides>0;
        }
        assert LetterGuides.strokes("ගෙදර").length==0;
        System.out.println("Study plans, grades, gestures, rounds and script coverage passed");
    }
}
