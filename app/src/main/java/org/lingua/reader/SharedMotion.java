package org.lingua.reader;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.PathInterpolator;
import android.widget.LinearLayout;
import java.util.WeakHashMap;

/** Selection and disclosure motion. State is local to the view, never to the data. */
final class SharedMotion {
    private SharedMotion(){}
    static final int CHANGE=190;
    static final PathInterpolator EASE=new PathInterpolator(.2f,0f,0f,1f);

    /** One rule follows the actual label bounds, including unequal widths and RTL. */
    static final class Tabs extends LinearLayout {
        final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
        final float density;
        float position;
        private ValueAnimator travel;
        public Tabs(Context context){this(context,Design.LIGHT_ACCENT,-1);}
        Tabs(Context context,int color,float start){
            super(context);
            setGravity(Gravity.CENTER_VERTICAL);
            paint.setColor(color);
            density=getResources().getDisplayMetrics().density;
            position=start;
        }
        private void move(int index){
            if(travel!=null){travel.cancel();travel=null;}
            if(position==index)return;
            if(position<0||position>=getChildCount()||!ValueAnimator.areAnimatorsEnabled()){
                position=index;
                return;
            }
            travel=ValueAnimator.ofFloat(position,index);
            travel.setDuration(CHANGE);
            travel.setInterpolator(EASE);
            travel.addUpdateListener(a->{position=(float)a.getAnimatedValue();invalidate();});
            travel.start();
        }
        int target=-1;
        @Override protected void dispatchDraw(Canvas canvas){
            super.dispatchDraw(canvas);
            for(int i=0;i<getChildCount();i++){
                if(!getChildAt(i).isSelected())continue;
                if(i!=target){target=i;move(i);}
                int low=Math.min((int)position,getChildCount()-1);
                View first=getChildAt(low),next=getChildAt(Math.min(low+1,getChildCount()-1));
                float t=position-low;
                float left=first.getLeft()+(next.getLeft()-first.getLeft())*t;
                float right=first.getRight()+(next.getRight()-first.getRight())*t;
                float inset=Math.min((right-left)*.2f,9*density);
                canvas.drawRect(left+inset,getHeight()-2*density,right-inset,getHeight(),paint);
                break;
            }
        }
        @Override protected void onDetachedFromWindow(){
            if(travel!=null){travel.cancel();travel=null;position=target;}
            super.onDetachedFromWindow();
        }
    }

    // During a collapse the body is still visible. Use the destination for a second tap.
    private static final WeakHashMap<View,Fold> active=new WeakHashMap<>();
    static boolean folding(View body){return active.containsKey(body);}
    static boolean closed(View body){
        Fold fold=active.get(body);
        return fold==null?body.getVisibility()==View.GONE:!fold.open;
    }
    static void fold(View body,View arrow,boolean open){
        Fold old=active.remove(body);
        if(old!=null)old.stop();
        if(!body.isAttachedToWindow()||!(body.getParent() instanceof ViewGroup parent)
                ||(arrow!=null&&!arrow.isLaidOut())||parent.getWidth()==0||!ValueAnimator.areAnimatorsEnabled()){
            body.setAlpha(1);
            if(old!=null)body.getLayoutParams().height=ViewGroup.LayoutParams.WRAP_CONTENT;
            body.setVisibility(open?View.VISIBLE:View.GONE);
            if(arrow!=null)arrow.setRotation(open?-90:90);
            return;
        }
        int width=parent.getWidth()-parent.getPaddingLeft()-parent.getPaddingRight();
        int start=body.getVisibility()==View.GONE?0:body.getHeight();
        int end=0;
        if(open){
            body.measure(View.MeasureSpec.makeMeasureSpec(Math.max(0,width),View.MeasureSpec.EXACTLY),
                         View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
            end=body.getMeasuredHeight();
        }
        Fold fold=new Fold(body,arrow,open);
        active.put(body,fold);
        fold.start(start,end);
    }
    private static final class Fold extends AnimatorListenerAdapter implements View.OnAttachStateChangeListener {
        final View body,arrow;
        final boolean open;
        final ValueAnimator animator=ValueAnimator.ofFloat(0f,1f);
        Fold(View body,View arrow,boolean open){this.body=body;this.arrow=arrow;this.open=open;}
        void start(int from,int to){
            float initial=arrow==null?0:arrow.getRotation(),turn=(open?-90:90)-initial;
            float alpha=body.getVisibility()==View.GONE?0f:body.getAlpha();
            body.addOnAttachStateChangeListener(this);
            body.setVisibility(View.VISIBLE);
            animator.setDuration(open?CHANGE:155);
            animator.setInterpolator(EASE);
            animator.addUpdateListener(a->{
                float t=(float)a.getAnimatedValue();
                if(arrow!=null)arrow.setRotation(initial+turn*t);
                body.setAlpha(alpha+((open?1f:0f)-alpha)*t);
                body.getLayoutParams().height=from+Math.round((to-from)*t);
                body.requestLayout();
            });
            animator.addListener(this);
            animator.start();
        }
        void stop(){
            body.removeOnAttachStateChangeListener(this);
            animator.removeAllListeners();
            animator.cancel();
        }
        @Override public void onAnimationEnd(Animator a){
            active.remove(body);
            body.removeOnAttachStateChangeListener(this);
            if(arrow!=null)arrow.setRotation(open?-90:90);
            body.setAlpha(1);
            body.getLayoutParams().height=ViewGroup.LayoutParams.WRAP_CONTENT;
            body.setVisibility(open?View.VISIBLE:View.GONE);
            body.requestLayout();
        }
        @Override public void onViewAttachedToWindow(View v){}
        @Override public void onViewDetachedFromWindow(View v){animator.end();}
    }
}
