package org.lingua.reader;

import android.animation.ValueAnimator;
import android.app.Dialog;
import android.content.Context;
import android.graphics.*;
import android.os.PowerManager;
import android.os.SystemClock;
import android.text.Layout;
import android.view.*;
import android.widget.*;
import androidx.recyclerview.widget.RecyclerView;
import java.util.ArrayList;
import static java.lang.Math.*;
import static org.lingua.reader.Fireflies.*;

/** Non-interactive sibling of the actual page. Never included in a book zoom capture.
 * Dialog windows share the page's coordinates and clock. Only the top window ticks. */
final class FireflyShelf extends View {
    private static final int[] GLOW={0xfff5a735,0xffffbf42,0xffffd477,0xff89ed49,0xff62ea76,0xffb6f348};
    private static final int[] CORE={0xffffebb1,0xffffe297,0xfffff0c2,0xffd4ff9e,0xffafffb4,0xffe8ff96};
    static final class SolidButton extends LinearLayout {
        public SolidButton(Context context){super(context);}
    }
    static final class Scene {
        final ArrayList<FireflyShelf> layers=new ArrayList<>();
        final Fireflies swarm;
        final Shader[] glow=new Shader[GLOW.length];
        int level,palette;
        float focus;
        View panel;
        boolean dirty=true;
        Scene(Fireflies swarm,int level,int palette,float focus){
            this.swarm=swarm;this.level=level;this.palette=palette;this.focus=focus;
            for(int i=0;i<GLOW.length;i++){
                int tint=GLOW[i]&0x00ffffff;
                glow[i]=new RadialGradient(0,0,1,new int[]{GLOW[i],tint|0xad000000,tint|0x45000000,tint|0x11000000,tint},
                    new float[]{0,.06f,.20f,.5f,1},Shader.TileMode.CLAMP);
            }
        }
        void redraw(){
            dirty=true;
            for(int i=0;i<layers.size();i++)layers.get(i).invalidate();
        }
        void refresh(){
            redraw();
            for(int i=0;i<layers.size();i++)layers.get(i).refresh();
        }
        void menu(Dialog dialog,View shell){
            if(shell==null||level==0)return;
            dialog.addContentView(new FireflyShelf(shell,this),new ViewGroup.LayoutParams(-1,-1));
        }
    }

