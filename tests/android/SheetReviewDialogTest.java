package org.lingua.reader;

import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.lang.reflect.*;
import java.nio.file.*;
import java.util.concurrent.*;
import org.json.*;
import org.junit.*;
import org.junit.runner.RunWith;
import org.robolectric.*;
import org.robolectric.annotation.*;
import org.robolectric.android.controller.ActivityController;
import static org.junit.Assert.*;
import static org.lingua.reader.ReviewQueue.*;

/** Disposable local review windows. No Google account, service or transport is used. */
@RunWith(RobolectricTestRunner.class)
@Config(sdk=35,qualifiers="w390dp-h844dp-mdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
public class SheetReviewDialogTest {
    MainActivity activity;
    ActivityController<MainActivity> controller;
    SheetReviewDialog sheet;
    int applied;
    StudyProfile pair=StudyProfile.THAI;
    final String book="fixtureOnly";
    final ReviewQueue queue=new ReviewQueue();
    final JSONObject draft=new JSONObject();
    int width,height;
    @Before public void launch()throws Exception{
        RuntimeEnvironment.getApplication().getSharedPreferences("lingua",0).edit().putBoolean("settings:autoUpdates",false).commit();
        controller=Robolectric.buildActivity(MainActivity.class).setup();activity=controller.get();
        width=activity.getResources().getDisplayMetrics().widthPixels;
        height=activity.getResources().getDisplayMetrics().heightPixels;
        field("dictionaryTab").setInt(activity,3);invoke("showWords");settle();
    }
    @After public void close(){
        if(sheet!=null)sheet.dismiss();
        controller.pause().stop().destroy();
    }
    Field field(String key)throws Exception{
        Field f=MainActivity.class.getDeclaredField(key);f.setAccessible(true);return f;
    }
    Object invoke(String name)throws Exception{
        Method m=MainActivity.class.getDeclaredMethod(name);m.setAccessible(true);return m.invoke(activity);
    }
    void settle()throws Exception{
        for(int i=0;i<3;i++){
            ((ExecutorService)field("statusIo").get(activity)).submit(()->{}).get(30,TimeUnit.SECONDS);
            spin();
        }
    }
    void spin(){Shadows.shadowOf(android.os.Looper.getMainLooper()).idleFor(java.time.Duration.ofMillis(100));}
    JSONArray row(String key,String word,String sound,String gloss)throws Exception{
        JSONArray row=new JSONArray();
        for(int i=0;i<=LAST;i++)row.put("");
        return row.put(0,word).put(1,sound).put(2,gloss).put(LAST-1,key.split("-")[0]).put(LAST,key);
    }
    Change edit(String key,String word,String sound,String gloss,int number,boolean conflict,int...cols)throws Exception{
        JSONArray old=row(key,word,sound,gloss),next=row(key,word,sound,gloss),fields=new JSONArray();
        for(int col:cols){
            String prefix="The ordinary verb for eating food. กิน also combines with ";
            String suffix=" For polite speech, use รับประทาน with the same meaning.";
            old.put(col,prefix+"water or medicine, where English says drink or take."+suffix);
            next.put(col,prefix+"น้ำ (water) or ยา (medicine). กินน้ำ means drink water and กินยา means take medicine by mouth."+suffix);
            fields.put(col);
        }
        Change c=new Change(book,pair.id,old,next,fields,conflict,number,false,"");
        queue.add(c);return c;
    }
    void removal(boolean fromSheet)throws Exception{
        JSONArray kept=row("W2-1","กินยา","kin yaa","take medicine").put(3,"The original entry.");
        JSONArray blank=SheetSlots.blank(kept);
        queue.add(new Change(book,pair.id,fromSheet?kept:blank,fromSheet?blank:kept,new JSONArray(),false,
            549,true,"private context",fromSheet?"Archive note · This combination is covered by กิน. See the surviving meaning and the example about medicine.":""));
    }
    void example()throws Exception{
        edit("W1-1","กิน","kin","eat",484,false,3,10,14,35);
        edit("W1-2","กิน","kin","consume",548,false,3,4,6,8,9,10,15,19,34);
        removal(true);
        JSONArray old=row("W3-1","ทั้งหลาย","tháng lǎai","all").put(3,"Used with a group.").put(5,"After a noun.");
        JSONArray next=row("W3-1","ทั้งหลาย","tháng lǎai","all")
            .put(3,"Use after a noun to refer to all members of a group, especially in formal writing or speech.")
            .put(5,"Place ทั้งหลาย after the noun it modifies.").put(6,"เพื่อนทั้งหลาย")
            .put(7,"phûean tháng lǎai").put(8,"all the friends").put(9,"Practice example")
            .put(32,"ทั้ง + หลาย").put(34,"Compare with ทุกคน when referring to people.").put(35,"Check register in context.");
        queue.add(new Change(book,pair.id,old,next,new JSONArray("[3,5,6,7,8,9,32,34,35]"),false,575,false,""));
    }
    void show(){
        sheet=new SheetReviewDialog(activity,pair,new ReviewPlan(queue,draft),new SheetReviewDialog.Actions(){
            public void save(){}
            public boolean ready(){return true;}
            public void confirm(){applied++;}
        });
        sheet.show();sheet.getWindow().setLayout(-1,sheet.preferredHeight());spin();
    }
    View root(){return ((ViewGroup)sheet.findViewById(android.R.id.content)).getChildAt(0);}
    View find(View view,String target){
        if(target.equals("Edit")&&!view.isClickable()&&view instanceof TextView)return null;
        if(target.equals("@input")&&view instanceof EditText)return view;
        if(view instanceof TextView t&&target.equals(t.getText().toString())||target.equals(view.getContentDescription()))return view;
        if(view instanceof ViewGroup g)for(int i=0;i<g.getChildCount();i++){
            View v=find(g.getChildAt(i),target);if(v!=null)return v;
        }
        return null;
    }
    View require(String text){View v=find(root(),text);assertNotNull(text,v);return v;}
    void tap(String text){
        View view=require(text);
        while(view!=null&&!view.isClickable())view=view.getParent() instanceof View v?v:null;
        assertNotNull(text,view);assertTrue(text,view.isEnabled());assertTrue(text,view.performClick());spin();
    }
    void layout(View v,int h){
        v.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(h,View.MeasureSpec.EXACTLY));
        v.layout(0,0,width,h);
    }
    void snapshot(String name)throws Exception{
        View background=(View)field("root").get(activity);
        layout(background,height);layout(root(),sheet.preferredHeight());spin();layout(root(),sheet.preferredHeight());
        Bitmap b=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888);
        Canvas canvas=new Canvas(b);
        background.draw(canvas);canvas.drawColor(0x4d000000);
        canvas.translate(0,height-sheet.preferredHeight());root().draw(canvas);
        Path output=Path.of(System.getProperty("probe"));Files.createDirectories(output);
        try(OutputStream stream=Files.newOutputStream(output.resolve("native-"+name+".png"))){
            b.compress(Bitmap.CompressFormat.PNG,100,stream);
        }
        b.recycle();
    }
    @Test public void compareAndConfirm()throws Exception{
        example();show();snapshot("overview");assertFalse(require("Review choices").isEnabled());
        tap("eat");snapshot("detail");assertNull(find(root(),"Edit changes"));
        tap("Show full context");tap("Show changes only");tap("Expand all");
        layout(root(),sheet.preferredHeight());
        View parent=require("Collapse all");
        while(!(parent instanceof ScrollView))parent=(View)parent.getParent();
        int[] before=new int[2],after=new int[2];
        require("Use Sheets").getLocationInWindow(before);
        parent.scrollTo(0,300);spin();assertTrue(parent.getScrollY()>0);
        require("Use Sheets").getLocationInWindow(after);assertArrayEquals(before,after);
        parent.scrollTo(0,0);tap("Collapse all");
        tap("See full Sheets entry");require("Headword");tap("Use Sheets");require("2 of 4 chosen");
        tap("Select edits");require("3 of 4 chosen");tap("Clear edits");require("0 of 4 chosen");
        tap("Use Sheets for กิน · eat");require("2 to phone");
        tap("Removals 1");tap("take medicine");snapshot("remove");require(queue.changes.get(2).reason);
        tap("See preserved phone entry");require("The original entry.");tap("Remove from phone");
        tap("Chosen 3");tap("Review choices · 3");snapshot("confirm");assertEquals(0,applied);
        tap("Back to review");tap("All 4");tap("all");tap("Edit");snapshot("edit");
        ((EditText)require("@input")).setText("My own choice");tap("Save choice");require("Edited");
        tap("all");require("My own choice");sheet.onBackPressed();spin();
        tap("Review choices · 4");require("Send to Sheets");assertEquals(0,applied);
        tap("Confirm removals & changes");assertEquals(1,applied);
    }
    @Test @Config(qualifiers="w320dp-h660dp-mdpi")
    public void narrowAndLong()throws Exception{
        RuntimeEnvironment.setFontScale(1.5f);
        pair=new StudyProfile("si","en");
        Change c=edit("W1-1","අර්ථය","atthaya","meaning",2,true,3,10);
        c.sheet.put(10,"สวัสดี සිංහල saṅkhārā ".repeat(500));
        removal(false);
        for(int i=3;i<403;i++)edit("W"+i+"-1","ආයුබෝවන් "+i,"āyubōvan","greeting "+i,i,false,3);
        show();snapshot("narrow");tap("Next");require("16–30 of 402");tap("Previous");tap("meaning");
        tap("Expand all");snapshot("long");tap("Later");tap("take medicine");require("Missing");
        tap("Remove from Sheets");tap("Review choices · 2");require("Review later");
        tap("Back to review");tap("Select edits");require("402 of 402 chosen");tap("Review choices · 402");
        tap("Next");require("16–30 of 402");assertEquals(0,applied);
    }
    @Test public void newAndDependentMeanings()throws Exception{
        pair=new StudyProfile("pi","en");
        JSONArray a=row("W0-1","dhamma","dhamma","teaching"),b=row("W0-2","dhamma","dhamma","law");
        for(JSONArray value:new JSONArray[]{a,b}){
            queue.add(new Change(book,"pi:en",new JSONArray(),value,new JSONArray().put(0).put(1).put(2),false));
        }
        show();tap("New 2");tap("law");require("Add");require("Skip");
        assertNull(find(root(),"Keep mine"));assertNull(find(root(),"Edit"));
        tap("Add");require("2 to phone");tap("teaching");tap("Skip");require("0 to phone");
        tap("Review choices · 2");require("Skip");assertEquals(0,applied);
    }
    @Test public void linkedAdditionAndSplit()throws Exception{
        Change c=edit("W2-1","บ้าน","bâan","house",2,false,14);
        JSONArray added=row("W2-2","บ้าน","bâan","home");
        queue.add(new Change(book,pair.id,new JSONArray(),added,new JSONArray().put(0).put(2),false));
        JSONArray old=row("W4-2","บ้าน","bâan","residence"),next=row("W4-2","บ้านพัก","bâan phák","residence");
        queue.add(new Change(book,pair.id,old,next,new JSONArray().put(0).put(1),true));
        show();tap("house");assertNull(find(root(),"Keep mine"));assertNull(find(root(),"Edit"));
        tap("Later");assertEquals(LATER,c.choice(draft));tap("home");assertNull(find(root(),"Skip"));
        tap("Add");require("2 of 3 chosen");tap("residence");assertNull(find(root(),"Edit"));
        tap("Use Sheets");require("3 to phone");require("1 to Sheets");
        tap("Review choices · 3");require("Send to Sheets");assertEquals(0,applied);
    }
    @Test public void editValidationAndBack()throws Exception{
        JSONArray old=row("W9-1","บ้าน","bâan","house"),next=row("W9-1","บ้าน","bâan","home");
        queue.add(new Change(book,pair.id,old,next,new JSONArray().put(2),false));
        show();tap("house → home");tap("Edit");
        EditText input=(EditText)require("@input");
        input.setText("");tap("Save choice");assertNotNull(input.getError());assertEquals(0,draft.length());
        sheet.onBackPressed();spin();require("Compare changes");tap("Keep mine");require("1 to Sheets");
        tap("Review choices · 1");require("บ้าน · house");sheet.onBackPressed();spin();require("Review changes");
        assertEquals(0,applied);
    }
    @Test public void retainAndRejectStaleQueue()throws Exception{
        example();
        SharedPreferences storage=(SharedPreferences)invoke("pilotPrefs");
        storage.edit().putString("id",book).putBoolean("auto",false).putBoolean("notes",true)
            .putString("queue",queue.encode(book,pair.id)).commit();
        Object underlying=field("body").get(activity);
        invoke("openSheetReview");settle();sheet=(SheetReviewDialog)field("sheetReview").get(activity);
        tap("eat");tap("Later");sheet.dismiss();spin();
        invoke("openSheetReview");settle();sheet=(SheetReviewDialog)field("sheetReview").get(activity);
        require("2 of 4 chosen");tap("Review choices · 2");
        storage.edit().putString("queue","").commit();tap("Confirm choices");
        assertTrue(sheet.isShowing());assertSame(underlying,field("body").get(activity));
        assertEquals("",field("validating").get(activity));assertFalse(field("pilotBusy").getBoolean(activity));
    }
}
