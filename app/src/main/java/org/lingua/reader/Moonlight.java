package org.lingua.reader;

import static java.lang.Math.*;

/** The same moon and wind follow the reader. Only visible time advances the weather. */
final class Moonlight extends Atmosphere {
    static final int DEFAULT_LEVEL=55,DEFAULT_BREEZE=60;
    static final String FOLLOW="settings:moonlightFollow";
    final boolean preview;
    boolean follow=true;
    LunarPhase phase;
    private long minute=Long.MIN_VALUE;
    private double seconds;
    private float breeze=.6f,attention;
    float u=.7f,v=.24f;
    private float scale=1;
    final NightFlight owl;
    final float[] glints=new float[8];
    float fog,water,nearWater,lift,drift;
    float radius(){
        return preview?min(height*.135f,width*.09f):scale*min(22,min(width*.063f,height*.064f));
    }
    // Prefer open sky above the lake. A filled grid often leaves only the
    // space beside its heading, where a smaller disc can still be seen.
    void clearing(){
        if(preview||width<=0||height<=0)return;
        u=.7f;v=.24f;scale=1;
        float score=-1,r=radius();
        for(int i=0;i<61;i++){
            float x=.7f+.075f*(i%5-2),y=.24f+.045f*(i/5-2);
            if(i>=25){
                x=.31f+.04f*((i-25)%9);
                y=(top+31+16*((i-25)/9))/height;
            }
            float gap=clearance(x*width,y*height);
            float rank=min(r+10,gap)-18*abs(x-.7f)-21*abs(y-.24f);
            if(i>=25)rank-=16*abs(x-.47f);
            if(rank>score){
                u=x;v=y;score=rank;
                scale=clip((gap-6)/r,.61f,i>=25?.83f:1);
            }
        }
    }
    float sway,flutter,cloud,mist,ripple,veil,reflection,warmth;
    Moonlight(long seed,boolean preview){
        this(seed,preview,System.nanoTime());
    }
    Moonlight(long seed,boolean preview,long encounters){
        owl=new NightFlight(encounters^seed);
        this.preview=preview;if(preview)v=.28f;
        seconds=new java.util.Random(seed^0x1754b0L).nextDouble()*3600;
        clock(System.currentTimeMillis());
        weather();
    }
    void clock(long now){
        long stamp=Math.floorDiv(now,60000);
        if(stamp==minute&&phase!=null)return;
        minute=stamp;phase=follow?LunarPhase.at(now):LunarPhase.FULL;
    }
    void follow(boolean value){
        follow=value;phase=null;clock(System.currentTimeMillis());
    }
    void breeze(int strength){breeze=clip(strength/100f,0,1);}
    @Override void settle(int level,float focus){
        attention=level<=0?0:focus;
    }
    @Override int size(){return attention>0?1:0;}
    @Override void disturb(float l,float t,float r,float b,float dy,boolean panel){
        // Turning a page can't move the sky outside the window.
    }
    boolean still(){return breeze==0;}
    int delay(){
        if(breeze==0||attention<.1f)return 0;
        if(owlVisible())return 48;
        return attention<.4f?360:attention<.7f?200:112;
    }
    private boolean openSky(){return !preview&&!sheltered&&attention>=.7f&&breeze>0;}
    boolean owlVisible(){return openSky()&&owl.flying;}
    @Override void step(float elapsed){
        if(delay()==0)return;
        if(openSky())owl.step(clip(elapsed,0,.22f));
        seconds+=clip(elapsed,0,.7f)*(.18+.94*breeze)*(.49+.51*attention);
        weather();
    }
    private void weather(){
        double t=seconds;
        double gust=.54+.25*sin(.19*t+.8*sin(.11*t))+.21*sin(.41*t);
        sway=(float)(.5*sin(.48*t)+gust*(.4*sin(.83*t)+.19*sin(1.29*t)));
        flutter=(float)(.48*sin(.76*t+2)+.35*gust*cos(1.75*t)+.17*sin(2.01*t));
        cloud=(float)(t*.0048+.023*sin(t*.12));
        mist=(float)(t*.0019+.009*sin(t*.15));
        fog=(float)(t*.009+.019*sin(t*.17)+.014*cos(t*.23));
        water=(float)(.006*t+.004*sin(.46*t));
        nearWater=(float)(.014*t+.003*sin(.92*t)+.004*cos(.53*t));
        lift=(float)(sin(t*.64)+.52*sin(t*1.41));
        drift=(float)(.7*sin(.84*t)+.38*cos(1.25*t));
        for(int i=0;i<glints.length;i++){
            double wave=.5+.5*sin((.63+.089*i)*t+i*2.41+.84*sin(t*.23+i));
            glints[i]=(float)(wave*wave*wave*(.7+.3*cos(t*.34+i)));
        }
        veil=(float)(.52+.12*sin(.021*t)+.19*sin(.083*t+.6*cos(.037*t))+.17*sin(.196*t));
        warmth=(float)(.93+.04*sin(.75*t)+.03*sin(1.08*t+.85*cos(.32*t)));
        ripple=(float)(.5+.32*sin(1.07*t+.8*sin(.34*t))+.18*sin(.63*t));
        reflection=(float)(.73+.13*cos(.85*t)+.09*sin(.17*t)+.05*sin(1.87*t));
    }
}
