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
import static org.lingua.reader.Atmosphere.*;
import org.lingua.reader.Fireflies.Fly;

/** Non-interactive sibling of the actual page. Never included in a book zoom capture.
 * Dialog windows share the page's coordinates and clock. Only the top window ticks. */
final class AtmosphereLayer extends View {
    private static final int[] GLOW={0xfff5a735,0xffffbf42,0xffffd477,0xff89ed49,0xff62ea76,0xffb6f348};
    private static final int[] CORE={0xffffebb1,0xffffe297,0xfffff0c2,0xffd4ff9e,0xffafffb4,0xffe8ff96};
    static final class SolidButton extends LinearLayout {
        public SolidButton(Context context){super(context);}
    }
    static final class Scene {
        final ArrayList<AtmosphereLayer> layers=new ArrayList<>();
        final Atmosphere model;
        final Shader[] glow=new Shader[GLOW.length];
        int level,palette;
        float focus;
        View panel;
        boolean dirty=true;
        Scene(Atmosphere model,int level,int palette,float focus){
            this.model=model;this.level=level;this.palette=palette;this.focus=focus;
            if(model instanceof Fireflies)for(int i=0;i<GLOW.length;i++){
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
            dialog.addContentView(new AtmosphereLayer(shell,this),new ViewGroup.LayoutParams(-1,-1));
        }
    }

