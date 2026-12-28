package org.lingua.reader;

import java.util.ArrayList;
import java.util.Random;
import static java.lang.Math.*;

/** The only units here are dp and seconds. The shelf supplies visible geometry, never Views. */
final class Fireflies {
    static final int DEFAULT_LEVEL=45;
    private static final int LIMIT=8;
    private static final class Area {
        float left,top,right,bottom;
        String book;
        float distance(float x,float y){
            return max(max(left-x,x-right),max(top-y,y-bottom));
        }
    }
    static final class Fly {
        final float depth,pace,phase,rest;
        float x,y,fromX,fromY,toX,toY,bend,duration,elapsed,wait,shine,tilt,wings;
        String perch;
        Fly(Random random){
            depth=.45f+.55f*random.nextFloat();
            pace=11+random.nextFloat()*14;
            phase=random.nextFloat()*31;
            rest=5+random.nextFloat()*18;
        }
        boolean flying(){return elapsed<duration;}
    }
    private final Random random;
    private final ArrayList<Area> areas=new ArrayList<>();
    private final Fly[] flies=new Fly[LIMIT];
    private float width,height,activity,quiet;
    private double time;
    private int areaCount,count;
    Fireflies(long seed){
        random=new Random(seed);
        for(int i=0;i<flies.length;i++)flies[i]=new Fly(random);
    }
    int size(){return count;}
    Fly get(int i){return flies[i];}

