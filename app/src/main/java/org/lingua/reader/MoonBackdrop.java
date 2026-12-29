package org.lingua.reader;

import android.graphics.*;
import android.graphics.drawable.*;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;
import java.lang.ref.WeakReference;
import java.util.concurrent.CompletableFuture;
import static java.lang.Math.*;

/** A single window onto the lake. Draw underneath the content and align
 * dialog backgrounds with the same horizon, moon and wind as the page. */
final class MoonBackdrop extends Drawable {
    private static final Handler MAIN=new Handler(Looper.getMainLooper());
    private static CompletableFuture<MoonGarden> cached;
    private final Moonlight moon;
    private final MoonSurface surface=new MoonSurface();
    private final Paint p=new Paint(Paint.FILTER_BITMAP_FLAG|Paint.ANTI_ALIAS_FLAG);
    private final RectF dest=new RectF(),window=new RectF();
    private final Path border=new Path();
    private final float corner;
    private final Shader bloom=new RadialGradient(0,0,1,new int[]{0xffe3eeff,0x97baceff,0x507da3e0,0x006383bd},
        new float[]{0,.18f,.46f,1},Shader.TileMode.CLAMP);
    private MoonGarden image;
    private int alpha=255;
    private float strength,detail;
    private boolean book;
    private float warmth=1;
    private long arrived;
    private boolean positioned;
    static MoonBackdrop install(View target,Moonlight model){
        Drawable base=target.getBackground();
        float corner=base instanceof GradientDrawable?Design.SHEET*target.getResources().getDisplayMetrics().density:0;
        MoonBackdrop night=new MoonBackdrop(model,corner);
        target.setBackground(base==null?night:new LayerDrawable(new Drawable[]{base,night}));
        return night;
    }
    private MoonBackdrop(Moonlight model,float corner){
        this.moon=model;this.corner=corner;
        if(cached==null)cached=CompletableFuture.supplyAsync(MoonGarden::new);
        if(cached.isDone()){
            if(!cached.isCompletedExceptionally())image=cached.getNow(null);
            return;
        }
        WeakReference<MoonBackdrop> ref=new WeakReference<>(this);
        cached.thenAccept(scene->MAIN.post(()->{
            MoonBackdrop layer=ref.get();
            if(layer==null||layer.getCallback()==null)return;
            layer.image=scene;layer.arrived=SystemClock.uptimeMillis();layer.invalidateSelf();
        }));
    }
    void align(float w,float h,float x,float y,int level,float focus){
        float amount=(float)sqrt(level*.01)*(.32f+.68f*focus)*(corner>0?.52f:1);
        if(window.width()!=w||window.height()!=h)positioned=false;
        if(window.left==-x&&window.top==-y&&strength==amount&&positioned)return;
        strength=amount;window.set(-x,-y,w-x,h-y);invalidateSelf();
    }
    void protect(boolean main,boolean reading,boolean busy){
        // Pick the clearing once, after layout. Scrolling never drags the moon
        // across the sky. The soft halo can stay even where the disc recedes.
        if(main&&!positioned)moon.clearing();
        float open=reading||busy?0:1;
        // Protect the warm windows and their trail, even on a scrolling list.
        float water=MoonGarden.SHORE*moon.height;
        float depth=max(moon.height,moon.width*.61f);
        for(int i=0;i<moon.areas()&&open>0;i++){
            Atmosphere.Area a=moon.bounds(i);
            float gap=max(max(a.l-moon.width*.35f,moon.width*.23f-a.r),
                max(water-depth*.04f-a.b,a.t-water-depth*.10f));
            open=min(open,(float)ValleyLight.rise(0,24,gap));
        }
        if(book!=reading||warmth!=open){book=reading;warmth=open;invalidateSelf();}
        positioned=true;
        float gap=moon.clearance(moon.u*moon.width,moon.v*moon.height);
        float r=moon.radius();
        float clear=(float)ValleyLight.rise(r,r+4,gap);
        float value=moon.preview?1:reading||busy?0:clear;
        if(value!=detail){detail=value;invalidateSelf();}
    }
    void reveal(boolean enabled,boolean moving){
        if(!enabled){setAlpha(0);return;}
        if(arrived!=0&&moving){
            float t=min(1,(SystemClock.uptimeMillis()-arrived)/1100f);
            if(t<1){setAlpha(round(255*t*t*(3-2*t)));return;}
        }
        arrived=0;setAlpha(255);
    }
    @Override protected void onBoundsChange(Rect r){
        if(corner==0)return;
        border.reset();
        border.addRoundRect(new RectF(r),new float[]{corner,corner,corner,corner,0,0,0,0},Path.Direction.CW);
    }
    private void bitmap(Canvas c,Bitmap image,float x,float y,float w,float h,float opacity){
        int a=round(255*min(1,opacity));if(a<1)return;
        dest.set(x,y,x+w,y+h);p.setAlpha(a);c.drawBitmap(image,null,dest,p);
    }
    private void clouds(Canvas c,float w,float h,float offset,float y,float opacity){
        float tile=w*1.53f,x=-tile*(offset-(float)floor(offset));
        bitmap(c,image.cloud,x,y,tile,h,opacity);
        if(x+tile<w)bitmap(c,image.cloud,x+tile,y,tile,h,opacity);
    }
    private void halo(Canvas c,float x,float y,float w,float h,float opacity){
        c.save();c.translate(x,y);c.scale(w,h);
        p.setAlpha(round(opacity*255));p.setShader(bloom);c.drawCircle(0,0,1,p);
        p.setShader(null);c.restore();
    }
    @Override public void draw(Canvas c){
        if(image==null||alpha==0||strength<=0||moon.width==0)return;
        float w=window.width(),h=window.height(),dp=w/moon.width;
        float x=w*moon.u,y=h*moon.v,r=dp*moon.radius();
        float gain=strength*alpha/255f;
        float glow=(float)sqrt(moon.phase.lit);
        float light=gain*(.26f+.74f*glow)*(1-.27f*moon.veil);
        float room=gain*(moon.preview?1:book?.44f:.59f);
        c.save();
        if(corner>0)c.clipPath(border);else c.clipRect(getBounds());
        c.translate(window.left,window.top);
        float shore=h*MoonGarden.SHORE;
        // Keep the tree line and cabin proportional when the screen is very wide.
        float landH=max(h,w*.61f);
        bitmap(c,image.distance,0,shore-landH*MoonGarden.SHORE,w,landH,room*(.60f+.30f*glow));
        halo(c,x,y,r*6.8f,r*6.8f,light*(.09f+.43f*detail));
        halo(c,x,shore,w*.39f,h*.095f,light*(book?.045f:.13f));
        clouds(c,w,h*.32f,moon.mist+.46f,shore-h*.28f,room*.43f);
        surface.draw(c,image.stone,moon.phase,x,y,r,min(1,gain*1.18f)*detail*(1-.18f*moon.veil));
        clouds(c,w,h*.39f,moon.cloud,y-h*.185f,room*(.21f+.55f*moon.veil));
        float cabinWidth=min(w,landH*.88f)*90/400;
        bitmap(c,image.windows,w*116/400-cabinWidth*.5f,shore-landH*54/640,cabinWidth,landH*128/640,
            gain*moon.warmth*(.21f+.78f*warmth));
        float tail=min(w*.5f,h*.48f);
        for(int i=0;i<2;i++){
            float fade=i==0?moon.ripple:1-moon.ripple;
            bitmap(c,image.silver[i],x-tail*.5f,shore,tail,h-shore,
                light*moon.reflection*(.17f+.78f*fade)*(moon.preview?1:book?.29f:.64f));
        }
        bitmap(c,image.foreground,0,shore+landH*(.5f-MoonGarden.SHORE),w,landH*.5f,gain);
        // Two independently swaying boughs, anchored beyond the frame.
        float size=min(w*.73f,h*.64f);
        c.save();c.rotate(2.55f*moon.sway,-.04f*size,0);
        bitmap(c,image.west,-size*.09f,-size*.044f,size,size,room);c.restore();
        c.save();c.rotate(-2.85f*moon.flutter,w+size*.05f,0);
        bitmap(c,image.east,w-size*.78f,-size*.08f,size,size,room*.92f);c.restore();
        c.restore();
    }
    @Override public void setAlpha(int value){if(value!=alpha){alpha=value;invalidateSelf();}}
    @Override public int getAlpha(){return alpha;}
    @Override public void setColorFilter(ColorFilter filter){}
    @Override public int getOpacity(){return PixelFormat.TRANSLUCENT;}
}