    private final Scene scene;
    private final View content;
    private final Atmosphere model;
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
    public AtmosphereLayer(Context context){this(new FrameLayout(context),new Scene(new Fireflies(0),45,Fireflies.MIX,1));}
    AtmosphereLayer(View content,Scene scene){
        super(content.getContext());
        this.content=content;this.scene=scene;model=scene.model;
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
        model.step((now-previous)*.001f);
        previous=now;
        // A sheet that covers a whole window should not make it redraw behind it.
        for(int i=0;i<scene.layers.size();i++){
            AtmosphereLayer layer=scene.layers.get(i);
            if(layer==this||layer.clipBottom>(i==0?layer.content.getPaddingTop()/density:layer.edge))layer.invalidate();
        }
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
        AtmosphereLayer main=scene.layers.get(0);
        main.getLocationOnScreen(location);
        int originX=location[0],originY=location[1];
        float h=main.getHeight()/density;
        model.layout(main.getWidth()/density,h);
        model.viewport(main.content.getPaddingTop()/density,h-main.content.getPaddingBottom()/density);
        float limit=h;
        for(int i=scene.layers.size()-1;i>=0;i--){
            AtmosphereLayer layer=scene.layers.get(i);
            layer.getLocationOnScreen(location);
            layer.x0=(location[0]-originX)/density;layer.y0=(location[1]-originY)/density;
            layer.clipBottom=limit;
            layer.content.getLocationOnScreen(location);
            float y=(location[1]-originY)/density;
            if(i>0)limit=min(limit,y);
        }
        for(int i=0;i<scene.layers.size();i++){
            AtmosphereLayer layer=scene.layers.get(i);
            View page=layer.content;
            page.getLocationOnScreen(location);
            float x=(location[0]-originX)/density,y=(location[1]-originY)/density;
            if(i>0)layer.panel(page,y,h);
            layer.adjusting=false;
            layer.map(page,x,y,0,h);
            adjusting|=layer.adjusting;
        }
        boolean editing=content.findFocus() instanceof EditText;
        model.settle(scene.level,editing?.04f:scene.focus);
        if(model instanceof Galaxy sky&&scene.layers.size()>1)sky.meteorAge=-1;
        // A persistent transform may require remapping, but must not itself start
        // a frame loop when Android has disabled motion.
        if(dirty||wasAdjusting&&!adjusting)invalidate();
        return true;
    }
    private void panel(View v,float y,float height){
        float from=lastPanel==key(v)?edge:height;
        if(abs(y-from)>.5f)model.disturb(0,min(y,from)-16,getWidth()/density,max(y,from)+8,y-from,true);
        edge=y;lastPanel=key(v);
        model.panel(y,key(v));
    }
    private static long key(View v){return ((long)System.identityHashCode(v)+1)<<24;}
    private void scrolled(View view,int offset,float x,float t,float r,float b){
        Integer prior=offsets.put(view,offset);
        if(prior!=null&&offset!=prior)model.disturb(x,t,r,b,(prior-offset)/density,false);
    }
    // Clip traversal to visible children. Custom-painted content, images, controls
    // in use and the Research illustration are opaque to the entire light.
    private void map(View view,float x,float y,float lo,float hi){
        if(model.saturated()||view.getVisibility()!=VISIBLE||view.getWidth()==0||view.getHeight()==0)return;
        float r=x+view.getWidth()/density,b=y+view.getHeight()/density;
        if(b<=lo||y>=hi||r<=0||x>=getWidth()/density)return;
        if(view.getTranslationX()!=0||view.getTranslationY()!=0)adjusting=true;
        if(view.getScaleX()!=1||view.getScaleY()!=1){
            adjusting=true;
            float dx=(view.getScaleX()-1)*(r-x),dy=(view.getScaleY()-1)*(b-y);
            model.area(min(x,x-dx),max(lo,min(y,y-dy)),max(r,r+dx),min(hi,max(b,b+dy)),0,BLOCK);
            return;
        }
        if(view==scene.panel)panel(view,y,getHeight()/density);
        float t=max(lo,y),bottom=min(b,hi);
        long id=key(view);
        boolean clipped=t!=y||bottom!=b;
        if(view instanceof SolidButton){
            model.area(x,t,r,bottom,id,clipped?BLOCK:RIM);
        }else if(view instanceof BookJacket jacket){
            long book=jacket.bookId==null?id:Long.MIN_VALUE+(jacket.bookId.hashCode()&0xffffffffL);
            model.area(x,t,r,bottom,book,clipped?BLOCK:BOOK);
        }else if(view instanceof EditText||view instanceof CompoundButton||view instanceof ProgressBar||
                view.isPressed()||view.isAccessibilityFocused()||view instanceof TextView tv&&tv.hasSelection()){
            model.area(x,t,r,bottom,0,BLOCK);
        }else if(view instanceof TextView label){
            text(label,x,y,t,bottom,id);
        }else if(view instanceof ViewGroup group){
            if(group instanceof RecyclerView list)scrolled(group,list.computeVerticalScrollOffset(),x,t,r,bottom);
            else if(group instanceof ScrollView||group instanceof androidx.core.widget.NestedScrollView)
                scrolled(group,group.getScrollY(),x,t,r,bottom);
            if(group!=content&&group.isClickable()&&group.getWidth()<=Design.TOUCH*density){
                model.area(x,t,r,bottom,id,clipped?BLOCK:RIM);return;
            }
            if(group.isClickable()&&!clipped&&group!=content)model.area(x,y,r,y+1,id,RIM);
            float ox=x-group.getScrollX()/density,oy=y-group.getScrollY()/density;
            for(int i=0;i<group.getChildCount()&&!model.saturated();i++){
                View child=group.getChildAt(i);
                map(child,ox+child.getX()/density,oy+child.getY()/density,t,bottom);
            }
        }else if(view.getClass()!=View.class||view.getBackground()!=null){
            model.area(x,t,r,bottom,id,!clipped&&b-y<=2?RIM:BLOCK);
        }
    }
    private void text(TextView label,float x,float y,float t,float b,long id){
        Layout layout=label.getLayout();
        if(layout==null||layout.getLineCount()==0||label.getBackground()!=null||label.getRotation()!=0){
            model.area(x,t,x+label.getWidth()/density,b,id,t==y?RIM:BLOCK);return;
        }
        float ox=x+(label.getCompoundPaddingLeft()-label.getScrollX())/density;
        float oy=y+(label.getBaseline()-layout.getLineBaseline(0)-label.getScrollY())/density;
        CharSequence value=layout.getText();
        int start=layout.getLineForVertical(max(0,(int)((t-oy)*density)));
        for(int i=start;i<layout.getLineCount()&&!model.saturated();i++){
            float top=oy+layout.getLineTop(i)/density,end=oy+layout.getLineBottom(i)/density;
            if(top>=b)break;
            float l=ox+layout.getLineLeft(i)/density,r=ox+layout.getLineRight(i)/density;
            if(r-l<1)continue;
            float point=Float.NaN;
            int from=layout.getLineStart(i),to=layout.getLineEnd(i);
            // Use the ink of short plain Latin labels. For styled and complex
            // scripts reserve the entire shaped line, including marks and leading.
            if(layout.getLineCount()==1&&to>from&&to-from<=96&&layout.getEllipsisCount(i)==0&&value instanceof String plain){
                int bracket=-1,letter=-1;
                boolean latin=true;
                for(int j=from;j<to;j++){
                    char c=plain.charAt(j);
                    if(c<32||c>126){latin=false;break;}
                    if(c==')'||c=='(')bracket=j;
                    if(c=='O'&&letter<0&&(j==from||j==to-1||plain.charAt(j-1)==' '||plain.charAt(j+1)==' '))letter=j;
                }
                if(latin){
                    label.getPaint().getTextBounds(plain,from,to,ink);
                    float baseline=oy+layout.getLineBaseline(i)/density;
                    top=min(baseline-1,baseline+ink.top/density);end=max(baseline+1,baseline+ink.bottom/density);
                    if(letter>=0&&model instanceof Fireflies&&top>=t&&end<=b&&layout.getParagraphDirection(i)==1){
                        // Measure only the printed O. Its neighbours still protect
                        // their ink, so the fly can disappear behind the next letter.
                        float at=ox+layout.getPrimaryHorizontal(letter)/density;
                        label.getPaint().getTextBounds(plain,letter,letter+1,ink);
                        float a=at+ink.left/density,z=at+ink.right/density;
                        float up=baseline+ink.top/density,down=baseline+ink.bottom/density;
                        if(z-a>=6&&z-a<31&&down-up>=7&&down-up<34&&a>=0&&z<=getWidth()/density&&up>=t&&down<=b){
                            int before=letter,after=letter+1;
                            while(before>from&&plain.charAt(before-1)==' ')before--;
                            while(after<to&&plain.charAt(after)==' ')after++;
                            if(before>from)model.area(l-1,top,ox+layout.getPrimaryHorizontal(before)/density,end,id+0x10000,TEXT);
                            model.area(a,up,z,down,id+0x20000+letter,Fireflies.CAPITAL_O);
                            if(after<to)model.area(ox+layout.getPrimaryHorizontal(after)/density,top,r+1,end,id+0x30000,TEXT);
                            continue;
                        }
                    }
                    if(bracket>=0)point=ox+(layout.getPrimaryHorizontal(bracket)+layout.getPrimaryHorizontal(bracket+1))/(2*density);
                }
            }
            model.area(l-1,max(t,top),r+1,min(b,end),id+i,top<t||end>b?BLOCK:TEXT,point);
        }
    }
    @Override protected void onDraw(Canvas c){
        if(scene.level==0||model.saturated())return;
        c.save();c.scale(density,density);c.translate(-x0,-y0);
        float lower=scene.layers.indexOf(this)>0?edge:content.getPaddingTop()/density;
        c.clipRect(x0,lower,x0+getWidth()/density,min(clipBottom,y0+getHeight()/density-content.getPaddingBottom()/density));
        int delay;
        if(model instanceof Galaxy sky){
            drawStars(c,sky,lower);
            delay=sky.delay();
        }else delay=drawFlies(c,(Fireflies)model,lower);
        c.restore();
        if(active&&top()&&!scheduled&&delay>0&&model.size()>0){
            scheduled=true;postOnAnimationDelayed(frame,delay);
        }
    }
    private int drawFlies(Canvas c,Fireflies swarm,float lower){
        boolean flying=false;
        for(int i=0;i<model.size();i++){
            Fly f=swarm.get(i);flying|=f.flying();
            if(f.y<lower||f.y>=clipBottom)continue;
            float gap=model.clearance(f.x,f.y);
            if(gap<1.4f)continue;
            float energy=min(1,f.shine)*min(1,(gap-1.4f)/1.15f)*(scene.layers.size()>1?.78f:1);
            float radius=(12+11*f.depth)*(.73f+.4f*energy);
            int colour=f.colour(scene.palette);
            c.save();
            c.translate(f.x,f.y);
            // Keep the bright nucleus inside free space. Let a much fainter,
            // diffuse glow fall naturally across padding instead of stencilling
            // the rectangular bounds of every line into the light.
            light.setShader(scene.glow[colour]);
            float close=1-min(1,gap/radius);
            if(close>0){
                c.save();c.scale(radius,radius);
                light.setAlpha(round(39*energy*close));
                c.drawCircle(0,0,1,light);c.restore();
            }
            float core=min(radius,gap);
            c.save();c.scale(core,core);
            light.setAlpha(round(energy*(233-39*close)));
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
        return flying?18:54;
    }
    private static final int[] STAR={0xfff9ead2,0xffd6dcff,0xffcad9ff,0xfff8eee5,
        0xffbcd4ff,0xffe3e8ff,0xffecf2ff,0xffe2eafe};
    private final RadialGradient mist=new RadialGradient(0,0,1,
        new int[]{0xff8393e5,0x708197e1,0x004161a8},new float[]{0,.42f,1},Shader.TileMode.CLAMP);
    private void halo(Canvas c,float x,float y,float radius,int alpha){
        if(radius<2||alpha<2)return;
        light.setShader(mist);light.setAlpha(alpha);
        c.save();c.translate(x,y);c.scale(radius,radius);c.drawCircle(0,0,1,light);c.restore();
        light.setShader(null);
    }
    private void drawStars(Canvas c,Galaxy sky,float lower){
        float dim=scene.layers.size()>1?.74f:1;
        for(int i=0;i<sky.size();i++){
            Galaxy.Star s=sky.star(i);
            if(s.y<lower||s.y>=clipBottom||s.shine<.03f)continue;
            float energy=s.shine*dim;
            // Inscribe the entire glow in empty space, including over a moving sheet.
            if(s.cloud)halo(c,s.x,s.y,min(s.gap,34*s.breath),round(energy*43*s.breath));
            if(s.radius>.76f)halo(c,s.x,s.y,min(s.gap,(7+energy*5)*s.breath),round(energy*94));
            light.setColor(STAR[s.tint]);light.setAlpha(round(energy*255));
            c.drawCircle(s.x,s.y,s.radius,light);
            if(s.radius>1&&energy>.48f){
                float reach=min(s.gap,energy*3.7f);
                light.setAlpha(round(energy*92));
                c.drawOval(s.x-.26f,s.y-reach,s.x+.26f,s.y+reach,light);
                c.drawOval(s.x-reach*.76f,s.y-.25f,s.x+reach*.76f,s.y+.25f,light);
            }
        }
        if(sky.meteorAge<0||scene.layers.size()>1)return;
        float t=sky.meteorAge/Galaxy.PASS;
        float alpha=128*(float)sin(PI*t);
        light.setColor(0xffdce9ff);light.setStrokeWidth(.72f);
        for(int i=0;i<12&&t>i*.019f;i++){
            float a=t-i*.019f,b=max(0,a-.019f);
            light.setAlpha(round(alpha*(1-i/12f)));
            c.drawLine(sky.mx+sky.dx*a,sky.my+sky.dy*a,sky.mx+sky.dx*b,sky.my+sky.dy*b,light);
        }
        light.setAlpha(round(alpha*1.55f));c.drawCircle(sky.mx+sky.dx*t,sky.my+sky.dy*t,.87f,light);
    }
}
