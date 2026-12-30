package org.lingua.reader;

import java.util.Random;
import static java.lang.Math.*;

/** Dust suspended at different depths. Coordinates follow the room across
 * layout changes. Velocities, the reach of a draught and clearances use dp. */
final class OldLibrary extends Atmosphere {
    static final int DEFAULT_LEVEL=45,DEFAULT_DUST=60,DEFAULT_LAMP=70,DEFAULT_SUN=85;
    static final String SUNBEAM="settings:oldLibrarySunbeam";
    static final String LAMPS="settings:oldLibraryLamps",BRIGHTNESS="settings:oldLibraryBrightness";
    private static final int LIMIT=140;
    static final class Mote {
        final float depth,phase,drift,weight,roll,softness,radius;
        float u,v,x,y,alpha,windX,windY,vx,vy,angle;
        Mote(Random random){
            u=random.nextFloat();v=random.nextFloat();
            depth=random.nextFloat();phase=random.nextFloat()*6.28f;
            drift=random.nextFloat()*2-1;
            weight=.36f+.63f*random.nextFloat();
            roll=.33f+.83f*random.nextFloat();
            // A shallow plane of focus. The nearest flakes are broad and hazy.
            softness=abs(depth-.54f)*2;
            radius=.76f+1.13f*depth+2.25f*softness*softness*depth;
        }
    }
    private final Mote[] motes=new Mote[LIMIT];
    private float dust=DEFAULT_DUST*.01f,level,focus,quiet;
    private double time;
    final Encounter eddy;
    private float centreX,centreY,spin;
    LibrarySun sun;
    private LibrarySun destination;
    private final LibrarySun origin=new LibrarySun();
    private float elapsed;
    private long started;
    // Reconcile against real elapsed time even if no particle frame was drawn.
    void clock(LibrarySun next,long now,boolean motion){
        advanceLight(now);
        if(!motion){sunlight(next);return;}
        LibrarySun previous=destination;
        retime(next);
        if(destination!=null&&previous!=destination)started=now;
    }
    void advanceLight(long now){
        if(destination!=null&&started>=0)progress(max(0,(now-started)*.001f-elapsed));
    }
    float brightness=DEFAULT_LAMP*.01f;
    float beam=DEFAULT_SUN*.01f;
    boolean lamps=true;
    LibrarySun preview;
    void sunbeam(int percent){beam=clip(percent,0,100)*.01f;}
    boolean previewNight(){return preview!=null&&preview.day==0;}
    void previewLight(boolean night){
        preview=new LibrarySun();
        if(!night){
            preview.day=1;preview.source=.12f;preview.slope=.63f;preview.warmth=.72f;
        }
        sunlight(preview);
    }
    float fire(){return lamps?brightness:0;}
    void lighting(int percent,boolean enabled){
        brightness=clip(percent,0,100)*.01f;
        lamps=enabled;
    }
    // Rebase on the visible light, even if another resume interrupts a dissolve.
    void retime(LibrarySun next){
        if(sun==null){sunlight(next);return;}
        if(destination!=null&&destination.distance(next)<.0002f)return;
        if(sun.distance(next)<.0002f){sunlight(next);return;}
        origin.blend(sun,sun,0);
        elapsed=0;started=-1;destination=next;
    }
    boolean transitioning(){return destination!=null;}
    void finishTransition(){if(destination!=null)sunlight(destination);}
    private void progress(float dt){
        if(destination==null)return;
        elapsed+=dt;
        float t=min(1,elapsed/3.6f);
        if(t>=1){finishTransition();return;}
        sun.blend(origin,destination,t*t*(3-2*t));
    }
    double seconds(){return time;}
    void sunlight(LibrarySun value){
        destination=null;sun=new LibrarySun();sun.blend(value,value,0);
        for(int i=0;i<count;i++)expose(motes[i]);
    }
    private int count;

