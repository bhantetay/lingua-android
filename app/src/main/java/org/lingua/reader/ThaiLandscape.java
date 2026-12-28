package org.lingua.reader;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.util.LruCache;
import android.view.View;
import android.view.ViewTreeObserver;
import androidx.core.graphics.PathParser;
import java.lang.ref.WeakReference;
import java.util.Calendar;
import java.util.Random;
import java.util.concurrent.*;
import static java.lang.Math.*;
import static org.lingua.reader.ValleyLight.*;

/** The Research header. Only the clock, logical word count and pixel width leave the UI thread. */
final class ThaiLandscape extends View {
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private static final ThreadPoolExecutor WORKER=new ThreadPoolExecutor(0,1,15,TimeUnit.SECONDS,
        new LinkedBlockingQueue<>(),r->new Thread(()->{
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);r.run();
        },"Thai landscape"));
    // Different dictionaries at the same growth stage can reuse the same scene.
    // At 720px this holds three recent word counts. A minute change replaces the
    // old version in place. No dictionary contents or Activity references are cached.
    private static final LruCache<Integer,ThaiPanorama> SCENES=new LruCache<Integer,ThaiPanorama>(8*1024){
        @Override protected int sizeOf(Integer words,ThaiPanorama p){
            return (p.sky.getAllocationByteCount()+p.land.getAllocationByteCount()+p.bank.getAllocationByteCount()
                +p.clouds.getAllocationByteCount()+p.lake.getAllocationByteCount()+1023)/1024;
        }
    };
    private final int words;
    private final PowerManager power;
    private final Rect visible=new Rect();
    private final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final RectF destination=new RectF();
    private final Path wings=new Path();
    private static final int ROWS=80;
    private final float[] ripples=new float[8*(ROWS+1)];
    private final float[] dots=new float[224*4];
    private final Runnable clock=()->refresh(true);
    private ThaiPanorama scene;
    private Runnable pending;
    private int request;
    private boolean moving;
    private boolean wasVisible;
    private final ViewTreeObserver.OnScrollChangedListener scroll=()->{
        // A scrolled-out hardware layer can return without calling onDraw.
        if(moving&&!wasVisible&&getLocalVisibleRect(visible))invalidate();
    };
    private static int minute(){
        Calendar time=Calendar.getInstance();
        return 60*time.get(Calendar.HOUR_OF_DAY)+time.get(Calendar.MINUTE);
    }
    // The single worker rechecks the cache in case Personal just prepared this scene.
    private static ThaiPanorama render(int width,int time,int words){
        ThaiPanorama p=SCENES.get(words);
        if(matches(p,width,time,words))return p;
        p=new ThaiPanorama(new ValleyLight(time,words),width);
        SCENES.put(words,p);
        return p;
    }
    // Called on the main thread. Keep just the latest queued warm-up, even when
    // a previous dictionary is still rendering. Never capture the activity.
    private static Runnable warmup;
    static void warm(int screenWidth,int count){
        int words=min(count,3000),width=min(1080,max(540,screenWidth));
        if(warmup!=null)WORKER.remove(warmup);
        if(matches(SCENES.get(words),width,minute(),words))return;
        warmup=()->render(width,minute(),words);
        WORKER.execute(warmup);
    }
    public ThaiLandscape(Context context){this(context,0);}
    ThaiLandscape(Context context,int count){
        super(context);
        words=max(0,min(count,3000));
        power=context.getSystemService(PowerManager.class);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        Random random=new Random(713);
        for(int i=0;i<dots.length;i++)dots[i]=random.nextFloat();
    }
    @Override protected void onMeasure(int w,int h){
        int width=MeasureSpec.getSize(w);
        int height=round(width*610f/1800);
        setMeasuredDimension(width,resolveSize(height,h));
    }
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
        super.onSizeChanged(w,h,oldW,oldH);
        refresh(false);
    }
    @Override public void onVisibilityAggregated(boolean shown){
        super.onVisibilityAggregated(shown);
        if(shown)refresh(false);else stop();
    }
    @Override public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);
        if(focused)refresh(false);else moving=false;
    }
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();
        getViewTreeObserver().addOnScrollChangedListener(scroll);
    }
    @Override protected void onDetachedFromWindow(){
        getViewTreeObserver().removeOnScrollChangedListener(scroll);
        stop();super.onDetachedFromWindow();
    }
    private void stop(){
        moving=false;removeCallbacks(clock);request++;
        if(pending!=null){WORKER.remove(pending);pending=null;}
    }
    private void refresh(boolean ticking){
        stop();
        if(!isAttachedToWindow()||!isShown()||getWindowVisibility()!=VISIBLE||getWidth()==0)return;
        moving=hasWindowFocus()&&ValueAnimator.areAnimatorsEnabled()&&(power==null||!power.isPowerSaveMode());
        postDelayed(clock,60040-System.currentTimeMillis()%60000);
        int width=min(1080,max(540,getWidth())),time=minute(),count=words,ticket=request;
        ThaiPanorama cached=SCENES.get(count);
        if(matches(cached,width,time,count)){scene=cached;invalidate();return;}
        // A retained view can still contain yesterday's light. Drop it before
        // the first draw, even if the worker hasn't finished the new artwork.
        // A new View may arrive during a minute rollover or width change.
        // Reuse the existing layers while the exact resolution finishes.
        if(cached!=null&&cached.light.canShow(time,true))scene=cached;
        if(scene==null||!scene.light.canShow(time,ticking||scene==cached)){
            scene=null;
            ValleyLight l=new ValleyLight(time,count);
            brush.setShader(new LinearGradient(0,0,0,max(getHeight(),1),new int[]{l.zen,l.horizon,l.deep},null,Shader.TileMode.CLAMP));
            invalidate();
        }
        WeakReference<ThaiLandscape> target=new WeakReference<>(this);
        pending=()->{
            ThaiPanorama next=render(width,minute(),count);
            MAIN.post(()->{
                ThaiLandscape v=target.get();
                if(v!=null&&v.request==ticket&&v.isAttachedToWindow()){
                    if(next.light.minute!=minute()){v.refresh(false);return;}
                    v.pending=null;v.scene=next;v.invalidate();
                }
            });
        };
        WORKER.execute(pending);
    }
    private static boolean matches(ThaiPanorama p,int width,int minute,int words){
        return p!=null&&p.width==width&&p.light.minute==minute&&p.light.words==words;
    }
    private void layer(Canvas c,Bitmap bitmap,float x,float width,float height){
        destination.set(x,0,x+width,height);c.drawBitmap(bitmap,null,destination,brush);
    }
    @Override protected void onDraw(Canvas c){
        if(scene==null){c.drawRect(0,0,getWidth(),getHeight(),brush);return;}
        double t=ValueAnimator.areAnimatorsEnabled()?SystemClock.uptimeMillis()*.001:0;
        c.save();c.scale(getWidth()/1800f,getHeight()/610f);
        brush.setShader(null);brush.setColor(Color.WHITE);brush.setStyle(Paint.Style.FILL);
        layer(c,scene.sky,0,1800,373);
        layer(c,scene.clouds,(float)(-110+107*sin(t*.019)),2020,290);
        layer(c,scene.land,0,1800,373);
        water(c,t);
        details(c,scene.light,t);
        brush.setColor(Color.WHITE);layer(c,scene.bank,0,1800,610);
        wind(c,scene.light,t);
        c.restore();
        wasVisible=getLocalVisibleRect(visible);
        if(moving&&wasVisible)postInvalidateDelayed(35);
    }
    // One mesh moves only the reflections. Its outside vertices stay pinned to the banks.
    private void water(Canvas c,double t){
        for(int row=0,i=0;row<=ROWS;row++){
            float y=row*239f/ROWS,h=371+y;
            float drift=(float)(sin(t*1.3+y*.47+7*cos(y*.15+t*.35))*(1.8+y*.037));
            ripples[i++]=0;ripples[i++]=h;
            ripples[i++]=600+drift;ripples[i++]=h;
            ripples[i++]=1200+drift;ripples[i++]=h;
            ripples[i++]=1800;ripples[i++]=h;
        }
        c.drawBitmapMesh(scene.lake,3,ROWS,ripples,0,null,0,brush);
    }
    private void wind(Canvas c,ValleyLight l,double t){
        wings.rewind();
        for(int i=0;i<40;i++){
            float x=i<24?156+270*dots[4*i]:1356+404*dots[4*i],height=13+68*dots[4*i+1];
            float dx=(float)(-24+66*dots[4*i+2]+6*cos(t*.72+x*.02)+2*sin(t*1.14))*(i<24?1:-1);
            wings.moveTo(x,613);wings.quadTo(x,613-height*.66f,x+dx,613-height);
            wings.quadTo(x-dx*.11f,614-height*.6f,x-5,614);
        }
        brush.setColor(mix(l.dark,0xff040c17,.62));c.drawPath(wings,brush);
        double glow=clamp(l.night+l.warm*.42);
        if(glow>.1)for(int i=800;i<dots.length;i+=4){
            double b=dots[i+1]*23,x=(i%8==0?110:1370)+370*dots[i]+14*sin(t*.3+b),y=425+167*dots[i+2]+6*cos(t*.55+b);
            double a=clamp(.2+.76*sin(t*.67+b*17))*glow;
            oval(c,x,y,6,6,alpha(0xffe9fe73,a*.17));oval(c,x,y,2,2,alpha(0xfffff792,a));
        }
    }
    private void oval(Canvas c,double x,double y,double w,double h,int color){
        brush.setColor(color);c.drawOval((float)(x-w),(float)(y-h),(float)(x+w),(float)(y+h),brush);
    }
    private static final float[][] BIRDS={{0,0,1.05f,0},{-71,22,.76f,2},{53,23,.57f,3},{-125,44,.5f,6},{106,38,.39f,8}};
    private void details(Canvas c,ValleyLight l,double t){
        if(l.night<1)for(float[] bird:BIRDS){
            float h=(float)(6+6*sin(t*3.6+bird[3]));
            wings.rewind();wings.moveTo(-15,-h);wings.quadTo(-5,-7,0,1);wings.quadTo(5,-6,15,-h-1);
            wings.quadTo(6,-3,0,4);wings.quadTo(-8,-5,-15,-h);
            c.save();c.translate((float)(778+bird[0]+141*sin(t*.0539-.63)),(float)(76+bird[1]+7*sin(t*.27+bird[3])+11*sin(t*.06)));
            c.scale(bird[2],bird[2]);brush.setColor(alpha(l.dark,.85*(1-l.night)));c.drawPath(wings,brush);c.restore();
        }
        for(int i=0;i<800;i+=4){
            double f=dots[i],b=dots[i+1]*23,v=dots[i+2],p=v*v,r=dots[i+3];
            if(i<640){
                double x=l.lx+(f-.5)*(102+172*p)+14*sin(t*.47+b);
                double a=l.beam*(1-abs(f-.5)*1.98)*(.79-.29*p)*(.56+.41*sin(b+t*1.93));
                if(a>.04)oval(c,x,373+p*229,2+r*(9+17*p),.7+p*.58,alpha(l.beamColor,a));
            }else if(i<800&&l.night>.1){
                oval(c,300+f*1200,v*120,1+r,1+r,alpha(Color.WHITE,.41*l.night*(1+sin(t*1.7+b))));
            }
        }
        double jetty=l.grow(388,432)*clamp(l.night+l.warm*.55);
        if(jetty>0)for(int i=0;i<33;i++)
            oval(c,837+sin(i*23.1+t*.69)*5,527+i*2,1+4*abs(sin(i-t)),.75,alpha(0xffffbd61,jetty*.72*(1-i/33.)));
        if(l.words>70)boat(c,l,t,1010+62*sin(t*.021-1),416,.27f,l.grow(70,770),false);
        if(l.words>417){
            double x=1280+43*sin(t*.033),y=496+sin(t*.37)*2,p=l.grow(417,674);
            c.save();c.translate((float)x,(float)y+3);c.scale(1,-.56f);boat(c,l,t,0,0,.95f,p*.26,true);c.restore();
            boat(c,l,t,x,y,.95f,p,true);
            for(int i=0;i<12;i++)oval(c,x+46*sin(i*13.28+t*.37),y+5+i*1.8,4+6*abs(cos(i*3.8)),.8,alpha(l.water,p*.6));
        }
    }
    private static final Path HULL=PathParser.createPathFromPathData("M-101-19Q-33-9 79-17L98-41L107-42Q94-15 74 0Q9 7-92-2ZM-95-30H-72V-17H-95Z");
    private static final Path STRIPE=PathParser.createPathFromPathData("M-99-14Q-22-2 86-13L103-39M100-40q-4 9-15 11t-13 7");
    private static final Path TRIM=PathParser.createPathFromPathData("M-105-20Q-30-8 79-17L103-46M100-42q-2 9-14 10t-17 8");
    private static final Path COVER=PathParser.createPathFromPathData("M-80-41Q-71-48-49-48L23-48Q33-48 42-41Z");
    private void boat(Canvas c,ValleyLight l,double t,double x,double y,float scale,double a,boolean full){
        c.save();c.translate((float)x,(float)(y+sin(t*1.16)*1.1));c.scale(scale,scale);c.rotate((float)(.52*sin(t*1.2)));
        int hull=alpha(mix(l.dark,0xff511d1a,.21),a),gold=alpha(mix(l.glint,l.field,.28),a);
        oval(c,-5,2,121,2,alpha(l.dark,a*.72));
        brush.setColor(hull);c.drawPath(HULL,brush);
        brush.setStrokeWidth(3);c.drawLine(-73,-19,-144,5,brush);c.drawLine(97,-35,108,-54,brush);
        if(full){
            c.drawLine(-67,-11,-71,-43,brush);c.drawLine(-3,-11,-7,-43,brush);c.drawLine(29,-11,25,-43,brush);
            brush.setColor(alpha(mix(l.ridge,l.dark,.53),a));c.drawPath(COVER,brush);
            brush.setColor(gold);c.drawLine(-80,-41,42,-41,brush);
        }
        brush.setStyle(Paint.Style.STROKE);brush.setStrokeWidth(4);
        brush.setColor(alpha(mix(0xffda6428,l.dark,.22+.62*l.night),a));c.drawPath(STRIPE,brush);
        brush.setStrokeWidth(2);brush.setColor(gold);c.drawPath(TRIM,brush);brush.setStyle(Paint.Style.FILL);c.restore();
    }
}
