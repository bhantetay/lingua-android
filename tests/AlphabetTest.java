package org.lingua.reader;
import java.util.*;

public class AlphabetTest {
    public static void main(String[] args){
        Alphabet th=new Alphabet("th",0),si=new Alphabet("si",0);
        assert th.groups.get("Consonants").size()==44;
        assert th.groups.get("Consonant classes").size()==44;
        assert si.groups.get("Consonants").size()==41;
        assert si.resume(new Alphabet.Session(si.groups.get("Consonants"),3,1,0).encode()).cards.size()==41;
        for(int i=0;i<5;i++)assert th.groups.get("Tone marks").get(i).tone==i;
        for(Alphabet a:Arrays.asList(th,si,new Alphabet("pi",0),new Alphabet("pi",1),new Alphabet("pi",2),new Alphabet("pi",3))){
            Set<String> ids=new HashSet<>();
            for(Alphabet.Card c:a.all()){
                assert !c.glyph.isEmpty()&&!c.answer.isEmpty();
                assert ids.add(c.id()):c.id();
            }
            for(int order=0;order<3;order++){
                Alphabet.Session all=a.entire(order);
                assert all.cards.size()==ids.size()&&all.cards.containsAll(a.all());
                Alphabet.Session last=new Alphabet.Session(all.cards,4,all.cards.size()-1,18);
                Alphabet.Session copy=a.resume(last.encode());
                assert copy.mode==4&&copy.pos==last.pos&&copy.cards.equals(all.cards);
            }
            if(a.code.equals("pi"))assert a.all().size()==48;
        }
        List<Alphabet.Card> list=th.groups.get("Consonants");
        Map<String,ReviewSchedule.State> scores=new HashMap<>();
        java.util.function.Function<Alphabet.Card,ReviewSchedule.State> lookup=c->scores.getOrDefault(c.id(),new ReviewSchedule.State(0,0,0,0));
        assert Alphabet.plan(list,lookup,0,0,false).size()==5;
        assert Alphabet.plan(list,lookup,0,0,true).isEmpty();
        Alphabet.Card first=list.get(0);
        Alphabet.Session firstSet=th.recommend(lookup,0,0);
        assert firstSet.mode==0&&firstSet.cards.size()==5&&firstSet.chapter().equals("Consonants");
        assert firstSet.cards.get(0)==first;
        assert first.answer.equals("g")&&first.voice.equals("กา")&&first.nameVoice.equals("กอ ไก่");
        for(Alphabet.Card c:list){
            assert !c.letterName.isEmpty()&&!c.nameVoice.equals(c.voice);
            assert !c.answer.contains(c.letterName)&&!c.note.contains(c.letterName);
            assert c.syllable.startsWith(c.voice);
        }
        String saved=new Alphabet.Session(firstSet.cards,0,2,1).encode();
        Alphabet.Session resumed=th.resume(saved);
        assert resumed.cards.equals(firstSet.cards)&&resumed.pos==2&&resumed.correct==1;
        assert si.resume(saved)==null;
        assert th.resume("0,1,1\n"+first.id())==null;
        assert th.resume("0,0,0\n"+first.id()+"\n"+first.id())==null;
        assert th.resume("0,0,0\nmissing")==null;
        for(Alphabet.Card c:list)scores.put(c.id(),ReviewSchedule.rate(lookup.apply(c),2,1));
        assert th.recommend(lookup,5,0).chapter().equals("Vowels");
        for(Alphabet.Card c:th.all())scores.put(c.id(),ReviewSchedule.rate(lookup.apply(c),2,1));
        assert th.recommend(lookup,5,0)==null;
        assert th.recommend(lookup,ReviewSchedule.DAY+1,0).mode==3;
        scores.clear();
        scores.put(first.id(),ReviewSchedule.rate(lookup.apply(first),0,100));
        assert !Alphabet.plan(list,lookup,101,0,false).contains(first);
        assert Alphabet.plan(list,lookup,600100,0,true).get(0)==first;
        assert ReleaseCheck.code("build-99-1")==199;
        for(String tag:new String[]{"build--1","foo-99-1","build-0-1","build-999999999999-1"}){
            try{ReleaseCheck.code(tag);throw new AssertionError(tag);}catch(IllegalArgumentException expected){}
        }
        assert Alphabet.readable("กา","กมา")&&!Alphabet.readable("ก่า","กมา")&&!Alphabet.readable("่","่");
        assert ReleaseCheck.LIMIT>81730561L;
        assert ReleaseCheck.waitTime(1,0)==0;
        assert ReleaseCheck.waitTime(10,20)==0;
        assert ReleaseCheck.waitTime(20,10)==ReleaseCheck.PERIOD-10;
        assert ReleaseCheck.waitTime(ReleaseCheck.PERIOD+1,1)==0;
        System.out.println("Alphabet inventories, study queues and update checks passed");
    }
}
