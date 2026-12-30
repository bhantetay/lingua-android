package org.lingua.reader;

import static java.lang.Math.*;

public class OldLibraryTest {
    private static double linear(int component){
        double x=(component&255)/255d;
        return x<=.04045?x/12.92:pow((x+.055)/1.055,2.4);
    }
    private static double luminance(int rgb){
        return .2126*linear(rgb>>16)+.7152*linear(rgb>>8)+.0722*linear(rgb);
    }
    private static void light(boolean wide){
        Lamplight scene=new Lamplight(wide);
        int[] pixels=scene.render();
        assert pixels.length==scene.width*scene.height;
        // The top row of spines should still read as a shelf before any light is added.
        int lo=255,hi=0;
        for(int i=scene.width*scene.height/3;i<scene.width*scene.height/3+scene.width;i++){
            int red=(pixels[i]>>>16)&255;lo=min(lo,red);hi=max(hi,red);
        }
        assert hi-lo>=23:hi-lo;
        double peak=0;
        for(int rgb:pixels){
            assert (rgb>>>24)==255;
            peak=max(peak,luminance(rgb));
        }
        assert (luminance(Design.DARK_MUTED)+.05)/(peak+.05)>=4.5:peak;
        assert Lamplight.light(.8f,.25f)>Lamplight.light(.2f,.25f);
    }
    private static void flicker(){
        double cross=0,powerA=0,powerB=0;
        for(int i=0;i<1200;i++){
            double t=i*.12;
            float a=Lamplight.heat(t,false),b=Lamplight.heat(t,true);
            assert abs(a)<=1&&abs(b)<=1&&abs(Lamplight.lean(t,false))<=1;
            assert abs(a-Lamplight.heat(t+.12,false))<.5;
            assert abs(b-Lamplight.heat(t+.12,true))<.5;
            cross+=a*b;powerA+=a*a;powerB+=b*b;
        }
        assert min(powerA,powerB)>80&&abs(cross/sqrt(powerA*powerB))<.2;
    }
    private static OldLibrary shelf(int seed){
        OldLibrary s=new OldLibrary(seed);
        s.layout(360,750);s.viewport(24,720);
        s.area(20,111,172,327,1,Atmosphere.BOOK);
        s.area(20,337,165,356,2,Atmosphere.TEXT);
        s.settle(45,.94f);
        return s;
    }
    public static void main(String[] args){
        flicker();
        light(false);light(true);
        int visible=0;
        for(int seed=0;seed<32;seed++){
            OldLibrary s=shelf(seed);
            boolean lit=false;
            for(int frame=0;frame<160;frame++){
                s.step(.05f);
                for(int i=0;i<s.size();i++){
                    OldLibrary.Mote p=s.mote(i);
                    assert p.alpha>=0&&p.alpha<=1&&p.x>=0&&p.y>=0&&p.x<=360&&p.y<=750;
                    if(p.alpha>0)assert s.clearance(p.x,p.y)>p.radius;
                    if(p.alpha>.10f)lit=true;
                }
            }
            if(lit)visible++;
        }
        assert visible>=30:visible;
        OldLibrary s=shelf(8),t=shelf(8);
        assert s.size()>30&&s.size()<100;
        s.step(900);t.step(.14f);
        int blown=0,still=0;
        for(int i=0;i<s.size();i++)assert s.mote(i).u==t.mote(i).u;
        s.disturb(0,384,360,758,-350,true);
        for(int i=0;i<s.size();i++){
            OldLibrary.Mote p=s.mote(i);
            if(abs(p.y-400)<80){assert p.windY<0;blown++;}
            if(abs(p.y-400)>100){assert p.windY==0;still++;}
        }
        assert still>blown&&blown>0;
        for(int j=0;j<15;j++)s.disturb(0,0,360,750,180,false);
        for(int i=0;i<s.size();i++)assert s.mote(i).windY<=24;
        for(int j=0;j<80;j++)s.step(.05f);
        for(int i=0;i<s.size();i++)assert abs(s.mote(i).windY)<.01;
        s.turnPage(1);t.turnPage(-1);
        for(int i=0;i<s.size();i++)assert s.mote(i).windX<0&&t.mote(i).windX>0;
        float u=s.mote(0).u,v=s.mote(0).v;
        s.layout(750,360);s.settle(45,.94f);
        assert s.mote(0).x==u*750&&s.mote(0).y==v*360;
        s.settle(45,.25f);
        for(int i=0;i<260;i++)s.step(.1f);
        assert s.delay()==0;
        s.turnPage(1);assert s.delay()>0;
        s.settle(45,.04f);assert s.delay()==0;
        s.dust(0);s.settle(100,.94f);assert s.delay()==0&&s.size()==0;
        s.dust(100);s.settle(100,.94f);assert s.size()>t.size();
        s.layout(3000,4000);s.settle(100,.94f);assert s.size()<=140;
        s.settle(0,1);assert s.delay()==0;
        System.out.println("Old Library light, contrast, drift, occlusion, gestures and quiet reading passed ("+visible+"/32)");
    }
}
