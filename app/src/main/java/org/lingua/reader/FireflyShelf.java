package org.lingua.reader;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.os.PowerManager;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import androidx.recyclerview.widget.RecyclerView;
import static java.lang.Math.*;

/** Draw beneath the actual shelf. The child owns every touch, cover and accessibility label. */
final class FireflyShelf extends FrameLayout {
    private final Fireflies swarm;
    private final PowerManager power;
    private final float density;
    private final Rect visible=new Rect();
    private final Paint light=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Shader amber,green;
    private int level;
    private boolean active,scheduled,geometryDirty=true,fling;
    private long previous,checkPower;
    private final Runnable frame=this::tick;
    private void tick(){
        scheduled=false;
        if(!active)return;
        long now=SystemClock.uptimeMillis();
        if(now>=checkPower){
            if(!allowed()){stop();return;}
            checkPower=now+1500;
        }
        swarm.step((now-previous)*.001f);
        previous=now;
        invalidate();
    }

    // Give layout tools a reproducible preview without a Library or saved books.
    public FireflyShelf(Context context){this(new FrameLayout(context),new Fireflies(0),Fireflies.DEFAULT_LEVEL);}
    FireflyShelf(ViewGroup content,Fireflies swarm,int level){
        super(content.getContext());
        this.swarm=swarm;this.level=level;
        density=getResources().getDisplayMetrics().density;
        power=getContext().getSystemService(PowerManager.class);
        setWillNotDraw(false);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        amber=glow(0xfff6ae38);
        green=glow(0xffcadd68);
        addView(content,new LayoutParams(-1,-1));
        if(content instanceof RecyclerView shelf){
            shelf.addOnScrollListener(new RecyclerView.OnScrollListener(){
                @Override public void onScrolled(RecyclerView rv,int dx,int dy){
                    geometryDirty=true;
                    fling|=abs(dy)>10*density;
                    invalidate();
                }
            });
        }
    }
    private Shader glow(int rgb){
        int tint=rgb&0x00ffffff;
        return new RadialGradient(0,0,1,new int[]{rgb,tint|0xb0000000,tint|0x49000000,tint|0x14000000,tint},
                new float[]{0,.055f,.18f,.48f,1},Shader.TileMode.CLAMP);
    }
    void intensity(int value){
        level=value;geometryDirty=true;refresh();
    }
    private boolean allowed(){
        return ValueAnimator.areAnimatorsEnabled()&&(power==null||!power.isPowerSaveMode());
    }
    private void stop(){
        active=scheduled=false;removeCallbacks(frame);
    }
    private void refresh(){
        stop();
        if(level>0&&isAttachedToWindow()&&isShown()&&getWindowVisibility()==VISIBLE&&hasWindowFocus()&&allowed()){
            previous=SystemClock.uptimeMillis();checkPower=previous+1500;
            active=true;
        }
        invalidate();
    }
    @Override public void onVisibilityAggregated(boolean shown){
        super.onVisibilityAggregated(shown);
        if(shown)refresh();else stop();
    }
    @Override public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);
        if(focused)refresh();else stop();
    }
    @Override protected void onDetachedFromWindow(){
        stop();super.onDetachedFromWindow();
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        super.onLayout(changed,l,t,r,b);geometryDirty=true;invalidate();
    }

    // Only attached rows are traversed, and only after a change. Covers hide flight
    // naturally. Include every other painted leaf, including the menu over each cover.
    private void map(View view,float x,float y){
        if(view.getVisibility()!=VISIBLE||view.getWidth()==0||view.getHeight()==0)return;
        x+=view.getX()/density;y+=view.getY()/density;
        float right=x+view.getWidth()/density,bottom=y+view.getHeight()/density;
        if(view instanceof BookJacket book){
            swarm.area(x,y,right,bottom,book.bookId);
        }else if(view instanceof ViewGroup group){
            if(group.isClickable()&&group.getWidth()<=Design.TOUCH*density){
                swarm.area(x,y,right,bottom,null);
                return;
            }
            for(int i=0;i<group.getChildCount();i++)
                map(group.getChildAt(i),x-view.getScrollX()/density,y-view.getScrollY()/density);
        }else if(view.getClass()!=View.class||view.getBackground()!=null){
            swarm.area(x,y,right,bottom,null);
        }
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        if(level==0)return;
        if(geometryDirty){
            swarm.layout(getWidth()/density,getHeight()/density);
            map(getChildAt(0),0,0);
            swarm.settle(level,fling);
            geometryDirty=fling=false;
        }
        c.save();c.scale(density,density);
        boolean flying=false;
        for(int i=0;i<swarm.size();i++){
            Fireflies.Fly f=swarm.get(i);
            flying|=f.flying();
            float gap=swarm.clearance(f.x,f.y,false);
            if(gap<=3)continue;
            float energy=min(1,f.shine)*min(1,(gap-3)*.28f);
            float radius=min(gap-1,(13+12*f.depth)*(.75f+.4f*energy));
            boolean gold=f.phase<21;
            c.save();c.translate(f.x,f.y);
            c.save();c.scale(radius,radius);
            light.setShader(gold?amber:green);light.setAlpha(round(energy*242));
            c.drawCircle(0,0,1,light);c.restore();
            light.setShader(null);
            c.rotate(f.tilt);
            if(f.depth>.78f&&f.wings>0){
                light.setColor(0xfff9f1c9);light.setAlpha(round(96*energy*f.wings));
                float tip=1.25f+1.2f*f.wings;
                c.drawOval(-tip,-2.4f,0,-.65f,light);
                c.drawOval(0,-2.4f,tip,-.65f,light);
            }
            light.setColor(gold?0xfffff0ac:0xfff4ffb2);
            light.setAlpha(round(255*min(1,energy*1.5f)));
            c.drawOval(-1.12f*f.depth,-1.5f*f.depth,1.12f*f.depth,1.5f*f.depth,light);
            c.restore();
        }
        c.restore();
        if(active&&!scheduled&&swarm.size()>0&&getLocalVisibleRect(visible)){
            scheduled=true;
            postOnAnimationDelayed(frame,flying?23:60);
        }
    }
}
