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
    int width=a.getResources().getConfiguration().screenWidthDp*2;
    host.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(1481,View.MeasureSpec.AT_MOST));
    host.layout(0,0,width,host.getMeasuredHeight());
 }
 void save(View host,String name)throws Exception{
    Bitmap b=Bitmap.createBitmap(host.getWidth(),host.getHeight(),Bitmap.Config.ARGB_8888);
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
 View description(View view,String label){
    if(label.contentEquals(view.getContentDescription()==null?"":view.getContentDescription()))return view;
    if(view instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){
        View found=description(g.getChildAt(i),label);if(found!=null)return found;
    }
    return null;
 }
 void settle()throws Exception{
    for(int i=0;i<3;i++){
        ((java.util.concurrent.ExecutorService)field("statusIo")).submit(()->{}).get(40,java.util.concurrent.TimeUnit.SECONDS);
        spin();
    }
 }
 void simulateCheck(boolean checking)throws Exception{
    Field busy=MainActivity.class.getDeclaredField("pilotBusy");busy.setAccessible(true);
    Field sync=MainActivity.class.getDeclaredField("syncState");sync.setAccessible(true);
    sync.set(a,checking?invoke("pilotPrefs",new Class[0]):null);busy.setBoolean(a,checking);
    invoke("refreshSyncStatus",new Class[]{String.class},checking?"Checking":"");
 }
 void drag(String pair,int direction,boolean cancel)throws Exception{
    layout(home());
    View v=description(home(),"Reorder "+pair);assertNotNull(pair,v);
    assertTrue(v.isFocusable()&&v.getWidth()>=96&&v.getHeight()>=96);
    long now=android.os.SystemClock.uptimeMillis();
    for(int action:new int[]{MotionEvent.ACTION_DOWN,MotionEvent.ACTION_MOVE,cancel?MotionEvent.ACTION_CANCEL:MotionEvent.ACTION_UP}){
        MotionEvent event=MotionEvent.obtain(now,now+10,action,32,action==0?42:42+direction*1200,0);
        assertTrue(v.dispatchTouchEvent(event));event.recycle();
        if(action==MotionEvent.ACTION_MOVE){
            simulateCheck(true);simulateCheck(false);settle();
            assertSame(v,description(home(),"Reorder "+pair));
        }
    }
    for(int i=0;i<5;i++)spin();
 }
 @Test @Config(sdk=35,qualifiers="w320dp-h700dp-xhdpi")
 public void preferencesAndNavigation()throws Exception{
    var prefs=RuntimeEnvironment.getApplication().getSharedPreferences("lingua",0);
    prefs.edit().putBoolean("settings:autoUpdates",false).putStringSet("studyPairs",new java.util.HashSet<>(java.util.Arrays.asList("th:en","fr:en","de:en","si:en"))).commit();
    var ctl=Robolectric.buildActivity(MainActivity.class).setup();a=ctl.get();
    invoke("showWords",new Class[0]);hit("Research",false);waitFor("Reorder",false);
    assertEquals("th:en\nfr:en\nde:en\nsi:en",prefs.getString(DictionaryOrder.ORDER,""));
    description(home(),"Add dictionary").performClick();waitFor("Language you’re learning",true);
    ShadowDialog.getLatestDialog().dismiss();
    description(home(),"Scheduled AI research").performClick();waitFor("Choose a dictionary",true);
    ShadowDialog.getLatestDialog().dismiss();
    hit("Reorder",false);snap("handles");
    drag("Thai → English",1,false);
    assertTrue(prefs.getString(DictionaryOrder.ORDER,"").startsWith("fr:en\nde:en\nth:en"));
    drag("German → English",-1,false);
    drag("French → English",1,true);
    assertEquals("de:en\nfr:en\nth:en\nsi:en",prefs.getString(DictionaryOrder.ORDER,""));
    View grip=description(home(),"Reorder German → English");
    var actions=grip.createAccessibilityNodeInfo().getActionList();
    int later=actions.stream().filter(action->"Move later".equals(action.getLabel())).findFirst().get().getId();
    assertTrue(grip.performAccessibilityAction(later,null));
    hit("Done",false);
    String saved=prefs.getString(DictionaryOrder.ORDER,"");
    assertTrue(saved.startsWith("fr:en\nde:en\nth:en"));
    simulateCheck(true);
    hit("Personal",false);settle();
    simulateCheck(false);
    hit("Research",false);waitFor("Reorder",false);
    assertEquals(saved,prefs.getString(DictionaryOrder.ORDER,""));
    View active=waitFor("Thai → English  ACTIVE",false);
    while(!active.isLongClickable())active=(View)active.getParent();
    assertNull(description(home(),"Options for Thai → English"));
    assertTrue(active.performLongClick());spin();
    assertFalse(prefs.getStringSet(DictionaryOrder.HIDDEN,null).contains("th:en"));
    waitFor("Reorder dictionaries",true);
    hit("Hide in More dictionaries",true);
    assertTrue(prefs.getStringSet(DictionaryOrder.HIDDEN,null).contains("th:en"));
    View german=waitFor("German → English",false);
    while(!german.isLongClickable())german=(View)german.getParent();
    assertTrue(german.performAccessibilityAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_LONG_CLICK,null));
    hit("Hide in More dictionaries",true);
    assertEquals(3,prefs.getStringSet(DictionaryOrder.HIDDEN,null).size());
    hit("Thai → English  ACTIVE",false);waitFor("Your words",false);
    hit("‹  All dictionaries",false);waitFor("Thai → English  ACTIVE",false);
    assertTrue(((StudyProfile)field("study")).thai());
    ctl.pause().stop().destroy();
    prefs.edit().putStringSet("studyPairs",new java.util.HashSet<>(java.util.Arrays.asList("ar:en","th:en","fr:en","de:en","si:en"))).commit();
    ctl=Robolectric.buildActivity(MainActivity.class).setup();a=ctl.get();
    invoke("showWords",new Class[0]);hit("Research",false);waitFor("Thai → English  ACTIVE",false);
    assertEquals(saved+"\nar:en",prefs.getString(DictionaryOrder.ORDER,""));
    RuntimeEnvironment.setFontScale(1.5f);invoke("showWords",new Class[0]);settle();
    View more=waitFor("More dictionaries  3",false);
    ScrollView scroller=(ScrollView)panorama(home()).getParent().getParent();
    android.graphics.Rect bounds=new android.graphics.Rect();
    more.getDrawingRect(bounds);scroller.offsetDescendantRectToMyCoords(more,bounds);
    scroller.scrollTo(0,bounds.top-30);
    snap("hidden");
    TextView label=(TextView)waitFor("Thai → English  ACTIVE",false);
    assertTrue(label.isShown());assertTrue(label.getLayout().getLineCount()>1);
    assertEquals(label.getLayout().getLineForOffset(label.length()-1),label.getLayout().getLineForOffset(label.length()-6));
    assertEquals(0,label.getLayout().getEllipsisCount(label.getLineCount()-1));
    for(String lang:new String[]{"German","Sinhala","Thai"})description(home(),"Show "+lang+" → English again").performClick();
    assertTrue(prefs.getStringSet(DictionaryOrder.HIDDEN,null).isEmpty());
    assertNull(find(home(),"More dictionaries  1"));
    var other=new StudyProfile("si","en");
    prefs.edit().putString(other.key("batchHistory"),"[{}]").commit();
    invoke("refreshSyncedWords",new Class[0]);settle();
    assertEquals(saved+"\nar:en",prefs.getString(DictionaryOrder.ORDER,""));
    assertTrue(((StudyProfile)field("study")).thai());
    hit("Sinhala → English",false);waitFor("Your words",false);
    invoke("refreshSyncedWords",new Class[0]);back();settle();
    assertNotNull(find(home(),"Sinhala → English  ACTIVE"));
    assertEquals(saved+"\nar:en",prefs.getString(DictionaryOrder.ORDER,""));
    ctl.pause().stop().destroy();
 }
 @Test @Config(sdk=35,qualifiers="w320dp-h700dp-xhdpi")
 public void deliveryInformation()throws Exception{
    Files.createDirectories(root);
    RuntimeEnvironment.setFontScale(1.3f);
    var prefs=RuntimeEnvironment.getApplication().getSharedPreferences("lingua",0);
    prefs.edit().putBoolean("settings:autoUpdates",false).putBoolean("fullSync",true).commit();
    var ctl=Robolectric.buildActivity(MainActivity.class).setup();a=ctl.get();
    var sync=(android.content.SharedPreferences)invoke("pilotPrefs",new Class[0]);
    for(ResearchLevel depth:ResearchLevel.values()){
        int selected=switch(depth){
            case QUICK -> ScheduledResearch.RESULTS;
            case STANDARD -> ScheduledResearch.MANUAL;
            case DEEP -> ScheduledResearch.DIRECT;
        };
        String draft=new ScheduledResearch(2,3,depth,false,selected).settings();
        sync.edit().putString("id","only_synthetic_workbook_id_123456").putBoolean("auto",false)
            .putString("scheduleDraft",draft).commit();
        invoke("scheduledResearchGuide",new Class[0]);settle();layout(home());
        View page=waitFor("Delivery and permission",false);
        while(!(page instanceof ScrollView))page=(View)page.getParent();
        page.scrollTo(0,600);int position=page.getScrollY();assertTrue(position>0);
        hit("Delivery and permission",false);
        Dialog menu=ShadowDialog.getLatestDialog();
        View picker=dialog();layout(picker);
        if(depth==ResearchLevel.STANDARD)save(picker,"delivery-modes");
        for(int i=0;i<ScheduledResearch.MODES.length;i++){
            String mode=ScheduledResearch.MODES[i];
            View info=description(picker,"About "+mode);
            assertTrue(info instanceof ImageButton&&info.isFocusable()&&info.isClickable());
            assertTrue(info.getWidth()>=96&&info.getHeight()>=96);
            assertTrue(info.createAccessibilityNodeInfo().isClickable());
            TextView label=(TextView)find(picker,mode);
            assertEquals(i==selected,((View)label.getParent()).isSelected());
            assertEquals(0,label.getLayout().getEllipsisCount(label.getLineCount()-1));
            int[] xy=new int[2];info.getLocationInWindow(xy);
            assertTrue(xy[0]>=0&&xy[0]+info.getWidth()<=picker.getWidth());
            long now=android.os.SystemClock.uptimeMillis();
            for(int action:new int[]{MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP}){
                MotionEvent e=MotionEvent.obtain(now,now+10,action,info.getX()+info.getWidth()/2f,info.getY()+info.getHeight()/2f,0);
                assertTrue(((View)info.getParent()).dispatchTouchEvent(e));e.recycle();
            }
            spin();Dialog help=ShadowDialog.getLatestDialog();assertNotSame(menu,help);
            View content=dialog();layout(content);
            StringBuilder copy=new StringBuilder();dump(content,copy);
            assertTrue(copy.toString(),copy.toString().contains(new String[]{"keyed JSON","Research results tab",depth.label+" depth"}[i]));
            assertNotNull(find(content,mode));
            if(depth==ResearchLevel.STANDARD)save(content,"delivery-help-"+i);
            if(i==0)help.onBackPressed();else description(content,"Close").performClick();
            spin();assertFalse(help.isShowing());assertTrue(menu.isShowing());
            assertEquals(draft,sync.getString("scheduleDraft",""));
            assertSame(page.getRootView(),home().getRootView());assertEquals(position,page.getScrollY());
        }
        if(depth==ResearchLevel.STANDARD){
            View label=find(picker,ScheduledResearch.MODES[ScheduledResearch.RESULTS]);
            ((View)label.getParent()).performClick();spin();
            waitFor("Allow external writes?",true);hit("Cancel",true);
            assertEquals(draft,sync.getString("scheduleDraft",""));
        }else menu.dismiss();
        spin();
    }
    ctl.pause().stop().destroy();
 }
 @Test public void combinedReplies()throws Exception{
    Files.createDirectories(root);
    var prefs=RuntimeEnvironment.getApplication().getSharedPreferences("lingua",0);
    JSONArray all=new JSONArray(),history=new JSONArray();
    String book="offline_combined_research_test";
    java.util.Map<String,String> replies=new java.util.LinkedHashMap<>();
    for(String w:new String[]{"อ่าน","ให้","ไป","มา","แล้ว"}){
        JSONObject e=new JSONObject().put("source","th").put("target","en").put("word",w)
            .put("meaning",all.length()<3?"read\nstudy":"read").put("researchId",java.util.UUID.randomUUID().toString());
        all.put(e);
        for(int slot=0;slot<ResearchFile.senses(e).size();slot++){
            String id="000000000000000"+replies.size();
            String key="Q"+ResearchBatch.key(e,ResearchFile.revision(e),slot).substring(1);
            JSONObject m=new JSONObject().put("key",key).put("status","Ready").put("meaning",ResearchFile.senses(e).get(slot))
                .put("definition","A sample definition.").put("reading","àan").put("partOfSpeech","Verb");
            JSONObject row=new JSONObject().put("word",w).put("from","th").put("to","en").put("meanings",new JSONArray().put(m));
            replies.put("reply."+id,new JSONObject().put("words",new JSONArray().put(row)).toString());
            history.put(ScheduledResearch.delivery(book,id,key).put("received",true));
        }
    }
    prefs.edit().putBoolean("settings:autoUpdates",false).putString("vocab",all.toString())
        .putString("batchHistory",history.toString()).commit();
    var ctl=Robolectric.buildActivity(MainActivity.class).setup();a=ctl.get();
    var sync=(android.content.SharedPreferences)invoke("pilotPrefs",new Class[0]);
    var edit=sync.edit().putString("id",book).putBoolean("auto",false);
    replies.forEach(edit::putString);edit.commit();
    invoke("showWords",new Class[0]);hit("Research •",false);
    waitFor("8 replies for 5 words to review",false);
    hit("Thai → English  ACTIVE",false);
    waitFor("Check 8 replies for 5 words from Sheets before saving.",false);
    snap("replies-overview");
    hit("Review all replies",false);hit("Select all",true);waitFor("Apply (5)",true);
    ShadowDialog.getLatestDialog().dismiss();spin();
    assertEquals(all.toString(),prefs.getString("vocab",""));
    for(String key:replies.keySet())assertTrue(sync.contains(key));
    hit("Review all replies",false);waitFor("Review research",true);hit("Select all",true);
    layout(dialog());dialog().jumpDrawablesToCurrentState();
    save(dialog(),"replies-list");
    CheckBox skip=(CheckBox)description(dialog(),"Include ให้");assertNotNull(skip);
    assertTrue(skip.isChecked());skip.performClick();spin();assertFalse(skip.isChecked());
    hit("Apply (4)",true);waitFor("Research imported",false);
    JSONArray saved=new JSONArray(prefs.getString("vocab",""));
    assertEquals(5,saved.length());
    assertEquals("read\nstudy",saved.getJSONObject(0).getString("meaning"));
    assertTrue(ResearchProgress.done(saved.getJSONObject(0),"study"));
    assertFalse(ResearchProgress.done(saved.getJSONObject(1),"read"));
    assertEquals(2,replies.keySet().stream().filter(sync::contains).count());
    assertEquals(all.toString(),prefs.getString("researchUndo",""));
    hit("Done",false);waitFor("Check 2 replies for 1 word from Sheets before saving.",false);
    hit("Review all replies",false);hit("Select all",true);hit("Apply (1)",true);
    waitFor("Research imported",false);
    for(String key:replies.keySet())assertFalse(sync.contains(key));
    hit("Done",false);waitFor("You’re up to date",false);
    ctl.pause().stop().destroy();
 }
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
    waitFor("More dictionaries  5",false);
    snap("dashboard");
    hit("More dictionaries  5",false);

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
    ShadowDialog.getLatestDialog().dismiss();back();waitFor("More dictionaries  5",false);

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
