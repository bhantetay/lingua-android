package org.lingua.reader;

import java.util.*;

public class ToneFlowTest {
    public static void main(String[] args){
        String phrase="อ่านหนังสือ";
        List<int[]> grouped=Collections.singletonList(new int[]{0,phrase.length()});
        List<Integer> bounds=Arrays.asList(0,"อ่าน".length(),phrase.length());
        List<int[]> pieces=ToneFlow.components(phrase,grouped,bounds,w->true,w->ThaiReading.starter(w)!=null);
        ToneFlow split=new ToneFlow(phrase,pieces,ThaiReading::starter);
        assert split.words.size()==2;
        assert split.words.get(0).text.equals("อ่าน")&&split.words.get(1).text.equals("หนังสือ");
        assert split.words.get(1).start=="อ่าน".length();
        assert ToneFlow.components(phrase,grouped,bounds,w->false,w->true).size()==1;
        assert ToneFlow.components(phrase,grouped,bounds,w->true,w->w.equals("อ่าน")).size()==1;
        assert ToneFlow.components(phrase,grouped,Arrays.asList(0,4),w->true,w->true).size()==1;
        String text="มา หนังสือ! abc";
        ToneFlow f=new ToneFlow(text,Arrays.asList(new int[]{0,2},new int[]{2,3},
            new int[]{3,10},new int[]{10,11},new int[]{12,15}),
            w->w.equals("มา")?ThaiReading.manual("maa:M"):w.equals("หนังสือ")?ThaiReading.manual("nang:R sue:R"):null);
        assert f.words.size()==3;
        assert f.words.get(0).tones[0]==0;
        assert Arrays.equals(f.words.get(1).tones,new int[]{4,4});
        assert f.words.get(2).tones[0]==-1;
        f.begin(100,1,0);
        assert !f.timed&&f.position(100)==0;
        assert f.position(351)>1;
        f.range(360,0,2);
        assert f.timed&&f.position(900)<1;
        f.range(910,3,10);
        assert f.position(1160)==1.5f;
        f.range(1200,0,2);
        assert f.position(1210)>1.5f;
        f.range(1230,12,15);
        assert f.position(1230)==2;
        f.begin(0,.5f,3);
        assert !f.timed&&f.position(500)==1.5f;
        f.range(510,-1,200);
        assert !f.timed;
        f.range(520,3,15);
        assert f.position(3000)>2&&f.position(3000)<3;
        for(int t=0;t<5;t++)for(int j=0;j<=100;j++){
            float y=ToneFlow.height(t,j/100f);
            assert y>=0&&y<=1;
        }
        assert ToneFlow.height(2,0)>ToneFlow.height(2,1);
        assert ToneFlow.height(4,.3f)<ToneFlow.height(4,0);
        for(int left=-1;left<5;left++)for(int right=-1;right<5;right++){
            float end=ToneFlow.contour(-2,left,right,1);
            float next=ToneFlow.contour(left,right,-2,0);
            assert Math.abs(end-next)<.0001f;
            for(int j=0;j<=100;j++){
                float y=ToneFlow.contour(left,right,left,j/100f);
                assert y>=0&&y<=1;
            }
        }
        float dot=.6f;
        for(int i=0;i<20;i++){
            float next=ToneFlow.follow(dot,1.2f,16);
            assert next>=dot&&next<1.2f&&next-dot<.2f;
            dot=next;
        }
        assert dot>1.19f&&ToneFlow.follow(dot,1,16)==dot;
        f.begin(0,.25f,0);
        assert f.position(500)==.5f;
        assert f.position(1000)==1f;
        System.out.println("Tone flow offsets, contours, range timing, fallback and resume passed");
    }
}
