package org.lingua.reader;

import java.util.Arrays;

public class MilkyWayTest {
    public static void main(String[] args){
        int[] first=new MilkyWay(53277).render();
        assert first.length==MilkyWay.WIDTH*MilkyWay.HEIGHT;
        assert first.length*4<=5*1024*1024;
        assert Arrays.equals(first,new MilkyWay(53277).render());
        assert !Arrays.equals(first,new MilkyWay(53278).render());
        for(int seed:new int[]{0,1,99,27,53277}){
            int[] image=new MilkyWay(seed).render();
            long core=0,margin=0;
            int nCore=0,nMargin=0,points=0,bright=0;
            for(int i=0;i<image.length;i++){
                int pixel=image[i];
                assert pixel>>>24==255;
                int r=(pixel>>16)&255,g=(pixel>>8)&255,b=pixel&255;
                int luma=(r*3+g*6+b)/10;
                if(luma>110)points++;
                if(luma>190)bright++;
                float x=(i%MilkyWay.WIDTH)/(float)MilkyWay.WIDTH,y=(i/MilkyWay.WIDTH)/(float)MilkyWay.WIDTH;
                float d=Math.abs(.8f*(x-.5f)+.6f*(y-1));
                if(d<.15f){nCore++;core+=luma;}
                if(d>.61f){nMargin++;margin+=luma;}
            }
            assert core/nCore>margin/nMargin+6;
            assert margin/nMargin<18;
            assert points>100&&points<image.length/200;
            assert bright<image.length/3000;
            MilkyWay.developPage(image);
            int peak=0;
            for(int i=0;i<image.length/4;i++){
                int c=image[i];
                assert c>>>24==255;
                assert (c>>16&255)<=70&&(c>>8&255)<=70&&(c&255)<=98;
                peak=Math.max(peak,c&255);
            }
            assert peak>72;
        }
        System.out.println("Galaxy exposure repeatability, memory, dark space and highlight bounds passed");
    }
}
