package org.lingua.reader;

import android.content.res.AssetManager;
import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import java.io.IOException;
import java.lang.ref.WeakReference;
import java.time.ZonedDateTime;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import static java.lang.Math.*;

/** A single room in window coordinates, even when viewed through a sheet. */
final class LibraryBackdrop extends Drawable {
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private static final class Room {
        final Bitmap shelves,beam,amber;
        final Map<String,LibrarySun.Point> zones;
        Room(boolean wide,AssetManager assets){
            Lamplight room=new Lamplight(wide);
            shelves=Bitmap.createBitmap(room.render(),room.width,room.height,Bitmap.Config.ARGB_8888);
            shelves.prepareToDraw();
            // Cache the shafts as an opacity mask. The angle and colour can
            // change all day without rendering the shelves or uploading textures.
            int w=512,h=256;
            int[] pixels=new int[w*h];
            for(int y=0;y<h;y++)for(int x=0;x<w;x++)
                pixels[y*w+x]=round(255*LibrarySun.beam(1.4f*(x/(float)w-.5f),y/(float)h))<<24;
            beam=Bitmap.createBitmap(pixels,w,h,Bitmap.Config.ARGB_8888).extractAlpha();
            beam.prepareToDraw();
            for(int y=0;y<h;y++)for(int x=0;x<w;x++)
                pixels[y*w+x]=min(255,round(225*Lamplight.light(x/(float)w,y/(float)h)))<<24;
            amber=Bitmap.createBitmap(pixels,w,h,Bitmap.Config.ARGB_8888).extractAlpha();
            amber.prepareToDraw();
            zones=readZones(assets);
        }
        private static Map<String,LibrarySun.Point> readZones(AssetManager assets){
            try{return LibrarySun.zones(assets.open("library-zones.txt"));}
            catch(IOException missing){return Collections.emptyMap();}
        }
    }
    private static CompletableFuture<Room> portrait,landscape;
    private final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF window=new RectF();
    private final Path border=new Path();
    private final LibraryLamp lamp=new LibraryLamp();
    // A small feathered veil under the text. Reuse it while only flames or
    // dust move. Overlapping lines share the strongest shade, never stack.
    private Bitmap shade;
    private int[] opacity;
    void protect(){
        int cols=min(256,max(1,round(model.width/5))),rows=min(256,max(1,round(model.height/5)));
        if(shade==null||shade.getWidth()!=cols||shade.getHeight()!=rows){
            shade=Bitmap.createBitmap(cols,rows,Bitmap.Config.ARGB_8888);
            opacity=new int[cols*rows];
        }
        java.util.Arrays.fill(opacity,model.saturated()?0xff15171a:0);
        float dx=model.width/cols,dy=model.height/rows;
        for(int i=0;i<model.areas()&&!model.saturated();i++){
            Atmosphere.Area a=model.bounds(i);
            if(a.kind==Atmosphere.BOOK||a.kind==Atmosphere.CAPITAL_O||a.b-a.t<2)continue;
            int left=max(0,(int)((a.l-81)/dx)),right=min(cols,1+(int)((a.r+81)/dx));
            int top=max(0,(int)((a.t-62)/dy)),bottom=min(rows,1+(int)((a.b+62)/dy));
            for(int y=top;y<bottom;y++){
                float v=(y+.5f)*dy;
                float fy=Lamplight.soft(max(0,max(a.t-v,v-a.b)-2)/60);
                for(int x=left;x<right;x++){
                    float u=(x+.5f)*dx;
                    int n=round(255*fy*Lamplight.soft(max(0,max(a.l-u,u-a.r)-2)/79));
                    int index=y*cols+x;
                    if(n>(opacity[index]>>>24))opacity[index]=(n<<24)|0x15171a;
                }
            }
        }
        shade.setPixels(opacity,0,cols,0,0,cols,rows);
        invalidateSelf();
    }
    private final float corner;
    private final OldLibrary model;
    private final AssetManager assets;
    private Room image;
    private CompletableFuture<Room> requested;
    private int strength,alpha=255;
    private long arrived;
    private double lastTime;

