package org.lingua.reader;

import java.util.Random;
import static java.lang.Math.*;

/** A fixed distant sky and a shallow foreground. No book or vocabulary input. */
final class Galaxy extends Atmosphere {
    static final int DEFAULT_LEVEL=45,DEFAULT_TWINKLE=60;
    private static final int LIMIT=480;
    static final class Star {
        final float u,v,depth,phase,radius,light,tempo;
        final int tint;
        final boolean cloud;
        float x,y,gap,shine,age,span,peak,rest,glint,breath=1;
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
            tempo=.72f+1.95f*r.nextFloat();
        }
    }
    final long seed;
    private final Star[] stars=new Star[LIMIT];
    private final Random random;
    private int count;
    private float time,focus,level,shift,still,twinkle=DEFAULT_TWINKLE*.01f;
    private float nextGlint=.25f,nextFlare;
    float meteorIn,meteorAge=-1,mx,my,dx,dy;
    static final float PASS=1.35f;

    Galaxy(long seed){this(seed,System.nanoTime());}
    Galaxy(long seed,long motionSeed){
        this.seed=seed;
        // The sky belongs to this installation. The timing belongs to this visit.
        Random sky=new Random(seed);
        for(int i=0;i<LIMIT;i++)stars[i]=new Star(sky,i);
        random=new Random(motionSeed);
        meteorIn=Encounter.Window.METEOR.waitTime(random);
        nextFlare=28+random.nextFloat()*65;
    }
    int size(){return count;}
    Star star(int i){return stars[i];}
    void twinkle(int percent){twinkle=clip(percent,0,100)*.01f;}

    void settle(int intensity,float attention){
        if(attention!=focus)still=0;
        focus=attention;
        level=clip(intensity*.01f,0,1);
        int previous=count;
        if(level==0||saturated()||width<24||bottom-top<24){
            for(int i=0;i<count;i++)stars[i].span=0;
            count=0;meteorAge=-1;return;
        }
        int capacity=round(width*height*(.00039f+.00118f*level));
        count=min(LIMIT,round(max(32,capacity)*(.33f+.67f*focus)));
        if(meteorAge>=0&&(sheltered||focus<.7f||!openPath()))meteorAge=-1;
        for(int i=count;i<previous;i++)stars[i].span=0;
        position(0,true);
    }
    void disturb(float left,float low,float right,float high,float delta,boolean panel){
        if(abs(delta)<.5f||right<=left||high<=low)return;
        meteorAge=-1;
        still=0;
        // Keep the sky anchored. Only the nearest layer responds to a gesture.
        shift=clip(shift+clip(delta,-70,70)*(panel?.022f:.042f),-7,7);
    }
    // Choose from visible stars only. A full shelf shouldn't hide every glint.
    // Each rise and fall has its own length, followed by a refractory period.
    private void glimmer(float dt){
        if(twinkle==0||focus<=.26f||meteorAge>=0||abs(shift)>.7f)return;
        if(!sheltered&&focus>=.7f&&height>=300)nextFlare-=dt;
        if((nextGlint-=dt)>0)return;
        boolean rare=nextFlare<=0&&!sheltered&&focus>=.7f&&height>=300;
        Star chosen=null;
        int available=0;
        for(int i=0;i<count;i++){
            Star s=stars[i];
            if(s.span>0||time<s.rest||s.gap<(rare?14:7))continue;
            if(random.nextInt(++available)==0)chosen=s;
        }
        if(chosen==null){nextGlint=.45f;return;}
        chosen.age=0;
        chosen.span=rare?3.6f:1.6f+random.nextFloat()*2;
        chosen.peak=rare?1.67f:.60f+.51f*random.nextFloat();
        chosen.rest=time+chosen.span+5+random.nextFloat()*16;
        if(rare)nextFlare=55+random.nextFloat()*116;
        float gap=.45f+random.nextFloat()*.98f;
        if(height>=300&&random.nextFloat()<.16f)gap+=1.2f+random.nextFloat()*1.8f;
        nextGlint=gap/(.6f+.55f*level)/max(.5f,focus);
    }
    private void position(float dt,boolean remap){
        float calm=focus<=.26f?min(1,still/25):0;
        float exposure=(.48f+.58f*level)*(.34f+.66f*focus)*(1-.63f*calm);
        float strength=twinkle*focus*(1-calm);
        for(int i=0;i<count;i++){
            Star s=stars[i];
            if(remap||s.depth>0){
                float d=s.depth*focus;
                float drift=time*(.059f+.021f*s.tempo);
                s.x=s.u*width+d*(float)(5.5*sin(drift+s.phase)+1.6*sin(time*.18-s.phase));
                s.y=s.v*height+d*(shift+4.1f*(float)cos(.83f*drift+s.phase));
                s.gap=clearance(s.x,s.y);
            }
            s.glint=0;
            if(s.span>0){
                s.age+=dt;
                if(s.age>=s.span||s.gap<3||focus<=.26f||sheltered&&s.peak>1.2f)s.span=0;
                else{
                    float t=s.age/s.span;
                    float wave=t<.39f?t/.39f:(1-t)/.61f;
                    s.glint=wave*wave*(3-2*wave)*s.peak*strength;
                }
            }
            // Small overlapping swells in the dust. Neighbours share some
            // light, but the whole sky never pulses in lockstep.
            float flicker=0;
            if(s.cloud||s.depth>0||s.light>.4f){
                double phase=.39*time+s.u*8+s.v*4;
                s.breath=1+strength*(float)(.036*sin(phase+.63*sin(.16*time+s.phase))+.024*sin(.57*time+s.phase));
                double beat=time*s.tempo+s.phase;
                flicker=strength*(float)(.44*sin(beat)+.26*sin(beat*1.63+phase));
            }
            float edge=clip((s.gap-2)/4,0,1);
            s.shine=clip(exposure*(s.light*(s.breath+flicker)+1.13f*s.glint)*edge*edge*(3-2*edge),0,1);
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
        }else if(!sheltered&&focus>=.7f&&height>=300&&abs(shift)<.25f&&(meteorIn-=dt*Encounter.Window.METEOR.rate(round(100*level)))<=0)meteor();
        glimmer(dt);
        position(dt,false);
    }
    float lightTime(){return time;}
    int delay(){
        if(count==0||focus<.1f||focus<=.26f&&still>=25)return 0;
        if(meteorAge>=0||abs(shift)>.2f)return 22;
        return focus<.5f?132:95;
    }
}
