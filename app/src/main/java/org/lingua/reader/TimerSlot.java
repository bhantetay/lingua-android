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

    TimerSlot(View title,TextView name,StudySession session,Supplier<Style> theme,int reserve){
        super(title.getContext());
        this.title=title;this.name=name;this.reserve=reserve;
        normalLines=name.getMaxLines();normalEnd=name.getEllipsize();
        addView(title);
        clock=new Clock(getContext(),session,theme,name.getTypeface());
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
        private boolean aggregated;
        Clock(Context context,StudySession session,Supplier<Style> theme,Typeface face){
            super(context);this.session=session;this.theme=theme;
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
            removeCallbacks(this);
            if(getViewTreeObserver().isAlive())getViewTreeObserver().removeOnScrollChangedListener(this);
            aggregated=false;super.onDetachedFromWindow();
        }
        @Override protected void onLayout(boolean changed,int l,int t,int r,int b){if(changed)sync();}
        @Override public void onScrollChanged(){
            if(inViewport!=runningVisible())sync();
        }
        private boolean runningVisible(){
            return aggregated&&session.visible()&&hasWindowFocus()&&getLocalVisibleRect(region);
        }
        void sync(){removeCallbacks(this);run();}
        @Override public void run(){
            inViewport=runningVisible();
            if(!inViewport)return;
            long now=SystemClock.elapsedRealtime();
            invalidate();
            if(session.status(now)==State.RUNNING)postDelayed(this,session.nextTick(now));
        }
        @Override protected void onDraw(Canvas c){
            if(!session.visible())return;
            long now=SystemClock.elapsedRealtime();
            Style sky=theme.get();
            int w=getWidth(),h=getHeight();
            boolean both=session.display==Display.BOTH;
            float symbolHeight=h;
            if(session.display!=Display.GRAPHIC){
                String label=session.clock(now);
                digits.setColor(TimerArt.color(sky));
                digits.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP,both?Design.CAPTION:Design.LABEL,getResources().getDisplayMetrics()));
                // Fit a long stopwatch or a large font inside its existing action slot.
                float ratio=Math.min(w*.96f/digits.measureText(label),(both?.4f:.8f)*h/digits.getFontSpacing());
                if(ratio<1)digits.setTextSize(digits.getTextSize()*ratio);
                digits.getFontMetrics(fm);
                float center=both?h*.78f:h*.5f;
                c.drawText(label,w*.5f,center-(fm.ascent+fm.descent)*.5f,digits);
                symbolHeight=h*.60f;
            }
            if(session.display!=Display.NUMBERS){
                float scale=Math.min(w*.90f/48,symbolHeight*.94f/40);
                c.save();c.translate(w*.5f-24*scale,symbolHeight*.5f-20*scale);
                c.scale(scale,scale);art.draw(c,session.style,sky,(float)session.fraction(now));c.restore();
            }
        }
    }
}
