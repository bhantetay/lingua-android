package org.lingua.reader;

import static org.lingua.reader.StudySession.*;

public class StudySessionTest {
    public static void main(String[] args){
        StudySession s=new StudySession();
        assert !s.visible()&&s.style==Style.MATCH&&s.clock(0).equals("25:00");
        s.toggle(100);assert s.status(100)==State.READY;
        s.enable(true,100);
        s.configure(false,4000);s.toggle(2000);
        for(int q=0;q<=4;q++){
            long t=2000+1000*q;
            assert s.fraction(t)==1-q*.25;
            assert s.clock(t).equals("00:0"+(4-q));
        }
        assert s.status(200000)==State.FINISHED&&s.clock(200000).equals("00:00");
        s.toggle(200001);
        assert s.clock(200002).equals("00:04")&&s.nextTick(200002)==999;
        s.toggle(201251);assert s.status(203000)==State.PAUSED&&s.time(203000)==2750;
        s.toggle(204000);s.display=Display.HIDDEN;s.style=Style.GALAXY;
        assert !s.visible()&&s.time(204050)==2700;
        String stored=s.save(2);
        s=StudySession.restore(stored,2,205000);
        assert s.time(205000)==1750&&!s.visible()&&s.style==Style.GALAXY;
        assert StudySession.restore(stored,2,207000).status(207000)==State.FINISHED;
        assert StudySession.restore(stored,3,5000).status(5000)==State.PAUSED;
        s.stop(205500);assert s.time(212000)==1250&&s.status(212000)==State.STOPPED;
        s.reset();assert s.time(212000)==4000;
        s.configure(true,4000);s.toggle(250000);
        for(int q=0;q<=4;q++)assert s.fraction(250000+q*1000)==q*.25;
        assert s.clock(254999).equals("00:04")&&s.nextTick(254999)==1;
        assert s.fraction(255500)==1&&s.clock(3850001).equals("1:00:00");
        s.enable(false,3850500);s.enable(true,4000000);
        assert s.status(4000000)==State.PAUSED&&s.elapsed(4000000)==3600500;
        for(Display d:Display.values())for(Style style:Style.values()){
            s.display=d;s.style=style;
            StudySession copy=StudySession.restore(s.save(4),4,4000000);
            assert copy.display==d&&copy.style==style&&copy.stopwatch&&copy.duration()==4000;
        }
        assert !StudySession.restore("broken",1,0).enabled;
        for(long invalid:new long[]{0,999,86400001L}){
            try{s.configure(false,invalid);throw new AssertionError();}catch(IllegalArgumentException expected){}
        }
    }
}
