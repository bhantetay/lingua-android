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
    interface Controls {
        void hold();
        void seek(int word,int syllable,boolean single);
        void cancel();
    }
    private Controls controls;
    private ToneTimeline timeline;
    private float pressOffset,pressCursor,preview;
    private long pressTime;
    private boolean dragging,down;
    void controls(Controls controls){this.controls=controls;}
    void timeline(ToneTimeline timeline){this.timeline=timeline;}
    private float positionAt(float x){
        if(pitch!=null&&timeline!=null&&downY<76*dp){
            float delta=(x-getWidth()*.5f)/(1.8f*dp);
            return timeline.position(Math.max(0,pressTime+delta*1000f*pitch.stride*pitch.step/pitch.rate));
        }
        float hit=x+pressOffset;
        int i=0;
        while(i+1<words.length&&edges[i+1]<hit)i++;
        return i+Math.max(0,Math.min(.999f,(hit-edges[i])/(edges[i+1]-edges[i])));
    }
    private final int accent,muted,primary;
    private ToneFlow flow;
    private float[] edges;
    private String[] words,readings;
    private float cursor,offset,downX,downY;
    private int active,press;
    private boolean animate;
    private VoicePitch pitch,previous,upcoming;
    private long time;
    private Shader history;
    private final Matrix matrix=new Matrix();
    private final Path trail=new Path();
    private final Paint glow=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint played=new Paint(Paint.ANTI_ALIAS_FLAG);
    private float pausedCursor;
    void neighbors(VoicePitch past,VoicePitch next){
        previous=past;upcoming=next;
    }
    void pitch(VoicePitch track,long ms){
        if(pitch==track&&time==ms)return;
        pitch=track;time=ms;invalidate();
    }
    private void grid(Canvas canvas){
        ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(dp*.7f);
        ink.setColor(muted);
        for(int i=0;i<3;i++){
            ink.setAlpha(i==1?46:23);
            float y=(14+i*24)*dp;
            canvas.drawLine(8*dp,y,getWidth()-8*dp,y,ink);
        }
    }
    private void dot(Canvas canvas,float x,float y,boolean voiced){
        ink.setColor(accent);
        ink.setStyle(Paint.Style.FILL);
        if(voiced){
            canvas.save();canvas.translate(x,y);canvas.drawCircle(0,0,12*dp,glow);canvas.restore();
            canvas.drawCircle(x,y,4.6f*dp,ink);
            ink.setColor(primary);ink.setAlpha(220);
            canvas.drawCircle(x,y,1.9f*dp,ink);
        }else{
            ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(1.6f*dp);
            ink.setAlpha(178);canvas.drawCircle(x,y,3.6f*dp,ink);
        }
    }
    private void progress(Canvas canvas,Path path,float x){
        matrix.setTranslate(x,0);
        history.setLocalMatrix(matrix);
        played.setShader(history);
        canvas.save();canvas.clipRect(0,0,x,76*dp);
        canvas.drawPath(path,played);canvas.restore();
    }
    private void drawPitch(Canvas canvas){
        float center=getWidth()*.5f;
        float unit=1.8f*dp;
        float pos=pitch.cursor(time);
        if(!animate){
            if(time==0||Math.abs(pos-pausedCursor)>14)pausedCursor=pos;
            pos=pausedCursor;
        }
        float x0=center;
        ink.setColor(accent);ink.setAlpha(72);ink.setStyle(Paint.Style.STROKE);ink.setStrokeWidth(dp);
        canvas.drawLine(x0,7*dp,x0,69*dp,ink);
        curve.rewind();
        // Windows start two steps into a clip and end two steps before its end.
        if(previous!=null)trace(previous,pos+previous.count+3,x0,unit);
        trace(pitch,pos,x0,unit);
        if(upcoming!=null)trace(upcoming,pos-pitch.count-3,x0,unit);
        ink.setColor(muted);ink.setAlpha(145);ink.setStrokeWidth(1.65f*dp);
        canvas.drawPath(curve,ink);progress(canvas,curve,x0);
        float level=pitch.marker(pos);
        dot(canvas,x0,dp*(66-56*Math.abs(level)),level>0);
    }
    private void trace(VoicePitch track,float pos,float x0,float unit){
        int start=Math.max(0,(int)(pos-x0/unit)-1);
        int end=Math.min(track.count,(int)(pos+(getWidth()-x0)/unit)+2);
        boolean connected=false;
        for(int i=start;i<end;i++){
            float level=track.point(i);
            if(level<=0){connected=false;continue;}
            float x=x0+(i-pos)*unit,y=dp*(66-56*level);
            if(connected)curve.lineTo(x,y);else curve.moveTo(x,y);
            connected=true;
        }
    }
    ToneRibbon(Context context,int accent,int muted,int primary,IntConsumer replay){
        super(context);this.accent=accent;this.muted=muted;this.primary=primary;this.replay=replay;
        dp=getResources().getDisplayMetrics().density;sp=getResources().getDisplayMetrics().scaledDensity;
        label.setTextAlign(Paint.Align.CENTER);
        ink.setStrokeCap(Paint.Cap.ROUND);ink.setStrokeJoin(Paint.Join.ROUND);
        int rgb=accent&0xffffff;
        glow.setShader(new RadialGradient(0,0,12*dp,new int[]{rgb|0x70000000,rgb|0x33000000,rgb},null,Shader.TileMode.CLAMP));
        history=new LinearGradient(-120*dp,0,0,0,new int[]{rgb|0x55000000,accent,accent},
                new float[]{0,.86f,1},Shader.TileMode.CLAMP);
        played.setStyle(Paint.Style.STROKE);played.setStrokeWidth(2.5f*dp);
        played.setStrokeCap(Paint.Cap.ROUND);played.setStrokeJoin(Paint.Join.ROUND);
        setFocusable(true);setClickable(true);
    }
    @Override protected void onMeasure(int w,int h){
        setMeasuredDimension(MeasureSpec.getSize(w),Math.round(80*dp+51*sp));
    }
    void bind(ToneFlow model){
        if(flow==model)return;
        down=dragging=false;timeline=null;flow=model;cursor=offset=0;active=press=-1;pitch=previous=upcoming=null;
        int n=model.words.size();
        edges=new float[n+1];words=new String[n];readings=new String[n];
        for(int i=0;i<n;i++){
            ToneFlow.Word w=model.words.get(i);
            label.setTextSize(17*sp);
            words[i]=TextUtils.ellipsize(w.text,label,175*dp,TextUtils.TruncateAt.END).toString();
            float width=label.measureText(words[i]);
            label.setTextSize(12*sp);
            readings[i]=TextUtils.ellipsize(w.reading,label,175*dp,TextUtils.TruncateAt.END).toString();
            edges[i+1]=edges[i]+Math.max(Math.max(model.words.size()==1?154*dp:82*dp,w.tones.length*46*dp),22*dp+Math.max(width,label.measureText(readings[i])));
        }
        move(0,false);
    }
    void seek(int start){
        int i=0;
        while(i+1<words.length&&flow.words.get(i).end<=start)i++;
        move(i,false);
    }
    void move(float position,boolean motion){
        if(flow==null||flow.words.isEmpty())return;
        cursor=position;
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
        return dp*(65-54*ToneFlow.contour(before,tone,after,t));
    }
    @Override protected void onDraw(Canvas canvas){
        if(flow==null||active<0)return;
        int focus=(int)cursor;
        float fraction=cursor-focus;
        int count=flow.words.get(focus).tones.length;
        if(pitch!=null&&words.length==1)fraction=.5f;
        else if(!animate)fraction=((int)(fraction*count)+.5f)/count;
        float total=edges[words.length];
        float inset=Math.min(12*dp,getWidth()*.1f);
        float px=edges[focus]+fraction*(edges[focus+1]-edges[focus]);
        float goal=total+2*inset<=getWidth()?(total-getWidth())*.5f:
                Math.max(-inset,Math.min(total-getWidth()+inset,px-getWidth()*.5f));
        offset=pitch==null?goal:px-getWidth()*.5f;
        grid(canvas);trail.rewind();
        ink.setStyle(Paint.Style.STROKE);
        float dotY=38*dp;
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
                ink.setColor(muted);
                ink.setAlpha(tone<0?95:158);
                ink.setStrokeWidth(1.65f*dp);
                curve.rewind();
                curve.moveTo(x,y(before,tone,after,0));
                for(int j=1;j<=40;j++){
                    float t=j/40f;
                    if(tone<0&&((int)(width*t/(4*dp))%2)==1)
                        curve.moveTo(x+t*width,y(before,tone,after,t));
                    else curve.lineTo(x+t*width,y(before,tone,after,t));
                }
                canvas.drawPath(curve,ink);
                if(x<=px-offset)trail.addPath(curve);
            }
            if(controls!=null&&tones.length>1){
                ink.setStyle(Paint.Style.FILL);
                int current=Math.min(tones.length-1,(int)((cursor-focus)*tones.length));
                for(int s=0;s<tones.length;s++){
                    boolean selected=i==focus&&s==current;
                    ink.setColor(selected?accent:muted);ink.setAlpha(selected?255:80);
                    float center=left+(s+.5f)*width;
                    canvas.drawRoundRect(center-width*.27f,73*dp,center+width*.27f,75*dp,dp,dp,ink);
                }
                ink.setStyle(Paint.Style.STROKE);
            }
            float center=(left+right)/2;
            label.setColor(i==focus?accent:primary);label.setTextSize(17*sp);
            canvas.drawText(words[i],center,77*dp+18*sp,label);
            label.setColor(i==focus?primary:muted);label.setTextSize(12*sp);
            canvas.drawText(readings[i],center,77*dp+40*sp,label);
        }
        if(pitch!=null){drawPitch(canvas);return;}
        progress(canvas,trail,px-offset);
        dot(canvas,px-offset,dotY,flow.words.get(focus).tones[(int)(fraction*count)]>=0);
    }
    @Override public boolean onTouchEvent(MotionEvent event){
        if(active<0||flow==null)return false;
        int action=event.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            down=true;dragging=false;
            downX=event.getX();downY=event.getY();pressOffset=offset;pressTime=time;pressCursor=cursor;
            preview=positionAt(downX);press=(int)preview;
            if(controls==null&&(downX+offset<0||downX+offset>=edges[words.length]))press=-1;
            return true;
        }
        if(!down)return false;
        float dx=event.getX()-downX,dy=event.getY()-downY;
        if(action==MotionEvent.ACTION_CANCEL||event.getPointerCount()!=1){
            if(dragging){
                move(pressCursor,animate);time=pressTime;
                controls.cancel();
            }
            down=dragging=false;press=-1;return true;
        }
        if(action==MotionEvent.ACTION_MOVE&&controls!=null){
            if(!dragging&&Math.abs(dx)>7*dp&&Math.abs(dx)>Math.abs(dy)){
                dragging=true;getParent().requestDisallowInterceptTouchEvent(true);
                controls.hold();
            }
            if(dragging){
                preview=positionAt(event.getX());move(preview,animate);
                if(timeline!=null)time=Math.round(timeline.millis(preview));
            }
        }else if(action==MotionEvent.ACTION_UP){
            down=false;
            if(dragging){
                dragging=false;getParent().requestDisallowInterceptTouchEvent(false);
                commit(false);
            }else if(press>=0&&Math.abs(dx)<12*dp&&Math.abs(dy)<12*dp)performClick();
            press=-1;
        }
        return true;
    }
    private void commit(boolean single){
        int index=(int)preview;
        int count=flow.words.get(index).tones.length;
        controls.seek(index,Math.min(count-1,(int)((preview-index)*count)),single);
    }
    @Override public boolean performClick(){
        super.performClick();
        if(active<0)return false;
        if(controls==null)replay.accept(press>=0?press:active);
        else{
            if(press<0)preview=cursor;
            commit(true);
        }
        return true;
    }
}
