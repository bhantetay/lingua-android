package org.lingua.reader;
import android.app.*;
import android.view.*;
import android.widget.*;
import android.graphics.*;
import org.json.*;
import java.nio.file.*;
import java.nio.file.Path;
import java.io.*;
import java.lang.reflect.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.shadows.ShadowDialog;
import static org.junit.Assert.*;

/** Disposable Android 35 flows. All words and workbook identifiers are local fixtures. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="w360dp-h806dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class ResearchScreenTest {
 MainActivity a;
 Path root=Path.of(System.getProperty("probe"));
 Object invoke(String name,Class<?>[] types,Object... args)throws Exception{
    Method m=MainActivity.class.getDeclaredMethod(name,types);m.setAccessible(true);return m.invoke(a,args);
 }
 Object field(String name)throws Exception{
    Field f=MainActivity.class.getDeclaredField(name);f.setAccessible(true);return f.get(a);
 }
 View find(View v,String text){
    if(text.equals("__search") && v instanceof EditText)return v;
    if(v instanceof TextView t && text.replace("  "," ").equals(t.getText().toString().replace("  "," ")))return v;
    if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){View m=find(g.getChildAt(i),text);if(m!=null)return m;}
    return null;
 }
 void layout(View host){
    host.measure(View.MeasureSpec.makeMeasureSpec(720,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1481,View.MeasureSpec.AT_MOST));
    host.layout(0,0,720,host.getMeasuredHeight());
 }
 void save(View host,String name)throws Exception{
    Bitmap b=Bitmap.createBitmap(720,host.getHeight(),Bitmap.Config.ARGB_8888);
    host.draw(new Canvas(b));
    try(FileOutputStream out=new FileOutputStream(root.resolve(name+".png").toFile())){b.compress(Bitmap.CompressFormat.PNG,100,out);}
    b.recycle();
 }
 View home()throws Exception{return (View)field("root");}
 View dialog(){Dialog d=ShadowDialog.getLatestDialog();return d==null||!d.isShowing()?null:d.getWindow().getDecorView();}
 void spin(){
    org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(50));
 }
 void dump(View v,StringBuilder b){
    if(v instanceof TextView t)b.append(t.getText().toString(),0,Math.min(t.getText().length(),70)).append("/");
    if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++)dump(g.getChildAt(i),b);
 }
 View waitFor(String label,boolean modal)throws Exception{
    View v=null;
    for(int i=0;i<140;i++){
      spin();v=modal?dialog():home();
      View hit=find(v,label);
      if(hit!=null)return hit;
      Thread.sleep(35);
    }
    StringBuilder b=new StringBuilder();dump(v,b);fail(label+" missing, saw "+b);return null;
 }
 void hit(String label,boolean modal)throws Exception{
    View v=waitFor(label,modal);
    while(v!=null&&!v.isClickable())v=(View)v.getParent();
    assertNotNull(label,v);assertTrue(label,v.isEnabled());v.performClick();spin();
 }
 void snap(String name)throws Exception{
    View h=home();layout(h);for(int i=0;i<12;i++){Thread.sleep(35);spin();}layout(h);
    Field worker=ThaiLandscape.class.getDeclaredField("WORKER");worker.setAccessible(true);
    ((java.util.concurrent.ExecutorService)worker.get(null)).submit(()->{}).get(40,java.util.concurrent.TimeUnit.SECONDS);
    for(int i=0;i<8;i++)spin();
    layout(h);save(h,name);
    if(name.equals("large")){
        View land=panorama(h);Field scene=ThaiLandscape.class.getDeclaredField("scene");scene.setAccessible(true);
        assertTrue(land.isShown());
        assertNotNull(scene.get(land));
    }
 }
 View panorama(View v){
    if(v instanceof ThaiLandscape)return v;
    if(v instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){View hit=panorama(g.getChildAt(i));if(hit!=null)return hit;}
    return null;
 }
 void back(){a.onBackPressed();spin();}
 @Test public void exercise()throws Exception{
    Files.createDirectories(root);
    var prefs=RuntimeEnvironment.getApplication().getSharedPreferences("lingua",0);
    JSONArray all=new JSONArray();
    for(String[] l:new String[][]{{"si","කියවන්න"},{"th","อ่าน"},{"pi","dhamma"},{"es","leer"}}){
       all.put(new JSONObject().put("word",l[1]).put("source",l[0]).put("target","en").put("meaning","read")
         .put("context","PRIVATE BOOK").put("researchId",java.util.UUID.randomUUID().toString()));
    }
    prefs.edit().putBoolean("settings:autoUpdates",false).putBoolean("settings:oldLibrary",false)
      .putString("vocab",all.toString()).putStringSet("studyPairs",new java.util.HashSet<>(java.util.Arrays.asList("si:en","pi:en","es:en","fr:en","it:en","ja:en","de:en"))).commit();
    var ctl=Robolectric.buildActivity(MainActivity.class).setup();a=ctl.get();
    invoke("showWords",new Class[0]);hit("Research",false);
    waitFor("More dictionaries (5)  ·  1 with work  ▾",false);
    snap("dashboard");
    hit("More dictionaries (5)  ·  1 with work  ▾",false);

    // Empty, disconnected workspace and explicit pair selection.
    hit("French → English",false);waitFor("Save your first word",false);
    hit("Scheduled AI research",false);waitFor("Connect Google Sheets",false);
    back();waitFor("Your words",false);back();
    hit("Scheduled AI research",false);hit("Sinhala → English",true);
    waitFor("Connect Google Sheets",false);assertTrue(((StudyProfile)field("study")).sinhala());
    back();waitFor("Your words",false);snap("pair");
    hit("Your words",false);waitFor("Fully researched",false);back();
    hit("Import results",false);waitFor("Paste ChatGPT reply",true);ShadowDialog.getLatestDialog().dismiss();
    hit("Create batch",false);waitFor("Create research batch",false);snap("batch");

    // Returning from landscape must keep the batch and its language.
    var landscape=new android.content.res.Configuration(a.getResources().getConfiguration());landscape.orientation=2;landscape.screenWidthDp=700;landscape.screenHeightDp=360;ctl.configurationChange(landscape);
    a=ctl.get();waitFor("Create research batch",false);
    var portrait=new android.content.res.Configuration(a.getResources().getConfiguration());portrait.orientation=1;portrait.screenWidthDp=360;portrait.screenHeightDp=806;ctl.configurationChange(portrait);
    a=ctl.get();waitFor("Create research batch",false);
    hit("Continue  →",false);waitFor("Copy prompt",true);hit("Copy prompt",true);
    var clip=a.getSystemService(android.content.ClipboardManager.class);
    assertTrue(clip.getPrimaryClip().getItemAt(0).getText().toString().contains("spoken and literary Sinhala"));
    ShadowDialog.getLatestDialog().dismiss();
    waitFor("Recent batches",false);back();hit("Pāli → English",false);waitFor("Your words",false);

    // An offline synthetic workbook. Copying alone cannot confirm a schedule.
    var sync=(android.content.SharedPreferences)invoke("pilotPrefs",new Class[0]);
    StudyProfile p=(StudyProfile)field("study");
    JSONArray ids=DictionarySync.all(all,p);
    sync.edit().putString("id","only_synthetic_workbook_id_123456").putString("ids",ids.toString())
       .putString("base",DictionarySync.rows(all,ids,p).toString()).putBoolean("auto",false).putString("status","Offline").commit();
    hit("Scheduled AI research",false);waitFor("Read-only trial prompt",false);snap("schedule");
    assertFalse(waitFor("Preview recurring instructions",false).isEnabled());
    hit("Read-only trial prompt",false);hit("Copy trial prompt",true);
    String trial=clip.getPrimaryClip().getItemAt(0).getText().toString();
    assertTrue(trial.contains("Pāli evidence")&&trial.contains("READ ONLY")&&!trial.contains("PRIVATE BOOK"));
    hit("I checked the trial against this sheet",false);hit("Preview recurring instructions",false);hit("Copy instructions",true);
    String instructions=clip.getPrimaryClip().getItemAt(0).getText().toString();
    assertTrue(instructions.contains("W0-1")&&instructions.contains("only_synthetic_workbook_id"));
    assertTrue(sync.contains("scheduleCopied"));assertFalse(sync.getBoolean("scheduleConfirmed",false));
    back();waitFor("Your words",false);invoke("dictionarySync",new Class[0]);waitFor("Receive changes",true);
    ShadowDialog.getLatestDialog().dismiss();back();waitFor("More dictionaries (5)  ·  1 with work  ▴",false);

    // Exercise the native review sheet without committing a change.
    hit("Thai → English",false);waitFor("Your words",false);
    JSONObject e=all.getJSONObject(1);
    String key="Q"+ResearchBatch.key(e,ResearchFile.revision(e),0).substring(1);
    JSONObject result=new JSONObject().put("key",key).put("status","Ready").put("meaning","read").put("reading","àan").put("definition","To understand written words.").put("partOfSpeech","Verb");
    JSONObject word=new JSONObject().put("from","th").put("to","en").put("word","อ่าน").put("meanings",new JSONArray().put(result));
    String raw=new JSONObject().put("words",new JSONArray().put(word)).toString();
    invoke("reviewBatch",new Class[]{String.class},raw);waitFor("Ready",true);waitFor("Needs attention",true);
    ShadowDialog.getLatestDialog().dismiss();
    back();waitFor("Scheduled AI research",false);

    // Simulate Android returning focus to the recreated window.
    ctl.visible().windowFocusChanged(true);
    RuntimeEnvironment.setFontScale(1.5f);
    invoke("showWords",new Class[0]);waitFor("Scheduled AI research",false);snap("large");

    // An off-screen pair remains searchable by name at large type sizes.
    var many=new java.util.HashSet<>(prefs.getStringSet("studyPairs",java.util.Collections.emptySet()));
    for(String lang:"ar bg el et he sv yue uk id ve sk no de nl ru pt tr hi ko fi lv la ur vi da zh".split(" "))many.add(lang+":en");
    prefs.edit().putStringSet("studyPairs",many).commit();
    invoke("showWords",new Class[0]);waitFor("Show more",false);
    EditText search=(EditText)find(home(),"__search");assertNotNull(search);search.setText("portuguese");
    hit("Portuguese → English",false);waitFor("Save your first word",false);
    ctl.pause().stop().destroy();
 }
}
