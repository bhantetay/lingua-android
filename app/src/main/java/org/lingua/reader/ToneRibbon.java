package org.lingua.reader;

import android.content.Context;
import android.graphics.*;
import android.view.*;
import android.text.TextPaint;
import android.text.TextUtils;
import java.util.function.IntConsumer;

/** A moving strip of words. Only the visible section is drawn. */
final class ToneRibbon extends View {
    private final float dp,sp;
    private final TextPaint label=new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ink=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path curve=new Path();
    private final IntConsumer replay;
    private final int accent,muted,primary;
    private ToneFlow flow;
    private float[] edges;
    private String[] words,readings;
    private float cursor,offset,downX,downY;
    private int active,press;
    private long last;
    private boolean animate;
    ToneRibbon(Context context,int accent,int muted,int primary,IntConsumer replay){
        super(context);this.accent=accent;this.muted=muted;this.primary=primary;this.replay=replay;
        dp=getResources().getDisplayMetrics().density;sp=getResources().getDisplayMetrics().scaledDensity;
        label.setTextAlign(Paint.Align.CENTER);
        ink.setStrokeCap(Paint.Cap.ROUND);ink.setStrokeJoin(Paint.Join.ROUND);
        setFocusable(true);setClickable(true);
    }
    @Override protected void onMeasure(int w,int h){
        setMeasuredDimension(MeasureSpec.getSize(w),Math.round(72*dp+49*sp));
    }
    void bind(ToneFlow model){
        if(flow==model)return;
        flow=model;cursor=offset=0;active=press=-1;last=0;
        int n=model.words.size();
        edges=new float[n+1];words=new String[n];readings=new String[n];
        for(int i=0;i<n;i++){
            ToneFlow.Word w=model.words.get(i);
            label.setTextSize(17*sp);
            words[i]=TextUtils.ellipsize(w.text,label,175*dp,TextUtils.TruncateAt.END).toString();
            float width=label.measureText(words[i]);
            label.setTextSize(12*sp);
            readings[i]=TextUtils.ellipsize(w.reading,label,175*dp,TextUtils.TruncateAt.END).toString();
            edges[i+1]=edges[i]+Math.max(Math.max(74*dp,w.tones.length*38*dp),22*dp+Math.max(width,label.measureText(readings[i])));
        }
        move(0,false);
    }
    void move(float position,boolean motion){
        if(flow==null||flow.words.isEmpty())return;
        animate=motion;cursor=position;
        int index=(int)position;
        if(index!=active){
            active=index;
            ToneFlow.Word w=flow.words.get(index);
            setContentDescription("Replay "+w.text+" "+w.reading);
        }
        invalidate();
    }
    private float y(int tone,float t){return dp*(55-42*ToneFlow.height(tone,t));}
    @Override protected void onDraw(Canvas canvas){
        if(flow==null||active<0)return;
        long now=android.os.SystemClock.uptimeMillis();
        float goal=Math.max(0,Math.min(edges[edges.length-1]-getWidth(),
            (edges[active]+edges[active+1])/2-getWidth()*.5f));
        if(edges[edges.length-1]<getWidth())goal=(edges[edges.length-1]-getWidth())/2;
        float mix=!animate||last==0?1:1-(float)Math.exp(-(now-last)/64f);
        last=now;offset+=(goal-offset)*mix;
        if(Math.abs(goal-offset)>.5f)postInvalidateOnAnimation();
        ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(dp);
        ink.setColor(muted);ink.setAlpha(38);
        canvas.drawLine(0,34*dp,getWidth(),34*dp,ink);
        float previous=-1;
        for(int i=0;i<words.length;i++){
            float left=edges[i]-offset,right=edges[i+1]-offset;
            if(right<0)continue;
            if(left>getWidth())break;
            int[] tones=flow.words.get(i).tones;
            float width=(right-left)/tones.length;
            for(int s=0;s<tones.length;s++){
                int tone=tones[s];
                float x=left+s*width,a=x+width*.13f,b=x+width*.87f;
                boolean current=i==active&&s==(int)((cursor-active)*tones.length);
                ink.setStyle(Paint.Style.STROKE);ink.setColor(muted);ink.setAlpha(64);ink.setStrokeWidth(dp);
                if(tone<0){
                    previous=-1;
                    for(float dash=a;dash<b;dash+=7*dp)canvas.drawLine(dash,34*dp,dash+2*dp,34*dp,ink);
                }else{
                    if(previous>=0){
                        curve.rewind();curve.moveTo(x,previous);
                        curve.cubicTo(a,previous,x,y(tone,0),a,y(tone,0));canvas.drawPath(curve,ink);
                    }
                    previous=y(tone,1);
                    curve.rewind();curve.moveTo(a,y(tone,0));
                    curve.quadTo((a+b)/2,2*y(tone,.5f)-(previous+y(tone,0))/2,b,previous);
                    ink.setColor(i==active?accent:muted);ink.setAlpha(i==active?255:150);
                    ink.setStrokeWidth((i==active?2.6f:1.7f)*dp);canvas.drawPath(curve,ink);
                    if(s+1<tones.length||i+1<words.length){
                        int next=s+1<tones.length?tones[s+1]:flow.words.get(i+1).tones[0];
                        if(next>=0){ink.setColor(muted);ink.setAlpha(64);ink.setStrokeWidth(dp);
                            canvas.drawLine(b,previous,x+width,previous,ink);}
                    }
                }
                if(current){
                    float t=animate?(cursor-active)*tones.length-s:.5f;
                    float px=a+t*(b-a),py=y(tone,t);
                    ink.setStyle(Paint.Style.FILL);ink.setColor(accent);ink.setAlpha(45);canvas.drawCircle(px,py,9*dp,ink);
                    ink.setAlpha(255);canvas.drawCircle(px,py,4*dp,ink);
                }
            }
            float center=(left+right)/2;
            label.setColor(i==active?accent:primary);label.setTextSize(17*sp);
            canvas.drawText(words[i],center,63*dp+18*sp,label);
            label.setColor(i==active?primary:muted);label.setTextSize(12*sp);
            canvas.drawText(readings[i],center,63*dp+40*sp,label);
        }
    }
    @Override public boolean onTouchEvent(MotionEvent event){
        if(active<0)return false;
        if(event.getActionMasked()==MotionEvent.ACTION_DOWN){
            press=-1;downX=event.getX();downY=event.getY();
            float x=event.getX()+offset;
            for(int i=0;i<words.length;i++)if(x>=edges[i]&&x<edges[i+1])press=i;
        }else if(event.getActionMasked()==MotionEvent.ACTION_UP){
            if(press>=0&&Math.abs(event.getX()-downX)<12*dp&&Math.abs(event.getY()-downY)<12*dp)performClick();
            press=-1;
        }else if(event.getActionMasked()==MotionEvent.ACTION_CANCEL)press=-1;
        return true;
    }
    @Override public boolean performClick(){
        super.performClick();
        if(active>=0)replay.accept(press>=0?press:active);
        return true;
    }
}
