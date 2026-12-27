package org.lingua.reader;

import java.util.*;

public class ToneTimelineTest {
    public static void main(String[] args){
        ToneFlow flow=new ToneFlow("x aa bb cc",Arrays.asList(new int[]{0,1},new int[]{2,4},
                new int[]{5,7},new int[]{8,10}),w->ThaiReading.manual("maa:M"));
        VoicePitch empty=new VoicePitch(16000,2,1);
        for(boolean rotated:new boolean[]{false,true}){
            List<int[]> ranges=new ArrayList<>();
            for(int[] r:new int[][]{{0,2,0},{3,5,3200},{3,5,3500},{0,2,10},{6,8,12800}})
                ranges.add(rotated?new int[]{r[2],r[0],r[1]}:r);
            ToneTimeline t=new ToneTimeline(flow,2,10,16000,16000,ranges,empty);
            assert t.marked;
            assert t.millis(-1)==0&&t.millis(5)==1000;
            assert Math.abs(t.millis(2)-200)<1&&Math.abs(t.millis(3)-800)<1;
            for(int i=0;i<300;i++){
                float expected=1+i/100f;
                assert Math.abs(t.position(t.millis(expected))-expected)<.002f;
            }
            assert t.position(0)==1&&t.position(100)==1.5f;
            assert t.position(200)==2&&t.position(500)==2.5f;
            assert t.position(800)==3&&t.position(1100)<4;
            float last=0;
            for(int i=0;i<=1000;i++){
                float p=t.position(i);
                assert p>=last&&p-last<.01f||i==0;
                last=p;
            }
        }
        byte[] pcm=new byte[32000];
        for(int i=0;i<16000;i++){
            if(i>4000&&i<12000)continue;
            int v=(int)(14000*Math.sin(2*Math.PI*(i<4000?155:255)*i/16000));
            pcm[2*i]=(byte)v;pcm[2*i+1]=(byte)(v>>8);
        }
        VoicePitch voice=new VoicePitch(16000,2,1);
        voice.append(pcm);voice.finish();
        assert voice.marker(voice.cursor(105))>0;
        assert voice.marker(voice.cursor(500))<0;
        assert voice.marker(voice.cursor(850))>voice.marker(voice.cursor(105));
        for(int i=1;i<990;i++)
            assert Math.abs(Math.abs(voice.marker(voice.cursor(i)))-Math.abs(voice.marker(voice.cursor(i-1))))<.04f;
        ToneTimeline missing=new ToneTimeline(flow,2,10,16000,16000,Collections.emptyList(),voice);
        assert !missing.marked&&missing.position(400)==missing.position(600);
        assert missing.position(995)>3.8f;
        ToneTimeline single=new ToneTimeline(flow,2,4,16000,16000,Collections.emptyList(),voice);
        assert single.cut(0,2,16000,voice)==0;
        assert single.cut(2,2,16000,voice)==16000;
        for(int n=2;n<=7;n++){
            int priorCut=0;
            for(int i=1;i<=n;i++){
                int cut=single.cut(i,n,16000,voice);
                assert cut>priorCut&&cut<=16000;
                priorCut=cut;
            }
        }
        ToneTimeline silent=new ToneTimeline(flow,5,7,16000,16000,Collections.emptyList(),empty);
        assert Math.abs(silent.cut(1,2,16000,empty)-8000)<3;
        ToneTimeline.Clock clock=new ToneTimeline.Clock();
        float prior=0;
        for(int i=0;i<=500;i+=8){
            float time=clock.read(100+i,(i/20)*20);
            assert time>=prior&&Math.abs(i-time)<26;
            prior=time;
        }
        assert clock.read(650,500)<=524;
        clock.reset();assert clock.read(9000,500)==500;
        clock.reset();assert clock.read(100,10,.25f)==10;
        assert clock.read(120,10,.25f)<=15;
        assert clock.read(200,10,.25f)<=16;
        System.out.println("Playback timing, rotated ranges, pause gaps and marker continuity passed");
    }
}
