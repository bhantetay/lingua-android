package org.lingua.reader;

import java.util.ArrayList;
import java.util.Random;
import static java.lang.Math.*;

/** One continuous population. All distances are in dp and times in seconds. */
final class Fireflies {
    static final int DEFAULT_LEVEL=45, LIMIT=8, BLOCK=0, BOOK=1, TEXT=2, RIM=3;
    static final int MIX=0, AMBER=1, GREEN=2;
    private static final int MAX_AREAS=384;
    static final class Area {
        float l,t,r,b,point;
        long id;
        int kind;
        float distance(float x,float y){return max(max(l-x,x-r),max(t-y,y-b));}
    }
    static final class Fly {
        final float depth,pace,phase,rest,curiosity,nerve,drift;
        final int hue;
        float x,y,fromX,fromY,toX,toY,bend,duration,elapsed,wait,shine,tilt,wings;
        float u,v,avoidUntil,bumpUntil,homeX,homeY,homeUntil;
        long perch,last,home;
        int side,homeSide;
        boolean reconsider;
        Fly(Random r){
            depth=.50f+.50f*r.nextFloat();pace=10+r.nextFloat()*16;phase=r.nextFloat()*31;
            curiosity=r.nextFloat();nerve=r.nextFloat();rest=4+(1-curiosity)*26;
            drift=.6f+r.nextFloat()*1.25f;hue=r.nextInt(6);
        }
        boolean flying(){return elapsed<duration;}
        int colour(int palette){return palette==AMBER?hue%3:palette==GREEN?3+hue%3:hue;}
    }
    private final Random random;
    private final ArrayList<Area> areas=new ArrayList<>();
    private final Fly[] flies=new Fly[LIMIT];
    private float width,height,activity,quiet,time,focus=1,still,top,bottom;
    private int areaCount,count;
    private boolean full;
    Fireflies(long seed){
        random=new Random(seed);
        for(int i=0;i<flies.length;i++)flies[i]=new Fly(random);
    }
    int size(){return count;}
    Fly get(int i){return flies[i];}
    private float rand(float a,float b){return a+random.nextFloat()*(b-a);}
    private boolean chance(float p){return random.nextFloat()<p;}
    private static float clip(float x,float low,float high){return max(low,min(high,x));}

