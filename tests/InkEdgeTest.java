package org.lingua.reader;

import static org.lingua.reader.Fireflies.*;
import static java.lang.Math.*;

public class InkEdgeTest {
    public static void main(String[] args){
        // Model an ascender, a lower letter, whitespace and a mark above a glyph.
        int[] pixels=new int[80*28];
        for(int x=0;x<80;x++){
            int first=x<10?5:x<20?15:x<50?28:x<63?12:8;
            for(int y=first;y<25;y++)pixels[y*80+x]=0xffddebff;
        }
        pixels[80*2+54]=0xffffffff;
        InkEdge edge=new InkEdge(pixels,80,28,.5f);
        assert edge.height(27.1f)==1;
        assert edge.height(6.9f)==2.5f; // Leave room for the taller neighbour.
        assert edge.height(7.5f)==7.5f;
        assert Float.isNaN(edge.seat(15,11,21));
        assert Float.isNaN(new InkEdge(new int[6],3,2,1).seat(1,0,3));
        int seated=0,air=0,marked=0,lower=0;
        for(int seed=0;seed<140;seed++){
            Fireflies s=new Fireflies(seed);
            s.layout(160,200);s.area(18,60,60,74,42,TEXT);
            s.ink(0,edge,19,60);s.settle(90,1);
            for(int i=0;i<s.size();i++){
                Fly fly=s.get(i);
                if(fly.perched()){
                    int column=(int)((fly.contactX()-19)*2);
                    int row=round((fly.contactY()-60)*2);
                    assert pixels[80*row+column]!=0;
                    if(row==2)marked++;
                    if(row==15)lower++;
                    seated++;
                }else air++;
                fly.wait=100;
            }
            float x=s.get(0).x,y=s.get(0).y,maxMove=0;
            for(int i=0;i<80;i++){
                s.step(.04f);
                Fly f=s.get(0);
                maxMove=max(maxMove,(float)hypot(f.x-x,f.y-y));
                if(f.perched()){
                    assert hypot(f.x-f.toX,f.y-f.toY)<.5;
                    assert abs(f.contactY()-60-edge.height(f.contactX()-19))<.01;
                    assert s.clearance(f.x,f.y)>1.99;
                }
            }
            assert maxMove>.08:seed;
        }
        assert seated>20&&air>20&&marked>0&&lower>0;
        System.out.println("Ink contacts "+seated+", raised marks "+marked+", lower strokes "+lower+", hovering "+air);
    }
}
