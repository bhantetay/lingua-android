package org.lingua.reader;

import android.animation.ValueAnimator;
import android.app.Dialog;
import android.content.Context;
import android.graphics.*;
import android.graphics.drawable.*;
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
    static final class SolidButton extends LinearLayout {
        public SolidButton(Context context){super(context);}
    }
    static final class Scene {
        final ArrayList<AtmosphereLayer> layers=new ArrayList<>();
        final Atmosphere model;
        int level,palette,tabDirection;
        boolean wings=true;
        Runnable phaseCaption;
        float focus;
        View panel;
        boolean dirty=true,reading,matchInk,preview;
        Scene(Atmosphere model,int level,int palette,float focus){
            this.model=model;this.level=level;this.palette=palette;this.focus=focus;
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
            AtmosphereLayer overlay=new AtmosphereLayer(shell,this);
            overlay.sheet=true;
            dialog.addContentView(overlay,new ViewGroup.LayoutParams(-1,-1));
        }
    }

    private final Scene scene;
    private final GalaxyPlate plate;
    private final LibraryBackdrop lamp;
    private final MoonBackdrop lake;
    private final LightBrushes brushes=new LightBrushes();
    private final InkSampler sampler;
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
    // Text views may be rebound while a fly is still following a glyph.
    // Distinguish each binding and character offset without retaining the text.
    private static long nextBinding;
    private static final class Binding extends java.lang.ref.WeakReference<CharSequence> {
        final long key=0x4000000000000000L|(++nextBinding<<24);
        final java.lang.ref.WeakReference<TextView> label;
        Binding(TextView view,CharSequence value){super(value);label=new java.lang.ref.WeakReference<>(view);}
    }
    private final java.util.WeakHashMap<TextView,Binding> bindings=new java.util.WeakHashMap<>();
    private final ArrayList<Binding> visibleLabels=new ArrayList<>();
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
        plate=model instanceof Galaxy sky&&scene.focus>.26f?
            GalaxyPlate.install(content,sky.seed,content.getBackground() instanceof android.graphics.drawable.GradientDrawable):null;
        lamp=model instanceof OldLibrary room?LibraryBackdrop.install(content,room):null;
        lake=model instanceof Moonlight moon?MoonBackdrop.install(content,moon):null;
        sampler=model instanceof Fireflies?new InkSampler(density):null;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        setFocusable(false);setClickable(false);
    }
    private boolean sheet;
    @Override protected void onMeasure(int width,int height){
        // A plain View takes the entire AT_MOST spec. A dialog's decorative
        // sibling should follow the already measured sheet, never enlarge it.
        if(sheet)setMeasuredDimension(resolveSize(content.getMeasuredWidth(),width),
            resolveSize(content.getMeasuredHeight(),height));
        else super.onMeasure(width,height);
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
            if(!allowed()){
                if(model instanceof Fireflies swarm){swarm.finishArrivals();scene.redraw();}
                stop();updateSun();return;
            }
            checkPower=now+1500;
        }
        boolean changing=model instanceof OldLibrary room&&room.transitioning();
        if(changing)((OldLibrary)model).advanceLight(SystemClock.elapsedRealtime());
        model.step((now-previous)*.001f);
        previous=now;
        // A sheet that covers a whole window should not make it redraw behind it.
        for(int i=0;i<scene.layers.size();i++){
            AtmosphereLayer layer=scene.layers.get(i);
            if(layer.lamp!=null&&(layer==this||layer.clipBottom>layer.y0))layer.lamp.advance(changing);
            if(layer.plate!=null&&model instanceof Galaxy sky)layer.plate.pulse(sky.lightTime());
            if(layer.lake!=null&&(layer==this||layer.clipBottom>layer.y0))layer.lake.invalidateSelf();
            if(layer==this||layer.clipBottom>(i==0?layer.content.getPaddingTop()/density:layer.edge))layer.invalidate();
        }
    }
    // This is separate from animation. Lamplight-only and reduced-motion
    // pages still follow the wall clock without a running frame loop.
    private final Runnable solar=this::updateSun;
    private void updateSun(){
        if(lamp==null&&lake==null||!top()||!isAttachedToWindow()||!isShown()||!hasWindowFocus()
                ||getWindowVisibility()!=VISIBLE||scene.level==0)return;
        if(lamp!=null)lamp.clock();
        if(model instanceof Moonlight moon){
            moon.clock(System.currentTimeMillis());
            if(scene.phaseCaption!=null)scene.phaseCaption.run();
        }
        for(AtmosphereLayer layer:scene.layers){
            if(layer.lamp!=null)layer.lamp.invalidateSelf();
            if(layer.lake!=null){layer.lake.phase();layer.lake.invalidateSelf();}
            layer.invalidate();
        }
        if(model instanceof Moonlight moon){
            if(moon.follow)postDelayed(solar,60000-System.currentTimeMillis()%60000);
        }else postDelayed(solar,30000-System.currentTimeMillis()%30000);
    }
    private boolean allowed(){
        return ValueAnimator.areAnimatorsEnabled()&&(power==null||!power.isPowerSaveMode());
    }
    private void stop(){
        active=scheduled=false;removeCallbacks(frame);removeCallbacks(solar);
    }
    private void refresh(){
        stop();updateSun();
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
    // A same-size text replacement can skip layout. Invalidate stale perches, too.
    private boolean replacedLabel(){
        for(int i=0;i<scene.layers.size();i++){
            ArrayList<Binding> visible=scene.layers.get(i).visibleLabels;
            for(int j=0;j<visible.size();j++){
                Binding binding=visible.get(j);
                TextView view=binding.label.get();
                if(view==null||!view.isAttachedToWindow()||view.getText()!=binding.get())return true;
            }
        }
        return false;
    }
    private boolean prepare(){
        if(plate!=null){
            plate.reading(scene.matchInk);
            plate.setAlpha(scene.level==0?0:255);
        }
        if(lamp!=null)lamp.reveal(scene.level>0,active&&top()&&((OldLibrary)model).delay()>0);
        if(lake!=null)lake.reveal(scene.level>0,active&&top()&&((Moonlight)model).delay()>0);
        if(!top()||scene.level==0||getWidth()==0)return true;
        if(!active&&model instanceof OldLibrary room&&room.transitioning()&&!allowed()){
            room.finishTransition();lamp.invalidateSelf();
        }
        if(scene.panel==null&&scene.layers.get(0)==this)lastPanel=0;
        if(!scene.dirty&&!adjusting&&SystemClock.uptimeMillis()>follow){
            if(!(model instanceof Fireflies)||!replacedLabel())return true;
            scene.dirty=true;
        }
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
            if(layer.plate!=null)layer.plate.align(main.getWidth(),main.getHeight(),x*density,y*density,scene.level,scene.focus);
            if(layer.lamp!=null)layer.lamp.align(main.getWidth(),main.getHeight(),x*density,y*density,scene.level,scene.focus);
            if(layer.lake!=null)layer.lake.align(main.getWidth(),main.getHeight(),x*density,y*density,scene.level,scene.focus);
            if(i>0)layer.panel(page,y,h);
            layer.adjusting=false;
            layer.visibleLabels.clear();
            layer.map(page,x,y,0,h);
            adjusting|=layer.adjusting;
        }
        boolean editing=content.findFocus() instanceof EditText;
        model.sheltered=scene.preview||scene.reading||scene.layers.size()>1||scene.panel!=null||
            editing||!active||model.saturated();
        float attention=editing?.04f:scene.focus;
        if(model instanceof Fireflies swarm){
            boolean crossing=scene.tabDirection!=0&&scene.layers.size()==1&&!editing&&allowed();
            if(scene.reading||editing||!active&&!allowed())swarm.finishArrivals();
            swarm.settle(scene.level,attention,crossing?scene.tabDirection:0);
            scene.tabDirection=0;
        }else model.settle(scene.level,attention);
        if(lake!=null)for(AtmosphereLayer layer:scene.layers)
            layer.lake.protect(layer==main,scene.reading,editing||scene.panel!=null||model.saturated());
        if(lamp!=null&&dirty)for(AtmosphereLayer layer:scene.layers)layer.lamp.invalidateSelf();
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
    // The ripple mask defines the hit target, not the painted button.
    private static boolean filled(Drawable background){
        if(background==null||background.getAlpha()==0)return false;
        if(background instanceof ColorDrawable c)return Color.alpha(c.getColor())!=0;
        if(background instanceof GradientDrawable g){
            android.content.res.ColorStateList color=g.getColor();
            return color!=null&&Color.alpha(color.getDefaultColor())!=0;
        }
        if(background instanceof LayerDrawable layers){
            for(int i=0;i<layers.getNumberOfLayers();i++){
                // A tab's narrow underline doesn't paint the padded label.
                if(layers.getId(i)==android.R.id.mask||layers.getLayerHeight(i)>0)continue;
                if(filled(layers.getDrawable(i)))return true;
            }
        }
        return false;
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
        }else if(sampler!=null&&view instanceof InkSampler.Icon&&view.getRotation()==0&&!clipped){
            int start=model.areas();
            model.area(x,t,r,bottom,id,TEXT);
            model.ink(start,sampler.icon(view),x,y);
        }else if(view instanceof ViewGroup group){
            // A fixed celestial body needs the whole path of scrolling content
            // kept clear. Individual gaps between moving rows are transient.
            if(model instanceof Moonlight&&(group instanceof RecyclerView||group instanceof ScrollView||
                    group instanceof androidx.core.widget.NestedScrollView)&&
                    (group.canScrollVertically(-1)||group.canScrollVertically(1))){
                model.area(x,t,r,bottom,id,BLOCK);
                return;
            }
            if(group instanceof RecyclerView list)scrolled(group,list.computeVerticalScrollOffset(),x,t,r,bottom);
            else if(group instanceof ScrollView||group instanceof androidx.core.widget.NestedScrollView)
                scrolled(group,group.getScrollY(),x,t,r,bottom);
            boolean painted=group!=content&&group.isClickable()&&(sampler==null||filled(group.getBackground()));
            if(painted&&group.getWidth()<=Design.TOUCH*density){
                model.area(x,t,r,bottom,id,clipped?BLOCK:RIM);return;
            }
            if(painted&&!clipped)model.area(x,y,r,y+1,id,RIM);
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
        boolean painted=sampler!=null?filled(label.getBackground()):label.getBackground()!=null;
        if(layout==null||layout.getLineCount()==0||painted||label.getRotation()!=0){
            model.area(x,t,x+label.getWidth()/density,b,id,painted&&t==y?RIM:BLOCK);return;
        }
        if(sampler!=null){
            Binding binding=bindings.get(label);
            if(binding==null||binding.get()!=label.getText()){
                binding=new Binding(label,label.getText());bindings.put(label,binding);
            }
            visibleLabels.add(binding);id=binding.key;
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
            if(model instanceof Moonlight){
                model.area(l-1,max(t,top),r+1,min(b,end),id+i,TEXT);
                continue;
            }
            float point=Float.NaN;
            boolean split=false;
            int before=model.areas();
            int from=layout.getLineStart(i),to=layout.getLineEnd(i);
            // A single-line title can have an Ellipsizer even when nothing
            // was truncated. Check the actual line and original unstyled text.
            if(to>from&&to-from<=192&&layout.getEllipsisCount(i)==0&&
                    label.getText() instanceof String plain&&to<=plain.length()&&
                    (value==plain||android.text.TextUtils.regionMatches(value,from,plain,from,to-from))){
                while(to>from&&(plain.charAt(to-1)=='\n'||plain.charAt(to-1)==' '))to--;
                int bracket=-1;
                boolean latin=true,capital=false,rtl=false;
                for(int j=from;j<to;j++){
                    char c=plain.charAt(j);
                    if(c<32||c>126)latin=false;
                    if(c>126&&layout.isRtlCharAt(j))rtl=true;
                    if(c==')'||c=='(')bracket=j;
                    if(c=='O')capital=true;
                }
                float baseline=oy+layout.getLineBaseline(i)/density;
                if(latin&&to>from){
                    label.getPaint().getTextBounds(plain,from,to,ink);
                    top=min(baseline-1,baseline+ink.top/density);end=max(baseline+1,baseline+ink.bottom/density);
                    if(bracket>=0)point=ox+(layout.getPrimaryHorizontal(bracket)+layout.getPrimaryHorizontal(bracket+1))/(2*density);
                }
                // Keep complex neighbours inside the full shaped line and
                // exclude bidirectional runs, combining marks and active reading.
                if(capital&&!scene.reading&&sampler!=null&&scene.focus>=.35f&&top>=t&&end<=b&&
                    layout.getParagraphDirection(i)==1&&!rtl)
                    split=letters(label,plain,layout,from,to,ox,baseline,l,r,top,end,id+i);
            }
            if(!split)model.area(l-1,max(t,top),r+1,min(b,end),id+i,top<t||end>b?BLOCK:TEXT,point);
            if(sampler!=null&&top>=t&&end<=b&&model.areas()>before){
                model.ink(before,sampler.line(layout,i),ox+(float)floor(layout.getLineLeft(i))/density,
                    oy+layout.getLineTop(i)/density);
            }
        }
    }
    private boolean letters(TextView label,String text,Layout layout,int from,int to,float ox,float baseline,
                            float left,float right,float top,float end,long line){
        int cursor=from,found=0;
        for(int j=from;j<to&&found<8;j++){
            if(text.charAt(j)!='O')continue;
            if(j>from&&Character.isLetterOrDigit(text.charAt(j-1))&&j+1<to&&Character.isLetterOrDigit(text.charAt(j+1)))continue;
            if(j+1<to){
                int type=Character.getType(text.codePointAt(j+1));
                if(type==Character.NON_SPACING_MARK||type==Character.COMBINING_SPACING_MARK||type==Character.ENCLOSING_MARK)continue;
            }
            float at=ox+layout.getPrimaryHorizontal(j)/density;
            label.getPaint().getTextBounds(text,j,j+1,ink);
            float l=at+ink.left/density,r=at+ink.right/density;
            float y=baseline+ink.top/density,b=baseline+ink.bottom/density;
            if(r-l<6||r-l>=31||b-y<7||b-y>=34||l<0||r>getWidth()/density||y<top||b>end)continue;
            int before=j;
            while(before>cursor&&text.charAt(before-1)==' ')before--;
            if(before>cursor){
                float edge=cursor==from?left-1:ox+layout.getPrimaryHorizontal(cursor)/density;
                model.area(edge,top,ox+layout.getPrimaryHorizontal(before)/density,end,line+0x10000+cursor,TEXT);
            }
            model.area(l,y,r,b,bindings.get(label).key+0x800000+j,CAPITAL_O);
            found++;
            cursor=j+1;
            while(cursor<to&&text.charAt(cursor)==' ')cursor++;
        }
        if(found>0&&cursor<to)
            model.area(ox+layout.getPrimaryHorizontal(cursor)/density,top,right+1,end,line+0x10000+cursor,TEXT);
        return found>0;
    }
    @Override protected void onDraw(Canvas c){
        if(scene.level==0||model.saturated()&&lake==null&&lamp==null)return;
        c.save();c.scale(density,density);c.translate(-x0,-y0);
        float lower=scene.layers.indexOf(this)>0?edge:content.getPaddingTop()/density;
        c.clipRect(x0,lower,x0+getWidth()/density,min(clipBottom,y0+getHeight()/density-content.getPaddingBottom()/density));
        int delay;
        if(model instanceof Moonlight moon){
            delay=moon.delay();
        }else if(model instanceof Galaxy sky){
            drawStars(c,sky,lower);
            delay=sky.delay();
        }else if(model instanceof Starlight sky){
            drawStarlight(c,sky,lower);
            delay=sky.delay();
        }else if(model instanceof OldLibrary room){
            if(!room.saturated())drawDust(c,room,lower);
            delay=room.delay();
        }else delay=drawFlies(c,(Fireflies)model,lower);
        c.restore();
        if(active&&top()&&!scheduled&&delay>0&&(model.size()>0||model instanceof OldLibrary)){
            scheduled=true;postOnAnimationDelayed(frame,delay);
        }
    }
    private void drawDust(Canvas c,OldLibrary room,float lower){
        float dim=scene.layers.size()>1?.68f:1;
        for(int i=0;i<room.size();i++){
            OldLibrary.Mote p=room.mote(i);
            if(p.alpha<.018f||p.y-p.radius<lower||p.y+p.radius>clipBottom)continue;
            int alpha=round(255*p.alpha*dim);
            c.save();
            c.translate(p.x,p.y);c.rotate(p.angle);
            c.scale(p.radius,p.radius*(.74f+p.softness*.24f));
            brushes.put(c,LightBrushes.DUST,0,0,1,alpha);
            c.restore();
        }
    }
    private int drawFlies(Canvas c,Fireflies swarm,float lower){
        boolean flying=false;
        for(int i=0;i<model.size();i++){
            Fly f=swarm.get(i);flying|=f.flying();
            if(f.y<lower||f.y>=clipBottom)continue;
            float gap=model.clearance(f.x,f.y);
            if(gap<1.4f)continue;
            // Only a real window edge can clip the halo. Text and view padding
            // still get the full soft falloff around each perch.
            float edge=min(min(f.x-x0,x0+getWidth()/density-f.x),
                min(f.y-lower,min(clipBottom,y0+getHeight()/density-content.getPaddingBottom()/density)-f.y));
            float fade=clip(edge/12,0,1);
            float energy=min(1,f.shine)*min(1,(gap-1.4f)/1.15f)*(scene.layers.size()>1?.78f:1)*fade*fade*(3-2*fade);
            if(energy<.003f)continue;
            float radius=(12+11*f.depth)*(.73f+.4f*energy);
            int colour=f.colour(scene.palette);
            c.save();
            c.translate(f.x,f.y);
            // Keep the bright nucleus inside free space. Let a much fainter,
            // diffuse glow fall naturally across padding instead of stencilling
            // the rectangular bounds of every line into the light.
            float close=1-min(1,gap/radius);
            if(close>0)brushes.put(c,LightBrushes.LIGHT+colour,0,0,radius,round(39*energy*close));
            brushes.put(c,LightBrushes.LIGHT+colour,0,0,min(radius,gap),round(energy*(233-39*close)));
            float space=min(gap,edge);
            if(f.perched()){
                // A fine point of contact stays fixed as the thorax rocks.
                light.setColor(0xffffdf9a);light.setStrokeWidth(.48f);
                light.setAlpha(round(130*min(1,.35f+energy)));
                c.drawLine(0,0,f.contactX()-f.x,f.contactY()-f.y,light);
            }
            c.rotate(f.tilt);
            float span=f.wingSpan(space);
            if(scene.wings&&span>1.25f){
                float angle=18*(f.wings-1);
                int alpha=round((135+49*f.wings)*(.64f+.36f*f.depth)*(float)sqrt(min(1,energy+.08f)));
                c.save();c.rotate(angle);
                brushes.put(c,LightBrushes.WING,0,0,span,alpha);c.restore();
                c.save();c.scale(-1,1);c.rotate(angle);
                brushes.put(c,LightBrushes.WING,0,0,span,alpha);c.restore();
            }
            brushes.put(c,LightBrushes.BODY+colour,0,0,1.57f*f.depth,round(255*min(1,energy*1.5f)));
            c.restore();
        }
        return flying?18:54;
    }
    private void halo(Canvas c,float x,float y,float radius,int alpha){
        if(radius>=2)brushes.put(c,LightBrushes.HALO,x,y,radius,alpha);
    }
    private void drawStarlight(Canvas c,Starlight sky,float lower){
        float dim=scene.layers.size()>1?.75f:1;
        for(int i=0;i<sky.size();i++){
            Starlight.Point p=sky.point(i);
            float alpha=p.alpha*dim;
            float gap=min(p.gap,min(p.y-lower,clipBottom-p.y));
            if(alpha<.02f||gap<=p.radius)continue;
            // Keep the small pool of light inside the same clear space as its centre.
            if(p.radius>.7f)halo(c,p.x,p.y,min(gap,p.radius*6),round(alpha*144*(p.radius-.7f)));
            brushes.star(c,p.tint,p.x,p.y,p.radius,round(255*alpha));
        }
    }
    private void drawStars(Canvas c,Galaxy sky,float lower){
        float dim=scene.layers.size()>1?.74f:1;
        for(int i=0;i<sky.size();i++){
            Galaxy.Star s=sky.star(i);
            if(s.y<lower||s.y>=clipBottom||s.shine<.03f)continue;
            float energy=s.shine*dim;
            // Inscribe the entire glow in empty space, including over a moving sheet.
            float sharp=s.radius*s.radius;
            float glint=min(1.35f,s.glint)*dim;
            float halo=clip((s.radius-.76f)*4,0,1);
            if(halo>0||glint>.01f)halo(c,s.x,s.y,min(s.gap,(4+sharp*5+glint*6)*s.breath),
                round(energy*(halo*65+glint*96)));
            brushes.star(c,s.tint,s.x,s.y,min(1.55f,.24f+.71f*sharp+glint*.85f),round(energy*246));
            // Only the very brightest points show a trace of diffraction.
            if((s.radius>1||glint>.28f)&&energy>.40f){
                float reach=min(s.gap,1+energy*4+glint*3);
                light.setColor(0xffe9edff);
                light.setAlpha(round((energy-.4f)*(108+glint*84)));
                c.drawOval(s.x-.22f,s.y-reach,s.x+.22f,s.y+reach,light);
                c.drawOval(s.x-reach*.65f,s.y-.22f,s.x+reach*.65f,s.y+.22f,light);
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
