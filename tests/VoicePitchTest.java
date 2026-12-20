package org.lingua.reader;
import java.util.*;
public class VoicePitchTest {
    public static void main(String[] args){
        for(int rate:new int[]{16000,22050,24000,44100,48000})
        for(int frequency:new int[]{0,100,175,260,340}){
            VoicePitch p=new VoicePitch(rate,2,1);
            byte[] audio=new byte[rate*2];
            for(int i=0;i<rate;i++){
                int v=(int)(16000*Math.sin(2*Math.PI*i*frequency/rate));
                audio[i*2]=(byte)v;audio[i*2+1]=(byte)(v>>8);
            }
            for(int i=0;i<audio.length;i+=213)p.append(Arrays.copyOfRange(audio,i,Math.min(i+213,audio.length)));
            assert p.voiced==(frequency!=0);
            assert Math.abs(p.sample(p.index(500))-frequency)<=frequency*.05;
            assert p.sample(-1)==0&&p.sample(p.count)==0;
        }
        System.out.println("Synthetic pitch, silence and PCM chunk boundaries passed");
    }
}
