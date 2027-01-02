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
        TimerMoon.load(RuntimeEnvironment.getApplication().getAssets(),50);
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
                assertTrue(name+" "+timerBox,timerBox.width()>=Math.round(48*a.getResources().getDisplayMetrics().density)&&timerBox.height()>=Math.round(48*a.getResources().getDisplayMetrics().density));
                assertTrue(name+" "+timerBox,new Rect(0,0,w,h).contains(timerBox));
                assertFalse(Rect.intersects(timerBox,bounds(slot.getChildAt(0))));
                for(Rect action:baseline.values())assertFalse(Rect.intersects(action,timerBox));
                assertTrue(slot.clock.isFocusable()&&slot.clock.isClickable());
                assertTrue(slot.clock.createAccessibilityNodeInfo().getContentDescription().toString().contains("12:30"));
                if(i==2)checkDrawing(slot.clock);
                if(w==720&&scale==1&&display==StudySession.Display.GRAPHIC){
                    int expected=new int[]{157,280,240,240,200,200,240,277}[i];
                    if(i==0||i==2||i==5||i==7)assertEquals(name,expected,timerBox.centerX()/(float)dp,12);
                }
                String group=w+"x"+h+"-"+scale;
                if(i==0&&display==StudySession.Display.GRAPHIC)Files.deleteIfExists(output.resolve("bounds-"+group+".txt"));
                java.nio.file.Files.createDirectories(output);
                java.nio.file.Files.write(output.resolve("bounds-"+group+".txt"),(name+" "+display+" "+timerBox+" title "+bounds(slot.getChildAt(0))+" other "+baseline+"\n").getBytes(java.nio.charset.StandardCharsets.UTF_8),StandardOpenOption.CREATE,StandardOpenOption.APPEND);
                if(display==StudySession.Display.GRAPHIC||i==2)shot(root,group+"-"+name+"-"+display);
            }
        }
    }
    Bitmap clockImage(View clock){
        Bitmap tile=Bitmap.createBitmap(clock.getWidth(),clock.getHeight(),Bitmap.Config.ARGB_8888);
        clock.draw(new Canvas(tile));return tile;
    }
    @Test public void previewAndLink()throws Exception{
        setup(1);
        View settings=page(7);tap(settings,"Study timer");
        View form=dialog();measure(form);measure(settings);
        TimerSlot.Clock sample=(TimerSlot.Clock)((ViewGroup)match(form,"Preview").getParent()).getChildAt(0);
        TimerSlot.Clock clock=((TimerSlot)value("timerSlot")).clock;
        Bitmap previous=null;
        for(String name:new String[]{"Graphic only","Numbers only","Graphic + numbers"}){
            tap(form,"Display");tap(dialog(),name);measure(form);measure(settings);
            Bitmap tile=clockImage(sample);
            assertTrue(name,tile.sameAs(clockImage(clock)));
            if(previous!=null)assertFalse(name,tile.sameAs(previous));
            previous=tile;
        }
        tap(form,"Style");assertNull(match(dialog(),"Hourglass"));tap(dialog(),"Galaxy");
        assertFalse(previous.sameAs(clockImage(sample)));
        tap(form,"Style");tap(dialog(),"Match atmosphere");tap(form,"Done");
        tap(settings,"Atmosphere");View root=a.findViewById(android.R.id.content);measure(root);
        clock=((TimerSlot)value("timerSlot")).clock;
        Bitmap before=clockImage(clock);
        for(String name:new String[]{"Fireflies","Galaxy","Starlight","The Old Library","Moonlight","Stillness"}){
            Shadows.shadowOf(clock).clearWasInvalidated();
            tap(root,name);
            assertTrue(name+" refreshed the toolbar",Shadows.shadowOf(clock).wasInvalidated());
            assertSame(clock,((TimerSlot)value("timerSlot")).clock);
            Bitmap current=clockImage(clock);
            assertFalse(name,before.sameAs(current));before=current;
        }
        timer.display=StudySession.Display.GRAPHIC;timer.style=Style.LINE; // Compare static artwork, independent of the advancing flame clock.
        Bitmap fixed=clockImage(clock);tap(root,"Galaxy");assertTrue(fixed.sameAs(clockImage(clock)));
        assertEquals(750000,timer.time(SystemClock.elapsedRealtime()));
    }
    @Test public void liveToolbarUnderControls()throws Exception{
        setup(1);timer.configure(false,15000);timer.style=Style.LINE;timer.display=StudySession.Display.BOTH;
        View root=page(0);TimerSlot.Clock clock=((TimerSlot)value("timerSlot")).clock;
        Bitmap ready=clockImage(clock);
        assertTrue(clock.performClick());idle();
        View form=dialog();measure(form);
        activity.windowFocusChanged(false);
        assertFalse(clock.hasWindowFocus());
        Method focus=ViewTreeObserver.class.getDeclaredMethod("dispatchOnWindowFocusChange",boolean.class);
        focus.setAccessible(true);focus.invoke(form.getViewTreeObserver(),true);
        var toolbar=Shadows.shadowOf(clock);
        toolbar.clearWasInvalidated();tap(form,"Start");
        assertTrue("Start redraws the toolbar",toolbar.wasInvalidated());
        toolbar.clearWasInvalidated();
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1050));
        assertTrue("Still ticking with sheet open",toolbar.wasInvalidated());
        assertEquals("00:14",timer.clock(SystemClock.elapsedRealtime()));
        assertFalse(ready.sameAs(clockImage(clock)));
        toolbar.clearWasInvalidated();tap(form,"Reset");
        assertTrue("Reset redraws the toolbar",toolbar.wasInvalidated());
        assertTrue(ready.sameAs(clockImage(clock)));
        assertNotNull(match(form,"00:15"));
        tap(form,"Start");focus.invoke(form.getViewTreeObserver(),false);
        toolbar.clearWasInvalidated();
        Shadows.shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(1100));
        assertFalse("No background ticks",toolbar.wasInvalidated());
        tap(form,"Done");
    }
    @Test public void moonEndpointsSurvivePhaseEviction(){
        var assets=RuntimeEnvironment.getApplication().getAssets();
        TimerMoon.load(assets,0);TimerMoon.load(assets,100);
        Bitmap dark=TimerMoon.get(0),full=TimerMoon.get(100);
        assertFalse(dark.sameAs(full));
        for(int phase=8;phase<96;phase+=6)TimerMoon.load(assets,phase);
        assertSame(full,TimerMoon.get(100));assertSame(dark,TimerMoon.get(0));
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
        tap(root,"Study timer");
        Dialog sheet=ShadowDialog.getLatestDialog();
        View form=dialog();tap(form,"Enable study timer");
        assertTrue(timer.enabled);
        assertFalse(timer.background);
        tap(form,"Keep running in background");assertTrue(timer.background);
        tap(form,"Start");assertEquals(State.RUNNING,timer.status(SystemClock.elapsedRealtime()));
        tap(form,"Pause");assertEquals(State.PAUSED,timer.status(SystemClock.elapsedRealtime()));
        tap(form,"Resume");tap(form,"Stop");assertEquals(State.STOPPED,timer.status(SystemClock.elapsedRealtime()));
        tap(form,"Reset");
        tap(form,"Duration");View fields=dialog();
        NumberPicker hours=(NumberPicker)description(fields,"Hours"),minutes=(NumberPicker)description(fields,"Minutes"),seconds=(NumberPicker)description(fields,"Seconds");
        assertEquals(25,minutes.getValue());sheetShot(fields,"duration");
        minutes.setValue(0);tap(fields,"Save");assertEquals(1500000,timer.duration());
        assertNotNull(match(fields,"Choose 1 second to 24 hours"));
        hours.setValue(24);seconds.setValue(1);tap(fields,"Save");assertEquals(1500000,timer.duration());
        hours.setValue(0);minutes.setValue(3);seconds.setValue(15);
        tap(fields,"Save");assertEquals(195000,timer.duration());
        tap(form,"Mode");tap(dialog(),"Stopwatch");assertTrue(timer.stopwatch);
        tap(form,"Style");assertNull(match(dialog(),"Hourglass"));tap(dialog(),"Galaxy");assertEquals(Style.GALAXY,timer.style);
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
        assertEquals(195000,restored.duration());assertNotSame(timer,restored);assertEquals(Style.GALAXY,restored.style);
        assertTrue(restored.stopwatch&&!restored.visible()&&restored.enabled&&restored.background);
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
    @Test public void foregroundOnly()throws Exception{
        setup(1);timer.configure(false,30000);timer.toggle(SystemClock.elapsedRealtime());
        page(0);page(7);
        activity.pause().stop();
        long held=timer.time(SystemClock.elapsedRealtime());
        assertEquals(State.PAUSED,timer.status(SystemClock.elapsedRealtime()));
        SystemClock.sleep(35000);
        assertEquals(held,timer.time(SystemClock.elapsedRealtime()));
        activity.restart().start().resume().visible();
        assertEquals(State.RUNNING,timer.status(SystemClock.elapsedRealtime()));
        assertTrue(timer.time(SystemClock.elapsedRealtime())>held-1000);
        activity.recreate();a=activity.get();
        timer=(StudySession)call("session");
        assertEquals(State.RUNNING,timer.status(SystemClock.elapsedRealtime()));
        timer.toggle(SystemClock.elapsedRealtime());
        activity.pause().stop().restart().start().resume().visible();
        assertEquals(State.PAUSED,timer.status(SystemClock.elapsedRealtime()));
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
            assertNotNull(match(dialog(),"Finished"));
            tap(dialog(),"Start");assertEquals(State.RUNNING,timer.status(SystemClock.elapsedRealtime()));
            tap(dialog(),"Pause");tap(dialog(),"Reset");
            sheetShot(dialog(),"timer");
            tap(dialog(),"Done");
        }finally{scale.invoke(null,1f);}
    }
    @Test @Config(qualifiers="w360dp-h806dp-xhdpi") public void honor()throws Exception{matrix(1);}
    @Test @Config(qualifiers="w320dp-h660dp-xhdpi") public void largestText()throws Exception{matrix(2);}
    @Test @Config(qualifiers="w768dp-h1024dp-hdpi") public void tablet()throws Exception{matrix(1.25f);}
    @Test @Config(qualifiers="w1024dp-h768dp-land-mdpi") public void tabletWide()throws Exception{matrix(1.5f);}
    @Test @Config(qualifiers="w360dp-h806dp-night-xhdpi") public void librarySearchAndFocus()throws Exception{
        setup(1.15f);
        List<?> books=(List<?>)value("books");
        Object first=books.remove(0);field("current").set(a,null);
        View empty=page(0);
        shot(empty,"empty-library");
        assertTrue(((TimerSlot)value("timerSlot")).clock.isShown());
        ((List<Object>)books).add(first);field("current").set(a,first);
        View shelf=page(0);View search=shelf.findViewById(android.R.id.content);
        View button=description(search,"Search library");assertNotNull(button);button.performClick();idle();measure(shelf);
        assertNull(value("timerSlot"));shot(shelf,"library-search");
        call("closeLibrarySearch");idle();measure(shelf);
        assertNotNull(value("timerSlot"));
        page(2);call("focusReading");idle();measure(shelf);
        assertFalse(((View)value("readerChrome")).isShown());shot(shelf,"reader-focus");
        call("focusReading");idle();measure(shelf);
        assertTrue(((View)value("readerChrome")).isShown());
        assertEquals(750000,timer.time(SystemClock.elapsedRealtime()));
        View settings=page(7);tap(settings,"Study timer");
        tap(dialog(),"Done");assertEquals(State.PAUSED,timer.status(SystemClock.elapsedRealtime()));
    }
    View description(View v,String name){
        if(name.equals(v.getContentDescription()))return v;
        if(v instanceof ViewGroup group)for(int i=0;i<group.getChildCount();i++){
            View result=description(group.getChildAt(i),name);if(result!=null)return result;
        }
        return null;
    }
    @Test @Config(qualifiers="w320dp-h660dp-xhdpi") public void timerLargeText()throws Exception{
        setup(2);timer.reset();View root=page(7);tap(root,"Study timer");View form=dialog();measure(form);
        sheetShot(form,"large-controls");TextView label=(TextView)match(form,"Preview");
        assertEquals(0,label.getLayout().getEllipsisCount(0));
        for(String name:new String[]{"Start","Resume","Reset","Stop","Done"}){
            View item=match(form,name);if(item==null)continue;
            assertTrue(name,item.getHeight()>=48*dp);
            assertEquals(name,1,((TextView)item).getLineCount());
        }
        tap(form,"Duration");View fields=dialog();sheetShot(fields,"large-duration");
        for(String unit:new String[]{"Hours","Minutes","Seconds"}){
            NumberPicker wheel=(NumberPicker)description(fields,unit);
            assertTrue(wheel.getWidth()>=48*dp);
            assertEquals(ViewGroup.FOCUS_BLOCK_DESCENDANTS,wheel.getDescendantFocusability());
        }
        ((NumberPicker)description(fields,"Minutes")).setValue(0);
        ((NumberPicker)description(fields,"Hours")).setValue(24);
        tap(fields,"Save");assertEquals(86400000,timer.duration());
        tap(form,"Duration");fields=dialog();
        assertEquals(24,((NumberPicker)description(fields,"Hours")).getValue());
        ((NumberPicker)description(fields,"Hours")).setValue(0);
        ((NumberPicker)description(fields,"Seconds")).setValue(1);
        tap(fields,"Save");assertEquals(1000,timer.duration());
    }
    @SuppressWarnings("unchecked")
    private Object localBook(String id,String title)throws Exception{
        Class<?> type=field("current").getType();
        Constructor<?> ctor=type.getDeclaredConstructors()[0];ctor.setAccessible(true);
        Object book=ctor.newInstance(id,title,"th","en",List.of("ทดสอบ"));
        Method save=MainActivity.class.getDeclaredMethod("saveBook",type);save.setAccessible(true);
        save.invoke(a,book);((List<Object>)value("books")).add(book);
        return book;
    }
    private View libraryRoot(){
        View root=a.findViewById(android.R.id.content);
        idle();measure(root);idle();measure(root);return root;
    }
    private void action(View root,String label){
        View hit=description(root,label);assertNotNull(label,hit);assertTrue(hit.performClick());idle();
    }
    private void selectBooks(){
        action(libraryRoot(),"Library options");tap(dialog(),"Select books");libraryRoot();
    }
    @Test @Config(qualifiers="w320dp-h660dp-xhdpi")
    public void librarySelection()throws Exception{
        setup(1.3f);
        List<?> books=(List<?>)value("books");books.clear();
        String x=UUID.randomUUID().toString(),y=UUID.randomUUID().toString(),z=UUID.randomUUID().toString();
        Object one=localBook(x,"River"),two=localBook(y,"River walk"),keep=localBook(z,"Forest");
        field("current").set(a,one);
        java.nio.file.Path files=a.getFilesDir().toPath().resolve("books");
        prefs.edit().putString("last",x).putInt("page:"+x,7).putInt("page:"+z,6)
            .putString("boundary:"+y+":1","x").putString("boundary:"+z+":1","keep")
            .putString("reading:marks","[{\"book\":\""+x+"\"},{\"book\":\""+z+"\"}]")
            .putString("vocab","keep").putBoolean("library:grid",true).apply();
        page(0);selectBooks();View root=libraryRoot();
        assertFalse(description(root,"Delete selected books").isEnabled());
        tap(root,"River");assertNotNull(match(root,"1 selected"));
        tap(root,"River");assertNotNull(match(root,"0 selected"));
        tap(root,"Select all");root=libraryRoot();assertNotNull(match(root,"3 selected"));
        shot(root,"book-selection-grid");tap(root,"Clear selection");root=libraryRoot();
        assertNotNull(match(root,"0 selected"));a.onBackPressed();
        assertNull(value("bookSelection"));assertEquals(3,books.size());
        prefs.edit().putBoolean("library:grid",false).apply();
        field("libraryQuery").set(a,"River");page(0);selectBooks();
        root=libraryRoot();tap(root,"Select all");root=libraryRoot();
        assertNotNull(match(root,"2 selected"));shot(root,"book-selection-list");
        action(root,"Delete selected books");tap(dialog(),"Cancel");
        assertEquals(3,books.size());assertTrue(Files.exists(files.resolve(x+".json")));
        action(root,"Delete selected books");tap(dialog(),"Delete");libraryRoot();
        assertEquals(List.of(keep),books);assertSame(keep,value("current"));
        assertFalse(Files.exists(files.resolve(x+".json")));assertFalse(Files.exists(files.resolve(y+".json")));
        assertTrue(Files.exists(files.resolve(z+".json")));
        assertFalse(prefs.contains("last"));assertFalse(prefs.contains("page:"+x));
        assertFalse(prefs.contains("boundary:"+y+":1"));assertEquals(6,prefs.getInt("page:"+z,-1));
        assertTrue(prefs.getString("reading:marks","").contains(z));assertFalse(prefs.getString("reading:marks","").contains(x));
        assertEquals("keep",prefs.getString("vocab",""));assertNull(value("bookSelection"));
    }
    @Test public void libraryRejectsAmbiguousDeletion()throws Exception{
        setup(1);List<?> books=(List<?>)value("books");books.clear();
        String id=UUID.randomUUID().toString(),other=UUID.randomUUID().toString();
        localBook(other,"Safe");localBook(id,"Duplicate");localBook(id,"Other duplicate");
        page(0);selectBooks();tap(libraryRoot(),"Select all");
        action(libraryRoot(),"Delete selected books");tap(dialog(),"Delete");
        assertEquals(3,books.size());assertTrue(Files.exists(a.getFilesDir().toPath().resolve("books/"+other+".json")));
    }
    @Test public void ringerOptInDoesNotOverrideOtherMutes(){
        StudySession s=new StudySession();
        for(int ringer:new int[]{android.media.AudioManager.RINGER_MODE_NORMAL,android.media.AudioManager.RINGER_MODE_SILENT,android.media.AudioManager.RINGER_MODE_VIBRATE}){
            for(boolean optIn:new boolean[]{false,true}){
                s.playInSilent=optIn;
                assertEquals(optIn||ringer==android.media.AudioManager.RINGER_MODE_NORMAL,TimerChime.blocked(s,ringer,false,false)==0);
                assertEquals(R.string.timer_dnd,TimerChime.blocked(s,ringer,true,false));
                assertEquals(R.string.timer_media_muted,TimerChime.blocked(s,ringer,false,true));
                s.volume=0;assertNotEquals(0,TimerChime.blocked(s,ringer,false,false));s.volume=48;
                s.sound=false;assertNotEquals(0,TimerChime.blocked(s,ringer,false,false));s.sound=true;
            }
        }
    }
    @Test public void soundsAndCameo()throws Exception{
        setup(1);View settings=page(7);tap(settings,"Study timer");
        View form=dialog();assertFalse(timer.cameo);
        tap(form,"Style");tap(dialog(),"Moonlight");tap(form,"Moonlight bicycle cameo");
        assertTrue(timer.cameo);assertTrue(timer.sound);
        assertFalse(timer.playInSilent);tap(form,"Play in silent mode");assertTrue(timer.playInSilent);
        SeekBar volume=(SeekBar)seek(form);assertNotNull(volume);
        assertEquals("Completion chime volume",volume.getContentDescription());
        for(int v:new int[]{0,50,100}){
            volume.setProgress(v);idle();assertEquals(v/100f,TimerChime.gain(timer),.0001);
            assertNotNull(match(form,"Chime volume · "+v+"%"));
            assertEquals(v!=0,match(form,"Preview chime").isEnabled());
        }
        tap(form,"Completion sound");assertEquals(0,TimerChime.gain(timer),0);
        assertFalse(volume.isEnabled());assertFalse(match(form,"Play in silent mode").isEnabled());tap(form,"Completion sound");volume.setProgress(50);
        tap(form,"Preview chime");tap(form,"Preview ending");
        sheetShot(form,"sound-controls");tap(form,"Done");
        activity.recreate();a=activity.get();timer=(StudySession)call("session");
        assertTrue(timer.sound&&timer.cameo&&timer.playInSilent);assertEquals(50,timer.volume);assertEquals(Style.MOON,timer.style);
        int[] delays={420,850,1130,420,1040,950};
        for(int i=0;i<6;i++){
            Style style=Style.values()[i+1];assertEquals(delays[i],TimerChime.delay(style));
            try(var stream=a.getResources().openRawResource(TimerChime.sound(style))){assertEquals('R',stream.read());}
        }
    }
    View seek(View v){
        if(v instanceof SeekBar)return v;
        if(v instanceof ViewGroup group)for(int i=0;i<group.getChildCount();i++){
            View result=seek(group.getChildAt(i));if(result!=null)return result;
        }
        return null;
    }
    @Test public void artwork()throws Exception{
        TimerArt art=new TimerArt();
        Bitmap contact=Bitmap.createBitmap(96*5,96*6,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(contact);canvas.drawColor(0xff15171a);
        for(int row=0;row<6;row++){
            Style style=Style.values()[row+1];
            for(int step=0;step<5;step++){
                float progress=1-step*.25f;
                if(style==Style.MOON)TimerMoon.load(RuntimeEnvironment.getApplication().getAssets(),Math.round(progress*100));
                canvas.save();canvas.translate(step*96+4,row*96+4);canvas.scale(.88f,.88f);
                art.draw(canvas,style,progress,-1,-1,false,0);canvas.restore();
                assertEquals(12-3*step,TimerArt.count(progress));
            }
        }
        save(contact,"quarters");
    }
    @Test public void earthlightKeepsTerrainThroughBothEndings(){
        var assets=RuntimeEnvironment.getApplication().getAssets();
        for(int phase:new int[]{0,1,25,50,100})TimerMoon.load(assets,phase);
        TimerArt art=new TimerArt();
        Bitmap image=Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(image);canvas.translate(4,4);canvas.scale(.88f,.88f);
        // Compare neighbours well inside the right (shadowed) half of the disk.
        // A flat disk or a radial haze has little local contrast in this region.
        for(boolean cameo:new boolean[]{false,true})for(float t:new float[]{-1,0,.5f,1.4f,2.4f,3.8f,5.4f}){
            if(!cameo&&t>4.4f)continue;
            image.eraseColor(0xff15171a);
            art.draw(canvas,Style.MOON,t<0?.5f:0,30000+Math.round(t*1000),t,cameo,0);
            int variation=0,light=0,n=0;
            for(int y=33;y<=63;y++)for(int x=52;x<=66;x++){
                int green=Color.green(image.getPixel(x,y));
                variation+=Math.abs(green-Color.green(image.getPixel(x+3,y)));
                light+=green;n++;
            }
            assertTrue("terrain at "+t+" cameo "+cameo+" contrast "+variation/(float)n,variation>n*3);
            if(!cameo||t<=0)assertTrue("shadow stays dark",light<n*90);
        }
        image.recycle();
    }
    @Test public void continuousProgress(){
        for(int phase=48;phase<=55;phase++)TimerMoon.load(RuntimeEnvironment.getApplication().getAssets(),phase);
        TimerArt art=new TimerArt();
        Bitmap tile=Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(tile);c.translate(4,4);c.scale(.88f,.88f);
        int[] prev=new int[96*96],curr=prev.clone();
        // Sample 1.5 seconds across the halfway point of a 30-second session.
        // Repeated frames reveal stepping, and a large isolated delta reveals a pop.
        for(Style style:Style.values())if(style!=Style.MATCH)for(int sign:new int[]{1,-1}){
            int changed=0,peak=0;
            for(int i=0;i<=90;i++){
                int ms=Math.round(i*1000/60f);
                tile.eraseColor(0xff15171a);
                float p=(sign>0?16100-ms:14600+ms)/30000f;
                art.draw(c,style,p,20000+ms,-1,false,sign*30000L);
                tile.getPixels(curr,0,96,0,0,96,96);
                if(i>0){
                    int delta=0;
                    for(int j=0;j<curr.length;j++)for(int shift=0;shift<24;shift+=8)
                        delta+=Math.abs(((curr[j]>>shift)&255)-((prev[j]>>shift)&255));
                    if(delta>0)changed++;
                    peak=Math.max(peak,delta);
                }
                int[] temp=prev;prev=curr;curr=temp;
            }
            assertTrue(style+" changed steps "+changed,changed>=85);
            assertTrue(style+" largest step "+peak,peak<10000);
        }
        tile.recycle();
    }
    @Test public void endings()throws Exception{
        for(int phase:new int[]{0,1,2,100})TimerMoon.load(RuntimeEnvironment.getApplication().getAssets(),phase);
        TimerArt art=new TimerArt();
        Files.createDirectories(output);
        Bitmap frame=Bitmap.createBitmap(96,96,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(frame);c.translate(4,4);c.scale(.88f,.88f);
        int[] pixels=new int[96*96];
        byte[] bytes=new byte[pixels.length*4];
        for(int row=0;row<7;row++){
            Style style=Style.values()[Math.min(6,row+1)];boolean cameo=row==6;
            Set<Integer> samples=new HashSet<>();
            try(var out=new java.io.BufferedOutputStream(Files.newOutputStream(output.resolve("ending-"+row+".rgba")))){
                int length=endingLength(style,cameo);
                for(int i=0;i*1000<30*(length+1000);i++){
                    int ms=i*1000/30;
                    frame.eraseColor(0xff15171a);
                    art.draw(c,style,Math.max(0,500-ms)/30000f,15000+ms,
                        ms<500||ms>=length+500?-1:(ms-500)/1000f,cameo,ms<500?30000:0);
                    frame.getPixels(pixels,0,96,0,0,96,96);
                    samples.add(Arrays.hashCode(pixels));
                    java.nio.ByteBuffer.wrap(bytes).order(java.nio.ByteOrder.LITTLE_ENDIAN).asIntBuffer().put(pixels);
                    out.write(bytes);
                }
            }
            assertTrue(style+" varied frames "+samples.size(),samples.size()>30);
        }
        frame.recycle();
    }
}
