package org.lingua.reader;
import java.util.*;

public class AlphabetTest {
    public static void main(String[] args){
        Alphabet th=new Alphabet("th",0),si=new Alphabet("si",0);
        assert th.groups.get("Consonants").size()==44;
        assert th.groups.get("Consonant classes").size()==44;
        assert si.groups.get("Consonants").size()==41;
        for(int i=0;i<5;i++)assert th.groups.get("Tone marks").get(i).tone==i;
        for(Alphabet a:Arrays.asList(th,si,new Alphabet("pi",0),new Alphabet("pi",1),new Alphabet("pi",2),new Alphabet("pi",3))){
            Set<String> ids=new HashSet<>();
            for(Alphabet.Card c:a.all()){
                assert !c.glyph.isEmpty()&&!c.answer.isEmpty();
                assert ids.add(c.id()):c.id();
            }
            if(a.code.equals("pi"))assert a.all().size()==48;
        }
        List<Alphabet.Card> list=th.groups.get("Consonants");
        Map<String,ReviewSchedule.State> scores=new HashMap<>();
        java.util.function.Function<Alphabet.Card,ReviewSchedule.State> lookup=c->scores.getOrDefault(c.id(),new ReviewSchedule.State(0,0,0,0));
        assert Alphabet.plan(list,lookup,0,0,false).size()==5;
        assert Alphabet.plan(list,lookup,0,0,true).isEmpty();
        Alphabet.Card first=list.get(0);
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
