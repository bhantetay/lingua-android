package org.lingua.reader;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.LinearInterpolator;
import androidx.core.graphics.PathParser;
import java.util.ArrayList;

/** Local practice only. All ink lives in this view and is discarded when it closes. */
final class WritingPad extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path segment=new Path();
    private final PathMeasure measure=new PathMeasure();
    private final ArrayList<Path> ink=new ArrayList<>(),model=new ArrayList<>();
    private final float[] point=new float[2];
    private final int accent,line,guide;
    private final String glyph;
    private final float unit;
    private float progress,length,scale,ox,oy,lastX,lastY;
    private ValueAnimator animator;
    private Path active;
    private boolean showing;

    WritingPad(Context c,String glyph,Typeface font,int accent,int line,int guide){
        super(c);this.glyph=glyph;this.accent=accent;this.line=line;this.guide=guide;
        unit=getResources().getDisplayMetrics().density;
        paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setTextAlign(Paint.Align.CENTER);paint.setTypeface(font);
        for(String vector:LetterGuides.strokes(glyph)){
            Path p=PathParser.createPathFromPathData(vector);
            model.add(p);measure.setPath(p,false);length+=measure.getLength();
        }
        setContentDescription("Trace "+glyph+" with your finger");
        setClickable(true);
    }
    boolean guided(){return !model.isEmpty();}
    void demoIfEmpty(){if(ink.isEmpty()&&!showing)replay();}
    void replay(){
        stop();showing=true;progress=1;
        if(!guided()||!ValueAnimator.areAnimatorsEnabled()){invalidate();return;}
        animator=ValueAnimator.ofFloat(0,1);
        animator.setDuration((long)(length*11+450));
        animator.setInterpolator(new LinearInterpolator());
        animator.addUpdateListener(a->{progress=a.getAnimatedFraction();invalidate();});
        animator.start();
    }
    private void stop(){
        if(animator!=null){animator.cancel();animator=null;}
        showing=false;active=null;
    }
    void undo(){
        stop();if(!ink.isEmpty())ink.remove(ink.size()-1);invalidate();
    }
    void clear(){stop();ink.clear();invalidate();}
    @Override protected void onDetachedFromWindow(){stop();super.onDetachedFromWindow();}
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
        scale=Math.min(w,h)/100f;ox=(w-scale*100)/2;oy=(h-scale*100)/2;
    }
    @Override protected void onDraw(Canvas c){
        if(scale<=0)return;
        paint.setColor(line);paint.setStrokeWidth(unit);
        c.drawLine(0,oy+21*scale,getWidth(),oy+21*scale,paint);
        c.drawLine(0,oy+79*scale,getWidth(),oy+79*scale,paint);
        c.save();c.translate(ox,oy);c.scale(scale,scale);
        paint.setColor(guide);paint.setAlpha(90);
        if(guided()){
            paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(4f);
            for(Path path:model)c.drawPath(path,paint);
        }else{
            paint.setStyle(Paint.Style.FILL);paint.setTextSize(80);
            float max=(getWidth()/scale)-10;
            paint.setTextSize(80*Math.min(1,max/Math.max(1,paint.measureText(glyph))));
            c.drawText(glyph,50,50-(paint.ascent()+paint.descent())/2,paint);
        }
        paint.setStyle(Paint.Style.STROKE);paint.setColor(accent);paint.setStrokeWidth(3.5f);
        if(showing&&guided()){
            float remaining=progress*length;
            for(Path path:model){
                measure.setPath(path,false);
                float amount=Math.min(remaining,measure.getLength());
                segment.rewind();measure.getSegment(0,amount,segment,true);
                c.drawPath(segment,paint);
                if(remaining<=measure.getLength()){
                    measure.getPosTan(amount,point,null);
                    paint.setStyle(Paint.Style.FILL);
                    c.drawCircle(point[0],point[1],3,paint);break;
                }
                remaining-=measure.getLength();
            }
        }else{
            if(ink.isEmpty()&&guided()){
                measure.setPath(model.get(0),false);measure.getPosTan(0,point,null);
                c.drawCircle(point[0],point[1],2,paint);
            }
            for(Path path:ink)c.drawPath(path,paint);
        }
        c.restore();
    }
    @Override public boolean performClick(){super.performClick();return true;}
    @Override public boolean onTouchEvent(MotionEvent event){
        if(scale<=0)return false;
        float x=(event.getX()-ox)/scale,y=(event.getY()-oy)/scale;
        switch(event.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                stop();getParent().requestDisallowInterceptTouchEvent(true);
                if(ink.size()>=128)ink.remove(0);
                active=new Path();ink.add(active);
                active.moveTo(x,y);active.lineTo(x+.01f,y);lastX=x;lastY=y;break;
            case MotionEvent.ACTION_MOVE:
                if(active!=null&&Math.abs(x-lastX)+Math.abs(y-lastY)>.35f){
                    active.quadTo(lastX,lastY,(x+lastX)/2,(y+lastY)/2);lastX=x;lastY=y;
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if(active!=null)active.lineTo(x,y);
                active=null;getParent().requestDisallowInterceptTouchEvent(false);
                if(event.getActionMasked()==MotionEvent.ACTION_UP)performClick();
                break;
        }
        invalidate();return true;
    }
}
