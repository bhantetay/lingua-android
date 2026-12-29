package org.lingua.reader;

import java.util.ArrayList;
import static java.lang.Math.*;

/** Shared visible geometry, in dp. A scene owns no Android views. */
abstract class Atmosphere {
    static final int BLOCK=0, BOOK=1, TEXT=2, RIM=3, CAPITAL_O=4;
    private static final int MAX_AREAS=384;
    static final class Area {
        float l,t,r,b,point;
        long id;
        int kind;
        InkEdge ink;
        float ox,oy;
        float roof(float x){
            if(ink==null)return t;
            float h=ink.height(x-ox);
            return h==Float.POSITIVE_INFINITY?t:max(t,oy+h);
        }
        float distance(float x,float y){
            if(kind!=CAPITAL_O){
                float gap=max(max(l-x,x-r),y-b);
                if(ink==null||gap>12||t-y>12)return max(gap,t-y);
                return max(gap,roof(x)-y);
            }
            // Measure to the tangent of the printed oval. A rectangular ink box
            // would hide the insect at each diagonal of an otherwise clear orbit.
            float rx=(r-l)*.5f,ry=(b-t)*.5f;
            float u=(x-l-rx)/rx,v=(y-t-ry)/ry;
            float radius=(float)sqrt(u*u+v*v);
            if(radius<=1)return 0;
            return radius*(radius-1)/(float)hypot(u/rx,v/ry);
        }
    }
    private final ArrayList<Area> areas=new ArrayList<>();
    private int areaCount;
    private boolean full;
    float width,height,top,bottom;
    boolean sheltered;
    boolean openShelf(float focus){
        return !sheltered&&!full&&focus>=.7f&&width>=180&&bottom-top>=200;
    }
    abstract void settle(int level,float focus);
    abstract void disturb(float left,float low,float right,float high,float dy,boolean panel);
    abstract void step(float seconds);
    abstract int size();

    void layout(float w,float h){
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
        a.ink=null;a.l=l;a.t=t;a.r=r;a.b=b;a.id=id;a.kind=kind;a.point=point;
    }
    void ink(int start,InkEdge edge,float x,float y){
        for(int i=start;i<areaCount;i++){
            Area a=areas.get(i);
            if(a.kind!=TEXT)continue;
            if(edge==null){a.kind=BLOCK;continue;}
            a.ink=edge;a.ox=x;a.oy=y;
        }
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
        for(int i=0;i<areaCount&&gap>0;i++){
            Area a=areas.get(i);
            if(y+gap<=a.t||y-gap>=a.b||x+gap<=a.l||x-gap>=a.r)continue;
            gap=min(gap,a.distance(x,y));
        }
        return full?0:gap;
    }
    static float clip(float x,float low,float high){return max(low,min(high,x));}
}
