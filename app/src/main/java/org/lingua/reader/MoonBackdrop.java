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
    private static CompletableFuture<Bitmap> current,full;
    private static int currentAngle;
    private CompletableFuture<Bitmap> request;
    private Bitmap disc;
    private final Path flight=new Path();
    private static final float[] STARS={.08f,.19f,.22f,.32f,.28f,.093f,.38f,.233f,
        .56f,.36f,.61f,.135f,.825f,.195f,.938f,.309f};
    private final Paint p=new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF dest=new RectF(),window=new RectF();
    private final Path border=new Path();
    private final float corner;
    private MoonGarden image;
    private int alpha=255;
    private float strength,detail;
    private boolean book;
    private float warmth=1;
    private final float[] starlight=new float[STARS.length/2];
    private long arrived;
    private boolean positioned;
    static MoonBackdrop install(View target,Moonlight model){
        Drawable base=target.getBackground();
        float corner=base instanceof GradientDrawable?Design.SHEET*target.getResources().getDisplayMetrics().density:0;
        if(cached==null){
            android.content.res.AssetManager assets=target.getResources().getAssets();
            cached=CompletableFuture.supplyAsync(()->new MoonGarden(assets));
        }
        MoonBackdrop night=new MoonBackdrop(model,corner);
        target.setBackground(base==null?night:new LayerDrawable(new Drawable[]{base,night}));
        return night;
    }
    private MoonBackdrop(Moonlight model,float corner){
        this.moon=model;this.corner=corner;
        phase();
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
    // Called only from the main thread. Share the illuminated sphere across
    // all windows, and discard replies from a previous preview or clock time.
    void phase(){
        LunarPhase phase=moon.phase;
        int key=(int)round(phase.angle*720/PI);
        CompletableFuture<Bitmap> next;
        if(phase==LunarPhase.FULL){
            if(full==null)full=cached.thenApplyAsync(g->g.surface.render(phase));
            next=full;
        }else{
            if(current==null||key!=currentAngle){
                currentAngle=key;
                current=cached.thenApplyAsync(g->g.surface.render(phase));
            }
            next=current;
        }
        if(request==next)return;
        request=next;
        if(next.isDone()&&!next.isCompletedExceptionally()){
            disc=next.getNow(null);invalidateSelf();return;
        }
        WeakReference<MoonBackdrop> ref=new WeakReference<>(this);
        next.thenAccept(result->MAIN.post(()->{
            MoonBackdrop layer=ref.get();
            if(layer==null||layer.request!=next)return;
            layer.disc=result;layer.invalidateSelf();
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
        float clear=(float)ValleyLight.rise(r-1,r+6,gap);
        float value=moon.preview?1:reading||busy?0:clear;
        if(value!=detail){detail=value;invalidateSelf();}
        // Isolated peaks matter as much as the average sky behind a line
        // of type. Keep every pulse, even at full reading intensity.
        for(int i=0;i<starlight.length;i++){
            float space=moon.clearance(moon.width*STARS[2*i],moon.height*STARS[2*i+1]);
            float peak=moon.preview?1:reading||busy?.19f:.19f+.81f*(float)ValleyLight.rise(2,12,space);
            if(peak!=starlight[i]){starlight[i]=peak;invalidateSelf();}
        }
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
    private void bitmap(Canvas c,Rect src,float x,float y,float w,float h,float opacity){
        int a=round(255*min(1,opacity));if(a<1)return;
        dest.set(x,y,x+w,y+h);p.setAlpha(a);c.drawBitmap(image.atlas,src,dest,p);
    }
    private void bitmap(Canvas c,MoonGarden.Cut cut,float x,float y,float w,float h,float opacity){
        bitmap(c,cut.src,x+cut.x*w,y+cut.y*h,w*cut.w,h*cut.h,opacity);
    }
    private void drift(Canvas c,Rect src,float w,float h,float offset,float y,float opacity){
        float tile=w*1.53f,x=-tile*(offset-(float)floor(offset));
        bitmap(c,src,x,y,tile,h,opacity);
        if(x+tile<w)bitmap(c,src,x+tile,y,tile,h,opacity);
    }
    private void owl(Canvas c,float w,float h,float dp,float gain){
        NightFlight bird=moon.owl;
        if(!moon.owlVisible()||bird.opacity<=0)return;
        c.save();
        float size=min(dp,w/340);
        c.translate(bird.x*w,bird.y*h);c.scale(size*bird.direction,size);
        c.rotate(bird.bank*42);
        p.setColor(0xff091221);p.setAlpha(round(194*gain*bird.opacity));
        flight.reset();
        // Rounded primary feathers, a broad head, short tail and foreshortened far wing.
        float flex=bird.wing*9;
        flight.moveTo(-4,0);
        flight.cubicTo(0,-3,6,-flex-4,11,-flex-1);
        flight.quadTo(11,-flex+1,4,1);
        flight.lineTo(3,-3.7f);flight.lineTo(4.5f,-2.55f);
        flight.quadTo(8,-3,8.5f,.3f);
        flight.lineTo(9.5f,1);flight.lineTo(8,1.25f);
        flight.quadTo(6,5,-5,2);
        flight.lineTo(-9,2.5f);flight.lineTo(-8,-.4f);flight.lineTo(-4,0);
        flight.cubicTo(-6,-2,-12,-flex+3,-15,-flex);
        flight.cubicTo(-14,-flex-5,-6,-flex-5,1,-1);
        flight.close();p.setAntiAlias(true);c.drawPath(flight,p);p.setAntiAlias(false);c.restore();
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
        // Leave headroom when the brightest fixed star, both clouds and a
        // twinkle coincide. Preserve the movement and the ridge silhouette.
        float sky=book?room*.74f:room;
        bitmap(c,image.distance,0,shore-landH*MoonGarden.SHORE,w,landH,sky*(.60f+.30f*glow));
        for(int i=0;i<moon.glints.length;i++){
            float sx=w*STARS[2*i],sy=h*STARS[2*i+1];
            float span=dp*(i%3==0?4.7f:3.8f);
            if(abs(sx-x)<r+span&&abs(sy-y)<r+span)continue;
            bitmap(c,image.star,sx-span,sy-span,span*2,span*2,
                sky*starlight[i]*(.12f+moon.glints[i]*.93f));
        }
        float halo=r*6.8f;
        bitmap(c,image.halo,x-halo,y-halo,2*halo,2*halo,light*(.09f+.43f*detail));
        bitmap(c,image.halo,x-w*.39f,shore-h*.095f,w*.78f,h*.19f,light*(book?.045f:.13f));
        if(disc!=null&&detail>0){
            float opacity=min(1,gain*1.18f)*detail*(1-.15f*moon.veil);
            dest.set(x-r,y-r,x+r,y+r);p.setAlpha(round(opacity*255));
            c.save();c.rotate(-12,x,y);c.drawBitmap(disc,null,dest,p);c.restore();
        }
        owl(c,w,h,dp,gain);
        drift(c,image.cloud,w,h*.39f,moon.cloud,y-h*.185f,sky*(.21f+.55f*moon.veil));
        drift(c,image.cloud,w,h*.32f,moon.mist+.46f,shore-h*.28f,sky*.43f);
        float valley=min(landH,h*1.3f);
        drift(c,image.cloud,w,valley*.105f,moon.fog,shore-valley*(.132f+.004f*moon.lift),room*(book?.32f:.89f));
        bitmap(c,image.ridge,0,shore-landH*100/640,w,landH*128/640,room*(.72f+.26f*glow));
        float cabinWidth=min(w,landH*.88f)*90/400;
        bitmap(c,image.windows,w*116/400-cabinWidth*.5f,shore-landH*54/640,cabinWidth,landH*128/640,
            gain*moon.warmth*(.21f+.78f*warmth));
        float tail=min(w*.5f,h*.48f),depth=h-shore;
        // Two feathered bands share the same tile. The nearer crests move
        // faster and meet the distant ones under the broken silver trail.
        drift(c,image.waves,w,depth*(.64f+.016f*moon.lift),moon.water,shore,room*(book?.11f:.32f));
        drift(c,image.waves,w,depth*(.78f+.023f*moon.drift),moon.nearWater,
            shore+depth*(.21f-.012f*moon.lift),room*(book?.09f:.29f));
        for(int i=0;i<2;i++){
            float fade=i==0?moon.ripple:1-moon.ripple;
            float wave=i==0?moon.lift:-moon.drift;
            float width=tail*(1+.054f*wave);
            bitmap(c,image.silver[i],x-width*.5f+tail*wave*.016f,shore,width,depth*(1+.043f*wave),
                light*moon.reflection*(.17f+.78f*fade)*(moon.preview?1:book?.25f:.64f));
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
