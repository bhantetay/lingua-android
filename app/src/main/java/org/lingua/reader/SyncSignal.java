package org.lingua.reader;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** Phone, workbook and two opposing paths. An indeterminate signal, never a percentage. */
final class SyncSignal extends View {
    private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF box=new RectF();
    private final int accent,line,ink;
    private boolean active,done;
    private ValueAnimator animation;
    private float phase;
    SyncSignal(Context c,int ink,int accent,int line){
        super(c);this.ink=ink;this.accent=accent;this.line=line;
        pen.setStrokeCap(Paint.Cap.ROUND);pen.setStrokeJoin(Paint.Join.ROUND);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    void show(boolean active,boolean done){
        this.active=active;this.done=done;
        if(active&&isAttachedToWindow()&&ValueAnimator.areAnimatorsEnabled()){
            if(animation==null){
                animation=ValueAnimator.ofFloat(0,1);animation.setRepeatCount(ValueAnimator.INFINITE);
                animation.setInterpolator(new LinearInterpolator());animation.setDuration(1350);
                animation.addUpdateListener(a->{phase=a.getAnimatedFraction();invalidate();});
                animation.start();
            }
        }else stop();
        invalidate();
    }
    private void stop(){if(animation!=null)animation.cancel();animation=null;phase=.5f;}
    @Override protected void onAttachedToWindow(){super.onAttachedToWindow();show(active,done);}
    @Override protected void onDetachedFromWindow(){stop();super.onDetachedFromWindow();}
    @Override protected void onDraw(Canvas c){
        float scale=Math.min(getWidth()/166f,getHeight()/50f);
        c.translate((getWidth()-166*scale)/2,(getHeight()-50*scale)/2);c.scale(scale,scale);
        pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(1.65f);pen.setColor(ink);
        box.set(5,6,28,44);c.drawRoundRect(box,4,4,pen);c.drawLine(14,39,19,39,pen);
        box.set(133,9,163,41);c.drawRoundRect(box,3,3,pen);
        c.drawLine(133,18,163,18,pen);c.drawLine(133,29,163,29,pen);c.drawLine(145,18,145,41,pen);
        pen.setColor(line);c.drawLine(39,20,121,20,pen);c.drawLine(39,30,121,30,pen);
        pen.setColor(accent);
        if(done&&!active){
            pen.setStyle(Paint.Style.FILL);c.drawCircle(80,25,15,pen);
            pen.setColor(Color.luminance(accent)>.45f?Color.BLACK:Color.WHITE);
            pen.setStrokeWidth(2.3f);c.drawLine(73,25,78,30,pen);c.drawLine(78,30,87,20,pen);
        }else{
            c.drawLine(116,16,121,20,pen);c.drawLine(116,24,121,20,pen);
            c.drawLine(44,26,39,30,pen);c.drawLine(44,34,39,30,pen);
            if(active){
                pen.setAlpha((int)(255*Math.sin(Math.PI*phase)));
                float start=39+phase*65;
                c.drawLine(start,20,start+17,20,pen);c.drawLine(160-start,30,143-start,30,pen);
            }
        }
    }
}