    OldLibrary(long seed){
        Random random=new Random(seed);
        eddy=new Encounter(seed,9,Encounter.Window.EDDY);
        for(int i=0;i<LIMIT;i++)motes[i]=new Mote(random);
    }
    int size(){return count;}
    Mote mote(int i){return motes[i];}
    void dust(int value){dust=clip(value,0,100)*.01f;}
    void settle(int intensity,float attention){
        if(focus!=attention)quiet=0;
        focus=attention;
        level=clip(intensity*.01f,0,1);
        if(level==0||dust==0||focus<.1f||saturated()||width<24||bottom-top<24){
            count=0;return;
        }
        float room=max(40,width*height/2500);
        count=min(LIMIT,round(room*(.35f+.65f*level)*(.55f+.45f*focus)*(.27f+dust)));
        for(int i=0;i<count;i++)expose(motes[i]);
    }
    private void expose(Mote p){
        p.x=p.u*width;p.y=p.v*height;
        float gap=clearance(p.x,p.y)-p.radius;
        if(gap<=0){p.alpha=0;return;}
        float edge=min(1,gap/7);
        float lift=sun==null?Lamplight.light(p.u,p.v):sun.light(p.u,p.v);
        if(sun!=null)lift*=sun.day*beam+(1-sun.day)*(.15f+1.15f*fire());
        float turn=(float)sin(time*p.roll+p.phase+.45*sin(time*.37+p.drift*4));
        p.angle=turn*61+17*p.drift;
        float light=(.16f+.84f*min(1,lift*1.48f))*(.56f+.44f*turn*turn);
        float exposure=(.52f+.48f*level)*(.27f+.73f*focus)*min(1,dust*1.5f);
        if(focus<=.26f)exposure*=1-.8f*min(1,quiet/25);
        p.alpha=light*exposure*edge*edge*(3-2*edge)*p.weight*(1-.54f*p.softness);
    }
    // The leading edge of a sheet moves the air on either side of the lip.
    // Repeated samples of a single fling can only charge a small, bounded gust.
    void disturb(float left,float low,float right,float high,float dy,boolean panel){
        if(abs(dy)<.25f||dust==0)return;
        if(!panel)quiet=0;
        else quiet=min(quiet,23.5f); // Even a settled page allows a brief, local response.
        float edge=dy<0?low+16:high-8;
        for(int i=0;i<count;i++){
            Mote p=motes[i];
            if(p.x<left||p.x>right)continue;
            float distance=panel?abs(p.y-edge):max(low-p.y,p.y-high);
            float local=clip(1-distance/(panel?94:40),0,1);
            float push=clip(dy,-80,80)*local*local*(.08f+.32f*p.depth);
            p.windY=clip(p.windY+push,-24,24);
            p.windX=clip(p.windX+push*p.drift*.58f,-12,12);
        }
    }
    void turnPage(int direction){
        quiet=0;
        for(int i=0;i<count;i++){
            Mote p=motes[i];
            float near=direction>0?p.u:1-p.u;
            p.windX=-direction*(3+18*p.depth)*near;
            p.windY=p.windX*p.drift*.53f;
        }
    }
    void step(float seconds){
        if(delay()==0)return;
        float dt=clip(seconds,0,.14f);
        if(started<0)progress(dt);
        if(count==0&&burning()){quiet+=dt;time+=dt;}
        if(count==0||focus<=.26f&&quiet>=25){
            for(int i=0;i<count;i++)expose(motes[i]);
            return;
        }
        quiet+=dt;time+=dt;
        if(eddy.starts(dt,openShelf(focus))){
            int open=0;
            for(int i=0;i<count;i++){
                Mote p=motes[i];
                float x=p.x+21*p.drift,y=p.y-18;
                if(p.alpha<.04f||clearance(x,y)<18)continue;
                if(eddy.pick(++open)==0){centreX=x;centreY=y;}
            }
            if(open==0)eddy.cancel();
            else spin=eddy.pick(2)==0?1:-1;
        }
        if(eddy.active()&&clearance(centreX,centreY)<12)eddy.cancel();
        float current=spin*eddy.pulse(0,9);
        float ease=(float)exp(-dt*2.1);
        float speed=(.62f+.38f*focus)*(focus<=.26f?max(0,1-quiet/25):1);
        for(int i=0;i<count;i++){
            Mote p=motes[i];
            // Neighbours share a slow eddy, but drift and turn independently.
            double flow=time*.37+p.v*6-p.u*2;
            float vx=(float)sin(flow)+.63f*(float)cos(time*(.23+p.roll*.47)+p.phase)+p.drift*.54f;
            float vy=(float)cos(time*.24+p.u*5+p.v)+.58f*(float)sin(time*(.31+p.roll*.51)+p.phase)+.14f;
            float rate=(.85f+2.42f*p.depth)*speed;
            // Smaller particles follow fine currents quickly. Larger flakes
            // keep momentum as they pass through rising air above a lamp.
            double curl=3*flow+p.u*17-time*1.13+p.phase;
            float fine=.29f*(1-.55f*p.depth);
            vx+=fine*(float)cos(curl);
            vy+=fine*(float)sin(curl)+.36f*(p.weight-.54f);
            if(sun!=null&&sun.day<1){
                float thermal=Lamplight.soft((p.u-.90f)*8)*Lamplight.soft((p.v-.24f)*5)
                    +Lamplight.soft((p.u-.16f)*9)*Lamplight.soft((p.v-.64f)*5);
                vy-=thermal*(1-sun.day)*fire()*2.25f;
            }
            // A passing draught curls nearby dust, then releases it with its
            // existing inertia. The centre rises and the outer flow dies away.
            if(current!=0){
                float dx=p.x-centreX,dy=p.y-centreY+1.7f*eddy.age;
                float falloff=max(0,1-(dx*dx+dy*dy)/8100);
                float turn=.19f*current*falloff*falloff;
                vx-=turn*dy;vy+=turn*dx;
            }
            float follow=dt/(dt+.22f+.52f*p.weight);
            p.vx+=(vx*rate-p.vx)*follow;
            p.vy+=(vy*rate-p.vy)*follow;
            p.u+=dt*(p.vx+p.windX)/width;
            p.v+=dt*(p.vy+p.windY)/height;
            p.windX*=ease;p.windY*=ease;
            // Both ends of the crossing are below the edge fade.
            p.u-=floor(p.u);p.v-=floor(p.v);
            expose(p);
        }
    }
    // With dust turned down to zero, only a burning wick needs a clock.
    private boolean burning(){
        return level>0&&focus>=.1f&&(focus>.26f||quiet<25)&&sun!=null&&sun.day<1&&fire()>0;
    }
    int delay(){
        if(transitioning())return 50;
        if(count==0||dust==0)return burning()?120:0;
        if(focus<=.26f&&quiet>=25)return 0;
        return focus<=.26f?110:focus<.6f?84:50;
    }
}
