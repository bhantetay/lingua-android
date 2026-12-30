package org.lingua.reader;

import java.io.FileInputStream;
import java.time.*;
import java.util.Map;
import static java.lang.Math.*;

public class LibrarySunTest {
    static Map<String,LibrarySun.Point> zones;
    static LibrarySun at(String name,int month,int day,int hour){
        ZonedDateTime now=ZonedDateTime.of(2028,month,day,hour,0,0,0,ZoneId.of(name));
        return new LibrarySun(now,zones.get(name));
    }
    public static void main(String[] args)throws Exception{
        zones=LibrarySun.zones(new FileInputStream("app/src/main/assets/library-zones.txt"));
        assert zones.size()>500;
        for(LibrarySun.Point p:zones.values())assert abs(p.latitude)<=90&&abs(p.longitude)<=180;
        assert zones.get("Asia/Calcutta").longitude==zones.get("Asia/Kolkata").longitude;
        assert abs(zones.get("Asia/Colombo").latitude-6.93)<.01;
        String name="Asia/Colombo";
        LibrarySun dawn=at(name,12,29,7),noon=at(name,12,29,12),afternoon=at(name,12,29,17);
        assert dawn.source<noon.source&&afternoon.source>noon.source;
        assert dawn.slope>.5&&afternoon.slope<-.5;
        assert noon.day==1&&noon.warmth<dawn.warmth;
        assert noon.light(.46f,.25f)>noon.light(.13f,.25f);
        assert dawn.light(.19f,.21f)>dawn.light(.83f,.21f);
        assert afternoon.light(.19f,.21f)<afternoon.light(.83f,.21f);
        assert at(name,12,29,5).day==0&&at(name,12,29,20).day==0;
        assert at("Europe/London",6,21,19).day>at("Europe/London",12,21,19).day+.9;
        assert at("Pacific/Auckland",12,21,19).day>at("Pacific/Auckland",6,21,19).day+.9;
        assert at("+05:45",2,29,12).day==1&&at("UTC",1,1,0).day==0;
        LibrarySun.Point polar=new LibrarySun.Point(80,0);
        assert new LibrarySun(ZonedDateTime.parse("2028-06-21T00:00Z"),polar).day==1;
        assert new LibrarySun(ZonedDateTime.parse("2028-12-21T12:00Z"),polar).day==0;
        ZonedDateTime now=ZonedDateTime.of(2028,3,12,1,59,0,0,ZoneId.of("America/New_York"));
        LibrarySun.Point ny=zones.get(now.getZone().getId());
        assert now.plusMinutes(1).getHour()==3;
        assert abs(new LibrarySun(now,ny).source-new LibrarySun(now.plusMinutes(1),ny).source)<.01;
        float prior=0;
        for(int i=0;i<1440;i++){
            LibrarySun s=new LibrarySun(now.plusMinutes(i),ny);
            assert abs(s.day-prior)<.04;
            prior=s.day;
        }
        OldLibrary room=new OldLibrary(1);
        room.layout(360,750);room.dust(0);room.settle(45,.94f);
        room.sunlight(noon);
        LibrarySun night=at(name,12,29,23);
        room.retime(night);
        assert room.sun.day==1&&room.transitioning()&&room.delay()>0;
        for(int i=0;i<18;i++)room.step(.1f);
        float midway=room.sun.day;
        assert abs(midway-.5f)<.001f&&noon.day==1&&night.day==0;
        room.retime(noon);
        assert room.sun.day==midway;
        for(int i=0;i<38;i++)room.step(.1f);
        assert room.sun.day==1&&!room.transitioning()&&room.delay()==0;
        room.sunbeam(250);assert room.beam==1;
        room.sunbeam(-1);assert room.beam==0;
        room.sunbeam(53);assert abs(room.beam-.53f)<.001f;
        OldLibrary preview=new OldLibrary(2);
        preview.previewLight(false);assert preview.sun.day==1&&!preview.previewNight();
        preview.previewLight(true);assert preview.sun.day==0&&preview.previewNight();
        assert room.sun.day==1&&room.preview==null;
        for(int y=0;y<=100;y++){
            float v=y*.01f;
            assert LibrarySun.beam(-.7f,v)==0&&LibrarySun.beam(.697f,v)==0;
            for(int x=0;x<=200;x++){
                float value=LibrarySun.beam(x*.007f-.7f,v);
                assert value>=0&&value<=1;
            }
        }
        room.lighting(86,false);
        assert room.fire()==0&&abs(room.brightness-.86f)<.001f;
        room.lighting(86,true);
        assert abs(room.fire()-.86f)<.001f;
        room.retime(night);room.finishTransition();
        assert room.sun.day==0&&!room.transitioning()&&room.delay()>0;
        double before=room.seconds();room.step(.12f);
        assert room.size()==0&&room.seconds()>before;
        room.lighting(0,true);assert room.delay()==0&&room.fire()==0;
        room.lighting(180,true);assert room.delay()>0&&room.fire()==1;
        room.lighting(86,false);
        assert room.delay()==0;
        // On a busy page there may be no dust frames. A solar tick still finishes the dissolve.
        room.sunlight(noon);room.clock(night,5000,true);
        room.advanceLight(6800);
        assert abs(room.sun.day-.5f)<.001f;
        room.clock(night,35000,true);
        assert room.sun.day==0&&!room.transitioning();
        room.clock(noon,70000,false);
        assert room.sun.day==1&&!room.transitioning();
        ZonedDateTime local=ZonedDateTime.of(2026,12,29,17,0,0,0,ZoneId.of(name));
        for(int minute=0;minute<=790;minute++){
            room.clock(new LibrarySun(local.plusMinutes(minute),zones.get(name)),80000+minute*60000L,true);
            if(minute>=90)assert room.sun.day==0:minute;
        }
        room.clock(new LibrarySun(local.plusHours(14),zones.get(name)),60000000,true);
        room.advanceLight(60004000);
        assert room.sun.day>0;
        System.out.println("Zone points, seasonal day length, solar arc, daylight saving, polar and fixed-offset clocks passed");
    }
}
