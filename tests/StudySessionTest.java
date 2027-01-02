package org.lingua.reader;

import static org.lingua.reader.StudySession.*;

public class StudySessionTest {
    public static void main(String[] args){
        StudySession legacy=StudySession.restore("7|true|false|BOTH|HOURGLASS|60000|9000|1000|RUNNING|true|false|false|true|48|false|-1",7,3000);
        assert legacy.style==Style.MATCH&&legacy.display==Display.BOTH&&legacy.volume==48;
        assert !legacy.playInSilent;
        legacy.playInSilent=true;
        assert StudySession.restore(legacy.save(7),7,3000).playInSilent;
        assert legacy.time(3000)==49000&&legacy.background&&legacy.status(3000)==State.RUNNING;
        for(boolean watch:new boolean[]{true,false}){
            StudySession a=StudySession.restore("7|true|"+watch+"|BOTH|MOON|10000|0|0|RUNNING",7,100);
            assert !a.background&&a.leave(1500)&&!a.leave(1600);
            String away=a.save(7);
            assert !StudySession.restore(away,8,0).enter(90000);
            a=StudySession.restore(away,7,90000);
            assert a.elapsed(90000)==1500&&a.enter(90000)&&!a.enter(90100);
            assert a.elapsed(90700)==2200;
            a.toggle(90800);assert !a.leave(91000)&&!a.enter(92000);
            a.background=true;a.toggle(93000);assert !a.leave(94000);
            a=StudySession.restore(a.save(7),7,96000);
            assert a.background&&a.elapsed(96000)==5300;
        }
        for(boolean watch:new boolean[]{true,false}){
            StudySession a=new StudySession();
            a.enable(true,0);a.configure(watch,2000);a.toggle(5000);
            assert !a.beginEnding(6999,true);
            assert a.untilGoal(6999)==1;
            a.display=Display.BOTH;assert a.beginEnding(9200,true);
            assert a.endingAge(9200,Style.CANDLE)==0&&a.endingAge(10400,Style.CANDLE)==1200&&!a.beginEnding(10400,true);
            assert a.endingAge(16100,Style.CANDLE)==-1;
            assert !StudySession.restore(a.save(9),9,12000).beginEnding(12000,true);
            assert a.time(12000)==(watch?7000:0);
            a.reset();a.toggle(15000);
            assert a.beginEnding(17000,false)&&a.endingAge(17000,Style.LINE)==-1;
        }
        StudySession hidden=new StudySession();
        hidden.enable(true,0);hidden.display=Display.HIDDEN;hidden.configure(false,1000);hidden.toggle(0);
        assert hidden.beginEnding(1000,true)&&!hidden.beginEnding(1100,true);
        assert hidden.endingAge(1100,Style.MOON)==-1;
        hidden.reset();assert hidden.untilGoal(1500)==-1;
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
