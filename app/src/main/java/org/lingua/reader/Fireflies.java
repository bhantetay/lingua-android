package org.lingua.reader;

import java.util.Random;
import static java.lang.Math.*;

/** One continuous population. All distances are in dp and times in seconds. */
final class Fireflies extends Atmosphere {
    static final int DEFAULT_LEVEL=45, LIMIT=8;
    static final int MIX=0, AMBER=1, GREEN=2;
    static final class Fly {
        final float depth,pace,phase,rest,curiosity,nerve,drift;
        final int hue;
        float x,y,fromX,fromY,fromTilt,toX,toY,bend,duration,elapsed,wait,shine,tilt,wings;
        float u,v,avoidUntil,bumpUntil,homeX,homeY,homeUntil;
        long perch,last,home;
        int side,homeSide;
        int turns;
        float rx,ry,direction;
        boolean reconsider,circling,arriving;
        Fly(Random r){
            depth=.50f+.50f*r.nextFloat();pace=10+r.nextFloat()*16;phase=r.nextFloat()*31;
            curiosity=r.nextFloat();nerve=r.nextFloat();rest=4+(1-curiosity)*26;
            drift=.6f+r.nextFloat()*1.25f;hue=r.nextInt(6);
        }
        boolean flying(){return elapsed<duration;}
        // The outermost tip must clear adjacent ink even as the body turns.
        float wingSpan(float gap){
            float span=(.52f+.48f*depth)*(3.06f+2.54f*wings);
            return gap<=1.43f?0:min(span,gap-.18f);
        }
        boolean perched(){return !flying()&&perch!=0;}
        float contactX(){return toX+(side==1?2.6f:side==2?-2.6f:0);}
        float contactY(){return toY+(side==0?2.6f:side==3?-2.6f:0);}
        int colour(int palette){return palette==AMBER?hue%3:palette==GREEN?3+hue%3:hue;}
    }
    private final Random random;
    private final Fly[] flies=new Fly[LIMIT];
    private float activity,quiet,time,focus=1,still;
    private int count;
    private float nextLoop=24;
    final Encounter duet;
    private Fly first,second;
    Fireflies(long seed){
        random=new Random(seed);
        duet=new Encounter(seed,4.6f,Encounter.Window.DUET);
        for(int i=0;i<flies.length;i++)flies[i]=new Fly(random);
    }
    int size(){return count;}
    Fly get(int i){return flies[i];}
    private float rand(float a,float b){return a+random.nextFloat()*(b-a);}
    private boolean chance(float p){return random.nextFloat()<p;}