    static LibraryBackdrop install(View target,OldLibrary model){
        Drawable base=target.getBackground();
        float corner=base instanceof GradientDrawable?Design.SHEET*target.getResources().getDisplayMetrics().density:0;
        LibraryBackdrop lamp=new LibraryBackdrop(target.getResources().getAssets(),model,corner);
        target.setBackground(base==null?lamp:new LayerDrawable(new Drawable[]{base,lamp}));
        return lamp;
    }
    private LibraryBackdrop(AssetManager assets,OldLibrary model,float corner){
        this.assets=assets;this.model=model;this.corner=corner;lastTime=model.seconds();
    }
    private static CompletableFuture<Room> paint(boolean wide,AssetManager assets){
        return CompletableFuture.supplyAsync(()->new Room(wide,assets));
    }
    private void load(boolean wide){
        if(wide&&landscape==null)landscape=paint(true,assets);
        if(!wide&&portrait==null)portrait=paint(false,assets);
        CompletableFuture<Room> task=wide?landscape:portrait;
        if(task==requested)return;
        requested=task;arrived=0;
        if(task.isDone()){
            image=task.isCompletedExceptionally()?null:task.getNow(null);
            clock();
            return;
        }
        WeakReference<LibraryBackdrop> ref=new WeakReference<>(this);
        task.thenAccept(bitmap->MAIN.post(()->{
            LibraryBackdrop target=ref.get();
            if(target==null||target.requested!=task||target.getCallback()==null)return;
            target.image=bitmap;
            target.arrived=SystemClock.uptimeMillis();
            target.clock();
        }));
    }
    void clock(){
        if(image==null)return;
        ZonedDateTime now=ZonedDateTime.now();
        model.clock(model.preview!=null?model.preview:new LibrarySun(now,image.zones.get(now.getZone().getId())),
            SystemClock.elapsedRealtime(),android.animation.ValueAnimator.areAnimatorsEnabled());
        invalidateSelf();
    }
    void advance(boolean changing){
        if(!changing&&(model.sun==null||model.sun.day>=1||model.fire()==0||model.seconds()-lastTime<.09))return;
        lastTime=model.seconds();invalidateSelf();
    }
    void reveal(boolean enabled,boolean moving){
        if(!enabled){setAlpha(0);return;}
        if(arrived!=0&&moving){
            float t=min(1,(SystemClock.uptimeMillis()-arrived)/1050f);
            if(t<1){setAlpha(round(255*t*t*(3-2*t)));return;}
        }
        arrived=0;
        setAlpha(255);
    }
    void align(float w,float h,float x,float y,int level,float focus){
        load(w>h);
        int value=round(255*(float)sqrt(level*.01f)*(.23f+.77f*focus)*(corner>0?.58f:1));
        if(strength==value&&window.left==-x&&window.top==-y&&window.right==w-x&&window.bottom==h-y)return;
        strength=value;
        window.set(-x,-y,w-x,h-y);
        invalidateSelf();
    }
    // Only the diffuse pool may remain behind type. Ease out the lamp detail
    // as a line or control approaches the chimney, with no rectangular cutout.
    private float clearance(float u,float v,float scale){
        float x=model.width*u,y=model.height*v;
        float gap=40;
        for(int i=0;i<=4;i++)gap=min(gap,model.clearance(x,y-i*15*scale));
        return (float)ValleyLight.rise(13*scale,26*scale,gap);
    }
    @Override protected void onBoundsChange(Rect rect){
        if(corner<=0)return;
        border.reset();
        border.addRoundRect(new RectF(rect),new float[]{corner,corner,corner,corner,0,0,0,0},Path.Direction.CW);
    }
    @Override public void draw(Canvas c){
        LibrarySun sun=model.sun;
        if(image==null||sun==null||alpha==0||strength==0)return;
        c.save();
        if(corner>0)c.clipPath(border);else c.clipRect(getBounds());
        float amount=alpha*strength/65025f,w=window.width(),h=window.height();
        paint.setColor(Color.WHITE);paint.setAlpha(round(255*amount));
        c.drawBitmap(image.shelves,null,window,paint);
        float night=amount*(1-sun.day)*model.fire();
        if(night>0){
            paint.setColor(0xfff79644);paint.setAlpha(round(night*88));
            c.drawBitmap(image.amber,null,window,paint);
        }
        c.save();c.translate(window.left,window.top);
        if(sun.day>0&&model.beam>0){
            c.save();
            c.scale(w,h);
            c.translate(sun.source,0);c.skew(sun.slope,0);c.translate(-.7f,0);
            c.scale(1.4f/image.beam.getWidth(),1f/image.beam.getHeight());
            paint.setColor(ValleyLight.mix(0xffffda91,0xffff9e46,sun.warmth));
            paint.setAlpha(round(amount*sun.day*model.beam*(80+28*sun.warmth)));
            c.drawBitmap(image.beam,0,0,paint);c.restore();
        }
        if(night>0){
            float dp=min(1.32f,min(model.width/360,model.height/625));
            float size=dp*w/model.width;
            if(model.previewNight()){
                dp=min(1,model.height/125);
                size=dp*w/model.width;
            }
            float wick=night*1.60f;
            float top=model.previewNight()?.69f:.444f;
            lamp.draw(c,.90f*w,top*h,size,114,wick,clearance(.90f,top,dp),lastTime,false);
            lamp.draw(c,.16f*w,.856f*h,size*.77f,122,wick*.86f,clearance(.16f,.856f,dp*.77f),lastTime,true);
        }
        c.restore();
        // Base the veil on the diffuse room light, excluding the wick.
        float light=night*.58f+amount*sun.day*model.beam*.53f;
        if(shade!=null&&light>0){
            paint.setAlpha(round(255*light));
            c.drawBitmap(shade,null,window,paint);
        }
        c.restore();
    }
    @Override public void setAlpha(int value){if(alpha!=value){alpha=value;invalidateSelf();}}
    @Override public void setColorFilter(ColorFilter f){paint.setColorFilter(f);invalidateSelf();}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
