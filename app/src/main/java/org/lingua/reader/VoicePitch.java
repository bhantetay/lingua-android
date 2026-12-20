package org.lingua.reader;

/** Streaming normalized autocorrelation. Only the last window and pitch history are retained. */
final class VoicePitch {
    final int stride,step;
    private final int channels,bytes;
    private final float[] window;
    private final byte[] partial;
    private final float[] hz=new float[36000];
    private int filled,used,phase;
    private float sum;
    volatile int count;
    volatile boolean voiced;
    final int rate;
    VoicePitch(int rate,int bytes,int channels){
        this.rate=rate;this.bytes=bytes;this.channels=channels;
        stride=Math.max(1,Math.round(rate/6000f));
        step=Math.round(rate/(100f*stride));
        window=new float[step*4];partial=new byte[bytes*channels];
    }
    void append(byte[] buffer){
        for(byte value:buffer){
            partial[used++]=value;
            if(used<partial.length)continue;
            used=0;
            for(int c=0;c<channels;c++){
                int j=c*bytes;
                if(bytes==1)sum+=((partial[j]&255)-128)/128f;
                else if(bytes==2)sum+=((partial[j]&255)+(partial[j+1]<<8))/32768f;
                else sum+=Float.intBitsToFloat((partial[j]&255)|((partial[j+1]&255)<<8)|((partial[j+2]&255)<<16)|(partial[j+3]<<24));
            }
            if(++phase<stride)continue;
            window[filled++]=sum/(stride*channels);sum=0;phase=0;
            if(filled==window.length){
                float pitch=estimate();
                if(count>=hz.length)return;
                hz[count]=pitch;
                count++;
                if(pitch>0)voiced=true;
                filled-=step;System.arraycopy(window,step,window,0,filled);
            }
        }
    }
    private float estimate(){
        float energy=0;
        for(float sample:window)energy+=sample*sample;
        if(energy<window.length*.000008f)return 0;
        float prev=-1,best=.65f;
        int period=0;
        for(int lag=rate/(stride*450);lag<=rate/(stride*65);lag++){
            float dot=0,power=0;
            for(int i=lag;i<window.length;i++){
                float a=window[i],b=window[i-lag];
                dot+=a*b;power+=a*a+b*b;
            }
            float score=2*dot/(power+1e-10f);
            if(score<prev&&best>.84f)break;
            if(score>best){period=lag;best=score;}
            prev=score;
        }
        return period==0?0:rate/(float)(stride*period);
    }
    int index(long ms){return Math.round(ms*rate/(1000f*stride*step))-2;}
    float sample(int i){
        int n=count;
        if(i<0||i>=n)return 0;
        float mid=hz[i];
        if(i==0||i+1>=n)return mid;
        float a=hz[i-1],b=hz[i+1];
        return Math.max(Math.min(a,b),Math.min(mid,Math.max(a,b)));
    }
    static float height(float hz){
        return Math.max(0f,Math.min(1f,(float)(Math.log(hz/70)/Math.log(6))));
    }
}
