package org.lingua.reader;

import android.app.Dialog;
import android.content.SharedPreferences;
import android.graphics.*;
import android.os.*;
import android.view.*;
import android.widget.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.time.Duration;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.android.controller.ActivityController;
import org.robolectric.shadows.ShadowDialog;
import static org.junit.Assert.*;
import static org.lingua.reader.StudySession.*;

/** Android 35, local fixtures only. Run with -I tests/research-ui.gradle --tests '*TimerTest*'. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="w360dp-h750dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class TimerTest {
    final java.nio.file.Path output=Paths.get(System.getProperty("probe"));
    ActivityController<MainActivity> activity;
    MainActivity a;
    SharedPreferences prefs;
    StudySession timer;
    int w,h,dp;
    static final String[] sky={"","fireflies","galaxy","starlight","oldLibrary","moonlight"};
    static final String[] screens={"Library","Read","Open","Lookup","Personal","Research","Study","Settings"};
    Field field(String key)throws Exception{
        Field f=MainActivity.class.getDeclaredField(key);f.setAccessible(true);return f;
    }
    Object value(String key)throws Exception{return field(key).get(a);}
    Object call(String key)throws Exception{
        Method m=MainActivity.class.getDeclaredMethod(key);m.setAccessible(true);return m.invoke(a);
    }
    void idle(){Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(50));}
    void measure(View v){
        v.measure(View.MeasureSpec.makeMeasureSpec(w,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
        v.layout(0,0,w,h);
    }
    void save(Bitmap b,String name)throws Exception{
        Files.createDirectories(output);
        try(var out=Files.newOutputStream(output.resolve(name+".png"))){b.compress(Bitmap.CompressFormat.PNG,100,out);}
        b.recycle();
    }
    void shot(View root,String name)throws Exception{
        root.getViewTreeObserver().dispatchOnPreDraw();
        Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);root.draw(new Canvas(b));save(b,name);
    }
    void sheetShot(View decor,String name)throws Exception{
        View root=a.findViewById(android.R.id.content);
        View content=decor.findViewById(android.R.id.content);
        measure(root);measure(decor);decor.jumpDrawablesToCurrentState();
        Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);Canvas c=new Canvas(b);
        root.draw(c);c.drawColor(0x4d000000);
        View sheet=((ViewGroup)content).getChildAt(0);
        c.translate(0,h-sheet.getHeight());sheet.draw(c);save(b,name);
    }
    private void checkDrawing(TimerSlot.Clock clock){
        Bitmap tile=Bitmap.createBitmap(clock.getWidth(),clock.getHeight(),Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(tile);
        for(Style style:Style.values()){
            timer.style=style;
            tile.eraseColor(Color.TRANSPARENT);clock.draw(canvas);
            int count=0;
            for(int y=0;y<tile.getHeight();y++)for(int x=0;x<tile.getWidth();x++){
                if(Color.alpha(tile.getPixel(x,y))<64)continue;
                count++;
                if(x==0||x==tile.getWidth()-1||y==0||y==tile.getHeight()-1)fail("Clipped "+style+" "+timer.display);
            }
            assertTrue(style.name(),count>10);
        }
        timer.style=Style.MATCH;tile.recycle();
    }
    @SuppressWarnings("unchecked")
    void setup(float scale)throws Exception{
        RuntimeEnvironment.setFontScale(scale);
        prefs=RuntimeEnvironment.getApplication().getSharedPreferences("lingua",0);
        prefs.edit().putBoolean("settings:autoUpdates",false).putInt(ReadingTour.KEY,ReadingTour.CLOSED).commit();
        activity=Robolectric.buildActivity(MainActivity.class).setup();a=activity.get();
        var dm=a.getResources().getDisplayMetrics();w=dm.widthPixels;h=dm.heightPixels;dp=Math.round(dm.density);
        Constructor<?> create=field("current").getType().getDeclaredConstructors()[0];create.setAccessible(true);
        Object book=create.newInstance("fixture","The Forest Path and the Unusually Long Title of a Book about Silence","th","en",
            List.of("ในป่าอันเงียบสงบ มีต้นไม้ใหญ่อยู่ริมลำธาร","วันนี้อากาศดีมาก","แสงแดดยามเช้าลอดผ่านใบไม้"));
        ((List<Object>)value("books")).add(book);field("current").set(a,book);
        timer=(StudySession)call("session");timer.configure(false,1500000);
        timer.enable(true,0);timer.toggle(0);timer.toggle(750000);
    }
    @After public void close(){if(activity!=null)activity.pause().stop().destroy();}
    View page(int index)throws Exception{
        switch(index){
            case 0:call("showLibrary");break;
            case 1:call("showReadShelf");break;
            case 2:call("openReader");break;
            case 7:call("showSettings");break;
            default:
                field("dictionaryTab").setInt(a,new int[]{0,1,3,2}[index-3]);call("showWords");
        }
        for(int i=0;i<2;i++){
            ((ExecutorService)value("statusIo")).submit(()->{}).get(30,TimeUnit.SECONDS);idle();
        }
        View root=a.findViewById(android.R.id.content);measure(root);idle();measure(root);
        assertSame(timer,call("session"));return root;
    }
    Rect bounds(View v){
        int[] xy=new int[2];v.getLocationInWindow(xy);
        return new Rect(xy[0],xy[1],xy[0]+v.getWidth(),xy[1]+v.getHeight());
    }
    Map<Integer,Rect> controls(ViewGroup bar,int slot){
        Map<Integer,Rect> positions=new HashMap<>();
        for(int i=0;i<bar.getChildCount();i++)if(i!=slot)positions.put(i,bounds(bar.getChildAt(i)));
        return positions;
    }
    void matrix(float scale)throws Exception{
        setup(scale);
        for(int i=0;i<screens.length;i++){
            String name=screens[i];
            timer.display=StudySession.Display.GRAPHIC;
            View root=page(i);
            TimerSlot slot=(TimerSlot)value("timerSlot");assertNotNull(name,slot);
            ViewGroup bar=(ViewGroup)slot.getParent();int index=bar.indexOfChild(slot);
            timer.enabled=false;slot.refresh();measure(root);
            Map<Integer,Rect> baseline=controls(bar,index);
            int height=bar.getHeight();
            Rect reading=i==2?bounds((View)value("readerScroll")):null;
            assertEquals(View.GONE,slot.clock.getVisibility());
            if(w==720)shot(root,"off-"+name);
            timer.enabled=true;
            for(StudySession.Display display:StudySession.Display.values()){
                timer.display=display;slot.refresh();measure(root);
                assertEquals(name+" height",height,bar.getHeight());
                assertEquals(name+" actions",baseline,controls(bar,index));
                if(i==2)assertEquals(reading,bounds((View)value("readerScroll")));
                if(display==StudySession.Display.HIDDEN){
                    assertEquals(View.GONE,slot.clock.getVisibility());continue;
                }
                Rect timerBox=bounds(slot.clock);
                assertTrue(name+" "+timerBox,timerBox.width()>=48*dp&&timerBox.height()>=48*dp);
                assertTrue(name+" "+timerBox,new Rect(0,0,w,h).contains(timerBox));
                assertFalse(Rect.intersects(timerBox,bounds(slot.getChildAt(0))));
                for(Rect action:baseline.values())assertFalse(Rect.intersects(action,timerBox));
                assertTrue(slot.clock.isFocusable()&&slot.clock.isClickable());
                assertTrue(slot.clock.createAccessibilityNodeInfo().getContentDescription().toString().contains("12:30"));
                if(i==2)checkDrawing(slot.clock);
                if(w==720&&display==StudySession.Display.GRAPHIC){
                    int expected=new int[]{157,280,240,240,200,200,240,277}[i];
                    if(i==0||i==2||i==5||i==7)assertEquals(name,expected,timerBox.centerX()/(float)dp,12);
                }
                if(display==StudySession.Display.GRAPHIC||i==2)shot(root,w+"-"+name+"-"+display);
            }
        }
    }
    @Test public void regular()throws Exception{matrix(1);}
    View match(View view,String text){
        if(view instanceof TextView t&&t.getText().toString().equals(text))return t;
        if(view instanceof ViewGroup all)for(int i=0;i<all.getChildCount();i++){
            View hit=match(all.getChildAt(i),text);if(hit!=null)return hit;
        }
        return null;
    }
    void tap(View root,String label){
        View v=match(root,label);assertNotNull(label,v);
        while(!v.isClickable())v=(View)v.getParent();
        assertTrue(label,v.isEnabled());v.performClick();idle();
    }
    View dialog(){return ShadowDialog.getLatestDialog().getWindow().getDecorView();}
    @Test @Config(qualifiers="w320dp-h660dp-xhdpi")
    public void controls()throws Exception{
        setup(1.3f);
        timer.reset();timer.enabled=false;
        View root=page(7);
        tap(root,"Learning");idle();
        tap(a.findViewById(android.R.id.content),"Study timer");
        Dialog sheet=ShadowDialog.getLatestDialog();
        View form=dialog();tap(form,"Enable study timer");
        assertTrue(timer.enabled);
        tap(form,"Start");assertEquals(State.RUNNING,timer.status(SystemClock.elapsedRealtime()));
        tap(form,"Pause");assertEquals(State.PAUSED,timer.status(SystemClock.elapsedRealtime()));
        tap(form,"Resume");tap(form,"Stop");assertEquals(State.STOPPED,timer.status(SystemClock.elapsedRealtime()));
        tap(form,"Reset");
        tap(form,"Duration");View fields=dialog();
        ((EditText)match(fields,"25")).setText("3");
        ((EditText)match(fields,"0")).setText("15");
        tap(fields,"Save");assertEquals(195000,timer.duration());
        tap(form,"Mode");tap(dialog(),"Stopwatch");assertTrue(timer.stopwatch);
        tap(form,"Style");tap(dialog(),"Hourglass");assertEquals(Style.HOURGLASS,timer.style);
        tap(form,"Display");tap(dialog(),"Graphic + numbers");
        sheetShot(form,"controls");
        tap(form,"Start");tap(form,"Done");assertFalse(sheet.isShowing());
        root=page(0);TimerSlot slot=(TimerSlot)value("timerSlot");
        assertTrue(slot.clock.performClick());idle();form=dialog();
        tap(form,"Display");tap(dialog(),"Hidden");assertFalse(timer.visible());
        tap(form,"Done");assertEquals(View.GONE,slot.clock.getVisibility());
        long elapsed=timer.elapsed(SystemClock.elapsedRealtime());
        activity.pause().stop();
        SystemClock.sleep(5500);
        activity.restart().start().resume().visible();
        assertTrue(timer.elapsed(SystemClock.elapsedRealtime())>=elapsed+5500);
        activity.recreate();a=activity.get();
        StudySession restored=(StudySession)call("session");
        assertEquals(195000,restored.duration());assertNotSame(timer,restored);assertEquals(Style.HOURGLASS,restored.style);
        assertTrue(restored.stopwatch&&!restored.visible()&&restored.enabled);
        assertEquals(timer.elapsed(SystemClock.elapsedRealtime()),restored.elapsed(SystemClock.elapsedRealtime()));
    }
    @Test @Config(qualifiers="w320dp-h660dp-xhdpi") public void narrow()throws Exception{matrix(1.5f);}
    @Test @Config(qualifiers="w750dp-h360dp-land-xhdpi") public void wide()throws Exception{matrix(1.2f);}
    @Test @Config(qualifiers="w360dp-h806dp-xhdpi") public void atmospheres()throws Exception{
        setup(1);
        Field title=value("current").getClass().getDeclaredField("title");
        title.setAccessible(true);title.set(value("current"),"The Amber Hours");
        Bitmap strips=Bitmap.createBitmap(w*2,4*92*dp,Bitmap.Config.ARGB_8888);
        Canvas preview=new Canvas(strips);
        for(int i=0;i<sky.length;i++){
            var edit=prefs.edit();
            for(int k=1;k<sky.length;k++)edit.putBoolean("settings:"+sky[k],i==k).putBoolean("settings:"+(k==1?"firefly":sky[k])+"MatchText",true);
            edit.commit();
            View root=page(2);
            assertEquals(Style.values()[i+1],call("timerTheme"));
            if(i>0)assertNotNull("Atmosphere layer "+i,value("readerLights"));
            shot(root,"scene-"+i);
            if(i==0){
                Method settings=MainActivity.class.getDeclaredMethod("settingsPage",int.class);
                settings.setAccessible(true);settings.invoke(a,SettingsDirectory.ATMOSPHERE);
                root=a.findViewById(android.R.id.content);measure(root);idle();measure(root);
            }
            strip(preview,root,i);
            if(i==0||i==4)strip(preview,page(i==0?5:0),i==0?7:6);
            assertEquals(750000,timer.time(SystemClock.elapsedRealtime()));
        }
        save(strips,"toolbars");
    }
    private void strip(Canvas c,View root,int index){
        c.save();c.translate(index%2*w,index/2*92*dp);
        c.clipRect(0,0,w,92*dp);root.getViewTreeObserver().dispatchOnPreDraw();root.draw(c);c.restore();
    }
    @Test public void reducedMotionAndExpiry()throws Exception{
        Method scale=org.robolectric.shadows.ShadowValueAnimator.class.getDeclaredMethod("setDurationScale",float.class);
        scale.setAccessible(true);scale.invoke(null,0f);
        try{
            setup(1);assertFalse((boolean)call("motion"));
            timer.configure(false,3000);timer.toggle(SystemClock.elapsedRealtime());
            page(0);page(2);page(5);page(7);
            assertEquals(State.RUNNING,timer.status(SystemClock.elapsedRealtime()));
            Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(3200));
            TimerSlot slot=(TimerSlot)value("timerSlot");
            assertTrue(slot.clock.createAccessibilityNodeInfo().getContentDescription().toString().contains("00:00 remaining, finished"));
            slot.clock.performClick();idle();
            assertNotNull(match(dialog(),"Time’s up · remaining"));
            tap(dialog(),"Start");assertEquals(State.RUNNING,timer.status(SystemClock.elapsedRealtime()));
            tap(dialog(),"Pause");tap(dialog(),"Reset");
            sheetShot(dialog(),"timer");
            tap(dialog(),"Done");
        }finally{scale.invoke(null,1f);}
    }
    @Test public void artwork()throws Exception{
        Bitmap contact=Bitmap.createBitmap(960,1120,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(contact);canvas.drawColor(Design.DARK_BG);
        TimerArt art=new TimerArt();
        for(int row=0;row<7;row++){
            Style style=Style.values()[row+1];
            int accent=TimerArt.color(row==6?Style.LINE:style);
            double previous=Double.MAX_VALUE;
            for(int step=0;step<=4;step++){
                float progress=1-step/4f;
                canvas.save();canvas.translate(step*192,row*160);canvas.scale(4,4);
                art.draw(canvas,style,Style.LINE,progress);canvas.restore();
                int on=0,points=0;
                for(int y=0;y<160;y++)for(int x=0;x<192;x++){
                    int pixel=contact.getPixel(step*192+x,row*160+y);
                    if(pixel==accent)on++;
                    if(style==Style.MOON&&Color.red(pixel)>120)points++;
                }
                if(row<6){assertTrue(style+" "+step+" "+on,on<previous);previous=on;}
                if(style==Style.MOON)assertEquals(progress,points/(Math.PI*3600),.055);
                int lit=0;for(int i=0;i<12;i++)lit+=TimerArt.part(progress,12,i);
                assertEquals(12-3*step,lit);
            }
        }
        save(contact,"quarters");
    }
}
