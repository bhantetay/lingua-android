package org.lingua.reader;

import static org.lingua.reader.Fireflies.*;
import static java.lang.Math.*;

public class FireflyTabsTest {
    private static void shelf(Fireflies swarm,int direction,float focus){
        swarm.layout(360,752);
        swarm.viewport(22,732);
        swarm.area(20,70,138,252,77,BOOK);
        swarm.area(144,90,330,114,78,TEXT);
        swarm.area(0,672,360,732,0,BLOCK);
        swarm.settle(100,focus,direction);
    }
    public static void main(String[] args){
        boolean[] first=new boolean[LIMIT];
        for(int seed=0;seed<140;seed++){
            Fireflies swarm=new Fireflies(seed);
            shelf(swarm,0,1);
            Fly[] original=new Fly[LIMIT];
            for(int i=0;i<LIMIT;i++){
                original[i]=swarm.get(i);
                assert !original[i].arriving;
            }
            for(int direction:new int[]{1,-1,1,-1}){
                shelf(swarm,direction,direction>0?.45f:.94f);
                float early=5,late=0;
                int leader=-1;
                for(int i=0;i<swarm.size();i++){
                    Fly f=swarm.get(i);
                    assert f==original[i]&&f.arriving&&f.flying()&&f.perch==0;
                    assert direction>0?f.x<0:f.x>swarm.width;
                    assert swarm.clearance(f.toX,f.toY)>=5;
                    assert f.elapsed<=0&&f.elapsed>-2.5f;
                    if(-f.elapsed<early){early=-f.elapsed;leader=i;}
                    late=max(late,-f.elapsed);
                }
                assert leader>=0&&early<.12f&&late-early>.75f;
                first[leader]=true;
                for(int tick=0;tick<18;tick++){
                    swarm.step(.033f);
                    for(int i=0;i<swarm.size();i++){
                        Fly f=swarm.get(i);
                        float x=f.x;
                        if(f.elapsed<0)assert f.x==f.fromX;
                        if(f.arriving&&f.elapsed>=0)assert direction*(x-f.fromX)>=0;
                    }
                }
                Fly lead=swarm.get(leader);
                assert direction*(lead.x-lead.fromX)>2;
                float elapsed=lead.elapsed;
                shelf(swarm,0,direction>0?.45f:.94f);
                assert lead.elapsed==elapsed; // Measuring again never restarts a crossing.
            }
            for(int tick=0;tick<180;tick++)swarm.step(.04f);
            for(int i=0;i<swarm.size();i++)assert !swarm.get(i).arriving;
            shelf(swarm,1,.75f);swarm.finishArrivals();
            for(int i=0;i<swarm.size();i++){
                Fly f=swarm.get(i);assert !f.arriving&&!f.flying()&&f.x==f.toX;
            }
            shelf(swarm,-1,.95f);swarm.layout(750,360);
            for(int i=0;i<swarm.size();i++)assert !swarm.get(i).arriving;
            swarm.area(0,0,750,360,0,BLOCK);
            swarm.settle(100,1,1);
            assert swarm.size()==0;
        }
        int leaders=0;
        for(boolean led:first)if(led)leaders++;
        assert leaders>=4;
        System.out.println("140 groups, both directions, rapid reversals, "+leaders+" different leaders");
    }
}
