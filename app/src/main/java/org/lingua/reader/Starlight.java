package org.lingua.reader;

import java.util.Random;
import static java.lang.Math.*;

/** A stationary sky on the ordinary page colour. Only a few points change at a time. */
final class Starlight extends Atmosphere {
    static final int DEFAULT_LEVEL=45,DEFAULT_TWINKLE=65;
    private static final int LIMIT=300;
    static final class Point {
        final float u,v,light,size;
        final int tint;
        float x,y,gap,alpha,radius,begin,end,depth;
        Point(Random field,Point previous){
            // Occasional close pairs in a much larger expanse of empty sky.
            if(previous!=null&&field.nextInt(13)==0){
                double angle=field.nextDouble()*2*PI;
                float distance=.012f+field.nextFloat()*.026f;
                u=previous.u+(float)cos(angle)*distance;
                v=previous.v+(float)sin(angle)*distance*.5f;
            }else{
                u=field.nextFloat();v=field.nextFloat();
            }
            float scale=field.nextFloat();scale*=scale;
            size=.44f+.62f*scale;
            light=.29f+.67f*scale;
            tint=field.nextInt(8);
        }
    }
    private final Point[] points=new Point[LIMIT];
    private final Random timing;
    private float time,next,focus,level,still,twinkle=DEFAULT_TWINKLE*.01f;
    private int count,last=-1;
    private boolean changing;
    final Encounter pair;
    private Point lead,reply;

    Starlight(long seed){this(seed,System.nanoTime());}
    Starlight(long seed,long motionSeed){
        Random field=new Random(seed^0x51a7e57aL);
        for(int i=0;i<LIMIT;i++)points[i]=new Point(field,i==0?null:points[i-1]);
        timing=new Random(motionSeed);
        pair=new Encounter(motionSeed,7,Encounter.Window.PAIR);
        next=.4f+timing.nextFloat()*.85f;
    }
    int size(){return count;}
    Point point(int i){return points[i];}
    void twinkle(int value){twinkle=clip(value,0,100)*.01f;}
    void settle(int intensity,float attention){
        if(focus!=attention)still=0;
        focus=attention;
        level=clip(intensity*.01f,0,1);
        if(level==0||saturated()||width<24||bottom-top<24){count=0;return;}
        count=min(LIMIT,round(max(32,width*height*(.00021f+.00087f*level))*(.48f+.52f*focus)));
        for(int i=0;i<count;i++){
            Point p=points[i];
            p.x=p.u*width;p.y=p.v*height;
            p.gap=clearance(p.x,p.y);
        }
        illuminate();
    }
    void disturb(float left,float low,float right,float high,float delta,boolean panel){
        if(!panel&&abs(delta)>.5f)still=0;
    }
    private void choose(){
        // Sample the unobstructed lights. Bias toward ones that can be seen at
        // phone size, including the narrow margins of a densely packed shelf.
        int pick=-1;
        float total=0;
        for(int i=0;i<count;i++){
            Point p=points[i];
            if(p.gap<5||p.end>time||i==last)continue;
            float weight=p.light*p.light;
            total+=weight;
            if(timing.nextFloat()*total<weight)pick=i;
        }
        if(pick<0){last=-1;next=time+2;return;}
        last=pick;
        Point p=points[pick];
        p.begin=time;p.end=time+3.1f+timing.nextFloat()*4.7f;
        p.depth=.76f+timing.nextFloat()*.24f;
        float spacing=.9f+timing.nextFloat()*2.4f;
        if(height>200&&timing.nextFloat()<.32f)spacing+=7+timing.nextFloat()*13;
        next=time+spacing/((.56f+.8f*level)*max(.5f,focus));
    }
    private void neighbours(){
        int matches=0;
        for(int i=0;i<count;i++){
            Point a=points[i];
            if(a.gap<8||a.light<.58f||a.end>time)continue;
            for(int j=0;j<i;j++){
                Point b=points[j];
                if(b.gap<8||b.light<.58f||b.end>time)continue;
                double gap=hypot(a.x-b.x,a.y-b.y);
                if(gap>54||gap<10)continue;
                if(pair.pick(++matches)==0){lead=a;reply=b;}
            }
        }
        if(matches==0)pair.cancel();
    }
    private void illuminate(){
        if(pair.active()&&(!openShelf(focus)||twinkle==0||lead.gap<6||reply.gap<6))pair.cancel();
        boolean reading=focus<=.26f;
        float calm=reading?clip(still/25,0,1):0;
        float exposure=(.33f+.64f*level)*(.37f+.63f*focus)*(1-.66f*calm);
        changing=false;
        for(int i=0;i<count;i++){
            Point p=points[i];
            float fade=0;
            if(twinkle>0&&time<p.end&&p.gap>1){
                float fraction=(time-p.begin)/(p.end-p.begin);
                float t=min(fraction/.43f,(1-fraction)/.57f);
                fade=t*t*(3-2*t)*twinkle*p.depth*focus*(1-calm);
                changing=true;
            }
            if(pair.active()&&(p==lead||p==reply)){
                fade=max(fade,pair.pulse(p==lead?0:2.1f,4.8f)*twinkle*focus);
                changing=true;
            }
            float edge=clip((p.gap-1)/4,0,1);
            p.alpha=exposure*p.light*edge*edge*(3-2*edge)*(1-fade);
            p.radius=p.size*(1-.58f*fade);
        }
    }
    void step(float seconds){
        if(delay()==0)return;
        float dt=clip(seconds,0,changing?.25f:1.65f);
        time+=dt;still+=dt;
        if(pair.starts(dt,twinkle>0&&openShelf(focus)))neighbours();
        if(twinkle>0&&time>=next&&focus>.26f&&!pair.active())choose();
        illuminate();
    }
    int delay(){
        if(count==0||focus<.1f||focus<=.26f&&still>=25)return 0;
        if(changing)return 115;
        if(focus<=.26f)return 750;
        if(twinkle==0)return 0;
        return max(115,min(1450,round((next-time)*1000)));
    }
}