    private final Scene scene;
    private final View content;
    private final Fireflies swarm;
    private final PowerManager power;
    private final float density;
    private final Paint light=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int[] location=new int[2];
    private final Rect ink=new Rect();
    private final Runnable frame=this::tick;
    private final ViewTreeObserver.OnGlobalLayoutListener layout=this::changed;
    private final ViewTreeObserver.OnScrollChangedListener scroll=this::changed;
    private final ViewTreeObserver.OnGlobalFocusChangeListener focus=(a,b)->changed();
    private final ViewTreeObserver.OnPreDrawListener ready=this::prepare;
    private final java.util.WeakHashMap<View,Integer> offsets=new java.util.WeakHashMap<>();
    private boolean active,scheduled,adjusting;
    private float x0,y0,edge=Float.NaN,clipBottom;
    private long previous,checkPower,follow;
    private long lastPanel;
    public FireflyShelf(Context context){this(new FrameLayout(context),new Scene(new Fireflies(0),45,MIX,1));}
    FireflyShelf(View content,Scene scene){
        super(content.getContext());
        this.content=content;this.scene=scene;swarm=scene.swarm;
        density=getResources().getDisplayMetrics().density;
        power=getContext().getSystemService(PowerManager.class);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setFocusable(false);setClickable(false);
    }
    private boolean top(){return !scene.layers.isEmpty()&&scene.layers.get(scene.layers.size()-1)==this;}
    private void changed(){
        scene.dirty=true;
        if(isAttachedToWindow())invalidate();
    }
    private void tick(){
        scheduled=false;
        if(!active||!top())return;
        long now=SystemClock.uptimeMillis();
        if(now>=checkPower){
            if(!allowed()){stop();return;}
            checkPower=now+1500;
        }
        swarm.step((now-previous)*.001f);
        previous=now;
        for(int i=0;i<scene.layers.size();i++)scene.layers.get(i).invalidate();
    }
    private boolean allowed(){
        return ValueAnimator.areAnimatorsEnabled()&&(power==null||!power.isPowerSaveMode());
    }
    private void stop(){
        active=scheduled=false;removeCallbacks(frame);
    }
    private void refresh(){
        stop();
        if(scene.level>0&&top()&&isAttachedToWindow()&&isShown()&&getWindowVisibility()==VISIBLE&&hasWindowFocus()&&allowed()){
            previous=SystemClock.uptimeMillis();checkPower=previous+1500;
            active=true;
        }
        changed();
    }
    @Override public void onVisibilityAggregated(boolean shown){
        super.onVisibilityAggregated(shown);
        if(shown)refresh();else stop();
    }
    @Override public void onWindowFocusChanged(boolean focused){
        super.onWindowFocusChanged(focused);
        if(focused)refresh();else stop();
    }
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();
        ViewTreeObserver tree=getViewTreeObserver();
        tree.addOnGlobalLayoutListener(layout);tree.addOnScrollChangedListener(scroll);
        tree.addOnGlobalFocusChangeListener(focus);tree.addOnPreDrawListener(ready);
        follow=SystemClock.uptimeMillis()+320;
        scene.layers.add(this);scene.refresh();
    }
    @Override protected void onDetachedFromWindow(){
        stop();
        ViewTreeObserver tree=getViewTreeObserver();
        tree.removeOnGlobalLayoutListener(layout);tree.removeOnScrollChangedListener(scroll);
        tree.removeOnGlobalFocusChangeListener(focus);tree.removeOnPreDrawListener(ready);
        scene.layers.remove(this);scene.refresh();
        super.onDetachedFromWindow();
    }
    private boolean prepare(){
        if(!top()||scene.level==0||getWidth()==0)return true;
        if(scene.panel==null&&scene.layers.get(0)==this)lastPanel=0;
        if(!scene.dirty&&!adjusting&&SystemClock.uptimeMillis()>follow)return true;
        boolean dirty=scene.dirty,wasAdjusting=adjusting;
        scene.dirty=adjusting=false;
        FireflyShelf main=scene.layers.get(0);
        main.getLocationOnScreen(location);
        int originX=location[0],originY=location[1];
        float h=main.getHeight()/density;
        swarm.layout(main.getWidth()/density,h);
        swarm.viewport(main.content.getPaddingTop()/density,h-main.content.getPaddingBottom()/density);
        float limit=h;
        for(int i=scene.layers.size()-1;i>=0;i--){
            FireflyShelf layer=scene.layers.get(i);
            layer.getLocationOnScreen(location);
            layer.x0=(location[0]-originX)/density;layer.y0=(location[1]-originY)/density;
            layer.clipBottom=limit;
            layer.content.getLocationOnScreen(location);
            float y=(location[1]-originY)/density;
            if(i>0)limit=min(limit,y);
        }
        for(int i=0;i<scene.layers.size();i++){
            FireflyShelf layer=scene.layers.get(i);
            View page=layer.content;
            page.getLocationOnScreen(location);
            float x=(location[0]-originX)/density,y=(location[1]-originY)/density;
            if(i>0)layer.panel(page,y,h);
            layer.adjusting=false;
            layer.map(page,x,y,0,h);
            adjusting|=layer.adjusting;
        }
        boolean editing=content.findFocus() instanceof EditText;
        swarm.settle(scene.level,editing?.04f:scene.focus);
        // A persistent transform may require remapping, but must not itself start
        // a frame loop when Android has disabled motion.
        if(dirty||wasAdjusting&&!adjusting)invalidate();
        return true;
    }
    private void panel(View v,float y,float height){
        float from=lastPanel==key(v)?edge:height;
        if(abs(y-from)>.5f)swarm.disturb(0,min(y,from)-16,getWidth()/density,max(y,from)+8,y-from,true);
        edge=y;lastPanel=key(v);
        swarm.panel(y,key(v));
    }
    private static long key(View v){return ((long)System.identityHashCode(v)+1)<<24;}
    private void scrolled(View view,int offset,float x,float t,float r,float b){
        Integer prior=offsets.put(view,offset);
        if(prior!=null&&offset!=prior)swarm.disturb(x,t,r,b,(prior-offset)/density,false);
    }
    // Clip traversal to visible children. Custom-painted content, images, controls
    // in use and the Research illustration are opaque to the entire light.
    private void map(View view,float x,float y,float lo,float hi){
        if(swarm.saturated()||view.getVisibility()!=VISIBLE||view.getWidth()==0||view.getHeight()==0)return;
        float r=x+view.getWidth()/density,b=y+view.getHeight()/density;
        if(b<=lo||y>=hi||r<=0||x>=getWidth()/density)return;
        if(view.getTranslationX()!=0||view.getTranslationY()!=0)adjusting=true;
        if(view.getScaleX()!=1||view.getScaleY()!=1){
            adjusting=true;
            float dx=(view.getScaleX()-1)*(r-x),dy=(view.getScaleY()-1)*(b-y);
            swarm.area(min(x,x-dx),max(lo,min(y,y-dy)),max(r,r+dx),min(hi,max(b,b+dy)),0,BLOCK);
            return;
        }
        if(view==scene.panel)panel(view,y,getHeight()/density);
        float t=max(lo,y),bottom=min(b,hi);
        long id=key(view);
        boolean clipped=t!=y||bottom!=b;
        if(view instanceof SolidButton){
            swarm.area(x,t,r,bottom,id,clipped?BLOCK:RIM);
        }else if(view instanceof BookJacket jacket){
            long book=jacket.bookId==null?id:Long.MIN_VALUE+(jacket.bookId.hashCode()&0xffffffffL);
            swarm.area(x,t,r,bottom,book,clipped?BLOCK:BOOK);
        }else if(view instanceof EditText||view instanceof CompoundButton||view instanceof ProgressBar||
                view.isPressed()||view.isAccessibilityFocused()||view instanceof TextView tv&&tv.hasSelection()){
            swarm.area(x,t,r,bottom,0,BLOCK);
        }else if(view instanceof TextView label){
            text(label,x,y,t,bottom,id);
        }else if(view instanceof ViewGroup group){
            if(group instanceof RecyclerView list)scrolled(group,list.computeVerticalScrollOffset(),x,t,r,bottom);
            else if(group instanceof ScrollView||group instanceof androidx.core.widget.NestedScrollView)
                scrolled(group,group.getScrollY(),x,t,r,bottom);
            if(group!=content&&group.isClickable()&&group.getWidth()<=Design.TOUCH*density){
                swarm.area(x,t,r,bottom,id,clipped?BLOCK:RIM);return;
            }
            if(group.isClickable()&&!clipped&&group!=content)swarm.area(x,y,r,y+1,id,RIM);
            float ox=x-group.getScrollX()/density,oy=y-group.getScrollY()/density;
            for(int i=0;i<group.getChildCount()&&!swarm.saturated();i++){
                View child=group.getChildAt(i);
                map(child,ox+child.getX()/density,oy+child.getY()/density,t,bottom);
            }
        }else if(view.getClass()!=View.class||view.getBackground()!=null){
            swarm.area(x,t,r,bottom,id,!clipped&&b-y<=2?RIM:BLOCK);
        }
    }
    private void text(TextView label,float x,float y,float t,float b,long id){
        Layout layout=label.getLayout();
        if(layout==null||layout.getLineCount()==0||label.getBackground()!=null||label.getRotation()!=0){
            swarm.area(x,t,x+label.getWidth()/density,b,id,t==y?RIM:BLOCK);return;
        }
        float ox=x+(label.getCompoundPaddingLeft()-label.getScrollX())/density;
        float oy=y+(label.getBaseline()-layout.getLineBaseline(0)-label.getScrollY())/density;
        CharSequence value=layout.getText();
        int start=layout.getLineForVertical(max(0,(int)((t-oy)*density)));
        for(int i=start;i<layout.getLineCount()&&!swarm.saturated();i++){
            float top=oy+layout.getLineTop(i)/density,end=oy+layout.getLineBottom(i)/density;
            if(top>=b)break;
            float l=ox+layout.getLineLeft(i)/density,r=ox+layout.getLineRight(i)/density;
            if(r-l<1)continue;
            float point=Float.NaN;
            int from=layout.getLineStart(i),to=layout.getLineEnd(i);
            // Use the ink of short plain Latin labels. For styled and complex
            // scripts reserve the entire shaped line, including marks and leading.
            if(layout.getLineCount()==1&&to>from&&to-from<=96&&layout.getEllipsisCount(i)==0&&value instanceof String plain){
                int bracket=-1;
                boolean latin=true;
                for(int j=from;j<to;j++){
                    char c=plain.charAt(j);
                    if(c<32||c>126){latin=false;break;}
                    if(c==')'||c=='(')bracket=j;
                }
                if(latin){
                    label.getPaint().getTextBounds(plain,from,to,ink);
                    float baseline=oy+layout.getLineBaseline(i)/density;
                    top=min(baseline-1,baseline+ink.top/density);end=max(baseline+1,baseline+ink.bottom/density);
                    if(bracket>=0)point=ox+(layout.getPrimaryHorizontal(bracket)+layout.getPrimaryHorizontal(bracket+1))/(2*density);
                }
            }
            swarm.area(l-1,max(t,top),r+1,min(b,end),id+i,top<t||end>b?BLOCK:TEXT,point);
        }
    }
    @Override protected void onDraw(Canvas c){
        if(scene.level==0||swarm.saturated())return;
        c.save();c.scale(density,density);c.translate(-x0,-y0);
        float lower=scene.layers.indexOf(this)>0?edge:content.getPaddingTop()/density;
        c.clipRect(x0,lower,x0+getWidth()/density,min(clipBottom,y0+getHeight()/density-content.getPaddingBottom()/density));
        boolean flying=false;
        for(int i=0;i<swarm.size();i++){
            Fly f=swarm.get(i);flying|=f.flying();
            if(f.y<lower||f.y>=clipBottom)continue;
            float gap=swarm.clearance(f.x,f.y);
            if(gap<1.4f)continue;
            float energy=min(1,f.shine)*min(1,(gap-1.4f)/1.15f)*(scene.layers.size()>1?.78f:1);
            float radius=(12+11*f.depth)*(.73f+.4f*energy);
            int colour=f.colour(scene.palette);
            c.save();
            if(gap<radius)for(int j=0;j<swarm.areas();j++){
                Area a=swarm.bounds(j);
                if(a.distance(f.x,f.y)<radius)c.clipOutRect(a.l,a.t,a.r,a.b);
            }
            c.translate(f.x,f.y);
            c.save();c.scale(radius,radius);
            light.setShader(scene.glow[colour]);light.setAlpha(round(energy*233));
            c.drawCircle(0,0,1,light);c.restore();
            light.setShader(null);c.rotate(f.tilt);
            if(f.depth>.78f&&f.wings>0){
                light.setColor(0xfff9f1c9);light.setAlpha(round(96*energy*f.wings));
                float tip=1.25f+1.2f*f.wings;
                c.drawOval(-tip,-2.4f,0,-.65f,light);c.drawOval(0,-2.4f,tip,-.65f,light);
            }
            light.setColor(CORE[colour]);light.setAlpha(round(255*min(1,energy*1.5f)));
            c.drawOval(-1.12f*f.depth,-1.5f*f.depth,1.12f*f.depth,1.5f*f.depth,light);
            c.restore();
        }
        c.restore();
        if(active&&top()&&!scheduled&&swarm.size()>0){
            scheduled=true;postOnAnimationDelayed(frame,flying?18:54);
        }
    }
}
