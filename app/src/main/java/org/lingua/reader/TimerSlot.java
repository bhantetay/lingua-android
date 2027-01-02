package org.lingua.reader;

import android.content.Context;
import android.graphics.*;
import android.os.SystemClock;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.*;
import java.util.function.Supplier;
import static org.lingua.reader.StudySession.*;

/** Shares only the title's flexible allocation. The toolbar measures its actions first. */
final class TimerSlot extends ViewGroup {
    private final View title;
    private final TextView name;
    private final int normalLines;
    private final TextUtils.TruncateAt normalEnd;
    final Clock clock;
    private final int reserve;
    private int x,lead,originalWidth=-1,originalHeight,lineBudget;

    TimerSlot(View title,TextView name,StudySession session,Supplier<Style> theme,int reserve,Runnable deadline){
        super(title.getContext());
        this.title=title;this.name=name;this.reserve=reserve;
        normalLines=name.getMaxLines();normalEnd=name.getEllipsize();
        addView(title);
        clock=new Clock(getContext(),session,theme,name.getTypeface(),deadline);
        addView(clock);
        refresh();
    }
    void refresh(){
        clock.setVisibility(clock.session.visible()?VISIBLE:GONE);
        clock.sync();
        requestLayout();
    }
    private void lines(int count,TextUtils.TruncateAt end){
        if(name.getMaxLines()!=count)name.setMaxLines(count);
        if(name.getEllipsize()!=end)name.setEllipsize(end);
    }
    @Override protected void onMeasure(int w,int h){
        int width=MeasureSpec.getSize(w);
        int touch=Math.round(Design.TOUCH*getResources().getDisplayMetrics().density);
        // The reader has an 8 dp gutter before its overflow button. With a clock,
        // move that gutter to the title side to keep the overflow target untouched.
        int gutter=title==name?0:Math.round(8*getResources().getDisplayMetrics().density);
        lead=0;
        if(clock.getVisibility()==GONE||width<touch){
            originalWidth=-1;
            lines(normalLines,normalEnd);
            title.measure(MeasureSpec.makeMeasureSpec(Math.max(0,width-gutter),MeasureSpec.EXACTLY),h);
            clock.measure(MeasureSpec.EXACTLY,MeasureSpec.EXACTLY);
            setMeasuredDimension(width,title.getMeasuredHeight());return;
        }
        // Measure the original title to preserve the number of reading lines on screen.
        if(width!=originalWidth){
            originalWidth=width;
            lines(normalLines,normalEnd);
            title.forceLayout();
            title.measure(MeasureSpec.makeMeasureSpec(width-gutter,MeasureSpec.EXACTLY),h);
            originalHeight=Math.max(touch,title.getMeasuredHeight());
            lineBudget=Math.max(1,name.getLineCount());
            if(normalLines>0)lineBudget=Math.min(normalLines,lineBudget);
        }
        int room=Math.max(0,width-touch);
        int extra=Math.min(reserve,Math.max(0,room-(int)Math.ceil(name.getPaint().measureText(name.getText().toString()))));
        x=room-extra;lead=Math.min(gutter,x);
        lines(lineBudget,TextUtils.TruncateAt.END);
        title.measure(MeasureSpec.makeMeasureSpec(x-lead,MeasureSpec.EXACTLY),h);
        int size=MeasureSpec.makeMeasureSpec(touch,MeasureSpec.EXACTLY);
        clock.measure(size,size);
        setMeasuredDimension(width,Math.max(originalHeight,title.getMeasuredHeight()));
    }
    @Override protected void onLayout(boolean changed,int l,int t,int r,int b){
        int y=(getHeight()-title.getMeasuredHeight())/2;
        title.layout(lead,y,lead+title.getMeasuredWidth(),y+title.getMeasuredHeight());
        y=(getHeight()-clock.getMeasuredHeight())/2;
        clock.layout(x,y,x+clock.getMeasuredWidth(),y+clock.getMeasuredHeight());
    }

