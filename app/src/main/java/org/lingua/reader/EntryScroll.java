package org.lingua.reader;

import android.content.Context;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.ScrollView;
import android.widget.TextView;
import java.util.function.IntConsumer;

/** Reserve deliberate, short horizontal gestures for paging. Leave selection and reading to Android. */
final class EntryScroll extends ScrollView {
    private final int slop;
    private final float density;
    private IntConsumer turn;
    private float x,y;
    private boolean watching,tracking;
    public EntryScroll(Context context){
        super(context);
        slop=ViewConfiguration.get(context).getScaledTouchSlop();
        density=getResources().getDisplayMetrics().density;
        setVerticalScrollBarEnabled(false);
    }
    void onPage(IntConsumer listener){turn=listener;}
    @Override public boolean dispatchTouchEvent(MotionEvent e){
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            x=e.getX();y=e.getY();
            View focus=findFocus();
            tracking=false;
            watching=turn!=null&&!(focus instanceof TextView field&&field.hasSelection());
        }
        if(e.getPointerCount()>1||action==MotionEvent.ACTION_CANCEL)watching=false;
        float dx=e.getX()-x,dy=e.getY()-y;
        if(watching&&!tracking&&action==MotionEvent.ACTION_MOVE){
            if(e.getEventTime()-e.getDownTime()>=ViewConfiguration.getLongPressTimeout())watching=false;
            else if(EntryNavigation.horizontal(dx,dy,slop)){
                MotionEvent cancel=MotionEvent.obtain(e);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                super.dispatchTouchEvent(cancel);
                cancel.recycle();
                tracking=true;
            }else if(Math.abs(dy)>slop)watching=false;
        }
        if(!tracking)return super.dispatchTouchEvent(e);
        if(action==MotionEvent.ACTION_UP||action==MotionEvent.ACTION_CANCEL){
            tracking=false;
            int direction=EntryNavigation.turn(dx,dy,getWidth(),density);
            if(watching&&direction!=0)turn.accept(direction);
        }
        return true;
    }
}
