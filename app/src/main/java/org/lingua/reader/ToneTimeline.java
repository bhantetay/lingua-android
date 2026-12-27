package org.lingua.reader;

import java.util.List;

/** Piecewise interpolation between actual sample offsets. Never advance through a long rest. */
final class ToneTimeline {
    private final float[] times;
    private final int first;
    private final float duration;
    final boolean marked;
    private float[] elapsed;
    private float interval;
    private float speakingTime(float ms){
        if(elapsed==null)return ms;
        float p=Math.max(0,ms/interval);
        int i=Math.min(elapsed.length-2,(int)p);
        return elapsed[i]+(elapsed[i+1]-elapsed[i])*(p-i);
    }
    ToneTimeline(ToneFlow flow,int start,int end,int samples,int rate,List<int[]> marks,VoicePitch pitch){
        int a=0,b=flow.words.size();
        while(a<b&&flow.words.get(a).end<=start)a++;
        while(b>a&&flow.words.get(b-1).start>=end)b--;
        first=a;
        int n=b-a;
        times=new float[n+1];
        duration=samples*1000f/rate;times[n]=duration;
        if(n==0){marked=false;return;}
        int previous=0;
        boolean anchored=false;
        // FileSynthesisCallback on some Android releases passes (frame,start,end)
        // instead of (start,end,frame). Detect the layout across the entire clip.
        int order=0;
        for(int[] raw:marks){
            if(raw[0]>=0&&raw[1]>raw[0]&&raw[1]<=end-start)order++;
            if(raw[1]>=0&&raw[2]>raw[1]&&raw[2]<=end-start)order--;
        }
        for(int[] raw:marks){
            int[] mark=order<0?new int[]{start+raw[1],start+raw[2],raw[0]}:
                                new int[]{start+raw[0],start+raw[1],raw[2]};
            if(mark[0]<start||mark[1]<=mark[0]||mark[1]>end||mark[2]<0||mark[2]>=samples)continue;
            int i=previous;
            while(i<n&&flow.words.get(a+i).end<=mark[0])i++;
            if(i>=n||flow.words.get(a+i).start>=mark[1]||mark[0]<flow.words.get(a+i).start&&i==previous&&anchored)continue;
            float t=mark[2]*1000f/rate;
            if(i==previous){
                if(i==0&&!anchored){times[0]=t;anchored=true;}
                continue;
            }
            if(t-times[previous]<12*(i-previous))continue;
            times[i]=t;
            fill(flow,previous,i);previous=i;
        }
        marked=previous>0;
        fill(flow,previous,n);
        // Exclude leading/trailing silence without cutting off unvoiced consonants.
        if(pitch.voiced){
            int lo=0,hi=pitch.count-1;
            while(lo<hi&&pitch.sample(lo)==0)lo++;
            while(hi>lo&&pitch.sample(hi)==0)hi--;
            float step=1000f*pitch.stride*pitch.step/rate;
            times[0]=Math.max(times[0],Math.min(times[1]-35,(lo+2)*step-80));
            times[n]=Math.min(times[n],Math.max(times[n-1]+35,(hi+2)*step+85));
            // Give the first and last consonants room. Hold between voiced islands.
            interval=step;elapsed=new float[pitch.count+6];
            int last=-1;
            for(int i=0;i<pitch.count;i++)if(pitch.point(i)>0){
                if(last>=0&&i-last>26)
                    for(int k=last+10;k<i-5;k++)elapsed[k]=1;
                last=i;
            }
            for(int i=1;i<elapsed.length;i++)
                elapsed[i]=elapsed[i-1]+(elapsed[i]==0?step:0);
            for(int i=0;i<=n;i++)times[i]=speakingTime(times[i]);
            if(!marked)fill(flow,0,n);
        }
    }
    private void fill(ToneFlow flow,int left,int right){
        float total=0;
        for(int i=left;i<right;i++){
            ToneFlow.Word w=flow.words.get(first+i);
            if(i>left)times[i]=total;
            total+=w.tones[0]<0?Math.min(3,1+w.text.length()*.12f):w.tones.length;
        }
        for(int i=left+1;i<right;i++)times[i]=times[left]+times[i]/total*(times[right]-times[left]);
    }
    float position(float ms){
        if(times.length==1)return 0;
        ms=speakingTime(ms);
        int lo=0,hi=times.length-1;
        while(hi-lo>1){
            int mid=(lo+hi)/2;
            if(times[mid]<=ms)lo=mid;else hi=mid;
        }
        return first+lo+Math.max(0,Math.min(.999f,(ms-times[lo])/Math.max(1,times[hi]-times[lo])));
    }
    // Invert the same clock used for the moving playhead, including quiet intervals.
    float millis(float word){
        if(word<=first)return 0;
        if(word>=first+times.length-1)return duration;
        float lo=0,hi=duration;
        for(int step=0;step<20;step++){
            float mid=(lo+hi)*.5f;
            if(position(mid)<word)lo=mid;else hi=mid;
        }
        return hi;
    }
    // When the engine supplies only word boundaries, syllable cuts are estimates.
    // Prefer a short voiceless interval near each cut to avoid clipping voiced vowels.
    int cut(int part,int count,int frames,VoicePitch pitch){
        if(part<=0)return 0;
        if(part>=count)return frames;
        float center=millis(first+part/(float)count);
        int unit=pitch.step*pitch.stride;
        int target=Math.round(center*frames/duration);
        int radius=Math.min(frames/(count*5),unit*7);
        int near=pitch.index(Math.round(center));
        for(int distance=0;distance*unit<=radius;distance++){
            for(int direction=-1;direction<=1;direction+=2){
                int i=near+distance*direction;
                if(i>0&&i+1<pitch.count&&pitch.sample(i)==0&&pitch.sample(i+1)==0)
                    return Math.min(frames-1,(i+2)*unit);
            }
        }
        return Math.min(frames-1,Math.max(1,target));
    }
    // AudioTrack heads often advance in bursts. Bridge one mixer period, then hold on stalls.
    static final class Clock {
        private long last;
        private float time;
        float read(long now,float head){return read(now,head,1f);}
        float read(long now,float head,float speed){
            if(last==0||Math.abs(head-time)>75)time=head;
            else if(head>0){
                float expected=time+Math.max(0,now-last)*speed;
                time=Math.max(time,Math.min(head+24*speed,expected+.18f*(head-expected)));
            }
            last=now;
            return time;
        }
        void reset(){last=0;}
    }
}