    static final class Clock extends View implements Runnable,ViewTreeObserver.OnScrollChangedListener {
        final StudySession session;
        final Supplier<Style> theme;
        final TimerArt art=new TimerArt();
        final Paint digits=new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Rect region=new Rect();
        private final Paint.FontMetrics fm=new Paint.FontMetrics();
        private boolean inViewport;
        private boolean aggregated,controlsFocused;
        private final Runnable deadline;
        boolean preview;
        Clock(Context context,StudySession session,Supplier<Style> theme,Typeface face,Runnable deadline){
            super(context);this.session=session;this.theme=theme;this.deadline=deadline;
            digits.setTextAlign(Paint.Align.CENTER);digits.setTypeface(face);
            digits.setFontFeatureSettings("tnum");
        }
        @Override public CharSequence getAccessibilityClassName(){return Button.class.getName();}
        @Override public void onInitializeAccessibilityNodeInfo(AccessibilityNodeInfo info){
            super.onInitializeAccessibilityNodeInfo(info);
            long now=SystemClock.elapsedRealtime();
            info.setContentDescription("Study timer, "+session.clock(now)+(session.stopwatch?" elapsed, ":" remaining, ")+session.status(now).name().toLowerCase(java.util.Locale.ROOT));
        }
        @Override public void onVisibilityAggregated(boolean visible){
            super.onVisibilityAggregated(visible);
            aggregated=visible;
            if(visible)getViewTreeObserver().addOnScrollChangedListener(this);
            else if(getViewTreeObserver().isAlive())getViewTreeObserver().removeOnScrollChangedListener(this);
            sync();
        }
        @Override public void onWindowFocusChanged(boolean focused){super.onWindowFocusChanged(focused);sync();}
        @Override protected void onDetachedFromWindow(){
            removeCallbacks(this);removeCallbacks(frame);
            if(getViewTreeObserver().isAlive())getViewTreeObserver().removeOnScrollChangedListener(this);
            aggregated=controlsFocused=inViewport=false;super.onDetachedFromWindow();
        }
        @Override protected void onLayout(boolean changed,int l,int t,int r,int b){if(changed)sync();}
        @Override public void onScrollChanged(){
            if(inViewport!=runningVisible())sync();
        }
        private boolean displayed(){
            return preview?session.display!=Display.HIDDEN:session.visible();
        }
        // The timer sheet takes focus, but leaves the toolbar visible above it.
        void controlsFocused(boolean focused){
            controlsFocused=focused;
            sync();
        }
        private boolean runningVisible(){
            return aggregated&&displayed()&&(hasWindowFocus()||controlsFocused)&&getLocalVisibleRect(region);
        }
        private final Runnable frame=()->{if(inViewport)invalidate();};
        void sync(){
            removeCallbacks(this);removeCallbacks(frame);
            run();
            // A tap can precede the next window focus callback. Paint the new
            // state once even then, without scheduling any background ticks.
            if(!inViewport&&aggregated&&displayed())invalidate();
        }
        @Override public void run(){
            inViewport=runningVisible();
            if(!inViewport)return;
            long now=SystemClock.elapsedRealtime();
            if(session.untilGoal(now)==0)deadline.run();
            invalidate();
            if(session.status(now)==State.RUNNING)postDelayed(this,session.nextTick(now));
        }
        private final TimerMoon moon=new TimerMoon();
        private String label="";
        private long lastSecond=-1;
        private long demo=-1;
        void previewEnding(){demo=SystemClock.elapsedRealtime();invalidate();}
        void cancelDemo(){demo=-1;invalidate();}
        @Override protected void onDraw(Canvas c){
            if(!displayed())return;
            long now=SystemClock.elapsedRealtime();
            Style sky=theme.get(),style=session.resolved(sky);
            boolean animate=android.animation.ValueAnimator.areAnimatorsEnabled();
            if(demo>=0&&now-demo>=endingLength(style,session.cameo))demo=-1;
            long age=!animate?-1:demo>=0?now-demo:session.endingAge(now,style);
            float t=age<0?1:age/(float)endingLength(style,session.cameo);
            int w=getWidth(),h=getHeight();
            boolean both=session.display==Display.BOTH;
            float symbolHeight=h;
            if(session.display!=Display.GRAPHIC){
                long second=(session.time(now)+(session.stopwatch?0:999))/1000;
                if(second!=lastSecond){lastSecond=second;label=session.clock(now);}
                digits.setColor(TimerArt.color(style));
                digits.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,both?Design.CAPTION:Design.LABEL,getResources().getDisplayMetrics()));
                // Fit a long stopwatch or a large font inside its existing action slot.
                float ratio=Math.min(w*.96f/digits.measureText(label),(both?.4f:.8f)*h/digits.getFontSpacing());
                if(ratio<1)digits.setTextSize(digits.getTextSize()*ratio);
                digits.getFontMetrics(fm);
                float center=both?h*.78f:h*.5f;
                c.drawText(label,w*.5f,center-(fm.ascent+fm.descent)*.5f,digits);
                if(!both&&t<1){
                    float extent=Math.min(w*.43f,digits.measureText(label)*.5f);
                    digits.setAlpha(Math.round(255*Math.min(1,(1-t)*2)));
                    digits.setStrokeWidth(Math.max(1,h*.032f));
                    c.drawLine(w*.5f-extent,h*.89f,w*.5f+extent*(Math.min(1,t*2)*2-1),h*.89f,digits);
                }
                symbolHeight=h*.60f;
            }
            boolean graphic=session.display!=Display.NUMBERS;
            float progress=(float)session.fraction(now);
            // A display frame can precede the activity's deadline callback by a few ms.
            if(animate&&age<0&&!session.stopwatch&&session.untilGoal(now)==0)progress=.0001f;
            boolean moving=session.status(now)==State.RUNNING&&!session.reached(now);
            if(graphic){
                float blend=1;
                // The stopwatch reaches a full dial, and a preview may start at any fraction.
                // Crossfade those into the ending, then return to the current live value.
                if(age>=0&&(demo>=0||session.stopwatch)){
                    float edge=Math.min(age,endingLength(style,session.cameo)-age)/280f;
                    if(edge<1)blend=edge*edge*(3-2*edge);
                }
                if(style==Style.MOON)moon.request(this,progress,age>=0);
                float side=Math.min(w,symbolHeight)*44/48;
                c.save();c.translate((w-side)/2,(symbolHeight-side)/2);
                c.scale(side/100,side/100);
                if(age<0||blend<1){
                    if(age>=0)c.saveLayerAlpha(-5,-5,105,105,Math.round(255*(1-blend)));
                    art.draw(c,style,progress,animate?now:-1,-1,session.cameo,
                        moving?(session.stopwatch?-session.duration():session.duration()):0);
                    if(age>=0)c.restore();
                }
                if(age>=0&&blend>0){
                    if(blend<1)c.saveLayerAlpha(-5,-5,105,105,Math.round(255*blend));
                    art.draw(c,style,0,now,age/1000f,session.cameo,0);
                    if(blend<1)c.restore();
                }
                c.restore();
            }
            if(!animate||!inViewport)return;
            if(age>=0||(graphic&&progress>0&&(style==Style.FIREFLIES||style==Style.STARLIGHT||style==Style.CANDLE))){
                postInvalidateOnAnimation();
            }else if(graphic&&moving){
                // On long sessions a change smaller than a fraction of a pixel can wait.
                // Never queue more than one extra frame alongside the exact second tick.
                long spacing=session.duration()/2400;
                if(spacing<=16)postInvalidateOnAnimation();
                else{
                    removeCallbacks(frame);
                    if(spacing<session.nextTick(now))postOnAnimationDelayed(frame,spacing-8);
                }
            }
        }
    }
}
