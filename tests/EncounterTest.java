package org.lingua.reader;

public class EncounterTest {
    public static void main(String[] args){
        Encounter timer=new Encounter(34,5,Encounter.Window.DUET);
        assert Encounter.Window.DUET.percent(100)==12;
        assert Encounter.Window.OWL.percent(100)==5&&Encounter.Window.OWL.percent(1)==5;
        java.util.Random trials=new java.util.Random(91238);
        int early=0,late=0;
        for(int i=0;i<100000;i++){
            float at=Encounter.Window.OWL.waitTime(trials);
            assert at>=90&&at<=3090;
            if(at<120)early++;
            if(at>2500)late++;
        }
        assert early>4800&&early<5200&&late>17000;
        System.out.println("Early owl encounters "+early+" / 100000");
        assert Encounter.Window.PAIR.percent(100)==8;
        assert Encounter.Window.EDDY.percent(100)==25;
        assert Encounter.Window.METEOR.percent(1)==0;
        assert Encounter.Window.METEOR.percent(45)==32;
        assert Encounter.Window.METEOR.percent(100)==100;
        for(int i=0;i<2000;i++)assert !timer.starts(1,false);
        int first=0;
        while(!timer.starts(1,true))assert ++first<466;
        assert first>=74&&timer.active();
        assert timer.pulse(0,3)==0;
        timer.starts(1.5f,true);
        assert timer.pulse(0,3)==1&&timer.pulse(1.6f,2)==0;
        timer.starts(.2f,false);assert !timer.active();
        for(int i=0;i<239;i++)assert !timer.starts(1,true);

        Fireflies f=new Fireflies(12);
        OldLibrary room=new OldLibrary(897);
        Starlight sky=new Starlight(398,132);
        Atmosphere[] scenes={f,room,sky};
        for(Atmosphere a:scenes){
            a.layout(360,750);a.viewport(24,690);a.settle(100,.94f);
            assert a.openShelf(.94f)&&!a.openShelf(.45f);
        }
        for(int i=0;i<f.size();i++){
            Fireflies.Fly fly=f.get(i);
            fly.duration=fly.elapsed=0;fly.wait=9999;
            fly.toX=fly.x=42+30*i;fly.toY=fly.y=256;
        }
        boolean lights=false,stars=false,dust=false;
        for(int i=0;i<9600;i++){
            for(Atmosphere a:scenes)a.step(.05f);
            lights|=f.duet.active();stars|=sky.pair.active();dust|=room.eddy.active();
            if(i<1180)assert !lights&&!stars&&!dust;
        }
        assert lights&&stars&&dust:lights+" "+stars+" "+dust;
        for(Atmosphere a:scenes){
            a.sheltered=true;
            assert !a.openShelf(.94f);
            for(int i=0;i<1500;i++)a.step(.1f);
        }
        assert !sky.pair.active()&&!room.eddy.active()&&!f.duet.active();
        System.out.println("Independent encounters, cooldown, pulse shape and shelter passed");
    }
}