    void layout(float w,float h){
        if(width>0&&height>0&&(width!=w||height!=h)){
            for(int i=0;i<count;i++){
                Fly f=flies[i];
                finishArrival(f);
                f.x=f.toX=f.x*w/width;f.y=f.toY=f.y*h/height;f.perch=0;f.turns=0;f.circling=false;
                f.duration=f.elapsed=f.wings=0;f.wait=rand(.2f,2);
            }
        }
        super.layout(w,h);
    }
    private boolean crowded(Fly f,float x,float y){
        for(int j=0;j<count;j++){
            Fly other=flies[j];
            if(other!=f&&abs(other.toX-x)<27&&abs(other.toY-y)<24)return true;
        }
        return false;
    }
    private Area find(long id){
        for(int j=0;j<areas();j++)if(bounds(j).id==id&&bounds(j).kind!=BLOCK)return bounds(j);
        return null;
    }
    private float px(Area a,float u,int side){
        return side==1?a.l-2.6f:side==2?a.r+2.6f:a.l+(a.r-a.l)*u;
    }
    private float py(Area a,float x,float v,int side){
        return side==0?a.roof(x)-2.6f:side==3?a.b+2.6f:a.t+(a.b-a.t)*v;
    }
    void settle(int level,float focus){settle(level,focus,0);}
    void settle(int level,float focus,int direction){
        if(this.focus!=focus)still=0;
        this.focus=focus;
        activity=clip(level*.01f,0,1);
        if(activity==0||width<24||bottom-top<20){count=0;return;}
        int target=min(2+round(6*activity),max(2,round(width*height/19000f)+2));
        target=max(1,round(target*(.30f+.70f*focus)));
        if(direction!=0&&!saturated()){
            follow(direction,target);
            step(0);
            return;
        }
        count=min(count,target);
        for(int i=0;i<count;i++){
            Fly f=flies[i];
            if(f.perch==0){
                if(!f.flying()&&clearance(f.x,f.y)<1)f.wait=min(.45f,f.wait);
                continue;
            }
            Area a=find(f.perch);
            if(a==null){depart(f);continue;}
            float x=px(a,f.u,f.side),y=py(a,x,f.v,f.side);
            if(f.turns>0){
                if(a.kind!=CAPITAL_O||focus<.35f||!room(a)||
                    abs((a.r-a.l)*.5f+3.7f-f.rx)>.6f||abs((a.b-a.t)*.5f+2.6f-f.ry)>.6f){
                    depart(f);continue;
                }
                if(f.circling){
                    // Carry the centre with this exact glyph, even on a fast reversal.
                    // step(0) below resamples the orbit at its unchanged phase.
                    f.toX=x;f.toY=y;
                    continue;
                }
                if(abs(x-f.toX)>.6f||abs(y-f.toY)>.6f){depart(f);continue;}
            }
            if(abs(x-f.toX)>24||abs(y-f.toY)>24||clearance(x,y)<2){depart(f);continue;}
            if(!f.flying()){f.x+=x-f.toX;f.y+=y-f.toY;}
            f.toX=x;f.toY=y;
        }
        while(count<target){
            Fly f=flies[count];
            f.perch=0;f.turns=0;f.circling=f.arriving=false;f.duration=f.elapsed=f.wings=f.tilt=0;
            if(!openPoint(f,true))break;
            f.x=f.toX;f.y=f.toY;
            if(chance(.32f))land(f,true);
            f.x=f.toX;f.y=f.toY;
            f.wait=f.perch!=0?rand(1,f.rest):rand(.1f,3.6f);
            count++;
        }
        step(0);
    }
    // The old tab has slipped behind one edge. Preserve the fly's height
    // and temperament, but look for open air on the newly measured page.
    // A new crossing replaces any unfinished one. No delayed callbacks.
    private void follow(int direction,int target){
        int prior=count;
        count=0;
        float earliest=Float.MAX_VALUE,latest=0;
        for(int i=0;i<target;i++){
            Fly f=flies[i];
            float y=f.y>top&&f.y<bottom?f.y:rand(top+9,bottom-9);
            float behind=clip(direction>0?1-f.x/width:f.x/width,0,1);
            float delay=rand(0,.52f)+behind*.65f+(f.perched()?rand(.3f,.85f):0)
                +(i>=prior?.48f:0)+(26-f.pace)*.022f;
            release(f);
            f.reconsider=false;f.home=0;f.bumpUntil=0;
            if(!arrivalPath(f,y,direction))break;
            f.arriving=true;
            f.duration=clip((float)hypot(f.toX-f.fromX,f.toY-f.fromY)/(62+f.pace*2.5f)+.42f,.9f,3.65f);
            f.elapsed=-delay;
            earliest=min(earliest,delay);latest=max(latest,delay);
            count++;
        }
        float span=rand(.78f,1.45f)+.09f*count;
        for(int i=0;i<count;i++){
            Fly f=flies[i];
            f.elapsed=-.07f-span*(-f.elapsed-earliest)/max(.001f,latest-earliest);
        }
        still=quiet=0;
    }
    private boolean arrivalPath(Fly f,float y,int direction){
        float best=-1;
        for(int attempt=0;attempt<18;attempt++){
            float entry=attempt<11?clip(y+rand(-35,35),top+9,bottom-9):rand(top+9,bottom-9);
            float target=clip(entry+rand(-68,68),top+8,bottom-8);
            float reach=width*rand(.12f,.85f);
            float x=direction>0?reach:width-reach;
            if(clearance(x,target)<5||crowded(f,x,target))continue;
            float bend=rand(-1,1)*min(24,reach*.21f);
            float score=attempt<11?1.4f:0;
            for(int j=0;j<count;j++)if(abs(entry-flies[j].fromY)<19)score-=2;
            for(int j=1;j<=5;j++){
                float t=j/6f;
                float gap=clearance(direction>0?t*reach:width-t*reach,
                    entry+t*(target-entry)+4*t*(1-t)*bend);
                score+=clip(gap/7,0,1);
            }
            score+=rand(0,.65f);
            if(score<=best)continue;
            best=score;
            f.x=f.fromX=direction>0?-2:width+2;
            f.y=f.fromY=entry;f.toX=x;f.toY=target;f.bend=bend;
            if(score>6.3f)break;
        }
        return best>=0;
    }
    private void finishArrival(Fly f){
        if(!f.arriving)return;
        f.arriving=false;f.x=f.toX;f.y=f.toY;
        f.tilt=0;f.elapsed=f.duration;f.wait=rand(.25f,2);
    }
    void finishArrivals(){
        for(int i=0;i<count;i++)finishArrival(flies[i]);
    }
    // Sample over the visible surfaces, with a fresh place on each. Distance,
    // temperament and short-term memory bias a choice without defining a route.
    private boolean land(Fly f,boolean spawn){
        float total=0;
        long chosen=0;
        for(int j=0;j<areas();j++){
            Area a=bounds(j);
            if(a.kind==BLOCK||a.r-a.l<3)continue;
            boolean home=f.home==a.id&&time<f.homeUntil&&chance(.48f);
            if(!home&&a.id==f.last&&time<f.avoidUntil&&chance(.92f))continue;
            int side=a.kind==BOOK?(chance(.48f)?0:1+random.nextInt(3)):0;
            float u=rand(.015f,.985f),v=rand(.02f,.98f);
            if(!Float.isNaN(a.point)&&chance(.53f))u=(a.point-a.l)/(a.r-a.l);
            if(home){u=f.homeX;v=f.homeY;side=f.homeSide;}
            if(a.ink!=null){
                float seat=a.ink.seat(px(a,u,side)-a.ox,a.l-a.ox,a.r-a.ox);
                if(Float.isNaN(seat))continue;
                u=(a.ox+seat-a.l)/(a.r-a.l);
            }else if(a.kind==CAPITAL_O)u=.5f;
            else if(a.kind==BOOK||a.kind==RIM){
                // Avoid hanging an insect from the missing corner of a rounded edge.
                float pad=min(.45f,4/(a.r-a.l));
                u=clip(u,pad,1-pad);
                float inset=min(.45f,4/(a.b-a.t));
                v=clip(v,inset,1-inset);
            }
            float x=px(a,u,side),y=py(a,x,v,side);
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
        f.arriving=false;
        f.fromX=f.x;f.fromY=f.y;f.fromTilt=f.tilt;f.elapsed=0;
        float span=(float)hypot(f.toX-f.x,f.toY-f.y);
        f.duration=max(boost>1?.38f:.9f,span/(f.pace*boost)*rand(.84f,1.22f));
        f.bend=rand(-1,1)*min(boost>2?6:24,span*.44f);
        f.reconsider=boost==1&&chance(.08f+f.curiosity*.13f);
    }
    private void release(Fly f){
        f.turns=0;f.circling=false;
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
            if(f.circling&&!panel)continue;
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
    private boolean room(Area a){
        float x=(a.l+a.r)*.5f,mid=(a.t+a.b)*.5f;
        return clearance(x,a.t-2.6f)>=2&&clearance(x,a.b+2.6f)>=2&&
            max(clearance(a.l-3.7f,mid),clearance(a.r+3.7f,mid))>=2;
    }
    private boolean notice(Fly f){
        if(time<nextLoop||focus<.35f)return false;
        // A single chance per encounter, even if a title contains several Os.
        // Reservoir sampling weights nearby letters without favouring layout order.
        Area picked=null;
        float total=0;
        for(int i=0;i<areas();i++){
            Area a=bounds(i);
            if(a.kind!=CAPITAL_O)continue;
            float x=(a.l+a.r)*.5f,y=a.t-2.6f;
            float distance=(float)hypot(x-f.x,y-f.y);
            if(distance>72||crowded(f,x,y)||!room(a))continue;
            if(picked==null&&!chance(.045f+.065f*f.curiosity))return false;
            float weight=1-distance/100;
            total+=weight;
            if(picked==null||chance(weight/total))picked=a;
        }
        if(picked==null)return false;
        release(f);
        f.perch=picked.id;f.u=.5f;f.side=0;f.toX=(picked.l+picked.r)*.5f;f.toY=picked.t-2.6f;
        f.rx=(picked.r-picked.l)*.5f+3.7f;f.ry=(picked.b-picked.t)*.5f+2.6f;
        f.turns=chance(.74f)?2:3;f.direction=chance(.5f)?1:-1;
        nextLoop=time+rand(150,360);
        flight(f,1.24f);
        return true;
    }
    private void circle(Fly f,float t){
        float angle=t*f.turns*(float)(2*PI);
        angle+=.14f*(float)sin(angle)+.28f*(float)sin(PI*t);
        float wave=(float)sin(PI*t);
        float wiggle=wave*(1.35f+.85f*(float)sin(angle*.77f+f.phase));
        f.x=f.toX+f.direction*(f.rx+wiggle)*(float)sin(angle);
        f.y=f.toY+f.ry-(f.ry+wiggle)*(float)cos(angle);
        f.tilt=38*f.direction*(float)cos(angle);
        f.wings=.66f+.32f*(float)sin(time*22+f.phase);
        if(t>=1){
            f.x=f.toX;f.y=f.toY;
            depart(f);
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
    // Two neighbours answer once. Neither leaves its perch to make this happen.
    private void answer(float dt){
        if(duet.starts(dt,openShelf(focus)&&count>=2)){
            int pairs=0;
            for(int i=0;i<count;i++)for(int j=0;j<i;j++){
                Fly a=flies[i],b=flies[j];
                if(a.flying()||b.flying()||a.wait<4.6f||b.wait<4.6f)continue;
                double d=hypot(a.x-b.x,a.y-b.y);
                if(d<29||d>158||clearance(a.x,a.y)<2||clearance(b.x,b.y)<2)continue;
                if(duet.pick(++pairs)==0){first=a;second=b;}
            }
            if(pairs==0)duet.cancel();
        }
        if(!duet.active())return;
        if(first.flying()||second.flying()||clearance(first.x,first.y)<2||clearance(second.x,second.y)<2){
            duet.cancel();return;
        }
        float gain=(.28f+.42f*activity)*focus;
        first.shine+=duet.pulse(0,2.65f)*gain*max(0,1-first.shine);
        second.shine+=duet.pulse(1.66f,2.9f)*gain*max(0,1-second.shine);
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
                if(f.elapsed>=0){
                    float t=f.elapsed/f.duration;
                    if(f.circling)circle(f,t);
                    else advance(f,t,f.arriving?t*(1+t*(1-t)):t*t*(3-2*t),calm);
                }
            }else if((f.wait-=dt)<=0&&quiet==0&&moving<1+round(activity*2*focus)){
                if(!notice(f)){
                    if(f.perch!=0)depart(f);
                    else if(visit(f)||(chance(f.home!=0?.75f:.68f-.56f*f.curiosity)&&land(f,false))||openPoint(f,false))flight(f,1);
                    else f.wait=1;
                }
                if(f.flying())moving++;
            }
            if(!f.flying()&&dt>0)rest(f,calm,dt);
            if(f.homeUntil<time)f.home=0;
            double phase=f.phase+time*(.83+f.depth*.61);
            double pulse=.5+.5*sin(phase+.68*sin(time*.78+f.phase));
            double warmth=.8+.2*sin(time*.48-f.phase);
            f.shine=(float)((.25+.75*pulse*pulse)*warmth*(.7+.65*activity)*(.65+.35*f.depth)*(.46+.54*focus)*(1-.52*calm));
            if(f.circling)f.shine=max(f.shine,.32f+.18f*activity);
        }
        answer(dt);
    }
    // A resting fly leans around its feet. A hovering one rides the air.
    // Never accumulate offsets into its anchor or the next leg of its flight.
    private void rest(Fly f,float calm,float dt){
        double phase=f.phase+time*(1.12+.57*f.drift);
        float drift=(float)sin(phase+.42*sin(time*.91+f.phase));
        float lift=(float)cos(phase*1.27+.55*sin(time*.63+2*f.phase));
        float ease=1-.47f*calm;
        float smooth=dt/(dt+.16f);
        if(f.perch!=0){
            float dx=drift*.42f*ease,dy=lift*.19f*ease;
            boolean vertical=f.side==1||f.side==2;
            float x=f.toX+(vertical?dy:dx),y=f.toY+(vertical?dx:dy);
            if(clearance(x,y)>1.99f){f.x+=(x-f.x)*smooth;f.y+=(y-f.y)*smooth;}
            f.tilt=(f.side==1?-90:f.side==2?90:f.side==3?180:0)+drift*10;
            f.wings=.10f+.075f*lift+.105f*(float)pow(.5+.5*sin(phase*.53),8);
        }else{
            float reach=min(1,max(0,(clearance(f.toX,f.toY)-1.6f)*.38f))*ease;
            f.x+=(f.toX+drift*reach*(.75f+f.depth)-f.x)*smooth;
            f.y+=(f.toY+lift*reach*(1.12f+f.depth)-f.y)*smooth;
            f.tilt=drift*15;
            f.wings=.63f+.29f*(float)sin(time*(17+4*f.drift)+f.phase);
        }
    }
    private void advance(Fly f,float t,float k,float calm){
        float arc=k*(1-k)*4;
        float sway=(float)sin(f.phase+time*2.5*f.drift)*min(3,f.duration);
        f.x=f.fromX+(f.toX-f.fromX)*k+arc*(f.bend+sway);
        f.y=f.fromY+(f.toY-f.fromY)*k+arc*(sway*.6f-abs(f.bend)*.62f-2);
        f.tilt=arc*clip(f.toX-f.fromX,-52,52)+f.fromTilt*max(0,1-t*5);
        if(f.arriving){
            f.x=f.fromX+(f.toX-f.fromX)*k;
            f.y=f.fromY+(f.toY-f.fromY)*k+arc*(f.bend+1.6f*sway);
            f.tilt=signum(f.toX-f.fromX)*(23+15*arc)*(1-t);
        }
        float open=f.perch==0?1:min(1,(1-t)*6);
        f.wings=(.68f+.32f*(float)sin(time*(17+4*f.drift)+f.phase))*open;
        if(f.perch!=0&&f.turns==0){
            float angle=f.side==1?-90:f.side==2?90:f.side==3?180:0;
            f.tilt+=angle*(1-open);
        }
        if(f.reconsider&&t>.46f&&t<.76f){
            release(f);f.reconsider=false;
            if(openPoint(f,false)){flight(f,1);f.reconsider=false;}
        }
        if(!f.flying()){
            f.arriving=false;
            f.x=f.toX;f.y=f.toY;
            if(f.turns>0){
                f.circling=true;f.elapsed=0;
                f.duration=f.turns*clip((f.rx+f.ry)*.082f,1.14f,2.3f)*rand(.88f,1.18f);
                return;
            }
            f.wait=f.perch!=0?f.rest*rand(.34f,1.9f):rand(.25f,4);
            f.wait*=(1.48f-activity*.85f)*(1+calm*4);
        }
    }
}
