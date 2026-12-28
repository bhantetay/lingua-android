package org.lingua.reader;

import static java.lang.Math.*;

public class GalaxyTest {
    private static void open(Galaxy sky,int level,float focus){
        sky.layout(360,760);sky.viewport(24,720);sky.settle(level,focus);
    }
    public static void main(String[] args){
        Galaxy sky=new Galaxy(53277),copy=new Galaxy(53277);
        open(sky,45,1);open(copy,45,1);
        int count=sky.size();
        assert count>100&&count<360;
        int far=0,near=0,changed=0;
        for(int i=0;i<count;i++){
            Galaxy.Star s=sky.star(i);
            assert s.x==copy.star(i).x&&s.y==copy.star(i).y;
        }
        sky.disturb(0,24,360,720,-92,false);
        sky.step(.05f);
        for(int i=0;i<count;i++){
            Galaxy.Star s=sky.star(i),base=copy.star(i);
            if(s.depth==0){assert s.x==base.x&&s.y==base.y;far++;}
            else{assert s.y<base.y&&base.y-s.y<4;near++;}
        }
        assert far>near*3&&near>20;
        for(int step=0;step<300;step++){
            sky.step(.1f);
            for(int i=0;i<count;i++){
                Galaxy.Star star=sky.star(i);
                assert star.breath>=.939f&&star.breath<=1.061f;
                assert star.shine>=0&&star.shine<=1;
                if(Math.abs(star.breath-1)>.03f)changed++;
            }
        }
        assert changed>300&&sky.meteorAge<0;
        sky.meteorIn=0;sky.step(.12f);
        assert sky.meteorAge>=0;
        // Cover the centre of the trajectory before another frame.
        float x=sky.mx+.5f*sky.dx,y=sky.my+.5f*sky.dy;
        sky.layout(360,760);sky.area(x-5,y-6,x+5,y+6,17,Atmosphere.TEXT);sky.settle(45,1);
        assert sky.meteorAge<0;
        open(sky,45,.25f);
        assert sky.size()<count;
        sky.meteorIn=0;
        for(int i=0;i<300;i++)sky.step(.1f);
        assert sky.delay()==0&&sky.meteorAge<0;
        float pos=sky.star(0).x;
        sky.step(120);assert sky.star(0).x==pos;
        sky.disturb(0,24,360,720,23,false);assert sky.delay()>0;
        sky.layout(360,760);sky.area(0,0,360,760,18,Atmosphere.BLOCK);sky.settle(100,1);
        for(int i=0;i<sky.size();i++)assert sky.star(i).shine==0;
        sky.meteorIn=0;sky.step(.08f);assert sky.meteorAge<0;
        open(sky,100,1);assert sky.size()>count;
        open(sky,0,1);assert sky.size()==0&&sky.delay()==0;
        System.out.println("Galaxy depth, stable pattern, local pulses, quiet reading and interrupted meteor passed");
    }
}
