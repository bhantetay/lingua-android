package org.lingua.reader;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;
import android.view.animation.LinearInterpolator;

/** A page slips into a book, or a copy separates, before the confirmation fills. */
final class CompletionMark extends View {
    enum Kind { SAVE, COPY, CHECK }
    private final Kind kind;
    private final int fill,contrast;
    private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private float progress=1;
    private ValueAnimator animation;

    public CompletionMark(Context context){
        this(context,Kind.CHECK,Design.LIGHT_ACCENT,Design.LIGHT_SURFACE);
    }
    CompletionMark(Context context,Kind kind,int fill,int contrast){
        super(context);
        this.kind=kind;this.fill=fill;this.contrast=contrast;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        pen.setStrokeCap(Paint.Cap.ROUND);pen.setStrokeJoin(Paint.Join.ROUND);
    }
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();
        if(!ValueAnimator.areAnimatorsEnabled())return;
        progress=0;
        animation=ValueAnimator.ofFloat(0,1);
        animation.setDuration(kind==Kind.CHECK?470:840);
        animation.setInterpolator(new LinearInterpolator());
        animation.addUpdateListener(a->{progress=a.getAnimatedFraction();invalidate();});
        animation.start();
    }
    @Override protected void onDetachedFromWindow(){
        if(animation!=null){animation.cancel();animation=null;}
        progress=1;
        super.onDetachedFromWindow();
    }
    private static float unit(float t){return Math.max(0,Math.min(1,t));}
    @Override protected void onDraw(Canvas canvas){
        int save=canvas.save();
        canvas.scale(getWidth()/40f,getHeight()/40f);
        float t=kind==Kind.CHECK?progress:unit((progress-.38f)/.62f);
        pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(2.2f);pen.setColor(fill);
        if(kind!=Kind.CHECK&&t<.32f){
            float u=unit(progress/.44f);
            pen.setAlpha(Math.round(255*(1-t/.32f)));
            if(kind==Kind.SAVE){
                float y=2+15*u*u;
                int clip=canvas.save();
                canvas.clipRect(0,0,40,19);
                canvas.drawRoundRect(13,y,27,y+16,2,2,pen);
                canvas.drawLine(17,y+5,23,y+5,pen);
                canvas.restoreToCount(clip);
                path.reset();path.moveTo(4,18);path.quadTo(12,16,20,21);
                path.quadTo(28,16,36,18);path.lineTo(36,33);path.quadTo(28,31,20,36);
                path.quadTo(12,31,4,33);path.close();canvas.drawPath(path,pen);
                canvas.drawLine(20,21,20,35,pen);
            }else{
                float offset=8*u*(2-u);
                canvas.drawRoundRect(6,12,26,36,3,3,pen);
                canvas.drawRoundRect(6+offset,12-offset,26+offset,36-offset,3,3,pen);
            }
        }
        pen.setColor(fill);pen.setStyle(Paint.Style.FILL);
        float radius=unit(t/.5f);
        canvas.drawCircle(20,20,18*radius*(2-radius),pen);
        pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(3.4f);pen.setColor(contrast);
        float a=unit((t-.32f)/.23f),b=unit((t-.55f)/.39f);
        if(a>0){
            path.reset();path.moveTo(11,20);path.lineTo(11+6*a,20+6*a);
            if(b>0)path.lineTo(17+12*b,26-13*b);
            canvas.drawPath(path,pen);
        }
        canvas.restoreToCount(save);
    }
}
