package org.lingua.reader;

import android.app.*;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.icu.text.BreakIterator;
import android.os.*;
import android.speech.tts.TextToSpeech;
import android.text.*;
import android.text.method.LinkMovementMethod;
import android.text.style.ClickableSpan;
import android.view.*;
import android.widget.*;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    private static final int IMPORT=11, PAGE=3;
    private static final String SAMPLE="sample-thai";
    private static final String[] TH={
        "ทุกเช้าฉันตื่นแต่เช้า แล้วออกไปเดินเล่นในสวน อากาศเย็นสบายและมีเสียงนกร้อง",
        "เมื่อเดินกลับมาถึงบ้าน ฉันดื่มน้ำหนึ่งแก้ว แล้วอ่านหนังสืออยู่ริมหน้าต่าง",
        "วันนี้ฉันอยากเรียนรู้คำศัพท์ใหม่ๆ จึงเลือกอ่านเรื่องสั้นภาษาไทย",
        "บางครั้งฉันไม่เข้าใจทุกคำ แต่ก็พยายามเดาความหมายจากเรื่องที่อ่าน",
        "เมื่อพบคำที่น่าสนใจ ฉันจดไว้ในสมุด และกลับมาทบทวนในวันถัดไป",
        "การเรียนภาษาทีละนิดทุกวันทำให้ฉันมีความมั่นใจมากขึ้น"};
    private static final String[] EN={
        "Every morning, I wake up early and go for a walk in the garden. The air is pleasantly cool, and birds are singing.",
        "When I get back home, I drink a glass of water and read a book by the window.",
        "Today I want to learn new vocabulary, so I choose to read a short story in Thai.",
        "Sometimes I don't understand every word, but I try to guess the meaning from what I'm reading.",
        "When I find an interesting word, I write it in a notebook and review it the following day.",
        "Learning a language a little every day helps me become more confident."};
    private static final String[][] DICT={{"ทุก","every"},{"เช้า","morning; early"},{"ฉัน","I"},{"ตื่น","wake up"},{"เดิน","walk"},{"สวน","garden"},{"อากาศ","air; weather"},{"เย็น","cool"},{"สบาย","comfortable"},{"นก","bird"},{"ร้อง","sing; cry"},{"บ้าน","home"},{"ดื่ม","drink"},{"น้ำ","water"},{"แก้ว","glass"},{"อ่าน","read"},{"หนังสือ","book"},{"วันนี้","today"},{"ภาษาไทย","Thai language"},{"คำศัพท์","vocabulary"},{"ความหมาย","meaning"},{"เรียน","learn"},{"ทบทวน","review"},{"วัน","day"},{"ทุกวัน","every day"},{"มั่นใจ","confident"},{"เดินเล่น","take a walk"},{"หน้าต่าง","window"},{"เรื่องสั้น","short story"},{"อยาก","want"},{"เข้าใจ","understand"},{"เลือก","choose"},{"ใหม่","new"},{"กลับ","return"},{"พบ","find; encounter"},{"จด","write down"},{"ทีละนิด","a little at a time"}};
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private android.content.SharedPreferences prefs, cache;
    private final ArrayList<Book> books=new ArrayList<>();
    private JSONArray vocab=new JSONArray();
    private Book current;
    private int page=0, screen=0; private volatile int generation=0;
    private boolean parallel=true, dark=false, ttsReady=false; private volatile boolean auto=false;
    private float readerSize=26;
    private int bg, paper, ink, muted, accent, tint, line;
    private LinearLayout root, body;
    private TextToSpeech tts;

    private static final class Book {
        String id,title,source,target; ArrayList<String> paragraphs;
        Book(String id,String title,String source,String target,List<String> p){this.id=id;this.title=title;this.source=source;this.target=target;paragraphs=new ArrayList<>(p);}
        JSONObject json() throws JSONException {return new JSONObject().put("id",id).put("title",title).put("source",source).put("target",target).put("paragraphs",new JSONArray(paragraphs));}
        static Book read(JSONObject j)throws JSONException{JSONArray a=j.getJSONArray("paragraphs");ArrayList<String> p=new ArrayList<>();for(int i=0;i<a.length();i++)p.add(a.getString(i));return new Book(j.getString("id"),j.getString("title"),j.getString("source"),j.getString("target"),p);}
    }
    @Override public void onCreate(Bundle b){super.onCreate(b);prefs=getSharedPreferences("lingua",MODE_PRIVATE);cache=getSharedPreferences("translations",MODE_PRIVATE);parallel=prefs.getBoolean("parallel",true);readerSize=prefs.getFloat("size",26);load();colors();tts=new TextToSpeech(this,status->ttsReady=status==TextToSpeech.SUCCESS);showLibrary();}
    @Override public void onDestroy(){io.shutdownNow();if(tts!=null){tts.stop();tts.shutdown();}super.onDestroy();}
    private void colors(){
        String mode=prefs.getString("theme","system");
        dark=mode.equals("dark")||(mode.equals("system")&&(getResources().getConfiguration().uiMode&Configuration.UI_MODE_NIGHT_MASK)==Configuration.UI_MODE_NIGHT_YES);
        bg=hex(dark?"#111312":"#F6F5F2");paper=hex(dark?"#1D201E":"#FFFFFF");
        ink=hex(dark?"#F4F2ED":"#20231F");muted=hex(dark?"#B2B8B0":"#666C66");
        accent=hex(dark?"#A7D5BA":"#27654F");tint=hex(dark?"#2A3D33":"#E6EFE8");line=hex(dark?"#343A35":"#E3E4DF");
    }
    private int hex(String s){return Color.parseColor(s);} private int d(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
    private GradientDrawable shape(int fill,int r){GradientDrawable g=new GradientDrawable();g.setColor(fill);g.setCornerRadius(d(r));return g;}
    private LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout horizontal(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private TextView text(String s,float size,int color,boolean bold){
        TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);
        v.setTypeface(Typeface.create(bold?"sans-serif-medium":"sans-serif",Typeface.NORMAL));
        v.setIncludeFontPadding(true);v.setFontFeatureSettings("kern");return v;
    }
    private TextView heading(String s){TextView v=text(s,36,ink,true);v.setLetterSpacing(-.035f);return v;}
    private TextView eyebrow(String s){TextView v=text(s,11,muted,true);v.setLetterSpacing(.12f);return v;}
    private void touch(View v,int fill,int radius,Runnable run){
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(dark?0x24FFFFFF:0x16000000),shape(fill,radius),shape(Color.WHITE,radius)));
        v.setClickable(true);v.setFocusable(true);v.setOnClickListener(w->{w.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);run.run();});
    }
    private TextView action(String s,boolean primary,Runnable run){
        TextView v=text(s,15,primary?(dark?hex("#13271C"):Color.WHITE):accent,true);v.setGravity(Gravity.CENTER);
        v.setPadding(d(12),d(10),d(12),d(10));v.setMinHeight(d(48));touch(v,primary?accent:tint,14,run);return v;
    }
    private TextView link(String label,Runnable run){TextView v=text(label,14,accent,true);v.setGravity(Gravity.CENTER);v.setPadding(d(12),0,d(12),0);v.setMinHeight(d(48));touch(v,Color.TRANSPARENT,12,run);return v;}
    private AlertDialog.Builder alert(){return new AlertDialog.Builder(this,dark?android.R.style.Theme_Material_Dialog_Alert:android.R.style.Theme_Material_Light_Dialog_Alert);}
    private void space(LinearLayout r,int width){r.addView(new View(this),new LinearLayout.LayoutParams(d(width),1));}
    private void flexible(LinearLayout r){r.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));}
    private final class Glyph extends View {
        final String kind;final int color;final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        Glyph(String k,int c){super(MainActivity.this);kind=k;color=c;setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);}
        void path(Canvas c,float... xy){Path a=new Path();a.moveTo(xy[0],xy[1]);for(int i=2;i<xy.length;i+=2)a.lineTo(xy[i],xy[i+1]);c.drawPath(a,p);}
        @Override protected void onDraw(Canvas c){super.onDraw(c);float scale=Math.min(getWidth(),getHeight())/24f;c.save();c.translate((getWidth()-24*scale)/2,(getHeight()-24*scale)/2);c.scale(scale,scale);p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(1.65f);p.setStrokeCap(Paint.Cap.ROUND);p.setStrokeJoin(Paint.Join.ROUND);
            switch(kind){
                case "library":c.drawRoundRect(3,4,7,20,1,1,p);c.drawRoundRect(10,4,14,20,1,1,p);path(c,17,5,21,19);break;
                case "book":{Path a=new Path();a.moveTo(12,6);a.cubicTo(8,3,4,4,2.5f,5);a.lineTo(2.5f,19);a.cubicTo(6,17,9,18,12,20);a.cubicTo(15,18,18,17,21.5f,19);a.lineTo(21.5f,5);a.cubicTo(18,3,15,4,12,6);c.drawPath(a,p);path(c,12,6,12,20);break;}
                case "words":path(c,6,3,18,3,18,21,12,17,6,21,6,3);break;
                case "settings":c.drawCircle(12,12,4,p);c.drawCircle(12,12,8,p);for(int i=0;i<8;i++){double a=i*Math.PI/4;path(c,12+(float)Math.cos(a)*8,12+(float)Math.sin(a)*8,12+(float)Math.cos(a)*10,12+(float)Math.sin(a)*10);}break;
                case "back":path(c,15,5,8,12,15,19);break;
                case "plus":path(c,12,5,12,19);path(c,5,12,19,12);break;
                case "audio":path(c,3,9,7,9,12,5,12,19,7,15,3,15,3,9);c.drawArc(9,6,21,18,-52,104,false,p);c.drawArc(6,2,25,22,-44,88,false,p);break;
                case "close":path(c,6,6,18,18);path(c,18,6,6,18);break;
                default:path(c,9,5,16,12,9,19);
            }c.restore();
        }
    }
    private LinearLayout iconButton(String kind,String label,Runnable run){LinearLayout box=horizontal();box.setGravity(Gravity.CENTER);box.setMinimumWidth(d(48));box.setMinimumHeight(d(48));box.addView(new Glyph(kind,accent),new LinearLayout.LayoutParams(d(23),d(23)));box.setContentDescription(label);touch(box,tint,24,run);return box;}
    private void progressLine(LinearLayout parent,int value,int max){ProgressBar p=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);p.setMax(Math.max(1,max));p.setProgress(value);p.setProgressTintList(ColorStateList.valueOf(accent));p.setProgressBackgroundTintList(ColorStateList.valueOf(line));parent.addView(p,new LinearLayout.LayoutParams(-1,d(5)));}
    private int pageCount(Book b){return Math.max(1,(b.paragraphs.size()+PAGE-1)/PAGE);}
    private void importText(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("text/plain");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,IMPORT);}
    private void readBook(Book b){current=b;page=prefs.getInt("page:"+b.id,0);position();openReader();}
    private TextView cover(Book b,boolean large){TextView v=text(b.source.equalsIgnoreCase("Thai")||b.source.startsWith("th")?"ก":"Aa",large?58:32,0xFFF6EDE0,false);v.setGravity(Gravity.CENTER);v.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{0xFF386F59,0xFF193B32}));((GradientDrawable)v.getBackground()).setCornerRadius(d(large?12:7));v.setElevation(d(large?5:2));return v;}
    
    private void gap(LinearLayout l,int h){l.addView(new View(this),new LinearLayout.LayoutParams(1,d(h)));}
    private void divider(LinearLayout l){View v=new View(this);v.setBackgroundColor(line);l.addView(v,new LinearLayout.LayoutParams(-1,d(1)));}
    private void add(LinearLayout l,View v){l.addView(v,new LinearLayout.LayoutParams(-1,-2));}
    private void weight(LinearLayout l,View v){l.addView(v,new LinearLayout.LayoutParams(0,-2,1));}
    private void base(int tab){
        screen=tab;generation++;root=vertical();root.setBackgroundColor(tab==1?paper:bg);
        int surface=tab==1?paper:bg;getWindow().setStatusBarColor(surface);getWindow().setNavigationBarColor(surface);
        getWindow().getDecorView().setSystemUiVisibility(dark?0:View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR|View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR);
        if(Build.VERSION.SDK_INT>=35){root.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets x=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());v.setPadding(x.left,x.top,x.right,x.bottom);return insets;});}
        setContentView(root);body=vertical();root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        if(tab==1)return;
        LinearLayout bar=horizontal();bar.setBackgroundColor(paper);bar.setPadding(d(8),d(5),d(8),d(7));
        String[] names={"Library","Read","Words","Settings"};String[] icons={"library","book","words","settings"};
        for(int i=0;i<4;i++){final int n=i;LinearLayout item=vertical();item.setGravity(Gravity.CENTER);item.setMinimumHeight(d(56));item.setPadding(0,d(4),0,d(3));int c=i==tab?accent:muted;
            FrameLayout plate=new FrameLayout(this);if(i==tab)plate.setBackground(shape(tint,18));FrameLayout.LayoutParams ip=new FrameLayout.LayoutParams(d(24),d(24),Gravity.CENTER);plate.addView(new Glyph(icons[i],c),ip);item.addView(plate,new LinearLayout.LayoutParams(d(52),d(32)));
            TextView label=text(names[i],11,c,i==tab);label.setGravity(Gravity.CENTER);item.addView(label);item.setContentDescription(names[i]);item.setSelected(i==tab);
            touch(item,Color.TRANSPARENT,16,()->{auto=false;if(n==0)showLibrary();else if(n==1)openReader();else if(n==2)showWords();else showSettings();});weight(bar,item);
        }divider(root);add(root,bar);
    }
    @Override public void onBackPressed(){if(screen!=0){auto=false;showLibrary();}else super.onBackPressed();}
    
    private LinearLayout scroll(){ScrollView s=new ScrollView(this);s.setFillViewport(false);s.setClipToPadding(false);s.setVerticalScrollBarEnabled(false);LinearLayout col=vertical();col.setPadding(d(24),d(14),d(24),d(24));s.addView(col,new ScrollView.LayoutParams(-1,-2));body.addView(s,new LinearLayout.LayoutParams(-1,0,1));return col;}
    private void load(){books.add(new Book(SAMPLE,"A quiet morning","Thai","English",Arrays.asList(TH)));File dir=new File(getFilesDir(),"books");File[] files=dir.listFiles((f,n)->n.endsWith(".json"));if(files!=null){Arrays.sort(files);for(File f:files)try(FileInputStream in=new FileInputStream(f)){books.add(Book.read(new JSONObject(read(in,4_000_000))));}catch(Exception ignored){}}
        try{vocab=new JSONArray(prefs.getString("vocab","[]"));}catch(Exception ignored){}String id=prefs.getString("last",SAMPLE);for(Book b:books)if(b.id.equals(id))current=b;if(current==null)current=books.get(0);page=prefs.getInt("page:"+current.id,0);}
    private void saveBook(Book b)throws Exception{File dir=new File(getFilesDir(),"books");if(!dir.exists()&&!dir.mkdirs())throw new IOException("Cannot create library");try(FileOutputStream out=new FileOutputStream(new File(dir,b.id+".json"))){out.write(b.json().toString().getBytes(StandardCharsets.UTF_8));}}
    private void position(){prefs.edit().putString("last",current.id).putInt("page:"+current.id,page).apply();}
    private void showLibrary(){
        base(0);LinearLayout col=scroll();LinearLayout header=horizontal();LinearLayout titles=vertical();add(titles,eyebrow("LINGUA"));add(titles,heading("Library"));weight(header,titles);header.addView(iconButton("plus","Import a text",this::importText));add(col,header);gap(col,20);
        Book active=current==null?books.get(0):current;int p=Math.max(0,Math.min(prefs.getInt("page:"+active.id,0),pageCount(active)-1));
        add(col,text("Continue reading",23,ink,true));gap(col,12);
        LinearLayout hero=vertical();hero.setPadding(d(20),d(20),d(20),d(18));hero.setBackground(shape(paper,24));
        LinearLayout row=horizontal();row.addView(cover(active,true),new LinearLayout.LayoutParams(d(94),d(132)));space(row,18);LinearLayout meta=vertical();add(meta,eyebrow(active.source.toUpperCase(Locale.ROOT)));gap(meta,4);TextView title=text(active.title,24,ink,true);title.setLetterSpacing(-.025f);add(meta,title);gap(meta,8);add(meta,text("Page "+(p+1)+" of "+pageCount(active),13,muted,false));gap(meta,10);progressLine(meta,p+1,pageCount(active));weight(row,meta);add(hero,row);gap(hero,18);add(hero,action("Continue reading",true,()->readBook(active)));add(col,hero);gap(col,28);
        LinearLayout section=horizontal();weight(section,text("Your books",23,ink,true));section.addView(link("Import",this::importText));add(col,section);add(col,text(books.size()+ (books.size()==1?" book":" books"),14,muted,false));gap(col,12);
        LinearLayout shelf=vertical();shelf.setBackground(shape(paper,22));shelf.setPadding(d(14),d(4),d(14),d(4));
        for(int index=0;index<books.size();index++){Book b=books.get(index);LinearLayout item=horizontal();item.setPadding(d(2),d(12),d(2),d(12));item.addView(cover(b,false),new LinearLayout.LayoutParams(d(54),d(72)));space(item,14);LinearLayout info=vertical();add(info,text(b.title,17,ink,true));gap(info,3);add(info,text(b.source+"  ·  "+b.target,13,muted,false));add(info,text("Page "+(prefs.getInt("page:"+b.id,0)+1),12,muted,false));weight(item,info);item.addView(new Glyph("next",muted),new LinearLayout.LayoutParams(d(20),d(20)));touch(item,Color.TRANSPARENT,12,()->readBook(b));add(shelf,item);if(index<books.size()-1)divider(shelf);}
        add(col,shelf);gap(col,22);add(col,text("Books and vocabulary stay on this device.",12,muted,false));
    }
    
    private void openReader(){
        if(current==null)current=books.get(0);page=Math.max(0,Math.min(page,pageCount(current)-1));base(1);position();final int token=generation;final Book book=current;
        LinearLayout chrome=vertical();chrome.setPadding(d(16),d(4),d(16),d(10));LinearLayout top=horizontal();top.addView(iconButton("back","Back to library",()->{auto=false;showLibrary();}));space(top,8);
        LinearLayout info=vertical();TextView name=text(book.title,16,ink,true);name.setGravity(Gravity.CENTER);name.setMaxLines(1);name.setEllipsize(TextUtils.TruncateAt.END);add(info,name);TextView lang=text(book.source+"  ·  "+book.target,11,muted,false);lang.setGravity(Gravity.CENTER);add(info,lang);weight(top,info);space(top,8);
        top.addView(link("Aa",()->alert().setTitle("Text size").setItems(new String[]{"Small","Standard","Large","Extra large"},(a,i)->{readerSize=new float[]{21,26,31,36}[i];prefs.edit().putFloat("size",readerSize).apply();openReader();}).show()));add(chrome,top);gap(chrome,8);
        LinearLayout controls=horizontal();LinearLayout modes=horizontal();modes.setBackground(shape(bg,12));modes.setPadding(d(3),d(3),d(3),d(3));
        for(boolean mode:new boolean[]{false,true}){TextView option=text(mode?"Parallel":"Original",13,parallel==mode?ink:muted,true);option.setGravity(Gravity.CENTER);option.setMinimumHeight(d(42));option.setPadding(d(8),0,d(8),0);touch(option,parallel==mode?paper:Color.TRANSPARENT,10,()->{parallel=mode;if(!parallel)auto=false;prefs.edit().putBoolean("parallel",parallel).apply();openReader();});weight(modes,option);}
        weight(controls,modes);space(controls,8);controls.addView(link(auto?"Auto AI on":"Auto AI",()->{if(auto){auto=false;openReader();return;}if(!config("paragraph").ready()){toast("Set a paragraph provider first in Settings.");return;}alert().setTitle("Automatically translate this reading session?").setMessage("Untranslated paragraphs on each opened page will be sent with nearby text to your selected provider. API charges may apply.").setNegativeButton("Cancel",null).setPositiveButton("Enable",(x,y)->{auto=true;parallel=true;openReader();}).show();}));add(chrome,controls);add(body,chrome);divider(body);
        LinearLayout col=scroll();col.setPadding(d(26),d(22),d(26),d(28));int start=page*PAGE,end=Math.min(start+PAGE,book.paragraphs.size());
        add(col,eyebrow("PAGE "+(page+1)+"  /  "+pageCount(book)));gap(col,18);
        for(int i=start;i<end;i++){final int idx=i;String paragraph=book.paragraphs.get(i);LinearLayout panel=vertical();
            TextView original=text("",readerSize,ink,false);original.setTextLocale(locale(book.source));original.setLineSpacing(d(7),1.15f);original.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_SIMPLE);original.setHighlightColor(tint);original.setText(segments(book,idx,paragraph));original.setMovementMethod(LinkMovementMethod.getInstance());add(panel,original);gap(panel,10);
            TextView translation=text("",17,muted,false);translation.setLineSpacing(d(4),1.15f);String existing=paragraphTranslation(book,idx);translation.setText(existing.isEmpty()?"Translation not yet generated.":existing);translation.setVisibility(parallel?View.VISIBLE:View.GONE);
            LinearLayout actions=horizontal();actions.addView(iconButton("audio","Listen to paragraph",()->speak(paragraph,book.source)));space(actions,5);actions.addView(link("Translate",()->{translation.setVisibility(View.VISIBLE);requestParagraph(book,idx,translation,token,true);}));flexible(actions);add(panel,actions);gap(panel,9);add(panel,translation);add(col,panel);
            if(i<end-1){gap(col,24);divider(col);gap(col,24);}if(auto&&parallel&&existing.isEmpty())requestParagraph(book,idx,translation,token,false);
        }
        LinearLayout footer=vertical();footer.setBackgroundColor(paper);footer.setPadding(d(20),d(9),d(20),d(9));progressLine(footer,page+1,pageCount(book));gap(footer,4);LinearLayout pages=horizontal();TextView previous=link("‹  Previous",()->{if(page>0){page--;openReader();}});previous.setEnabled(page>0);previous.setAlpha(page>0?1f:.35f);weight(pages,previous);TextView num=text((page+1)+" of "+pageCount(book),12,muted,true);num.setGravity(Gravity.CENTER);pages.addView(num,new LinearLayout.LayoutParams(d(70),-2));TextView next=link("Next  ›",()->{if((page+1)*PAGE<book.paragraphs.size()){page++;openReader();}});next.setEnabled(page+1<pageCount(book));next.setAlpha(page+1<pageCount(book)?1f:.35f);weight(pages,next);add(footer,pages);divider(root);add(root,footer);
    }
    
    private Locale locale(String lang){switch(lang.toLowerCase(Locale.ROOT)){case "thai":return Locale.forLanguageTag("th-TH");case "english":return Locale.ENGLISH;case "sinhala":return Locale.forLanguageTag("si-LK");case "french":return Locale.FRENCH;case "german":return Locale.GERMAN;case "japanese":return Locale.JAPANESE;case "chinese":return Locale.CHINESE;case "spanish":return Locale.forLanguageTag("es");default:return Locale.forLanguageTag(lang);}}
    private SpannableString segments(Book book,int idx,String p){SpannableString s=new SpannableString(p);BreakIterator it=BreakIterator.getWordInstance(locale(book.source));it.setText(p);int start=it.first();for(int end=it.next();end!=BreakIterator.DONE;start=end,end=it.next()){String word=p.substring(start,end);if(!word.codePoints().anyMatch(Character::isLetterOrDigit))continue;s.setSpan(new ClickableSpan(){@Override public void onClick(View v){v.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);wordSheet(book,idx,word);}@Override public void updateDrawState(TextPaint ds){ds.setColor(ink);ds.setUnderlineText(false);}},start,end,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);}return s;}
    private String context(Book b,int i){StringBuilder s=new StringBuilder();for(int n=Math.max(0,i-1);n<=Math.min(b.paragraphs.size()-1,i+1);n++){String p=b.paragraphs.get(n);if(p.length()>2400)p=p.substring(0,2400);s.append(n==i?"[Current] ":"[Nearby] ").append(p).append('\n');}return s.toString();}
    private Ai.Config config(String task){String provider=prefs.getString(task+":provider","OpenAI"),model=prefs.getString(task+":model",Ai.MODELS[0]);String key="";try{key=Ai.decrypt(prefs.getString(task+":key",""));}catch(Exception ignored){}return new Ai.Config(provider,model,key);}
    private String cacheKey(Ai.Config c,Book b,int i,String selected,boolean word){try{String v="v1\n"+c.provider+"\n"+c.model+"\n"+b.source+"\n"+b.target+"\n"+word+"\n"+selected+"\n"+context(b,i);return android.util.Base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(v.getBytes(StandardCharsets.UTF_8)),android.util.Base64.NO_WRAP);}catch(Exception e){throw new IllegalStateException(e);}}
    private String paragraphTranslation(Book b,int i){Ai.Config c=config("paragraph");String value=cache.getString(cacheKey(c,b,i,b.paragraphs.get(i),false),"");if(value.isEmpty()&&b.id.equals(SAMPLE))return EN[i];return value;}
    private void requestParagraph(Book b,int i,TextView view,int token,boolean explicit){Ai.Config c=config("paragraph");if(!c.ready()){String local=paragraphTranslation(b,i);view.setText(local.isEmpty()?"Add your AI key and model in Settings to translate.":local+"\n\nOffline sample translation. Add an AI provider to compare.");return;}String p=b.paragraphs.get(i),key=cacheKey(c,b,i,p,false),cached=cache.getString(key,"");if(!cached.isEmpty()){view.setText(cached);return;}view.setText("Translating with "+c.provider+"…");io.execute(()->{try{if(!explicit&&(token!=generation||!auto))return;String result=cache.getString(key,"");if(result.isEmpty()){result=Ai.translate(c,b.source,b.target,p,context(b,i),false);cache.edit().putString(key,result).apply();}final String answer=result;runOnUiThread(()->{if(token==generation)view.setText(answer);});}catch(Exception e){runOnUiThread(()->{if(token==generation)view.setText("Translation unavailable. "+e.getMessage());});}});}
    private void speak(String value,String lang){if(!ttsReady){toast("Speech engine is not ready.");return;}int status=tts.setLanguage(locale(lang));if(status==TextToSpeech.LANG_MISSING_DATA||status==TextToSpeech.LANG_NOT_SUPPORTED){toast("Install a voice for "+lang+" in Android text-to-speech settings.");return;}tts.setSpeechRate(.85f);tts.speak(value,TextToSpeech.QUEUE_FLUSH,null,"lingua");}
    private void wordSheet(Book b,int i,String word){Dialog dialog=new Dialog(this);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);LinearLayout panel=vertical();panel.setPadding(d(24),d(12),d(24),d(24));panel.setBackground(shape(paper,28));View handle=new View(this);handle.setBackground(shape(line,3));LinearLayout.LayoutParams hp=new LinearLayout.LayoutParams(d(36),d(4));hp.gravity=Gravity.CENTER;panel.addView(handle,hp);gap(panel,12);LinearLayout titleRow=horizontal();weight(titleRow,eyebrow(b.source.toUpperCase(Locale.ROOT)+"  ·  DICTIONARY"));titleRow.addView(iconButton("close","Close",dialog::dismiss));add(panel,titleRow);add(panel,text(word,39,ink,true));gap(panel,10);String def="";if(b.id.equals(SAMPLE))for(String[] pair:DICT)if(pair[0].equals(word)){def=pair[1];break;}Ai.Config c=config("word");String key=cacheKey(c,b,i,word,true);String existing=cache.getString(key,def);final String[] result={existing};TextView definition=text(existing.isEmpty()?"No offline entry. Ask AI for a contextual explanation.":existing,19,ink,false);definition.setLineSpacing(d(3),1.08f);add(panel,definition);gap(panel,16);divider(panel);gap(panel,14);add(panel,eyebrow("IN THIS PASSAGE"));gap(panel,6);TextView passage=text(b.paragraphs.get(i),17,muted,false);passage.setMaxLines(4);passage.setEllipsize(TextUtils.TruncateAt.END);passage.setLineSpacing(d(3),1.12f);add(panel,passage);gap(panel,18);LinearLayout row=horizontal();weight(row,action("Listen",false,()->speak(word,b.source)));row.addView(new View(this),new LinearLayout.LayoutParams(d(8),1));weight(row,action("Explain with AI",false,()->{if(!c.ready()){toast("Configure a word provider in Settings.");return;}definition.setText("Asking "+c.provider+"…");io.execute(()->{try{String answer=cache.getString(key,"");if(answer.isEmpty()){answer=Ai.translate(c,b.source,b.target,word,context(b,i),true);cache.edit().putString(key,answer).apply();}final String a=answer;runOnUiThread(()->{if(dialog.isShowing()){result[0]=a;definition.setText(a);}});}catch(Exception e){runOnUiThread(()->{if(dialog.isShowing())definition.setText("Explanation unavailable. "+e.getMessage());});}});}));add(panel,row);gap(panel,10);add(panel,action("＋  Save to vocabulary",true,()->{if(result[0].isEmpty()){toast("Get a meaning before saving.");return;}saveWord(b,i,word,result[0]);dialog.dismiss();}));ScrollView sc=new ScrollView(this);sc.setVerticalScrollBarEnabled(false);sc.addView(panel);dialog.setContentView(sc);Window w=dialog.getWindow();if(w!=null){w.setBackgroundDrawableResource(android.R.color.transparent);w.setGravity(Gravity.BOTTOM);w.setLayout(-1,-2);}dialog.show();if(w!=null){int height=Math.min(getResources().getDisplayMetrics().heightPixels*8/10,Math.max(d(320),panel.getMeasuredHeight()));panel.measure(View.MeasureSpec.makeMeasureSpec(getResources().getDisplayMetrics().widthPixels,View.MeasureSpec.EXACTLY),View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));height=Math.min(getResources().getDisplayMetrics().heightPixels*8/10,panel.getMeasuredHeight());w.setLayout(-1,height);w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);w.setDimAmount(.32f);}}
    private void saveWord(Book b,int i,String word,String meaning){try{for(int n=0;n<vocab.length();n++){JSONObject j=vocab.getJSONObject(n);if(j.optString("word").equals(word)&&j.optString("source").equals(b.source)&&j.optString("target").equals(b.target)){toast("Already saved");return;}}vocab.put(new JSONObject().put("word",word).put("meaning",meaning).put("source",b.source).put("target",b.target).put("context",b.paragraphs.get(i)));prefs.edit().putString("vocab",vocab.toString()).apply();toast("Saved to vocabulary");}catch(Exception e){toast("Could not save word");}}
    private void showWords(){base(2);LinearLayout col=scroll();add(col,eyebrow("YOUR DICTIONARY"));gap(col,5);add(col,heading("Words"));add(col,text(vocab.length()+" saved words",15,muted,false));gap(col,20);if(vocab.length()==0){LinearLayout empty=vertical();empty.setGravity(Gravity.CENTER);empty.setPadding(d(24),d(34),d(24),d(28));empty.setBackground(shape(paper,24));empty.addView(new Glyph("words",accent),new LinearLayout.LayoutParams(d(38),d(38)));gap(empty,14);TextView title=text("Make words your own",21,ink,true);title.setGravity(Gravity.CENTER);add(empty,title);gap(empty,8);TextView hint=text("Tap a word as you read and save its meaning here.",15,muted,false);hint.setGravity(Gravity.CENTER);add(empty,hint);gap(empty,20);add(empty,action("Start reading",true,this::openReader));add(col,empty);}for(int i=vocab.length()-1;i>=0;i--){final int index=i;JSONObject j=vocab.optJSONObject(i);if(j==null)continue;LinearLayout p=vertical();p.setBackground(shape(paper,18));p.setPadding(d(18),d(14),d(18),d(14));add(p,text(j.optString("word"),27,ink,true));add(p,text(j.optString("meaning"),16,ink,false));gap(p,7);add(p,text(j.optString("context"),14,muted,false));gap(p,8);LinearLayout r=horizontal();r.addView(action("Listen",false,()->speak(j.optString("word"),j.optString("source"))));r.addView(new View(this),new LinearLayout.LayoutParams(d(8),1));r.addView(action("Remove",false,()->alert().setMessage("Remove this saved word?").setNegativeButton("Cancel",null).setPositiveButton("Remove",(a,b)->{vocab.remove(index);prefs.edit().putString("vocab",vocab.toString()).apply();showWords();}).show()));add(p,r);add(col,p);gap(col,10);}}
    private void showSettings(){base(3);LinearLayout col=scroll();add(col,eyebrow("PREFERENCES"));gap(col,5);add(col,heading("Settings"));gap(col,18);add(col,text("Appearance",19,ink,true));gap(col,8);LinearLayout modes=horizontal();for(String mode:new String[]{"system","light","dark"}){weight(modes,action(mode.substring(0,1).toUpperCase()+mode.substring(1),prefs.getString("theme","system").equals(mode),()->{prefs.edit().putString("theme",mode).apply();colors();showSettings();}));if(!mode.equals("dark"))modes.addView(new View(this),new LinearLayout.LayoutParams(d(6),1));}add(col,modes);gap(col,24);add(col,text("Translation providers",22,ink,true));add(col,text("Choose a model separately for paragraph translation and word explanations. Your own API key is required; provider charges may apply.",14,muted,false));gap(col,15);providerForm(col,"paragraph","Paragraph translation");gap(col,14);providerForm(col,"word","Word explanations");gap(col,18);add(col,action("Clear cached AI translations",false,()->alert().setMessage("Remove cached AI results? Saved vocabulary and books will be kept.").setNegativeButton("Cancel",null).setPositiveButton("Clear",(a,b)->{cache.edit().clear().apply();toast("Cache cleared");}).show()));gap(col,14);add(col,text("Privacy: text and neighboring paragraphs are sent directly to your selected provider only when you request AI or enable Auto AI. Keys are encrypted using Android Keystore. Offline sample text and saved words require no AI account.",13,muted,false));gap(col,14);add(col,text("Lingua · Design preview",12,muted,false));}
    private EditText field(String hint,String value){EditText e=new EditText(this);e.setTextColor(ink);e.setHintTextColor(muted);e.setTextSize(15);e.setSingleLine(true);e.setHint(hint);e.setText(value);e.setPadding(d(12),d(10),d(12),d(10));e.setBackground(shape(bg,12));return e;}
    private void providerForm(LinearLayout col,String task,String title){LinearLayout p=vertical();p.setBackground(shape(paper,20));p.setPadding(d(16),d(16),d(16),d(16));add(p,text(title,18,ink,true));gap(p,8);Ai.Config old=config(task);Spinner sp=new Spinner(this);ArrayAdapter<String> adapter=new ArrayAdapter<String>(this,android.R.layout.simple_spinner_item,Ai.PROVIDERS){@Override public View getView(int position,View convert,android.view.ViewGroup parent){TextView t=text(getItem(position),16,ink,true);t.setPadding(d(6),d(12),d(6),d(12));return t;}@Override public View getDropDownView(int position,View convert,android.view.ViewGroup parent){TextView t=text(getItem(position),16,ink,false);t.setBackgroundColor(paper);t.setPadding(d(14),d(14),d(14),d(14));return t;}};sp.setAdapter(adapter);int selected=Math.max(0,Arrays.asList(Ai.PROVIDERS).indexOf(old.provider));sp.setSelection(selected);add(p,sp);EditText model=field("Model ID",old.model);add(p,model);gap(p,8);EditText key=field("Provider API key",old.key);key.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);add(p,key);final int[] previous={selected};sp.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener(){public void onNothingSelected(android.widget.AdapterView<?> a){}public void onItemSelected(android.widget.AdapterView<?> a,View v,int pos,long id){if(pos!=previous[0]){model.setText(Ai.MODELS[pos]);key.setText("");previous[0]=pos;}}});gap(p,10);add(p,action("Save provider",true,()->{try{String k=key.getText().toString().trim();prefs.edit().putString(task+":provider",Ai.PROVIDERS[sp.getSelectedItemPosition()]).putString(task+":model",model.getText().toString().trim()).putString(task+":key",Ai.encrypt(k)).apply();toast("Provider settings saved");}catch(Exception e){toast("Could not encrypt provider key");}}));add(col,p);}
    private static String read(InputStream in,int limit)throws IOException{ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] a=new byte[8192];int n;while((n=in.read(a))!=-1){if(b.size()+n>limit)throw new IOException("Text file is too large for this prototype");b.write(a,0,n);}return b.toString("UTF-8");}
    @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(req!=IMPORT||result!=RESULT_OK||data==null||data.getData()==null)return;android.net.Uri uri=data.getData();String title="Imported text";try(android.database.Cursor cursor=getContentResolver().query(uri,null,null,null,null)){if(cursor!=null&&cursor.moveToFirst()){int i=cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);if(i>=0)title=cursor.getString(i).replaceFirst("(?i)\\.txt$","");}}catch(Exception ignored){}final String fileTitle=title;io.execute(()->{try(InputStream in=getContentResolver().openInputStream(uri)){if(in==null)throw new IOException("Cannot open file");String content=read(in,2_000_000).replace("\uFEFF","").trim();if(content.isEmpty())throw new IOException("File is empty");runOnUiThread(()->importDialog(fileTitle,content));}catch(Exception e){runOnUiThread(()->toast(e.getMessage()));}});}
    private void importDialog(String title,String content){LinearLayout form=vertical();form.setPadding(d(20),0,d(20),d(10));EditText name=field("Book title",title),source=field("Source language (name or BCP-47 tag)","Thai"),target=field("Translation language","English");add(form,name);gap(form,8);add(form,source);gap(form,8);add(form,target);alert().setTitle("Add to your library").setView(form).setNegativeButton("Cancel",null).setPositiveButton("Import",(a,b)->{String n=name.getText().toString().trim(),s=source.getText().toString().trim(),t=target.getText().toString().trim();if(n.isEmpty()||s.isEmpty()||t.isEmpty()){toast("All fields are required");return;}ArrayList<String> p=new ArrayList<>();for(String chunk:content.split("\\r?\\n+")){String z=chunk.trim();if(!z.isEmpty())splitParagraph(p,z,locale(s));}if(p.isEmpty()){toast("No text found");return;}Book book=new Book(UUID.randomUUID().toString(),n,s,t,p);try{saveBook(book);books.add(book);showLibrary();}catch(Exception e){toast("Could not save book");}}).show();}
    private void splitParagraph(ArrayList<String> out,String value,Locale loc){
        if(value.length()<=1800){out.add(value);return;}
        BreakIterator it=BreakIterator.getWordInstance(loc);it.setText(value);int start=0;
        while(start<value.length()){int end=Math.min(start+1800,value.length());if(end<value.length()){int boundary=it.preceding(end+1);if(boundary>start)end=boundary;else {BreakIterator chars=BreakIterator.getCharacterInstance(loc);chars.setText(value);end=chars.following(start);if(end==BreakIterator.DONE)end=value.length();}}String part=value.substring(start,end).trim();if(!part.isEmpty())out.add(part);start=end;}
    }
    private void toast(String s){Toast.makeText(this,s==null?"Something went wrong":s,Toast.LENGTH_SHORT).show();}
}
