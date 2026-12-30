package org.lingua.reader;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.lang.reflect.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import static org.junit.Assert.*;

/** Host-only comparison. Run alone via tests/research-ui.gradle. BENCH measures caller CPU and time to drain the UI and status queues, not device frames. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="w360dp-h806dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class DictionaryTimingTest {
 MainActivity a;
 Object invoke(String name,Class<?>[] types,Object... args)throws Exception{
    Method m=MainActivity.class.getDeclaredMethod(name,types);m.setAccessible(true);return m.invoke(a,args);
 }
 Object field(String name)throws Exception{
    Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);return f.get(a);
 }
 void set(String n,Object val)throws Exception{Field f=MainActivity.class.getDeclaredField(n);f.setAccessible(true);f.set(a,val);}
 void run(String name)throws Exception{invoke(name,new Class[0]);}
 void settle()throws Exception{
   for(int i=0;i<3;i++){
     ((java.util.concurrent.ExecutorService)field("statusIo")).submit(()->{}).get(40,java.util.concurrent.TimeUnit.SECONDS);
     Shadows.shadowOf(android.os.Looper.getMainLooper()).idle();
   }
 }
 int loads(View view){
   if(view instanceof ProgressBar)return 1;
   int count=0;
   if(view instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++)count+=loads(g.getChildAt(i));
   return count;
 }
 interface Action {void act()throws Exception;}
 void bench(String name,Action action)throws Exception{
   var cpu=Class.forName("java.lang.management.ManagementFactory").getMethod("getThreadMXBean").invoke(null);
   var clock=Class.forName("java.lang.management.ManagementFactory").getMethod("getRuntimeMXBean").invoke(null);
   long t=(long)Class.forName("java.lang.management.RuntimeMXBean").getMethod("getUptime").invoke(clock),start=(long)Class.forName("java.lang.management.ThreadMXBean").getMethod("getCurrentThreadCpuTime").invoke(cpu);
   action.act();
   long block=(long)Class.forName("java.lang.management.ThreadMXBean").getMethod("getCurrentThreadCpuTime").invoke(cpu)-start;
   int loading=loads((View)field("body"));
   settle();
   System.out.println("BENCH "+name+" blockUs "+block/1000+" settledMs "+((long)Class.forName("java.lang.management.RuntimeMXBean").getMethod("getUptime").invoke(clock)-t)+" loading "+loading);
 }
 @Test public void check()throws Exception{
   // Isolated host timing.
   var prefs=RuntimeEnvironment.getApplication().getSharedPreferences("lingua",0);
   JSONArray all=new JSONArray();
   for(int n=0;n<2400;n++)all.put(new JSONObject().put("source",new String[]{"th","si","pi","es"}[n%4]).put("target","en").put("word","word"+n)
    .put("meaning","term "+n).put("context","sample sentence ".repeat(8)).put("researchId","fixture"+n).put("researchStatus",n%3==0?"Reviewed":"Needs research"));
   prefs.edit().putBoolean("settings:autoUpdates",false).putString("vocab",all.toString()).commit();
   var ctl=Robolectric.buildActivity(MainActivity.class).setup();a=ctl.get();
   // Run both immediate and settled first taps in separate JVMs to avoid class-loading bias.
   if(Boolean.getBoolean("dictionaryAfterIdle")){
     ctl.visible().windowFocusChanged(true);
     Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(900));
     settle();
   }
   bench("first",()->run("showWords"));
   for(int k=0;k<5;k++){
     run("showLibrary");bench("return",()->run("showWords"));
     bench("switch",()->invoke("switchDictionary",new Class[]{String.class,String.class},((StudyProfile)field("study")).thai()?"Sinhala":"Thai","English"));
     set("dictionaryTab",3);bench("dashboard",()->run("showWords"));
     bench("refresh",()->run("refreshSyncedWords"));
     set("dictionaryTab",1);bench("personal",()->run("showWords"));
   }
   set("dictionaryTab",3);run("showWords");set("dictionaryTab",1);run("showWords");settle();
   assertNotNull(field("visibleWordRows"));assertNull(field("dashboard"));ctl.pause().stop().destroy();
 }
}
