package org.lingua.reader;

import java.util.HashSet;

public final class NightFlightTest {
    public static void main(String[] args){
        HashSet<Integer> starts=new HashSet<>();
        int east=0,west=0;
        for(int seed=0;seed<48;seed++){
            NightFlight owl=new NightFlight(seed*239L);
            int ticks=0;
            while(!owl.flying&&ticks<15500){owl.step(.2f);ticks++;}
            assert owl.flying&&ticks>=450;
            starts.add(ticks);
            if(owl.direction>0)east++;else west++;
            int frames=0,turns=0;
            assert owl.opacity==0;
            while(owl.flying){
                float x=owl.x,y=owl.y,wing=owl.wing;
                owl.step(.05f);
                if(!owl.flying)break;
                float advance=owl.direction*(owl.x-x);
                assert advance>0&&advance<.006f;
                assert owl.y>.20f&&owl.y<.46f&&Math.abs(owl.y-y)<.006f;
                assert owl.opacity>=0&&owl.opacity<=1;
                if(wing*owl.wing<0)turns++;
                frames++;assert frames<=301;
            }
            assert owl.opacity==0&&frames>=198&&turns>4;
            for(int i=0;i<4490;i++){
                owl.step(.2f);assert !owl.flying;
            }
        }
        assert east>12&&west>12&&starts.size()>44;
        Moonlight moon=new Moonlight(61,false,321);
        moon.settle(55,1);moon.sheltered=true;
        for(int i=0;i<18000;i++){moon.step(.2f);assert !moon.owl.flying;}
        moon.sheltered=false;
        for(int i=0;i<16000&&!moon.owlVisible();i++)moon.step(.2f);
        assert moon.owlVisible();
        float x=moon.owl.x;
        moon.breeze(0);moon.step(.2f);assert !moon.owlVisible()&&moon.owl.x==x;
        moon.breeze(100);moon.sheltered=true;moon.step(.2f);
        assert !moon.owlVisible()&&moon.owl.x==x;
        Moonlight preview=new Moonlight(61,true,321);
        preview.settle(55,1);
        for(int i=0;i<18000;i++){preview.step(.2f);assert !preview.owl.flying;}
        System.out.println("48 rare owl flights, variable onset, direction, glides, wing beats and quiet intervals");
    }
}
