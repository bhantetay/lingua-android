package org.lingua.reader;

import android.animation.ValueAnimator;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import java.lang.ref.WeakReference;
import java.util.ArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import static java.lang.Math.*;

/** A single distant exposure behind the ink. Only the nearer lights need a frame clock. */
final class GalaxyPlate extends Drawable {
    private static final ExecutorService WORK=Executors.newSingleThreadExecutor();
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private static final ArrayList<WeakReference<GalaxyPlate>> waiting=new ArrayList<>();
    private static WeakReference<Bitmap> cached=new WeakReference<>(null);
    private static long currentSeed;
    private static boolean painting;
    private final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Path border=new Path();
    private final RectF destination=new RectF();
    private final float corner;
    private Bitmap image;
    private long appeared;
    private float width,height,offsetX,offsetY;
    private int opacity,alpha=255;
    private final Matrix motion=new Matrix();
    private Shader swell;
    private float lastPulse;

    static GalaxyPlate install(View target,long seed,boolean rounded){
        GalaxyPlate plate=new GalaxyPlate(seed,rounded?Design.SHEET*target.getResources().getDisplayMetrics().density:0);
        Drawable base=target.getBackground();
        target.setBackground(base==null?plate:new LayerDrawable(new Drawable[]{base,plate}));
        return plate;
    }
    private GalaxyPlate(long seed,float corner){
        this.corner=corner;
        if(currentSeed!=seed){
            currentSeed=seed;cached.clear();waiting.clear();painting=false;
        }
        image=cached.get();
        if(image!=null)return;
        waiting.add(new WeakReference<>(this));
        if(painting)return;
        painting=true;
        WORK.execute(()->{
            android.os.Process.setThreadPriority(android.os.Process.THREAD_PRIORITY_BACKGROUND);
            try{
                int[] pixels=new MilkyWay(seed).render();
                Bitmap result=Bitmap.createBitmap(pixels,MilkyWay.WIDTH,MilkyWay.HEIGHT,Bitmap.Config.ARGB_8888);
                result.prepareToDraw();
                MAIN.post(()->deliver(seed,result));
            }catch(OutOfMemoryError exhausted){
                MAIN.post(()->deliver(seed,null));
            }
        });
    }
    private static void deliver(long seed,Bitmap result){
        if(currentSeed!=seed)return;
        painting=false;cached=new WeakReference<>(result);
        for(WeakReference<GalaxyPlate> ref:waiting){
            GalaxyPlate plate=ref.get();
            if(plate==null)continue;
            plate.image=result;
            if(ValueAnimator.areAnimatorsEnabled())plate.appeared=SystemClock.uptimeMillis();
            plate.invalidateSelf();
        }
        waiting.clear();
    }
    // Share the window origin with the moving stars, even inside a bottom sheet.
    void align(float w,float h,float left,float top,int level,float focus){
        float weight=focus<=.26f?.08f:.31f+.69f*focus;
        int value=level==0?0:round((39+1.83f*level)*weight*(corner>0?.74f:1));
        if(opacity==value&&width==w&&height==h&&offsetX==left&&offsetY==top)return;
        opacity=value;width=w;height=h;offsetX=left;offsetY=top;
        float scale=max(min(w,h)/MilkyWay.WIDTH,max(w,h)/MilkyWay.HEIGHT);
        float r=scale*MilkyWay.WIDTH*.5f;
        destination.set(-r,-2*r,r,2*r);
        invalidateSelf();
    }
    // A shallow moving exposure gradient through the dust. A few alpha
    // levels over many seconds, with no new texture uploads or full-sky flash.
    void pulse(float time){
        if(swell==null||abs(time-lastPulse)<.62f)return;
        lastPulse=time;
        motion.setTranslate((float)sin(time*.163f)*241,(float)cos(time*.094f)*325);
        swell.setLocalMatrix(motion);
        invalidateSelf();
    }
    @Override protected void onBoundsChange(Rect rect){
        super.onBoundsChange(rect);
        if(corner<=0)return;
        border.reset();
        border.addRoundRect(new RectF(rect),new float[]{corner,corner,corner,corner,0,0,0,0},Path.Direction.CW);
    }
    @Override public void draw(Canvas canvas){
        if(image==null||opacity<=0||alpha==0)return;
        float fade=1;
        if(appeared!=0){
            fade=min(1,(SystemClock.uptimeMillis()-appeared)/530f);
            if(fade<1)invalidateSelf();else appeared=0;
        }
        paint.setAlpha(round(alpha*opacity/255f*fade));
        canvas.save();
        if(corner>0)canvas.clipPath(border);else canvas.clipRect(getBounds());
        canvas.translate(width*.5f-offsetX,height*.5f-offsetY);
        if(width>height)canvas.rotate(90);
        if(swell==null){
            swell=new LinearGradient(0,0,342,225,
                new int[]{0xffffffff,0xf6ffffff,0xf0ffffff,0xf5ffffff,0xfdffffff},null,Shader.TileMode.MIRROR);
            Shader stars=new BitmapShader(image,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);
            paint.setShader(new ComposeShader(stars,swell,PorterDuff.Mode.DST_IN));
        }
        canvas.translate(destination.left,destination.top);
        canvas.scale(destination.width()/image.getWidth(),destination.height()/image.getHeight());
        canvas.drawRect(0,0,image.getWidth(),image.getHeight(),paint);
        canvas.restore();
    }
    @Override public void setAlpha(int a){if(alpha!=a){alpha=a;invalidateSelf();}}
    @Override public void setColorFilter(ColorFilter f){paint.setColorFilter(f);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
