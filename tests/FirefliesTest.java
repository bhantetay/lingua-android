package org.lingua.reader;

import static org.lingua.reader.Fireflies.*;

public class FirefliesTest {
    static void layout(Fireflies s,long id,int y,int intensity){
        s.layout(360,540);
        s.area(20,y,172,y+216,id,BOOK);
        s.area(124,y,172,y+48,0,BLOCK);
        s.area(20,y+222,172,y+296,0,BLOCK);
        s.area(202,360,334,386,17,TEXT,300);
        s.settle(intensity,1);
    }
    public static void main(String[] args){
        int flights=0,labels=0,top=0,left=0,right=0,first=0,bumped=0,held=0;
        int[] sides=new int[4];
        for(long seed=1;seed<=180;seed++){
            Fireflies a=new Fireflies(seed),b=new Fireflies(seed);
            layout(a,1,34,45);layout(b,1,34,45);
            assert a.size()==5;
            if(a.get(0).perch!=0)first++;
            for(int i=0;i<1800;i++){
                a.step(1/30f);b.step(1/30f);
                for(int j=0;j<a.size();j++){
                    Fly f=a.get(j),t=b.get(j);
                    assert f.x==t.x&&f.y==t.y&&f.shine==t.shine;
                    assert Float.isFinite(f.x)&&Float.isFinite(f.y)&&f.shine>0;
                    assert f.colour(GREEN)>=3&&f.colour(AMBER)<3&&f.colour(MIX)==f.hue;
                    if(f.flying())flights++;
                    else if(f.perch!=0){
                        assert a.clearance(f.x,f.y)>1.99f;
                        if(f.perch==17){labels++;continue;}
                        sides[f.side]++;
                        if(f.side==0){
                            top++;
                            if(f.x<49)left++;
                            if(f.x>142)right++;
                        }
                    }
                }
            }
            Fly f=a.get(0);
            float x=f.x,y=f.y;
            a.disturb(0,0,360,540,-16,false);
            if(f.bumpUntil>0){
                bumped++;assert f.toY<=Math.max(y,4);
                float dest=f.toY;a.disturb(0,0,360,540,-16,false);assert f.toY==dest;
            }else held++;
            a.step(120);
            assert Math.hypot(x-f.x,y-f.y)<10;
            layout(a,2,10,100);
            assert a.size()==8;
            for(int j=0;j<a.size();j++)assert a.get(j).perch!=1;
        }
        assert first>10&&first<140;
        assert flights>0&&labels>0&&top>0&&left>0&&right>0&&bumped>0&&held>0;
        for(int n:sides)assert n>0;
        Fireflies s=new Fireflies(7);
        s.layout(390,460);s.area(0,0,390,460,0,BLOCK);s.settle(45,1);assert s.size()==0;
        s.layout(390,460);s.settle(45,1);
        float x=s.get(0).x,y=s.get(0).y;
        s.disturb(0,y+1,390,460,-20,true);
        assert s.get(0).x==x&&s.get(0).y==y&&s.get(0).bumpUntil==0;
        Fly wing=s.get(0);
        wing.wings=0;
        float folded=wing.wingSpan(10);
        wing.wings=1;
        assert folded>0&&folded<wing.wingSpan(10)&&wing.wingSpan(10)<5.7f;
        assert wing.wingSpan(1)==0;
        for(float gap=1.4f;gap<8;gap+=.05f)assert wing.wingSpan(gap)<gap;
        s.settle(0,1);assert s.size()==0;
        s.layout(20,20);s.settle(45,1);assert s.size()==0;
        System.out.println("180 seeds · first landed "+first+" · outer left/right resting frames "+left+"/"+right+" · scroll reactions "+bumped+" · unaffected "+held);
    }
}
