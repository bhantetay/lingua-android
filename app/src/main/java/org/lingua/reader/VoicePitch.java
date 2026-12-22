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
        float prev=-1,best=.65f,left=0,right=0;
        int period=0;
        for(int lag=rate/(stride*450);lag<=rate/(stride*65);lag++){
            float dot=0,power=0;
            for(int i=lag;i<window.length;i++){
                float a=window[i],b=window[i-lag];
                dot+=a*b;power+=a*a+b*b;
            }
            float score=2*dot/(power+1e-10f);
            if(lag==period+1)right=score;
            if(score<prev&&best>.84f)break;
            if(score>best){period=lag;best=score;left=prev;right=score;}
            prev=score;
        }
        if(period==0)return 0;
        float delta=.5f*(right-left)/Math.max(.000001f,2*best-left-right);
        return rate/(stride*(period+Math.max(-.5f,Math.min(.5f,delta))));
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
    private volatile float[] trace;
    // Called on the analysis thread after synthesis, before playback.
    void finish(){
        float[] points=new float[count];
        for(int i=0;i<points.length;i++){
            float center=sample(i);
            if(center==0)continue;
            float sum=0,weight=0;
            for(int j=-3;j<=3;j++){
                float hz=sample(i+j);
                if(hz<=0||hz>center*1.45f||hz*1.45f<center)continue;
                float w=4-Math.abs(j);
                sum+=height(hz)*w;weight+=w;
            }
            points[i]=sum/weight;
        }
        suppressSpikes(points);
        trace=points;
    }
    // Pitch detectors can lock onto a harmonic or subharmonic for a few frames.
    // Correct only isolated excursions surrounded by similar voiced samples.
    static void suppressSpikes(float[] levels){
        for(int i=1;i<levels.length;i++){
            float base=levels[i-1],level=levels[i];
            if(base==0||level==0||Math.abs(level-base)<.21f)continue;
            for(int j=i+1;j<levels.length&&j<=i+5;j++){
                if(levels[j]==0)break;
                if(Math.abs(levels[j]-base)>.12f)continue;
                for(int k=i;k<j;k++)levels[k]=base+(levels[j]-base)*(k-i+1)/(j-i+1);
                break;
            }
        }
        // Break the line instead of drawing a vertical wall at a sustained register change.
        for(int i=1;i<levels.length;i++){
            if(levels[i-1]>0&&levels[i]>0&&Math.abs(levels[i]-levels[i-1])>.21f){
                levels[i-1]=0;levels[i]=0;
            }
        }
    }
    float point(int i){
        float[] points=trace;
        if(points!=null)return i>=0&&i<points.length?points[i]:0;
        float hz=sample(i);
        return hz>0?height(hz):0;
    }
    float cursor(float ms){return ms*rate/(1000f*stride*step)-2;}
    // A negative value represents a hollow, unvoiced marker. Never draw a pitch line across silence.
    float marker(float pos){
        int a=(int)Math.floor(pos),b=a+1;
        for(int j=0;j<16&&point(a)==0;j++)a--;
        for(int j=0;j<16&&point(b)==0;j++)b++;
        float x=point(a),y=point(b);
        if(x>0&&y>0&&b==a+1)return x+(y-x)*(pos-a);
        float t=Math.max(0,Math.min(1,(pos-a)/(b-a)));
        if(x==0||y==0||b-a>16){
            if(x>0&&pos-a<8)return -(x+(.5f-x)*Math.min(1,(pos-a)/8));
            if(y>0)return -(y+(.5f-y)*Math.min(1,(b-pos)/8));
            return -.5f;
        }
        return -(x+(y-x)*t*t*(3-2*t));
    }
    static float height(float hz){
        return .5f+.49f*(float)Math.tanh(2.2*Math.log(hz/165));
    }
}
