package org.lingua.reader;

import android.animation.ValueAnimator;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Build;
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
    private static final class Exposure {
        final Bitmap sky,page,veil;
        Exposure(long seed){
            int[] pixels=new MilkyWay(seed).render();
            sky=Bitmap.createBitmap(pixels,MilkyWay.WIDTH,MilkyWay.HEIGHT,Bitmap.Config.ARGB_8888);
            sky.prepareToDraw();
            MilkyWay.developPage(pixels);
            page=Bitmap.createBitmap(pixels,MilkyWay.WIDTH/2,MilkyWay.HEIGHT/2,Bitmap.Config.ARGB_8888);
            page.prepareToDraw();
            // Before API 28 a hardware ComposeShader needs two distinct shader types.
            if(Build.VERSION.SDK_INT<28){veil=null;return;}
            // A small seamless transmission map. Only the exposure moves through
            // the filaments, never the stars or the shape of the Milky Way.
            int n=128;
            for(int y=0;y<n;y++)for(int x=0;x<n;x++){
                double u=x*2*PI/n,v=y*2*PI/n;
                double p=u+sin(v)+.42*cos(2*u+v),q=v+.62*cos(2*u-v);
                double light=.49*sin(2*p+q)+.32*cos(3*q-p)+.19*sin(4*p-3*q);
                int a=(int)round(228+27*light);
                pixels[y*n+x]=(a<<24)|0xffffff;
            }
            veil=Bitmap.createBitmap(pixels,n,n,Bitmap.Config.ARGB_8888);
            veil.prepareToDraw();
        }
    }
    private static WeakReference<Exposure> cached=new WeakReference<>(null);
    private static long currentSeed;
    private static boolean painting;
    private final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Path border=new Path();
    private final RectF destination=new RectF();
    private final float corner;
    private Exposure image;
    private long appeared;
    private float width,height,offsetX,offsetY;
    private int opacity,alpha=255;
    private final Matrix motion=new Matrix();
    private Shader swell;
    private boolean reading;
    void reading(boolean enabled){
        if(reading==enabled)return;
        reading=enabled;swell=null;paint.setShader(null);
        invalidateSelf();
    }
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
                Exposure result=new Exposure(seed);
                MAIN.post(()->deliver(seed,result));
            }catch(OutOfMemoryError exhausted){
                MAIN.post(()->deliver(seed,null));
            }
        });
    }
    private static void deliver(long seed,Exposure result){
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
        int value=level==0?0:round((42+2.0f*level)*weight*(corner>0?.74f:1));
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
        if(abs(time-lastPulse)<.32f)return;
        lastPulse=time;
        if(swell!=null){moveVeil();invalidateSelf();}
    }
    private void moveVeil(){
        if(image.veil==null){
            motion.setTranslate(178*(float)sin(lastPulse*.117f),214*(float)sin(lastPulse*.081f));
        }else{
            motion.setScale(7,9);
            motion.postTranslate((lastPulse*17)%896+63*(float)sin(lastPulse*.17f),
                -(lastPulse*11)%1152+81*(float)sin(lastPulse*.103f));
        }
        swell.setLocalMatrix(motion);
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
            swell=image.veil==null?new LinearGradient(0,0,283,117,
                new int[]{0xfcffffff,0xe4ffffff,0xceffffff,0xe8ffffff,0xfaffffff},null,Shader.TileMode.MIRROR)
                :new BitmapShader(image.veil,Shader.TileMode.REPEAT,Shader.TileMode.REPEAT);
            moveVeil();
            Shader stars=new BitmapShader(reading?image.page:image.sky,Shader.TileMode.CLAMP,Shader.TileMode.CLAMP);
            if(reading){
                Matrix size=new Matrix();
                size.setScale(2,2);stars.setLocalMatrix(size);
            }
            paint.setShader(new ComposeShader(stars,swell,PorterDuff.Mode.DST_IN));
        }
        canvas.translate(destination.left,destination.top);
        canvas.scale(destination.width()/image.sky.getWidth(),destination.height()/image.sky.getHeight());
        canvas.drawRect(0,0,image.sky.getWidth(),image.sky.getHeight(),paint);
        canvas.restore();
    }
    @Override public void setAlpha(int a){if(alpha!=a){alpha=a;invalidateSelf();}}
    @Override public void setColorFilter(ColorFilter f){paint.setColorFilter(f);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
