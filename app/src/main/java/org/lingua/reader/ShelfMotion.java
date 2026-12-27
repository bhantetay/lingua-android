package org.lingua.reader;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.View;
import android.view.ViewGroup;

/** A transient, non-interactive overlay. Never retain an activity or a bitmap after navigation. */
final class ShelfMotion {
    private ShelfMotion(){}
    static Bitmap capture(View v){
        if(v==null||!v.isShown()||v.getWidth()<1||v.getHeight()<1||!ValueAnimator.areAnimatorsEnabled())return null;
        float scale=Math.min(1f,720f/Math.max(v.getWidth(),v.getHeight()));
        Bitmap snap=Bitmap.createBitmap(Math.max(1,Math.round(v.getWidth()*scale)),
            Math.max(1,Math.round(v.getHeight()*scale)),Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(snap);
        c.scale(scale,scale);
        try{v.draw(c);}
        catch(IllegalArgumentException|IllegalStateException unsupported){
            // Some device wallpapers and hardware bitmaps cannot draw to a software canvas.
            snap.recycle();return null;
        }
        return snap;
    }
    static Rect bounds(ViewGroup host,View jacket){
        if(jacket==null||!jacket.getLocalVisibleRect(new Rect()))return null;
        Rect bounds=new Rect(0,0,jacket.getWidth(),jacket.getHeight());
        host.offsetDescendantRectToMyCoords(jacket,bounds);
        return bounds;
    }
    static void play(ViewGroup host,Bitmap previous,Bitmap image,Rect origin,boolean opening){
        if(previous==null||origin==null||image==null||!ValueAnimator.areAnimatorsEnabled())return;
        int w=host.getWidth(),h=host.getHeight();
        if(w<=0||h<=0)return;
        float scale=Math.max((float)w/origin.width(),(float)h/origin.height());
        float dx=(w-origin.width()*scale)/2f,dy=(h-origin.height()*scale)/2f;
        RectF cover=new RectF(),screen=new RectF(0,0,w,h);
        ValueAnimator anim=ValueAnimator.ofFloat(0f,1f);
        View layer=new View(host.getContext()){
            final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
            @Override protected void onDraw(Canvas canvas){
                float t=anim.getAnimatedFraction(),k=opening?t:1-t;
                paint.setAlpha(Math.round(255*(1-t)));
                canvas.drawBitmap(previous,null,screen,paint);
                cover.set(origin.left+(dx-origin.left)*k,origin.top+(dy-origin.top)*k,
                    origin.right+(w-dx-origin.right)*k,origin.bottom+(h-dy-origin.bottom)*k);
                paint.setAlpha(Math.round(255*Math.min(1,(1-k)*1.45f)));
                canvas.drawBitmap(image,null,cover,paint);
            }
        };
        layer.layout(0,0,w,h);
        host.getOverlay().add(layer);
        anim.setInterpolator(SharedMotion.EASE);
        anim.setDuration(opening?275:235);
        anim.addUpdateListener(a->layer.invalidate());
        View.OnAttachStateChangeListener life=new View.OnAttachStateChangeListener(){
            public void onViewAttachedToWindow(View v){}
            public void onViewDetachedFromWindow(View v){anim.cancel();}
        };
        host.addOnAttachStateChangeListener(life);
        anim.addListener(new AnimatorListenerAdapter(){
            @Override public void onAnimationEnd(Animator a){
                host.removeOnAttachStateChangeListener(life);
                host.getOverlay().remove(layer);
            }
        });
        anim.start();
    }
}
