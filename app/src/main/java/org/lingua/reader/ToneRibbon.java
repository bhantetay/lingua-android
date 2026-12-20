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
    private float cursor,target,offset,downX,downY;
    private int active,press;
    private long last;
    private boolean animate;
    private VoicePitch pitch;
    private long time;
    void pitch(VoicePitch track,long ms){
        pitch=track;time=ms;invalidate();
    }
    // A fixed playhead separates the voiced history from the upcoming audio.
    private void drawPitch(Canvas canvas){
        float x0=getWidth()*.5f,unit=1.7f*dp;
        int center=pitch.index(time);
        int span=(int)(x0/unit)+2;
        float offset=animate?(time*pitch.rate/(1000f*pitch.stride*pitch.step)-2-center):0;
        ink.setStyle(Paint.Style.STROKE);ink.setColor(muted);ink.setStrokeWidth(dp);ink.setAlpha(70);
        canvas.drawLine(x0,6*dp,x0,61*dp,ink);
        for(int side=0;side<2;side++){
            curve.rewind();boolean connected=false;
            int start=side==0?center-span:center,end=side==0?center:center+span;
            for(int i=start;i<=end;i++){
                float hz=pitch.sample(i);
                if(hz<=0){connected=false;continue;}
                float x=x0+(i-center-offset)*unit,y=dp*(59-50*VoicePitch.height(hz));
                if(connected)curve.lineTo(x,y);else curve.moveTo(x,y);
                connected=true;
            }
            ink.setColor(side==0?accent:muted);ink.setAlpha(side==0?255:155);
            ink.setStrokeWidth((side==0?2.3f:1.6f)*dp);canvas.drawPath(curve,ink);
        }
        float hz=pitch.sample(center);
        if(hz<=0){
            ink.setStyle(Paint.Style.STROKE);ink.setColor(accent);ink.setAlpha(145);ink.setStrokeWidth(1.5f*dp);
            canvas.drawCircle(x0,34*dp,3.5f*dp,ink);
        }else{
            float y=dp*(59-50*VoicePitch.height(hz));
            ink.setStyle(Paint.Style.FILL);ink.setColor(accent);ink.setAlpha(44);
            canvas.drawCircle(x0,y,9*dp,ink);ink.setAlpha(255);canvas.drawCircle(x0,y,4*dp,ink);
        }
    }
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
        target=position;
        if(!motion||!animate||position<cursor-1||position-cursor>3){
            cursor=position;last=0;
        }
        animate=motion;
        int index=(int)position;
        if(index!=active){
            active=index;
            ToneFlow.Word w=flow.words.get(index);
            setContentDescription("Replay "+w.text+" "+w.reading);
        }
        invalidate();
    }
    private float y(int before,int tone,int after,float t){
        return dp*(55-42*ToneFlow.contour(before,tone,after,t));
    }
    @Override protected void onDraw(Canvas canvas){
        if(flow==null||active<0)return;
        long now=android.os.SystemClock.uptimeMillis();
        boolean snap=last==0||!animate;
        long elapsed=snap?16:now-last;
        last=now;
        if(animate){
            cursor=ToneFlow.follow(cursor,target,elapsed);
            if(target-cursor>.001f)postInvalidateOnAnimation();
        }
        int focus=(int)cursor;
        float fraction=cursor-focus;
        int count=flow.words.get(focus).tones.length;
        if(!animate)fraction=((int)(fraction*count)+.5f)/count;
        float total=edges[words.length];
        float inset=Math.min(12*dp,getWidth()*.1f);
        float px=edges[focus]+fraction*(edges[focus+1]-edges[focus]);
        float goal=total+2*inset<=getWidth()?(total-getWidth())*.5f:
                Math.max(-inset,Math.min(total-getWidth()+inset,px-getWidth()*.5f));
        if(snap)offset=goal;
        else offset+=(goal-offset)*(1-(float)Math.exp(-elapsed/86f));
        if(Math.abs(goal-offset)>.5f)postInvalidateOnAnimation();

        ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(dp);
        ink.setColor(muted);ink.setAlpha(30);
        canvas.drawLine(0,34*dp,getWidth(),34*dp,ink);
        float dotY=34*dp;
        for(int i=0;i<words.length;i++){
            float left=edges[i]-offset,right=edges[i+1]-offset;
            if(right<0)continue;
            if(left>getWidth())break;
            int[] tones=flow.words.get(i).tones;
            float width=(right-left)/tones.length;
            if(pitch==null)for(int s=0;s<tones.length;s++){
                int tone=tones[s];
                int before=-2,after=-2;
                if(s>0)before=tones[s-1];
                else if(i>0){
                    int[] prior=flow.words.get(i-1).tones;
                    before=prior[prior.length-1];
                }
                if(s+1<tones.length)after=tones[s+1];
                else if(i+1<words.length)after=flow.words.get(i+1).tones[0];
                float x=left+s*width;
                if(i==focus&&s==(int)(fraction*tones.length))
                    dotY=y(before,tone,after,fraction*tones.length-s);
                ink.setColor(i==focus?accent:muted);
                ink.setAlpha(tone<0?110:i==focus?255:168);
                ink.setStrokeWidth((i==focus?2.3f:1.6f)*dp);
                curve.rewind();
                curve.moveTo(x,y(before,tone,after,0));
                for(int j=1;j<=40;j++){
                    float t=j/40f;
                    if(tone<0&&((int)(width*t/(4*dp))%2)==1)
                        curve.moveTo(x+t*width,y(before,tone,after,t));
                    else curve.lineTo(x+t*width,y(before,tone,after,t));
                }
                canvas.drawPath(curve,ink);
            }
            float center=(left+right)/2;
            label.setColor(i==focus?accent:primary);label.setTextSize(17*sp);
            canvas.drawText(words[i],center,63*dp+18*sp,label);
            label.setColor(i==focus?primary:muted);label.setTextSize(12*sp);
            canvas.drawText(readings[i],center,63*dp+40*sp,label);
        }
        if(pitch!=null){drawPitch(canvas);return;}
        ink.setStyle(Paint.Style.FILL);ink.setColor(accent);ink.setAlpha(46);
        canvas.drawCircle(px-offset,dotY,9*dp,ink);
        ink.setAlpha(255);canvas.drawCircle(px-offset,dotY,4*dp,ink);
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
