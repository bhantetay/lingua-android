package org.lingua.reader;

import java.util.Random;
import static java.lang.Math.*;

/** A fixed distant sky and a shallow foreground. No book or vocabulary input. */
final class Galaxy extends Atmosphere {
    static final int DEFAULT_LEVEL=45;
    private static final int LIMIT=480;
    static final class Star {
        final float u,v,depth,phase,radius,light;
        final int tint;
        final boolean cloud;
        float x,y,gap,shine,wait,age,span,breath=1;
        Star(Random r,int i){
            u=r.nextFloat();
            // Loose knots of dust along a broken, oblique band.
            boolean band=i%3==2;
            float across=.76f-.53f*u+.06f*(float)sin(u*8);
            float along=across+(float)r.nextGaussian()*(i%2==0?.055f:.15f);
            v=band&&along>.01f&&along<.99f?along:r.nextFloat();
            cloud=band&&i%9==2;
            depth=i%5==0?.46f+.54f*r.nextFloat():0;
            phase=r.nextFloat()*6.28f;
            float size=r.nextFloat();
            radius=.35f+.28f*size+depth*.48f;
            light=(.29f+.62f*size)*(.63f+.48f*depth);
            tint=r.nextInt(8);
            wait=r.nextFloat()*43;
        }
    }
    final long seed;
    private final Star[] stars=new Star[LIMIT];
    private final Random random;
    private int count;
    private float time,focus,level,shift,still;
    float meteorIn,meteorAge=-1,mx,my,dx,dy;
    static final float PASS=1.35f;

    Galaxy(long seed){
        this.seed=seed;random=new Random(seed);
        for(int i=0;i<LIMIT;i++)stars[i]=new Star(random,i);
        meteorIn=45+random.nextFloat()*140;
    }
    int size(){return count;}
    Star star(int i){return stars[i];}

    void settle(int intensity,float attention){
        if(attention!=focus)still=0;
        focus=attention;
        level=clip(intensity*.01f,0,1);
        if(level==0||saturated()||width<24||bottom-top<24){count=0;meteorAge=-1;return;}
        int capacity=round(width*height*(.00039f+.00118f*level));
        count=min(LIMIT,round(max(32,capacity)*(.33f+.67f*focus)));
        if(meteorAge>=0&&(!openPath()||focus<.7f))meteorAge=-1;
        position(0,true);
    }
    void disturb(float left,float low,float right,float high,float delta,boolean panel){
        if(abs(delta)<.5f||right<=left||high<=low)return;
        meteorAge=-1;
        still=0;
        // Keep the sky anchored. Only the nearest layer responds to a gesture.
        shift=clip(shift+clip(delta,-70,70)*(panel?.022f:.042f),-7,7);
    }
    private void position(float dt,boolean remap){
        float calm=focus<=.26f?min(1,still/25):0;
        float exposure=(.48f+.58f*level)*(.34f+.66f*focus)*(1-.63f*calm);
        for(int i=0;i<count;i++){
            Star s=stars[i];
            if(remap||s.depth>0){
                float d=s.depth*focus;
                s.x=s.u*width+d*(float)(2.7*sin(time*.056+s.phase)+sin(time*.17-s.phase));
                s.y=s.v*height+d*(shift+2.2f*(float)cos(time*.083+s.phase));
                s.gap=clearance(s.x,s.y);
            }
            // A few brighten, spend a moment at their peak, then rest independently.
            float glint=0;
            if((s.wait-=dt)<=0){
                if(s.span==0)s.span=3+random.nextFloat()*6;
                s.age+=dt;
                if(s.age>=s.span){
                    s.age=s.span=0;s.wait=17+random.nextFloat()*66;
                }else{
                    float wave=(float)sin(PI*s.age/s.span);
                    glint=wave*wave*.52f;
                }
            }
            // Small overlapping swells in the dust. Neighbours share some
            // light, but the whole sky never pulses in lockstep.
            if(s.cloud||s.depth>0){
                double phase=.39*time+s.u*8+s.v*4;
                s.breath=1+(float)(.036*sin(phase+.63*sin(.16*time+s.phase))+.024*sin(.57*time+s.phase));
            }
            float edge=clip((s.gap-2)/4,0,1);
            s.shine=clip(exposure*(s.light*s.breath+glint)*edge*edge*(3-2*edge),0,1);
        }
    }
    private boolean openPath(){
        // Sample closer than the safety margin, including the entire fading tail.
        for(int n=0;n<=28;n++)if(clearance(mx+dx*n/28,my+dy*n/28)<6)return false;
        return true;
    }
    private void meteor(){
        meteorIn=95+random.nextFloat()*250;
        for(int i=0;i<12;i++){
            mx=random.nextFloat()*width;my=random.nextFloat()*height*.76f;
            dx=(42+random.nextFloat()*48)*(random.nextBoolean()?1:-1);
            dy=16+random.nextFloat()*25;
            if(openPath()){meteorAge=0;return;}
        }
    }
    void step(float seconds){
        if(count==0||focus<.1f||focus<=.26f&&still>=25)return;
        float dt=clip(seconds,0,.18f);
        time+=dt;still+=dt;
        shift*=(float)exp(-dt*1.65);
        if(meteorAge>=0){
            meteorAge+=dt;
            if(meteorAge>=PASS)meteorAge=-1;
        }else if(focus>=.7f&&height>=300&&abs(shift)<.25f&&(meteorIn-=dt*level/.6f)<=0)meteor();
        position(dt,false);
    }
    float lightTime(){return time;}
    int delay(){
        if(count==0||focus<.1f||focus<=.26f&&still>=25)return 0;
        if(meteorAge>=0||abs(shift)>.2f)return 22;
        return focus<.5f?132:95;
    }
}