    void layout(float w,float h){
        if(width>0&&height>0&&(width!=w||height!=h)){
            for(int i=0;i<count;i++){
                Fly f=flies[i];
                f.x=f.toX=f.x*w/width;f.y=f.toY=f.y*h/height;f.perch=0;
                f.duration=f.elapsed=f.wings=0;f.wait=rand(.2f,2);
            }
        }
        width=w;height=h;areaCount=0;full=false;top=0;bottom=h;
    }
    void viewport(float t,float b){top=t;bottom=b;}
    boolean saturated(){return full;}
    int areas(){return areaCount;}
    Area bounds(int i){return areas.get(i);}
    void area(float l,float t,float r,float b,long id,int kind){area(l,t,r,b,id,kind,Float.NaN);}
    void area(float l,float t,float r,float b,long id,int kind,float point){
        if(r<=0||b<=top||l>=width||t>=bottom||l>=r||t>=b)return;
        if(areaCount==MAX_AREAS){full=true;return;}
        if(areaCount==areas.size())areas.add(new Area());
        Area a=areas.get(areaCount++);
        a.l=l;a.t=t;a.r=r;a.b=b;a.id=id;a.kind=kind;a.point=point;
    }
    // The moving panel hides the old geometry below its leading edge.
    void panel(float y,long id){
        for(int i=areaCount-1;i>=0;i--){
            Area a=areas.get(i);
            if(a.t>=y){
                Area tail=areas.get(--areaCount);areas.set(i,tail);areas.set(areaCount,a);
            }else if(a.b>y){a.kind=BLOCK;a.b=y;}
        }
        area(0,y,width,y+1,id,RIM);
    }
    float clearance(float x,float y){
        float gap=min(40,min(min(x,width-x),min(y-top,bottom-y)));
        for(int i=0;i<areaCount&&gap>0;i++)gap=min(gap,areas.get(i).distance(x,y));
        return full?0:gap;
    }
    private boolean crowded(Fly f,float x,float y){
        for(int j=0;j<count;j++){
            Fly other=flies[j];
            if(other!=f&&abs(other.toX-x)<27&&abs(other.toY-y)<24)return true;
        }
        return false;
    }
    private Area find(long id){
        for(int j=0;j<areaCount;j++)if(areas.get(j).id==id&&areas.get(j).kind!=BLOCK)return areas.get(j);
        return null;
    }
    private float px(Area a,float u,int side){
        return side==1?a.l-2.6f:side==2?a.r+2.6f:a.l+(a.r-a.l)*u;
    }
    private float py(Area a,float v,int side){
        return side==0?a.t-2.6f:side==3?a.b+2.6f:a.t+(a.b-a.t)*v;
    }
    void settle(int level,float focus){
        if(this.focus!=focus)still=0;
        this.focus=focus;
        activity=clip(level*.01f,0,1);
        if(activity==0||width<24||bottom-top<20){count=0;return;}
        int target=min(2+round(6*activity),max(2,round(width*height/19000f)+2));
        target=max(1,round(target*(.30f+.70f*focus)));
        count=min(count,target);
        for(int i=0;i<count;i++){
            Fly f=flies[i];
            if(f.perch==0){
                if(!f.flying()&&clearance(f.x,f.y)<1)f.wait=min(.45f,f.wait);
                continue;
            }
            Area a=find(f.perch);
            if(a==null){depart(f);continue;}
            float x=px(a,f.u,f.side),y=py(a,f.v,f.side);
            if(abs(x-f.toX)>24||abs(y-f.toY)>24||clearance(x,y)<2){depart(f);continue;}
            f.toX=x;f.toY=y;
            if(!f.flying()){f.x=x;f.y=y;}
        }
        while(count<target){
            Fly f=flies[count];
            f.perch=0;f.duration=f.elapsed=f.wings=f.tilt=0;
            if(!openPoint(f,true))break;
            f.x=f.toX;f.y=f.toY;
            if(chance(.32f))land(f,true);
            f.x=f.toX;f.y=f.toY;
            f.wait=f.perch!=0?rand(1,f.rest):rand(.1f,3.6f);
            count++;
        }
        step(0);
    }
    // Sample over the visible surfaces, with a fresh place on each. Distance,
    // temperament and short-term memory bias a choice without defining a route.
    private boolean land(Fly f,boolean spawn){
        float total=0;
        long chosen=0;
        for(int j=0;j<areaCount;j++){
            Area a=areas.get(j);
            if(a.kind==BLOCK||a.r-a.l<3)continue;
            boolean home=f.home==a.id&&time<f.homeUntil&&chance(.48f);
            if(!home&&a.id==f.last&&time<f.avoidUntil&&chance(.92f))continue;
            int side=a.kind==BOOK?(chance(.48f)?0:1+random.nextInt(3)):0;
            float u=rand(.015f,.985f),v=rand(.02f,.98f);
            if(!Float.isNaN(a.point)&&chance(.53f))u=(a.point-a.l)/(a.r-a.l);
            if(home){u=f.homeX;v=f.homeY;side=f.homeSide;}
            float x=px(a,u,side),y=py(a,v,side);
            float dx=x-f.x,dy=y-f.y,dist2=dx*dx+dy*dy;
            if(!spawn&&dist2>(home?50000:25000)||clearance(x,y)<2||crowded(f,x,y))continue;
            float weight=(a.kind==BOOK?4f:a.kind==RIM?1.25f:1f)*(home?6:1);
            if(!spawn)weight/=1+dist2*.00023f;
            total+=weight;
            if(chance(weight/total)){
                chosen=a.id;f.toX=x;f.toY=y;f.u=u;f.v=v;f.side=side;
            }
        }
        f.perch=chosen;
        if(chosen!=0&&chosen==f.home)f.home=0;
        return chosen!=0;
    }
    private boolean openPoint(Fly f,boolean spawn){
        for(int i=0;i<45;i++){
            float x,y;
            if(spawn||i>30&&clearance(f.x,f.y)<1){
                x=rand(4,width-4);y=rand(top+4,bottom-4);
            }else{
                double angle=random.nextDouble()*PI*2;
                float distance=rand(12,74+56*f.curiosity);
                x=f.x+(float)cos(angle)*distance;y=f.y+(float)sin(angle)*distance;
            }
            if(clearance(x,y)<(i<20?7:3)||crowded(f,x,y))continue;
            f.toX=x;f.toY=y;return true;
        }
        return false;
    }
    private void flight(Fly f,float boost){
        f.fromX=f.x;f.fromY=f.y;f.elapsed=0;
        float span=(float)hypot(f.toX-f.x,f.toY-f.y);
        f.duration=max(boost>1?.38f:.9f,span/(f.pace*boost)*rand(.84f,1.22f));
        f.bend=rand(-1,1)*min(boost>2?6:24,span*.44f);
        f.reconsider=boost==1&&chance(.08f+f.curiosity*.13f);
    }
    private void release(Fly f){
        if(f.perch==0)return;
        f.last=f.perch;f.avoidUntil=time+rand(9,39);f.perch=0;
    }
    private void depart(Fly f){
        int side=f.side;release(f);
        float dx=side==1?-1:side==2?1:0,dy=side==0?-1:side==3?1:0;
        for(int i=0;i<8;i++){
            float x=f.x+dx*rand(9,30)+rand(-15,15),y=f.y+dy*rand(9,30)+rand(-15,15);
            if(clearance(x,y)>2){f.toX=x;f.toY=y;flight(f,1.3f);return;}
        }
        if(openPoint(f,false))flight(f,1);
        else{f.duration=f.elapsed=0;f.wait=.35f;}
    }
    // A scroll or rising edge imparts a local impulse. Repeated frame callbacks
    // from the same gesture should not send a whole swarm across the display.
    void disturb(float left,float low,float right,float high,float dy,boolean panel){
        if(abs(dy)<.45f)return;
        quiet=panel?.28f:.45f;
        still=0;
        float force=min(1,abs(dy)/14f);
        for(int i=0;i<count;i++){
            Fly f=flies[i];
            if(f.y<low||f.y>high||f.x<left||f.x>right||time<f.bumpUntil)continue;
            if(!chance((panel?.85f:.18f+.7f*force)*(1-.42f*f.nerve)))continue;
            if(panel&&f.perch!=0){
                f.home=f.perch;f.homeX=f.u;f.homeY=f.v;f.homeSide=f.side;f.homeUntil=time+rand(6,26);
            }
            release(f);
            f.bumpUntil=time+rand(.56f,1.6f);
            float reach=(panel?36:19)+force*31;
            f.toX=clip(f.x+rand(-reach*.65f,reach*.65f),4,width-4);
            f.toY=clip(f.y+signum(dy)*rand(8,reach),top+4,bottom-4);
            flight(f,2.3f+force*2);
        }
    }
    private boolean visit(Fly f){
        if(count<2||!chance(.055f))return false;
        Fly other=flies[random.nextInt(count)];
        if(other==f||hypot(other.x-f.x,other.y-f.y)>136)return false;
        float x=other.x+rand(-22,22),y=other.y-rand(9,22);
        if(clearance(x,y)<4)return false;
        f.toX=x;f.toY=y;return true;
    }
    void step(float seconds){
        float dt=clip(seconds,0,.05f);
        time+=dt;still+=dt;quiet=max(0,quiet-dt);
        float calm=focus<=.26f?min(1,still/38):0;
        int moving=0;
        for(int i=0;i<count;i++)if(flies[i].flying())moving++;
        for(int i=0;i<count;i++){
            Fly f=flies[i];
            if(f.flying()){
                f.elapsed=min(f.duration,f.elapsed+dt);
                float t=f.elapsed/f.duration,k=t*t*(3-2*t);
                float arc=k*(1-k)*4;
                float sway=(float)sin(f.phase+time*2.5*f.drift)*min(3,f.duration);
                f.x=f.fromX+(f.toX-f.fromX)*k+arc*(f.bend+sway);
                f.y=f.fromY+(f.toY-f.fromY)*k+arc*(sway*.6f-abs(f.bend)*.62f-2);
                f.tilt=arc*clip(f.toX-f.fromX,-52,52);
                f.wings=arc*(.6f+.4f*(float)sin(time*23+f.phase));
                if(f.reconsider&&t>.46f&&t<.76f){
                    release(f);f.reconsider=false;
                    if(openPoint(f,false)){flight(f,1);f.reconsider=false;}
                }
                if(!f.flying()){
                    f.x=f.toX;f.y=f.toY;
                    f.wait=f.perch!=0?f.rest*rand(.34f,1.9f):rand(.25f,4);
                    f.wait*=(1.48f-activity*.85f)*(1+calm*4);
                }
            }else if((f.wait-=dt)<=0&&quiet==0&&moving<1+round(activity*2*focus)){
                if(f.perch!=0)depart(f);
                else if(visit(f)||(chance(f.home!=0?.75f:.68f-.56f*f.curiosity)&&land(f,false))||openPoint(f,false))flight(f,1);
                else f.wait=1;
                if(f.flying())moving++;
            }
            if(f.homeUntil<time)f.home=0;
            double phase=f.phase+time*(.83+f.depth*.61);
            double pulse=.5+.5*sin(phase+.68*sin(time*.78+f.phase));
            double warmth=.8+.2*sin(time*.48-f.phase);
            f.shine=(float)((.25+.75*pulse*pulse)*warmth*(.7+.65*activity)*(.65+.35*f.depth)*(.46+.54*focus)*(1-.52*calm));
        }
    }
}