    void layout(float w,float h){
        if(width!=w||height!=h)count=0;
        width=w;height=h;areaCount=0;
    }
    void area(float l,float t,float r,float b,String book){
        if(r<=0||b<=0||l>=width||t>=height||l>=r||t>=b)return;
        if(areaCount==areas.size())areas.add(new Area());
        Area a=areas.get(areaCount++);
        a.left=l;a.top=t;a.right=r;a.bottom=b;a.book=book;
    }
    // Covers occlude naturally. Keep even the edge of a halo off labels and controls.
    float clearance(float x,float y,boolean includeCovers){
        float gap=40;
        for(int i=0;i<areaCount;i++){
            Area a=areas.get(i);
            if(includeCovers||a.book==null)gap=min(gap,a.distance(x,y));
        }
        return gap;
    }
    void settle(int level,boolean fastScroll){
        activity=max(0,min(100,level))*.01f;
        if(activity==0||width<24||height<20){count=0;return;}
        if(fastScroll)quiet=.65f;
        int target=min(2+round(6*activity),max(2,round(width*height/19000f)+2));
        count=min(count,target);
        for(int i=0;i<count;i++){
            Fly f=flies[i];
            if(f.perch==null)continue;
            Area a=null;
            for(int j=0;j<areaCount;j++){
                if(f.perch.equals(areas.get(j).book)){a=areas.get(j);break;}
            }
            if(fastScroll||a==null||a.top<5||a.top>height||abs(a.top-2-f.toY)>14||
                    f.toX<a.left||f.toX>a.right||clearance(f.toX,a.top-2,false)<4){
                lift(f);
            }else{
                f.toY=a.top-2;
                if(!f.flying())f.y=f.toY;
            }
        }
        // Establish the scene with one rested light and scattered, independent neighbours.
        while(count<target){
            Fly f=flies[count];
            f.perch=null;f.duration=f.elapsed=f.wings=f.tilt=0;
            if(!(count==0&&land(f))&&!openPoint(f,true))break;
            f.x=f.toX;f.y=f.toY;
            f.wait=f.perch!=null?f.rest*.52f:random.nextFloat()*(count==1?.65f:5f);
            count++;
        }
        step(0);
    }
    private boolean crowded(Fly f,float x,float y){
        for(int j=0;j<count;j++){
            Fly other=flies[j];
            if(other!=f&&abs(other.toX-x)<34&&abs(other.toY-y)<32)return true;
        }
        return false;
    }
    private boolean land(Fly f){
        if(areaCount==0)return false;
        int start=random.nextInt(areaCount);
        for(int j=0;j<areaCount;j++){
            Area a=areas.get((j+start)%areaCount);
            if(a.book==null||a.top<5||a.top>height||a.right-a.left<25)continue;
            float x=a.left+(.15f+.42f*random.nextFloat())*(a.right-a.left),y=a.top-2;
            if(x<4||x>width-4||clearance(x,y,false)<5||crowded(f,x,y))continue;
            if(count>0&&hypot(x-f.x,y-f.y)>128)continue;
            f.perch=a.book;f.toX=x;f.toY=y;
            return true;
        }
        return false;
    }
    private boolean openPoint(Fly f,boolean spawn){
        for(int i=0;i<48;i++){
            float x,y;
            if(spawn){
                x=5+random.nextFloat()*(width-10);y=5+random.nextFloat()*(height-10);
            }else{
                double angle=random.nextDouble()*PI*2;
                float distance=14+random.nextFloat()*76;
                x=f.x+(float)cos(angle)*distance;y=f.y+(float)sin(angle)*distance;
                if(x<4||y<4||x>width-4||y>height-4)continue;
            }
            if(clearance(x,y,true)<(i<22?7:4)||crowded(f,x,y))continue;
            f.toX=x;f.toY=y;return true;
        }
        // A fling can put a wide cover over the whole local flight range.
        // Keep flying behind it toward a more distant gap instead of staying trapped.
        return !spawn&&clearance(f.x,f.y,true)<=0&&openPoint(f,true);
    }
    private void startFlight(Fly f){
        f.fromX=f.x;f.fromY=f.y;f.elapsed=0;
        float span=(float)hypot(f.toX-f.x,f.toY-f.y);
        f.duration=max(1.15f,span/f.pace);
        f.bend=(random.nextFloat()-.5f)*min(36,span*.52f);
    }
    private void lift(Fly f){
        f.perch=null;f.wait=0;
        if(f.y<28&&openPoint(f,false)){
            startFlight(f);return;
        }
        f.toX=max(5,min(width-5,f.x+random.nextFloat()*42-21));
        f.toY=max(5,f.y-14-random.nextFloat()*11);
        startFlight(f);
    }
    void step(float seconds){
        // A dropped frame or a trip outside the app should never launch a catch-up flight.
        float dt=max(0,min(.08f,seconds));
        time+=dt;quiet=max(0,quiet-dt);
        int moving=0;
        for(int i=0;i<count;i++)if(flies[i].flying())moving++;
        for(int i=0;i<count;i++){
            Fly f=flies[i];
            if(f.flying()){
                f.elapsed=min(f.duration,f.elapsed+dt);
                float t=f.elapsed/f.duration,k=t*t*(3-2*t);
                float arc=k*(1-k)*4;
                // A curved glide, then a smaller correction as the feet reach the edge.
                float drift=(float)sin(f.phase+time*2.6)*min(3,f.duration);
                f.x=f.fromX+(f.toX-f.fromX)*k+arc*(f.bend+drift);
                f.y=f.fromY+(f.toY-f.fromY)*k-arc*(abs(f.bend)*.72f+2-drift*.5f);
                f.tilt=arc*max(-52,min(52,f.toX-f.fromX));
                f.wings=arc*(.6f+.4f*(float)sin(time*23+f.phase));
                if(!f.flying()){
                    f.x=f.toX;f.y=f.toY;
                    f.wait=f.perch!=null?f.rest*(.6f+random.nextFloat()):.3f+random.nextFloat()*3;
                    f.wait*=1.45f-activity*.8f;
                }
            }else if((f.wait-=dt)<=0&&quiet==0&&moving<1+round(activity*2)){
                if(f.perch!=null)lift(f);
                else if((random.nextFloat()<.38f&&land(f))||openPoint(f,false))startFlight(f);
                else f.wait=1;
                if(f.flying())moving++;
            }
            // Two slow, unrelated envelopes give each glow a soft rise and a long lull.
            double phase=f.phase+time*(.83+f.depth*.61);
            double pulse=.5+.5*sin(phase+.68*sin(time*.78+f.phase));
            double warmth=.8+.2*sin(time*.48-f.phase);
            f.shine=(float)((.25+.75*pulse*pulse)*warmth*(.7+.65*activity)*(.65+.35*f.depth));
        }
    }
}
