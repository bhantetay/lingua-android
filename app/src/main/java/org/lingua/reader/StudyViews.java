package org.lingua.reader;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.*;
import android.view.*;
import android.widget.LinearLayout;
import android.widget.ScrollView;

/** Small drawing and gesture primitives shared by Study sessions. */
final class StudyViews {
    private StudyViews(){}
    /** Measure natural heights first. A match-parent tile in a wrapping row can collapse
     * when the gap between tiles is its only child with a fixed height. */
    static final class PairRow extends LinearLayout {
        PairRow(Context c){super(c);setOrientation(HORIZONTAL);setBaselineAligned(false);}
        @Override protected void onMeasure(int width,int height){
            super.onMeasure(width,height);
            int h=getMeasuredHeight()-getPaddingTop()-getPaddingBottom();
            for(int i=0;i<getChildCount();i++){
                View child=getChildAt(i);
                if(((LayoutParams)child.getLayoutParams()).weight>0&&child.getMeasuredHeight()<h)
                    child.measure(MeasureSpec.makeMeasureSpec(child.getMeasuredWidth(),MeasureSpec.EXACTLY),
                        MeasureSpec.makeMeasureSpec(h,MeasureSpec.EXACTLY));
            }
        }
    }
    static final class Ring extends View {
        final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
        final RectF rect=new RectF();
        final int line,accent;
        final float target;
        ValueAnimator fill;
        float progress;
        Ring(Context c,int line,int accent,int value,int total){
            super(c);
            this.line=line;this.accent=accent;
            target=Math.min(1f,value/(float)Math.max(1,total));
            pen.setStyle(Paint.Style.STROKE);pen.setStrokeCap(Paint.Cap.ROUND);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }
        @Override protected void onAttachedToWindow(){
            super.onAttachedToWindow();
            progress=target;
            if(target<=0||!ValueAnimator.areAnimatorsEnabled())return;
            fill=ValueAnimator.ofFloat(0,target);
            fill.setDuration(460);fill.setInterpolator(SharedMotion.EASE);
            fill.addUpdateListener(a->{progress=(float)a.getAnimatedValue();invalidate();});
            fill.start();
        }
        @Override protected void onDetachedFromWindow(){
            if(fill!=null)fill.cancel();
            super.onDetachedFromWindow();
        }
        @Override protected void onDraw(Canvas c){
            float w=getWidth()*.065f;
            rect.set(w,w,getWidth()-w,getHeight()-w);pen.setStrokeWidth(w);
            pen.setColor(line);c.drawOval(rect,pen);
            if(progress>0){pen.setColor(accent);c.drawArc(rect,-90,progress*360,false,pen);}
        }
    }

    /** Keep normal scrolling, child buttons and system accessibility gestures intact. */
    static final class CardScroll extends ScrollView {
        final int threshold;
        float x,y;
        boolean horizontal,vertical;
        Runnable left,right;
        CardScroll(Context c){
            super(c);threshold=Math.round(54*c.getResources().getDisplayMetrics().density);
        }
        @Override public boolean dispatchTouchEvent(MotionEvent e){
            float dx=e.getX()-x,dy=e.getY()-y;
            switch(e.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                    x=e.getX();y=e.getY();horizontal=vertical=false;break;
                case MotionEvent.ACTION_POINTER_DOWN:
                case MotionEvent.ACTION_CANCEL:
                    vertical=true;break;
                case MotionEvent.ACTION_MOVE:
                    if(!vertical&&!horizontal){
                        if(Math.abs(dy)>threshold*.3f&&Math.abs(dy)>=Math.abs(dx))vertical=true;
                        if(StudyPlan.swipe(dx,dy,threshold*.45f)!=0){
                            horizontal=true;
                            MotionEvent cancel=MotionEvent.obtain(e);
                            cancel.setAction(MotionEvent.ACTION_CANCEL);
                            super.dispatchTouchEvent(cancel);cancel.recycle();
                        }
                    }
                    break;
                case MotionEvent.ACTION_UP:
                    if(horizontal&&!vertical){
                        int direction=StudyPlan.swipe(dx,dy,threshold);
                        Runnable task=direction==1?left:direction==-1?right:null;
                        if(task!=null)task.run();
                        return true;
                    }
                    break;
            }
            return horizontal||super.dispatchTouchEvent(e);
        }
    }
}
