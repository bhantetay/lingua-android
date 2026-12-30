package org.lingua.reader;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.*;
import android.widget.*;
import androidx.core.view.ViewCompat;

/** One vertical list inside the existing dashboard scroller. Only the handle claims touch. */
final class DictionaryDrag {
    interface Listener {void drop(String id,String target);}
    private final LinearLayout list;
    private final ScrollView scroll;
    private final Listener listener;
    private final float density;
    private final int[] location=new int[2];
    private View dragged;
    private int from,to,initialScroll;
    private float start,y;

    DictionaryDrag(LinearLayout list,ScrollView scroll,Listener listener){
        this.list=list;this.scroll=scroll;this.listener=listener;
        density=list.getResources().getDisplayMetrics().density;
    }
    boolean active(){return dragged!=null;}
    View handle(View row,String title,int color){
        Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);paint.setColor(color);
        View grip=new View(list.getContext()){
            @Override public boolean performClick(){
                super.performClick();
                announceForAccessibility(title+", position "+(list.indexOfChild(row)+1)+" of "+list.getChildCount());
                return true;
            }
            @Override protected void onDraw(Canvas canvas){
                for(int x=-1;x<=1;x+=2)for(int y=-1;y<=1;y++)
                    canvas.drawCircle(getWidth()/2f+x*3*density,getHeight()/2f+y*6*density,1.55f*density,paint);
            }
        };
        grip.setFocusable(true);grip.setClickable(true);
        grip.setContentDescription("Reorder "+title);
        ViewCompat.addAccessibilityAction(grip,"Move earlier",(v,args)->step(row,-1));
        ViewCompat.addAccessibilityAction(grip,"Move later",(v,args)->step(row,1));
        grip.setOnKeyListener((v,key,event)->{
            if(event.getAction()!=KeyEvent.ACTION_DOWN||!event.isCtrlPressed())return false;
            if(key==KeyEvent.KEYCODE_DPAD_UP)return step(row,-1);
            if(key==KeyEvent.KEYCODE_DPAD_DOWN)return step(row,1);
            return false;
        });
        grip.setOnTouchListener((v,event)->{
            switch(event.getActionMasked()){
                case MotionEvent.ACTION_DOWN:
                    if(active())return false;
                    from=to=list.indexOfChild(row);
                    if(from<0)return false;
                    dragged=row;start=y=event.getRawY();initialScroll=scroll.getScrollY();
                    list.requestDisallowInterceptTouchEvent(true);
                    row.animate().cancel();row.setTranslationZ(density);
                    return true;
                case MotionEvent.ACTION_MOVE:
                    if(row==dragged){y=event.getRawY();position();}
                    break;
                case MotionEvent.ACTION_UP:
                    if(row==dragged){
                        y=event.getRawY();position();
                        boolean tap=to==from&&Math.abs(start-y)<=ViewConfiguration.get(v.getContext()).getScaledTouchSlop();
                        finish(true);
                        if(tap)v.performClick();
                    }
                    break;
                case MotionEvent.ACTION_POINTER_DOWN:
                case MotionEvent.ACTION_CANCEL:
                    if(row==dragged)finish(false);
                    break;
            }
            return true;
        });
        return grip;
    }
    private boolean step(View row,int direction){
        int index=list.indexOfChild(row);
        View target=list.getChildAt(index+direction);
        if(active()||index<0||target==null)return false;
        View focus=row.findFocus();
        list.removeView(row);list.addView(row,index+direction);
        if(focus!=null)focus.requestFocus();
        listener.drop((String)row.getTag(),(String)target.getTag());
        row.announceForAccessibility("Position "+(index+direction+1)+" of "+list.getChildCount());
        return true;
    }
    private final Runnable edge=new Runnable(){
        public void run(){
            if(!active()||!list.isAttachedToWindow())return;
            scroll.getLocationOnScreen(location);
            float local=y-location[1],zone=44*density;
            int dir=local<zone?-1:local>scroll.getHeight()-zone?1:0;
            if(dir==0||!scroll.canScrollVertically(dir))return;
            scroll.scrollBy(0,dir*Math.round(6*density));position();
        }
    };
    private void position(){
        float shift=y-start+scroll.getScrollY()-initialScroll;
        shift=Math.max(-dragged.getTop(),Math.min(shift,list.getHeight()-dragged.getBottom()));
        dragged.setTranslationY(shift);
        int next=from;
        for(int i=0;i<list.getChildCount();i++){
            View v=list.getChildAt(i);
            float center=v.getTop()+v.getHeight()/2f;
            if(i<from&&dragged.getTop()+shift<center)next=Math.min(i,next);
            if(i>from&&dragged.getBottom()+shift>center)next=i;
        }
        if(next!=to){
            to=next;
            for(int i=0;i<list.getChildCount();i++)if(i!=from){
                int offset=i>=to&&i<from?1:i>from&&i<=to?-1:0;
                list.getChildAt(i).animate().translationY(offset*dragged.getHeight()).setDuration(145);
            }
        }
        list.removeCallbacks(edge);list.postOnAnimation(edge);
    }
    private void finish(boolean commit){
        list.removeCallbacks(edge);list.requestDisallowInterceptTouchEvent(false);
        View row=dragged;dragged=null;row.setTranslationZ(0);
        if(!commit)to=from;
        View target=list.getChildAt(to);
        String id=(String)row.getTag(),dest=(String)target.getTag();
        // Rebase translations onto the final layout, including rows still in flight.
        if(from!=to){
            for(int i=Math.min(from,to);i<=Math.max(from,to);i++){
                View v=list.getChildAt(i);
                int delta=v==row?(from<to?target.getBottom()-row.getBottom():target.getTop()-row.getTop())
                    :(from<to?-row.getHeight():row.getHeight());
                v.animate().cancel();v.setTranslationY(v.getTranslationY()-delta);
            }
            list.removeView(row);list.addView(row,to);
        }
        for(int i=0;i<list.getChildCount();i++)list.getChildAt(i).animate().translationY(0).setDuration(140);
        listener.drop(id,dest);
    }
}
