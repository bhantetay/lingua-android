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
    float radius(){
        return preview?min(height*.135f,width*.09f):scale*min(22,min(width*.063f,height*.064f));
    }
    // Prefer open sky above the lake. A filled grid often leaves only the
    // space beside its heading, where a smaller disc can still be seen.
    void clearing(){
        if(preview||width<=0||height<=0)return;
        u=.7f;v=.24f;scale=1;
        float score=-1,r=radius();
        for(int i=0;i<35;i++){
            float x=.7f+.075f*(i%5-2),y=.24f+.045f*(i/5-2);
            if(i>=25){x=.35f+.045f*(i-25);y=(top+29)/height;}
            float gap=clearance(x*width,y*height);
            float rank=min(r+8,gap)-18*abs(x-.7f)-21*abs(y-.24f);
            if(rank>score){
                u=x;v=y;score=rank;
                scale=clip((gap-4)/r,.61f,i>=25?.74f:1);
            }
        }
    }
    float sway,flutter,cloud,mist,ripple,veil,reflection,warmth;
    Moonlight(long seed,boolean preview){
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
    int delay(){
        if(breeze==0||attention<.1f)return 0;
        return attention<.4f?360:attention<.7f?200:112;
    }
    @Override void step(float elapsed){
        if(delay()==0)return;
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
        veil=(float)(.52+.12*sin(.021*t)+.19*sin(.083*t+.6*cos(.037*t))+.17*sin(.196*t));
        warmth=(float)(.93+.04*sin(.75*t)+.03*sin(1.08*t+.85*cos(.32*t)));
        ripple=(float)(.5+.32*sin(1.07*t+.8*sin(.34*t))+.18*sin(.63*t));
        reflection=(float)(.73+.13*cos(.85*t)+.09*sin(.17*t)+.05*sin(1.87*t));
    }
}
