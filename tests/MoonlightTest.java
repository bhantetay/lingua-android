package org.lingua.reader;

import java.time.Instant;
import static java.lang.Math.*;

public class MoonlightTest {
    private static long time(String iso){return Instant.parse(iso+":00Z").toEpochMilli();}
    public static void main(String[] args){
        // US Naval Observatory primary phases, UT, Dec 2026 through Feb 2027.
        String[] dates={"2026-12-09T00:52","2026-12-17T05:42","2026-12-24T01:28","2026-12-30T18:59",
            "2027-01-07T20:24","2027-01-15T20:34","2027-01-22T12:17","2027-01-29T10:55",
            "2027-02-06T15:56","2027-02-14T07:58","2027-02-20T23:23"};
        String[] names={"New moon","First quarter","Full moon","Last quarter"};
        double maxAngle=0;
        for(int i=0;i<dates.length;i++){
            LunarPhase p=LunarPhase.at(time(dates[i]));
            double delta=abs(IEEEremainder(toDegrees(p.angle)-i*90,360));
            maxAngle=max(maxAngle,delta);
            assert delta<.15:dates[i]+" "+delta;
            assert p.name().equals(names[i%4]);
            assert abs(p.lit-new double[]{0,.5,1,.5}[i%4])<.005;
        }
        double angle=0;
        for(int day=0;day<3653;day++){
            LunarPhase p=LunarPhase.at(time(dates[0])+day*86400000L);
            assert p.lit>=0&&p.lit<=1;
            double step=toDegrees((p.angle-angle+2*PI)%(2*PI));
            assert day==0||step>9&&step<16;
            angle=p.angle;
        }
        Moonlight a=new Moonlight(184,false),b=new Moonlight(184,true);
        a.layout(360,750);a.viewport(24,702);a.clearing();
        assert a.u==.7f&&a.v==.24f&&a.radius()==22;
        a.area(0,85,360,700,1,Atmosphere.BOOK);
        a.area(0,24,105,80,2,Atmosphere.TEXT);
        a.area(196,24,360,80,3,Atmosphere.BLOCK);
        a.clearing();
        assert a.radius()<19&&a.clearance(a.u*360,a.v*750)>a.radius();
        assert a.v*750-a.radius()>24&&a.v*750+a.radius()<85;
        // The top of the viewport stays reserved even when the first title is short.
        a.layout(360,750);a.viewport(24,702);
        a.area(0,128,360,702,1,Atmosphere.BLOCK);
        a.area(20,34,96,77,2,Atmosphere.TEXT);
        a.area(198,30,353,82,3,Atmosphere.BLOCK);
        a.area(20,96,104,116,4,Atmosphere.TEXT);
        a.area(247,96,345,116,5,Atmosphere.TEXT);
        a.clearing();
        assert a.v*750+a.radius()+5<128;
        assert a.clearance(a.u*360,a.v*750)>=a.radius()+5;
        b.layout(360,112);b.clearing();assert b.u==.7f&&b.v==.28f;
        a.clock(time(dates[0]));assert a.phase.lit<.005;
        a.follow(false);a.clock(time(dates[0]));assert a.phase.lit==1;
        a.follow(true);a.clock(time(dates[0]));assert a.phase.lit<.005;
        a.clock(time(dates[2]));assert a.phase.lit>.995;
        a.settle(55,1);b.settle(55,1);
        float begin=a.cloud,near=a.nearWater,water=a.water,fog=a.fog;
        int turns=0;
        float[] brightest=new float[a.glints.length];
        for(int i=0;i<6000;i++){
            float sway=a.sway;
            a.step(.17f);b.step(.17f);
            assert a.sway==b.sway&&a.ripple==b.ripple;
            assert abs(a.sway-sway)<.19;
            if(sway*a.sway<0)turns++;
            assert a.warmth>=.85&&a.warmth<=1;
            assert a.fog==b.fog&&a.lift==b.lift&&a.water==b.water&&a.drift==b.drift;
            for(int j=0;j<brightest.length;j++){
                assert a.glints[j]>=0&&a.glints[j]<=1;
                brightest[j]=max(brightest[j],a.glints[j]);
            }
            assert a.veil>=0&&a.veil<=1&&a.ripple>=0&&a.ripple<=1;
        }
        assert a.cloud-begin>3&&turns>30;
        assert a.nearWater-near>2*(a.water-water);
        assert a.water-water>3&&a.fog-fog>4;
        for(float peak:brightest)assert peak>.93f;
        float still=a.sway;near=a.nearWater;water=a.water;fog=a.fog;
        float star=a.glints[0],lift=a.lift;
        a.breeze(0);a.step(1);assert a.delay()==0&&a.sway==still;
        assert a.nearWater==near&&a.water==water&&a.fog==fog&&a.lift==lift&&a.glints[0]==star;
        a.breeze(100);a.settle(55,.25f);assert a.delay()>b.delay();
        a.settle(55,.04f);a.step(2);assert a.delay()==0&&a.sway==still;
        a.settle(0,1);assert a.size()==0;
        System.out.printf("11 lunar phases, max angular offset %.4f degrees, 10 years checked, %d changes in wind direction%n",maxAngle,turns);
    }
}
