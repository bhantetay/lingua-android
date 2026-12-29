package org.lingua.reader;

import android.app.*;
import org.lingua.reader.BookDraft.ChapterDraft;
import com.google.android.gms.auth.api.identity.AuthorizationRequest;
import com.google.android.gms.auth.api.identity.Identity;
import android.content.*;
import android.content.res.Configuration;
import android.graphics.Color;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Shader;
import android.graphics.drawable.BitmapDrawable;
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
import androidx.recyclerview.widget.RecyclerView;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.coordinatorlayout.widget.CoordinatorLayout;
import androidx.core.widget.NestedScrollView;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import org.json.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import java.util.concurrent.*;

public class MainActivity extends Activity {
    private static final int IMPORT=11, PAGE=3;
    private static final String[][] DICT={{"จะ","will; going to"},{"ทุก","every"},{"เช้า","morning; early"},{"ฉัน","I"},{"ตื่น","wake up"},{"เดิน","walk"},{"สวน","garden"},{"อากาศ","air; weather"},{"เย็น","cool"},{"สบาย","comfortable"},{"นก","bird"},{"ร้อง","sing; cry"},{"บ้าน","home"},{"ดื่ม","drink"},{"น้ำ","water"},{"แก้ว","glass"},{"อ่าน","read"},{"หนังสือ","book"},{"วันนี้","today"},{"ภาษาไทย","Thai language"},{"คำศัพท์","vocabulary"},{"ความหมาย","meaning"},{"เรียน","learn"},{"ทบทวน","review"},{"วัน","day"},{"ทุกวัน","every day"},{"มั่นใจ","confident"},{"เดินเล่น","take a walk"},{"หน้าต่าง","window"},{"เรื่องสั้น","short story"},{"อยาก","want"},{"เข้าใจ","understand"},{"เลือก","choose"},{"ใหม่","new"},{"กลับ","return"},{"พบ","find; encounter"},{"จด","write down"},{"ทีละนิด","a little at a time"}};
    private final ExecutorService deviceIo=Executors.newSingleThreadExecutor();
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private android.content.SharedPreferences prefs, cache;
    private final ArrayList<Book> books=new ArrayList<>();
    private JSONArray vocab=new JSONArray();
    private Book current;
    private static final int READ_SHELF=8;
    private String readQuery="";
    private int page=0, screen=0; private volatile int generation=0;
    private boolean parallel=true, ttsReady=false; private volatile boolean auto=false;
    private float readerSize=Design.THAI;
    private int bg, paper, ink, muted, accent, tint, line;
    private LinearLayout root, body;
    private int lastRenderedTab=-1, lastRenderedPage=-1; private String lastRenderedBook="";
    private TextToSpeech tts,primarySpeech,alternateSpeech;
    private boolean alternateReady;
    private String speechStyle="";
    private void releaseVoices(){
        if(primarySpeech!=null){primarySpeech.stop();primarySpeech.shutdown();}
        if(alternateSpeech!=null){alternateSpeech.stop();alternateSpeech.shutdown();}
        alternateSpeech=null;alternateReady=false;
    }
    private void optionalEngine(){
        if(alternateSpeech!=null||primarySpeech==null||primarySpeech.getEngines().stream().noneMatch(e->VoiceStyle.ENGINE.equals(e.name)))return;
        int revision=engineRevision;
        alternateSpeech=new TextToSpeech(this,status->{
            if(revision==engineRevision&&!isDestroyed())alternateReady=status==TextToSpeech.SUCCESS;
        },VoiceStyle.ENGINE);
        speechListener(alternateSpeech);
    }
    private boolean alternateAvailable(Locale lang){
        return alternateReady&&alternateSpeech!=null&&alternateSpeech.isLanguageAvailable(lang)>=0;
    }
    private int selectVoice(String language){
        Locale lang=locale(language);String key="settings:voice:"+lang.getLanguage();
        String voice=prefs.getString(key,"");
        if(voice.isEmpty()&&primarySpeech.isLanguageAvailable(lang)<0&&alternateAvailable(lang))voice=VoiceStyle.FEMALE;
        boolean extra=VoiceStyle.variant(voice);
        if(extra&&!alternateAvailable(lang))return TextToSpeech.LANG_MISSING_DATA;
        TextToSpeech next=extra?alternateSpeech:primarySpeech;
        if(next!=tts){tts.stop();tts=next;}
        speechStyle=extra?voice:"";
        return tts.setLanguage(lang);
    }

    private static final class Book {
        String id,title,source,target,author="",cover=""; ArrayList<String> paragraphs; ArrayList<String> originals=new ArrayList<>(),translations=new ArrayList<>(),chapterTitles=new ArrayList<>(); ArrayList<Integer> chapterStarts=new ArrayList<>();
        Book(String id,String title,String source,String target,List<String> p){this.id=id;this.title=title;this.source=source;this.target=target;paragraphs=new ArrayList<>(p);}
        JSONObject json() throws JSONException {return new JSONObject().put("id",id).put("title",title).put("source",source).put("target",target).put("paragraphs",new JSONArray(paragraphs)).put("author",author).put("cover",cover).put("translations",new JSONArray(translations)).put("chapterTitles",new JSONArray(chapterTitles)).put("chapterStarts",new JSONArray(chapterStarts)).put("originals",new JSONArray(originals));}
        static Book read(JSONObject j)throws JSONException{JSONArray a=j.getJSONArray("paragraphs");ArrayList<String> p=new ArrayList<>();for(int i=0;i<a.length();i++)p.add(a.getString(i));Book b=new Book(j.getString("id"),j.getString("title"),j.getString("source"),j.getString("target"),p);b.author=j.optString("author");b.cover=j.optString("cover");JSONArray raw=j.optJSONArray("originals");if(raw!=null)for(int i=0;i<Math.min(raw.length(),600);i++)b.originals.add(raw.optString(i));JSONArray tr=j.optJSONArray("translations"),ct=j.optJSONArray("chapterTitles"),cs=j.optJSONArray("chapterStarts");if(tr!=null)for(int i=0;i<tr.length();i++)b.translations.add(tr.optString(i));if(ct!=null&&cs!=null)for(int i=0;i<Math.min(ct.length(),cs.length());i++){b.chapterTitles.add(ct.optString(i));b.chapterStarts.add(cs.optInt(i));}return b;}
    }
    @Override public void onCreate(Bundle b){super.onCreate(b);if(b!=null){libraryOrigin=b.getString("libraryOrigin","");
            browseFolders=b.getBoolean("browseFolders");searchingLibrary=b.getBoolean("searchingLibrary");
            pictureTarget=b.getString("pictureTarget","");cameraName=b.getString("cameraName","");}localDictionaries=new LocalDictionaries(this);prefs=getSharedPreferences("lingua",MODE_PRIVATE);cache=getSharedPreferences("translations",MODE_PRIVATE);final android.content.SharedPreferences policyPrefs=prefs;Ai.freeOnly=()->policyPrefs.getBoolean("ai:freeOnly",false);migrateReaderPalette();parallel=prefs.getBoolean("parallel",true);readerSize=prefs.getFloat("size",Design.THAI);load();colors();installDiagnostics(prefs);initSpeech();int restore=b==null?(prefs.getBoolean("settings:resume",false)?1:0):b.getInt("lingua:screen",0);if(b!=null){
            readQuery=b.getString("lingua:readQuery",readQuery);
            shelfLanguage=b.getString("lingua:shelfLanguage",shelfLanguage);
            shelfAuthor=b.getString("lingua:shelfAuthor",shelfAuthor);
            libraryQuery=b.getString("lingua:libraryQuery",libraryQuery);
            libraryFolder=b.getString("lingua:libraryFolder",libraryFolder);
            searchingBooks=b.getBoolean("lingua:searchingBooks",searchingBooks);
            showAllFolders=b.getBoolean("lingua:showAllFolders",showAllFolders);
            readSection=b.getInt("lingua:readSection",readSection);
            shelfStatus=b.getInt("lingua:shelfStatus",shelfStatus);
        }if(restore==4&&b!=null){
            base(4);restoreDraft(true,b.getInt("draftChapter",-1),b.getBoolean("draftTranslation"));
        }else if(restore==LETTERS&&b!=null){dictionaryTab=2;alphabet=new AlphabetStudy();alphabet.restore(b);}else if(restore==1&&current!=null&&current.id.equals(prefs.getString("last",""))){
            readBook(current);
            if(b!=null&&b.containsKey("reader:at")){
                int at=b.getInt("reader:at");
                if(at>=0&&at<current.paragraphs.size()){
                    immersive=b.getBoolean("reader:focus");
                    if(immersive||page!=at/PAGE){pendingParagraph=at;openReader();}
                    restoreAnchor(new ReaderAnchor(at,b.getInt("reader:offset"),b.getInt("reader:delta")),true);
                }
            }
        }else if(restore==READ_SHELF)showReadShelf();else if(restore==2||restore==6){
            dictionaryTab=b.getInt("dictionaryTab",1);cardsOpen=b.getBoolean("cardsOpen");lookupQuery=b.getString("lookupQuery","");
            collectionFilter=b.getString("collectionFilter","");researchFilter=b.getString("researchFilter","");
            usageFilter=b.getString("usageFilter","");entryFilter=b.getString("entryFilter","");
            savedPart=b.getString("savedPart","");dateFrom=b.getString("dateFrom","");dateTo=b.getString("dateTo","");
            savedBook=b.getString("savedBook","");savedLanguage=b.getString("savedLanguage","");alphabetical=b.getBoolean("alphabetical");
            wordQuery=b.getString("lingua:query","");wordFilter=b.getString("lingua:filter","All");if(restore==6)restorePractice();else showWords();}else if(restore==3){settingsQuery=b.getString("settingsQuery","");fromSettingsSearch=b.getBoolean("settingsResult");settingsPage(b.getInt("settingsPage",0));}else showLibrary();loadReadings();reloadSegmentationLexicon();if(b!=null)restoreImageSearch(b);receivePicture(getIntent());}
    @Override protected void onSaveInstanceState(Bundle state){state.putString("libraryOrigin",libraryOrigin);state.putBoolean("browseFolders",browseFolders);state.putBoolean("searchingLibrary",searchingLibrary);state.putString("pictureTarget",pictureTarget);state.putString("cameraName",cameraName);state.putInt("settingsPage",section);if(screen==3||returnAppearance){state.putString("settingsQuery",settingsQuery);state.putBoolean("settingsResult",fromSettingsSearch);}state.putInt("lingua:screen",returnAppearance?3:screen);
        if(screen==1){
            ReaderAnchor anchor=pendingReflowAnchor!=null?pendingReflowAnchor:captureAnchor();
            if(anchor!=null){
                state.putInt("reader:at",anchor.index);state.putInt("reader:offset",anchor.offset);
                state.putInt("reader:delta",anchor.delta);state.putBoolean("reader:focus",immersive);
            }
        }
        state.putString("lingua:readQuery",readQuery);
        state.putString("lingua:shelfLanguage",shelfLanguage);
        state.putString("lingua:shelfAuthor",shelfAuthor);
        state.putString("lingua:libraryQuery",libraryQuery);
        state.putString("lingua:libraryFolder",libraryFolder);
        state.putBoolean("lingua:searchingBooks",searchingBooks);
        state.putBoolean("lingua:showAllFolders",showAllFolders);
        state.putInt("lingua:readSection",readSection);
        state.putInt("lingua:shelfStatus",shelfStatus);
        state.putString("lingua:query",wordQuery);state.putString("lingua:filter",wordFilter);state.putInt("dictionaryTab",dictionaryTab);state.putBoolean("cardsOpen",cardsOpen);state.putString("lookupQuery",lookupQuery);
        state.putString("collectionFilter",collectionFilter);state.putString("researchFilter",researchFilter);
        state.putString("usageFilter",usageFilter);state.putString("entryFilter",entryFilter);
        state.putString("savedPart",savedPart);state.putString("dateFrom",dateFrom);state.putString("dateTo",dateTo);
        state.putString("savedBook",savedBook);state.putString("savedLanguage",savedLanguage);state.putBoolean("alphabetical",alphabetical);
        if(googleSheet!=null&&googleSheet.isShowing()){
            state.putString("googleSense",googleSense);
            state.putString("googleTerms",googleTerms.getText().toString());
        }
        if(screen==LETTERS&&alphabet!=null)alphabet.save(state);
        if(screen==4&&draft!=null){
            state.putInt("draftChapter",draft.chapters.indexOf(pendingChapter));
            state.putBoolean("draftTranslation",pendingTranslation);
            flushDraft();
        }
        super.onSaveInstanceState(state);}
    @Override public void onDestroy(){releasePlayback();flushDraft();audioPlaying=false;audioGeneration++;utterance="";stopTicks();clearSlices();if(prefs!=null)prefs.unregisterOnSharedPreferenceChangeListener(pilotListener);pitchIo.shutdownNow();pictureIo.shutdownNow();mainHandler.removeCallbacksAndMessages(null);statusIo.shutdownNow();syncIo.shutdownNow();deviceIo.shutdownNow();paragraphIo.shutdownNow();dictionaryIo.shutdownNow();io.shutdownNow();releaseVoices();super.onDestroy();}
    private void colors(){
        bg=Design.DARK_BG;paper=Design.DARK_SURFACE;
        ink=Design.DARK_INK;muted=Design.DARK_MUTED;
        accent=Design.DARK_ACCENT;tint=Design.DARK_TINT;line=Design.DARK_LINE;
    }

    private int hex(String s){return Color.parseColor(s);} private int d(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
    private GradientDrawable shape(int fill,int r){GradientDrawable g=new GradientDrawable();g.setColor(fill);g.setCornerRadius(d(r));return g;}
    private LinearLayout vertical(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.VERTICAL);return l;}
    private LinearLayout horizontal(){LinearLayout l=new LinearLayout(this);l.setOrientation(LinearLayout.HORIZONTAL);l.setGravity(Gravity.CENTER_VERTICAL);return l;}
    private EditorialType editorialType;
    private EditorialType type(){if(editorialType==null)editorialType=new EditorialType(this);return editorialType;}
    private TextView text(String s,float size,int color,boolean bold){
        TextView v=new TextView(this);v.setText(s);v.setTextSize(size);v.setTextColor(color);
        v.setTypeface(type().ui(s,bold));
        v.setIncludeFontPadding(s.codePoints().anyMatch(cp->cp>=0x300));if(Build.VERSION.SDK_INT>=28)v.setFallbackLineSpacing(true);v.setLineSpacing(0,1.08f);return v;
    }
    private TextView heading(String s){TextView v=text(s,Design.TITLE,ink,false);if(!EditorialType.hasThai(s))v.setLetterSpacing(-.025f);if(Build.VERSION.SDK_INT>=28)v.setAccessibilityHeading(true);return v;}
    private TextView sectionTitle(String s){TextView v=text(s,Design.SECTION,ink,true);if(!EditorialType.hasThai(s))v.setLetterSpacing(-.01f);if(Build.VERSION.SDK_INT>=28)v.setAccessibilityHeading(true);return v;}
    private TextView eyebrow(String s){TextView v=text(s,Design.LABEL,muted,true);if(!EditorialType.hasThai(s))v.setLetterSpacing(.005f);return v;}
    private void touch(View v,int fill,int radius,Runnable run){
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x24FFFFFF),shape(fill,radius),shape(Color.WHITE,radius)));
        v.setClickable(true);v.setFocusable(true);v.setOnClickListener(w->{if(w.isEnabled())run.run();});
    }
    private void stripTab(TextView v,boolean selected){
        v.setSelected(selected);v.setTextColor(selected?ink:muted);
        if(v.getParent() instanceof SharedMotion.Tabs tabs)tabs.invalidate();
        v.setTypeface(type().ui(v.getText(),selected));
        v.setMinHeight(d(Design.TOUCH));
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x18FFFFFF),
            shape(Color.TRANSPARENT,0),shape(Color.WHITE,Design.RADIUS)));
    }
    private LinearLayout tabStrip(){return new SharedMotion.Tabs(this,accent,-1);}
    private void styleTab(TextView v,boolean selected){
        if(v.getParent() instanceof SharedMotion.Tabs){stripTab(v,selected);return;}
        v.setTextColor(selected?ink:muted);v.setTypeface(type().ui(v.getText(),selected));
        GradientDrawable base=shape(Color.TRANSPARENT,0);GradientDrawable rule=shape(selected?accent:Color.TRANSPARENT,0);
        android.graphics.drawable.LayerDrawable layers=new android.graphics.drawable.LayerDrawable(new android.graphics.drawable.Drawable[]{base,rule});
        layers.setLayerHeight(1,d(2));layers.setLayerGravity(1,Gravity.BOTTOM);layers.setLayerInset(1,d(9),0,d(9),0);
        v.setBackground(new RippleDrawable(ColorStateList.valueOf(0x18FFFFFF),layers,shape(Color.WHITE,4)));v.setSelected(selected);
    }
    private int buttonForeground(){double lum=Color.luminance(accent);return lum>.179?Color.BLACK:Color.WHITE;}
    private TextView action(String s,boolean primary,Runnable run){
        TextView v=text(s,Design.BODY,primary?buttonForeground():accent,true);v.setGravity(Gravity.CENTER);
        v.setPadding(d(12),d(6),d(12),d(6));v.setMinHeight(d(Design.TOUCH));touch(v,primary?accent:Color.TRANSPARENT,Design.RADIUS,run);return v;
    }
    private TextView link(String label,Runnable run){TextView v=text(label,Design.LABEL,accent,false);v.setGravity(Gravity.CENTER);v.setMinWidth(d(Design.TOUCH));v.setPadding(d(Design.X2),0,d(Design.X2),0);v.setMinHeight(d(Design.TOUCH));touch(v,Color.TRANSPARENT,Design.RADIUS,run);return v;}
    private AlertDialog.Builder alert(){return new AlertDialog.Builder(this,R.style.LinguaDialogDark);}
    private LinearLayout group(){LinearLayout g=vertical();g.setBackgroundColor(Color.TRANSPARENT);g.setPadding(0,0,0,0);return g;}
    private void groupTitle(LinearLayout col,String label){TextView h=sectionTitle(label);add(col,h);gap(col,Design.X2);}
    private TextView groupRow(LinearLayout col,String label,String detail,Runnable click){
        LinearLayout row=horizontal();row.setMinimumHeight(d(Design.ROW));row.setPadding(0,d(8),0,d(8));
        TextView name=text(label,Design.BODY,ink,false);
        TextView value=detail.isEmpty()?null:text(detail,Design.LABEL,muted,false);
        android.content.res.Configuration config=getResources().getConfiguration();
        if(value!=null&&(config.fontScale>1.15f||config.screenWidthDp<360||detail.length()>20)){
            LinearLayout labels=vertical();add(labels,name);gap(labels,3);add(labels,value);weight(row,labels);
        }else{
            weight(row,name);
            if(value!=null){space(row,Design.X2);value.setMaxWidth(d(144));row.addView(value);}
        }
        space(row,Design.X2);row.addView(new Glyph("next",muted),d(16),d(16));
        touch(row,Color.TRANSPARENT,Design.RADIUS,click);add(col,row);return value;
    }
    private void topTitle(LinearLayout col,String title,String backLabel,Runnable back){LinearLayout top=horizontal();top.addView(iconButton("back",backLabel,back));space(top,Design.X2);weight(top,heading(title));add(col,top);gap(col,Design.X4);}

    private void space(LinearLayout r,int width){r.addView(new View(this),new LinearLayout.LayoutParams(d(width),1));}
    private void flexible(LinearLayout r){r.addView(new View(this),new LinearLayout.LayoutParams(0,1,1));}
    private final class Glyph extends View implements InkSampler.Icon {
        public int shapeId(){return kind.hashCode();}
        String kind;int color;private android.graphics.drawable.Drawable vector;
        Glyph(String k,int c){super(MainActivity.this);color=c;setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);setKind(k);}
        void setKind(String k){kind=k;String asset;switch(k){case "book":asset="book_open";break;case "words":asset="bookmark";break;case "back":asset="chevron_left";break;case "next":asset="chevron_right";break;case "audio":asset="volume_2";break;case "close":asset="x";break;case "more":asset="ellipsis";break;default:asset=k.replace('-','_');}vector=getDrawable(iconResource(asset)).mutate();invalidate();}
        private int iconResource(String asset){
            switch(asset){
                case "research_spark":return R.drawable.research_spark;
                case "maximize":return R.drawable.lucide_maximize;
                case "minimize":return R.drawable.lucide_minimize;
                case "feather":return R.drawable.lucide_feather;
                case "info":return R.drawable.lucide_info;
                case "library":return R.drawable.lucide_library;
                case "book_open":return R.drawable.lucide_book_open;
                case "bookmark":return R.drawable.lucide_bookmark;
                case "settings":return R.drawable.lucide_settings;
                case "chevron_left":return R.drawable.lucide_chevron_left;
                case "chevron_right":return R.drawable.lucide_chevron_right;
                case "image":return R.drawable.lucide_image;
                case "camera":return R.drawable.lucide_camera;
                case "plus":return R.drawable.lucide_plus;
                case "volume_2":return R.drawable.lucide_volume_2;
                case "x":return R.drawable.lucide_x;
                case "ellipsis":return R.drawable.lucide_ellipsis;
                case "search":return R.drawable.lucide_search;
                case "check":return R.drawable.lucide_check;
                case "play":return R.drawable.lucide_play;
                case "pause":return R.drawable.lucide_pause;
                case "skip_back":return R.drawable.lucide_skip_back;
                case "skip_forward":return R.drawable.lucide_skip_forward;
                case "repeat":return R.drawable.lucide_repeat;
                case "languages":return R.drawable.lucide_languages;
                case "sliders_horizontal":return R.drawable.lucide_sliders_horizontal;
                case "headphones":return R.drawable.lucide_headphones;
                case "download":return R.drawable.lucide_download;
                case "pencil":return R.drawable.lucide_pencil;
                case "trash_2":return R.drawable.lucide_trash_2;
                case "history":return R.drawable.lucide_history;
                case "clipboard_paste":return R.drawable.lucide_clipboard_paste;
                case "file_text":return R.drawable.lucide_file_text;
                case "file_up":return R.drawable.lucide_file_up;
                case "table_2":return R.drawable.lucide_table_2;
                case "copy":return R.drawable.lucide_copy;
                case "share_2":return R.drawable.lucide_share_2;
                case "folders":return R.drawable.lucide_folders;
                case "undo_2":return R.drawable.lucide_undo_2;
                case "list_checks":return R.drawable.lucide_list_checks;
                case "circle_check":return R.drawable.lucide_circle_check;
                case "circle_dashed":return R.drawable.lucide_circle_dashed;
                case "circle_dot":return R.drawable.lucide_circle_dot;
                case "clock":return R.drawable.lucide_clock;
                case "arrow_up_down":return R.drawable.lucide_arrow_up_down;
                case "hard_drive":return R.drawable.lucide_hard_drive;
                case "rotate_ccw":return R.drawable.lucide_rotate_ccw;
                case "book_marked":return R.drawable.lucide_book_marked;
                case "folder_input":return R.drawable.lucide_folder_input;
                case "files":return R.drawable.lucide_files;
                case "archive":return R.drawable.lucide_archive;
                case "list_filter":return R.drawable.lucide_list_filter;
                case "notebook_pen":return R.drawable.lucide_notebook_pen;
                default:return R.drawable.lucide_chevron_right;
            }
        }
        @Override protected void onDraw(Canvas c){super.onDraw(c);if(vector==null)return;int size=Math.min(getWidth(),getHeight());int left=(getWidth()-size)/2,top=(getHeight()-size)/2;vector.setBounds(left,top,left+size,top+size);vector.setTint(color);vector.draw(c);}
    }
    private LinearLayout iconButton(String kind,String label,Runnable run){LinearLayout box=horizontal();box.setGravity(Gravity.CENTER);box.setMinimumWidth(d(Design.TOUCH));box.setMinimumHeight(d(Design.TOUCH));box.addView(new Glyph(kind,screen==1?accent:ink),new LinearLayout.LayoutParams(d(20),d(20)));box.setContentDescription(label);touch(box,Color.TRANSPARENT,Design.RADIUS,run);return box;}
    private void progressLine(LinearLayout parent,int value,int max){ProgressBar p=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);p.setMax(Math.max(1,max));p.setProgress(value);p.setProgressTintList(ColorStateList.valueOf(accent));p.setProgressBackgroundTintList(ColorStateList.valueOf(line));parent.addView(p,new LinearLayout.LayoutParams(-1,d(3)));}
    private int pageCount(Book b){return Math.max(1,(b.paragraphs.size()+PAGE-1)/PAGE);}
    private void importText(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("text/plain");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,IMPORT);}
    private void readBook(Book b){if(screen==0)libraryOrigin=b.id;else if(screen==READ_SHELF)libraryOrigin="";immersive=false;prefs.edit().putLong("opened:"+b.id,System.currentTimeMillis()).apply();current=b;page=Math.max(0,Math.min(pageCount(b)-1,prefs.getInt("page:"+b.id,0)));pendingParagraph=Math.max(0,Math.min(b.paragraphs.size()-1,prefs.getInt("paragraph:"+b.id,page*PAGE)));position();openReader();prepareReaderVoice();}
    // Keep a separate small copy so full-size grid artwork cannot evict the list preview.
    private static android.util.LruCache<String,Bitmap> bitmapCache(int kib){
        return new android.util.LruCache<String,Bitmap>(kib){
            protected int sizeOf(String key,Bitmap image){return 1+image.getAllocationByteCount()/1024;}
        };
    }
    private final android.util.LruCache<String,Bitmap> covers=bitmapCache(6144),jacketPreviews=bitmapCache(2048);
    private static Bitmap fitArt(Bitmap source,int side){
        int w=source.getWidth(),h=source.getHeight();
        int longest=Math.max(w,h);
        if(longest<=side)return source;
        return Bitmap.createScaledBitmap(source,Math.max(1,w*side/longest),Math.max(1,h*side/longest),true);
    }
    private void cacheJacket(String name,Bitmap image,boolean large){
        if(large)covers.put(name,image);
        if(large||jacketPreviews.get(name)==null)jacketPreviews.put(name,fitArt(image,192));
    }
    private View cover(Book b,boolean large){
        BookJacket frame=new BookJacket(this,b.id);
        frame.setBackground(shape(paper,3));
        String name=b.cover;
        if(name.isEmpty()){
            frame.addView(new ShelfCover(this,b.id),-1,-1);
            return frame;
        }
        ImageView image=new ImageView(this);image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        frame.addView(image,-1,-1);
        Bitmap cached=covers.get(name);
        if(cached==null)cached=jacketPreviews.get(name);
        if(cached!=null)image.setImageBitmap(cached);
        if(cached==null||large&&covers.get(name)==null)pictureIo.execute(()->{
            Bitmap found=covers.get(name);
            if(found==null)found=smallCover(name,large);
            if(found!=null)cacheJacket(name,found,large);
            Bitmap ready=found;
            runOnUiThread(()->{
                if(isDestroyed()||!name.equals(b.cover))return;
                if(ready!=null)image.setImageBitmap(ready);
                else if(image.getDrawable()==null)frame.addView(new ShelfCover(this,b.id),-1,-1);
            });
        });
        return frame;
    }
    private void replaceJacket(Book book){
        View old=root.findViewWithTag(book);
        if(old==null||!(old.getParent() instanceof ViewGroup parent)){showLibrary();return;}
        View next=cover(book,true);next.setTag(book);old.setTag(null);
        parent.addView(next,parent.indexOfChild(old)+1,old.getLayoutParams());
        if(!motion()){parent.removeView(old);return;}
        next.setAlpha(0f);
        next.animate().alpha(1f).setDuration(240).setInterpolator(SharedMotion.EASE)
            .withEndAction(()->parent.removeView(old)).start();
    }

    private View clearableSearch(EditText input){
        LinearLayout row=horizontal();
        weight(row,input);
        View clear=iconButton("close",ui("Clear search"),()->{input.setText("");input.requestFocus();});
        clear.setVisibility(input.length()==0?View.GONE:View.VISIBLE);
        watchField(input,value->clear.setVisibility(value.isEmpty()?View.GONE:View.VISIBLE));
        row.addView(clear);
        return row;
    }
    private EditText shelfSearch(String hint,String query){
        EditText search=field(hint,query);
        android.graphics.drawable.Drawable icon=getDrawable(R.drawable.lucide_search).mutate();
        icon.setTint(muted);
        icon.setBounds(0,0,d(18),d(18));
        search.setCompoundDrawablesRelative(icon,null,null,null);
        search.setCompoundDrawablePadding(d(10));
        return search;
    }

    private TextView bookTitle(Book book,int size){
        TextView title=text(book.title,size,ink,false);
        if(book.title.codePoints().allMatch(cp->!Character.isLetter(cp)||Character.UnicodeScript.of(cp)==Character.UnicodeScript.LATIN))
            title.setTypeface(type().face("latin_serif",400));
        title.setMaxLines(3);
        title.setEllipsize(TextUtils.TruncateAt.END);
        return title;
    }

    private String remainingTime(Book book){
        if(bookState(book)==3)return "Finished";
        int minutes=LibraryShelf.minutes(book.paragraphs,bookAnchor(book),book.source);
        return "About "+(minutes<60?minutes+" min":minutes/60+" hr"+(minutes%60<5?"":" "+minutes%60+" min"))+" left";
    }
    private void tintFeature(LinearLayout panel,CoverPalette.Art art){
        if(art==null)return;
        int sky=androidx.core.graphics.ColorUtils.blendARGB(bg,art.sky,.30f);
        int base=androidx.core.graphics.ColorUtils.blendARGB(bg,art.middle,.16f);
        GradientDrawable backdrop=new GradientDrawable(GradientDrawable.Orientation.TL_BR,new int[]{sky,base,bg});
        backdrop.setCornerRadius(d(Design.RADIUS));fadeSurface(panel,backdrop);
    }
    private View featuredBook(Book book){
        LinearLayout panel=vertical(),row=horizontal(),meta=vertical();
        panel.setBackgroundColor(bg);
        panel.setPadding(d(14),d(16),d(14),d(6));
        tintFeature(panel,jacketArt(book,art->tintFeature(panel,art)));
        boolean compact=shelfWidth()<320||getResources().getConfiguration().fontScale>1.2f;
        View image=bookArt(book,true,false);
        row.addView(image,d(compact?84:102),d(compact?124:150));space(row,compact?12:16);
        add(meta,text(book.source+" · "+book.target,Design.CAPTION,muted,true));gap(meta,5);
        add(meta,bookTitle(book,20));
        if(!book.author.isEmpty()){gap(meta,3);add(meta,text(book.author,Design.LABEL,muted,false));}
        gap(meta,12);add(meta,text(remainingTime(book),Design.LABEL,muted,false));
        gap(meta,4);shelfProgress(meta,book);weight(row,meta);
        shelfActions(row,book);
        add(panel,row);gap(panel,14);
        LinearLayout actions=horizontal();
        String label=bookState(book)==3?"Revisit book":bookState(book)==1?"Start reading":"Continue reading";
        weight(actions,action(label,true,()->openShelfBook(book)));
        space(actions,10);
        LinearLayout listen=horizontal();listen.setGravity(Gravity.CENTER);listen.setMinimumHeight(d(48));
        listen.addView(new Glyph("headphones",accent),d(18),d(18));space(listen,6);
        listen.addView(text("Listen",Design.LABEL,accent,true));listen.setPadding(d(8),0,d(8),0);
        touch(listen,Color.TRANSPARENT,6,()->{readBook(book);audioMenu(book,bookAnchor(book));});
        actions.addView(listen);add(panel,actions);gap(panel,8);
        return panel;
    }
    private void activityStrip(LinearLayout col){
        long today=java.time.LocalDate.now().toEpochDay();
        int[] days=new int[7];int total=0,peak=1;
        for(int i=0;i<7;i++){
            long day=today-6+i;
            days[i]=prefs.getLong("activity:day:"+day%7,-1)==day?prefs.getInt("activity:new:"+day%7,0):0;
            peak=Math.max(peak,days[i]);total+=days[i];
        }
        LinearLayout strip=horizontal(),chart=horizontal(),summary=vertical();
        strip.setPadding(0,d(14),0,d(14));chart.setGravity(Gravity.BOTTOM);
        for(int i=0;i<7;i++){
            View bar=new View(this);
            bar.setBackground(shape(days[i]==0?muted:accent,2));bar.setAlpha(days[i]==0?.36f:i==6?1f:.61f);
            if(i!=0)space(chart,4);
            chart.addView(bar,d(6),d(days[i]==0?2:5+23f*days[i]/peak));
        }
        strip.addView(chart);space(strip,14);
        add(summary,text("Last 7 days",Design.BODY,ink,true));
        add(summary,text(total==0?"New paragraphs appear here":total+(total==1?" new paragraph":" new paragraphs"),Design.LABEL,muted,false));
        weight(strip,summary);strip.addView(new Glyph("next",muted),d(16),d(16));
        touch(strip,Color.TRANSPARENT,6,this::readingProgress);
        strip.setContentDescription("Reading progress, "+total+" new paragraphs over the last seven days");
        add(col,strip);
    }
    private void gap(LinearLayout l,int h){l.addView(new View(this),new LinearLayout.LayoutParams(1,d(h)));}
    private void divider(LinearLayout l){View v=new View(this);v.setBackgroundColor(line);l.addView(v,new LinearLayout.LayoutParams(-1,1));}
    private void add(LinearLayout l,View v){l.addView(v,new LinearLayout.LayoutParams(-1,-2));}
    private void weight(LinearLayout l,View v){l.addView(v,new LinearLayout.LayoutParams(0,-2,1));}
    private boolean motion(){return android.animation.ValueAnimator.areAnimatorsEnabled();}
    private void enter(View v,float offset,boolean horizontal,int duration){v.animate().cancel();if(!motion()){v.setAlpha(1f);v.setTranslationX(0f);v.setTranslationY(0f);return;}v.setAlpha(.84f);if(horizontal)v.setTranslationX(d(offset));else v.setTranslationY(d(offset));v.animate().alpha(1f).translationX(0f).translationY(0f).setDuration(duration).setInterpolator(SharedMotion.EASE).start();}
    private GradientDrawable sheetShape(){GradientDrawable g=shape(paper,Design.SHEET);float r=d(Design.SHEET);g.setCornerRadii(new float[]{r,r,r,r,0,0,0,0});return g;}
    private void showSheet(Dialog dialog,int height){showSheet(dialog,height,true);}
    private void showSheet(Dialog dialog,int height,boolean ambient){
        if(ambient&&atmosphereScene!=null){
            ViewGroup host=dialog.findViewById(android.R.id.content);
            if(host!=null&&host.getChildCount()>0)atmosphereScene.menu(dialog,host.getChildAt(0));
        }
        Window w=dialog.getWindow();if(w!=null){w.setBackgroundDrawableResource(android.R.color.transparent);w.setGravity(Gravity.BOTTOM);w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);w.setDimAmount(.30f);w.setWindowAnimations(motion()?R.style.LinguaSheetMotion:0);}dialog.show();if(w!=null){w.setLayout(-1,height);w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);}}
    private boolean showingReport;
    private int navigationIndex(int tab){
        return tab==READ_SHELF?1:tab==0||tab==2||tab==3?tab:-1;
    }
    private void base(int tab){
        if(tab!=2)mainHandler.removeCallbacks(valleyClock);
        if(tab!=1)libraryOrigin="";
        if(screen==3){
            View focus=getCurrentFocus();
            if(focus instanceof EditText)getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(focus.getWindowToken(),0);
            if(tab!=3&&tab!=7&&tab!=1){settingsQuery="";fromSettingsSearch=false;}
        }
        if(tab!=1)returnAppearance=false;
        if(body!=null)body.animate().cancel();
        if(receipt!=null){receipt.animate().cancel();receipt=null;}
        if(tab!=LETTERS&&alphabet!=null){alphabet.stop();alphabet=null;}
        if(tab!=2&&tab!=6)cardsOpen=false;
        if(tab!=6){playing=null;reviewing=null;}
        if(screen==6&&tts!=null)tts.stop();
        settingsNav=updateDot=null;showingReport=false;waitingMeanings=Collections.emptyMap();
        readingBindings.clear();
        if(tab!=1||audioBook!=null&&audioBook!=current)closeAudio();if(tab!=1){stopAuto();manualQueue.clear();}audioBar=null;audioLabel=null;audioPlay=null;toneHeader=null;toneStatus=null;ribbon=null;rateButton=null;repeatButton=null;toneChevron=null;audioProgress=null;autoControl=null;autoStatus=null;
        int from=lastRenderedTab;String book=current==null?"":current.id;boolean pageTurn=from==1&&tab==1&&book.equals(lastRenderedBook)&&page!=lastRenderedPage;int direction=page>=lastRenderedPage?1:-1;boolean changedBook=from==1&&tab==1&&!book.equals(lastRenderedBook);lastRenderedTab=tab;lastRenderedBook=book;lastRenderedPage=page;
        if(panelAnimator!=null){panelAnimator.cancel();panelAnimator=null;}visibleWordRows=null;visibleWordCount=null;thaiDictionaryStatus=null;dictionaryFrame=null;selectedIndex=-1;selectedStart=-1;selectedEnd=-1;readerProgress=null;readerPageLabel=null;readerPrevious=null;readerNext=null;readerLayoutBusy=false;pendingReflowAnchor=null;anchorRevision++;appearanceFrame=null;appearanceContent=null;appearanceHeader=null;liveRows.clear();readerColumn=null;readerChrome=null;readerFooter=null;readerModes=null;readerModeOptions.clear();readerScroll=null;wallpaperState="";if(prefs.getBoolean("settings:usage",false)&&(tab!=screen||generation==0)){String metric="diagnostic:"+tab;prefs.edit().putInt(metric,prefs.getInt(metric,0)+1).apply();}screen=tab;generation++;colors();if(tab==1)readerColors();root=vertical();root.setBackgroundColor(tab==1?paper:bg);
        int surface=tab==1?paper:bg;getWindow().setStatusBarColor(surface);getWindow().setNavigationBarColor(surface);
        getWindow().getDecorView().setSystemUiVisibility(0);
        if(Build.VERSION.SDK_INT>=35){root.setOnApplyWindowInsetsListener((v,insets)->{android.graphics.Insets x=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout()|WindowInsets.Type.ime());v.setPadding(x.left,x.top,x.right,x.bottom);return insets;});}
        setContentView(root);readerLights=null;atmosphereScene=null;
        // The chooser has its own live sample. Books choose their own background.
        if(tab!=1&&!(tab==3&&section==SettingsDirectory.ATMOSPHERE))mountAtmosphere(tab);
        if(atmosphereScene!=null&&atmosphereScene.model instanceof Fireflies&&prefs.getBoolean(FOLLOW_TABS,false)){
            int origin=navigationIndex(from),destination=navigationIndex(tab);
            if(origin>=0&&destination>=0)atmosphereScene.tabDirection=Integer.compare(destination,origin);
        }
        body=vertical();root.addView(body,new LinearLayout.LayoutParams(-1,0,1));
        if(!coverTransition&&tab==1&&(from!=1||changedBook)&&motion()){
            body.setScaleX(.96f);body.setScaleY(.96f);body.setAlpha(.82f);
            body.animate().scaleX(1f).scaleY(1f).alpha(1f).setDuration(210)
                .setInterpolator(SharedMotion.EASE).start();
        }else if(!coverTransition&&from>=0&&from!=tab){
            int previous=from==READ_SHELF?1:from,next=tab==READ_SHELF?1:tab;
            enter(body,next>previous?14:-14,true,170);
        }
        pageSlide=pageTurn?direction:0;
        if(tab==1||(tab>=4&&tab!=READ_SHELF))return;
        int activeTab=tab==READ_SHELF?1:tab;
        LinearLayout bar=horizontal();bar.setBackgroundColor(paper);bar.setPadding(d(8),d(3),d(8),d(3));
        String[] names={"Library","Read","Dictionary","Settings"};for(int i=0;i<names.length;i++)names[i]=ui(names[i]);String[] icons={"library","book","languages","settings"};
        for(int i=0;i<4;i++){final int n=i;LinearLayout item=vertical();item.setGravity(Gravity.CENTER);item.setMinimumHeight(d(48));item.setPadding(0,d(2),0,d(2));int c=i==activeTab?accent:muted;
            FrameLayout plate=new FrameLayout(this);FrameLayout.LayoutParams ip=new FrameLayout.LayoutParams(d(20),d(20),Gravity.CENTER);plate.addView(new Glyph(icons[i],c),ip);item.addView(plate,new LinearLayout.LayoutParams(d(40),d(24)));
            if(i==3){
                settingsNav=item;updateDot=new View(this);
                GradientDrawable dot=new GradientDrawable();dot.setShape(GradientDrawable.OVAL);dot.setColor(accent);
                updateDot.setBackground(dot);updateDot.setVisibility(hasUpdate()?View.VISIBLE:View.GONE);
                plate.addView(updateDot,new FrameLayout.LayoutParams(d(7),d(7),Gravity.TOP|Gravity.END));
            }
            if(i==activeTab&&from>=0&&from!=tab&&motion()){
                plate.setScaleX(.88f);plate.setScaleY(.88f);
                plate.animate().scaleX(1).scaleY(1).setDuration(170)
                    .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
            }
            TextView label=text(names[i],Design.NAV,c,i==activeTab);label.setGravity(Gravity.CENTER);label.setMaxLines(2);item.addView(label);item.setContentDescription(names[i]+(i==3&&hasUpdate()?", update available":""));item.setSelected(i==activeTab);
            touch(item,Color.TRANSPARENT,12,()->{if(n==activeTab){if(n==3&&(section!=0||!settingsQuery.isEmpty())){settingsQuery="";settingsPage(0);}return;}auto=false;if(n==0)showLibrary();else if(n==1)showReadShelf();else if(n==2){if(dictionaryTab==0)dictionaryTab=1;showWords();}else showSettings();});weight(bar,item);
        }divider(root);add(root,bar);
        cacheMoonlightBar(bar);
    }
    // Leave the scrolling content independent. These two small, stationary
    // strips otherwise replay every icon and text run on each weather tick.
    private void cacheMoonlightBar(View strip){
        if(atmosphereScene==null||!(atmosphereScene.model instanceof Moonlight moon)
                ||!motion()||moon.still())return;
        android.os.PowerManager power=getSystemService(android.os.PowerManager.class);
        android.util.DisplayMetrics display=getResources().getDisplayMetrics();
        if((power==null||!power.isPowerSaveMode())&&(long)display.widthPixels*display.heightPixels<=1600000)
            strip.setLayerType(View.LAYER_TYPE_HARDWARE,null);
    }
    @Override public void onBackPressed(){
        if(screen==0&&searchingLibrary&&!browseFolders){closeLibrarySearch();return;}
        if(screen==0&&browseFolders){browseFolders=false;showLibrary();return;}
        if(screen==0&&shelfFiltered()){resetShelf();return;}
        if(screen==LETTERS&&alphabet!=null){alphabet.back();return;}
        if(screen==2&&dictionaryTab==2&&cardsOpen){cardsOpen=false;showWords(-1);return;}
        if(screen==2&&dictionaryTab==0&&lookupQuery.isEmpty()){dictionaryTab=1;showWords();return;}
        if(screen==READ_SHELF&&searchingBooks){searchingBooks=false;readQuery="";showReadShelf();return;}if(showingReport){showWords();return;}if(screen==2&&dictionaryTab==3&&batchScope>=0){batchScope=-1;showWords();return;}if(screen==3&&(section!=0||!settingsQuery.isEmpty())){settingsBack();return;}if(dictionaryFrame!=null){closeDictionary();return;}if(appearanceFrame!=null){if(appearancePage.isEmpty())closeAppearance();else changeAppearance(appearanceParent());return;}if(screen==2&&dictionaryTab==0&&!lookupQuery.isEmpty()){lookupQuery="";showWords();return;}if(screen==7){backFromStats();return;}if(screen==6){showWords();return;}if(screen==1){if(immersive)focusReading();else leaveBook();return;}if(screen==4){cancelDraft();}else if(screen!=0){auto=false;showLibrary();}else super.onBackPressed();}
    
    private LinearLayout scroll(){return scroll(new ScrollView(this));}
    private final ScreenState pagePositions=new ScreenState();
    private void rememberScroll(LinearLayout col,String key){
        ScrollView sc=(ScrollView)col.getParent();
        int y=pagePositions.offset(key);
        androidx.core.view.OneShotPreDrawListener.add(sc,()->{
            if(y>0)sc.scrollTo(0,y);
            sc.setOnScrollChangeListener((v,x,top,oldX,oldTop)->pagePositions.remember(key,top));
        });
    }
    private LinearLayout scroll(ScrollView s){s.setFillViewport(false);s.setClipToPadding(false);s.setVerticalScrollBarEnabled(false);LinearLayout col=vertical();col.setPadding(d(Design.INSET),d(Design.X2),d(Design.INSET),d(Design.X5));col.setFocusableInTouchMode(true);col.requestFocus();s.addView(col,new ScrollView.LayoutParams(-1,-2));body.addView(s,new LinearLayout.LayoutParams(-1,0,1));return col;}
    private void load(){study=new StudyProfile(prefs.getString("studySource",prefs.getString("lookup:source","Thai")),prefs.getString("studyTarget",prefs.getString("lookup:target",prefs.getString("settings:target","English"))));File dir=new File(getFilesDir(),"books");File[] files=dir.listFiles((f,n)->n.endsWith(".json"));if(files!=null){Arrays.sort(files);for(File f:files)try(FileInputStream in=new FileInputStream(f)){Book book=Book.read(new JSONObject(read(in,12_000_000)));if(!book.paragraphs.isEmpty())books.add(book);}catch(Exception ignored){}}
        try{vocab=new JSONArray(prefs.getString("vocab","[]"));}catch(Exception ignored){}
        selectCurrentBook();
    }
    private void selectCurrentBook(){
        current=LibraryShelf.current(books,prefs.getString("last",""),b->b.id,b->prefs.getLong("opened:"+b.id,0));
        page=current==null?0:bookAnchor(current)/PAGE;
        pendingParagraph=-1;
    }
    private void saveBook(Book b)throws Exception{saveBook(b,b.cover);}
    private void saveBook(Book b,String coverName)throws Exception{File dir=new File(getFilesDir(),"books");if(!dir.exists()&&!dir.mkdirs())throw new IOException("Cannot create library");android.util.AtomicFile file=new android.util.AtomicFile(new File(dir,b.id+".json"));FileOutputStream out=file.startWrite();try{out.write(b.json().put("cover",coverName).toString().getBytes(StandardCharsets.UTF_8));file.finishWrite(out);}catch(Exception e){file.failWrite(out);throw e;}}
    private void position(){SharedPreferences.Editor e=prefs.edit().putString("last",current.id);if(prefs.getBoolean("reader:bookmark",true))e.putInt("page:"+current.id,page);e.apply();}
    private String shelfLanguage="",shelfAuthor="";
    private int shelfStatus,readSection;
    private boolean searchingBooks;
    private static final String[] SHELVES={"All","Unread","Reading","Finished"};
    private int bookState(Book book){
        if(prefs.getBoolean("finished:"+book.id,false))return 3;
        return prefs.contains("opened:"+book.id)||prefs.contains("paragraph:"+book.id)||prefs.contains("page:"+book.id)?2:1;
    }
    private int bookAnchor(Book book){
        return LibraryShelf.paragraph(prefs.getInt("paragraph:"+book.id,-1),
            prefs.getInt("page:"+book.id,0),PAGE,book.paragraphs.size());
    }
    private int progressOf(Book book){
        return LibraryShelf.progress(bookAnchor(book),book.paragraphs.size(),bookState(book)==3);
    }
    private String bookProgress(Book book){
        int state=bookState(book);
        return state==2?"Page "+(bookAnchor(book)/PAGE+1)+" of "+pageCount(book):SHELVES[state];
    }
    private void shelfProgress(LinearLayout col,Book book){
        int percent=progressOf(book);
        LinearLayout row=horizontal();
        LinearLayout track=vertical();weight(row,track);
        progressLine(track,percent,100);space(row,7);
        TextView amount=text(percent+"%",Design.CAPTION,percent==100?accent:muted,false);
        amount.setContentDescription(percent==100?"Finished":percent+" percent through the book");
        row.addView(amount);add(col,row);
    }
    private void resetShelf(){
        openCollection(null,0);
    }
    private void openCollection(String folder,int status){
        searchingLibrary=browseFolders=false;shelfLanguage=shelfAuthor=libraryQuery="";
        showAllFolders=folder==null;libraryFolder=showAllFolders?"":folder;shelfStatus=status;showLibrary();
    }
    private void shelfFilter(boolean language){
        Set<String> options=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
        for(Book book:books){
            String value=language?book.source:book.author;
            if(!value.isEmpty())options.add(value);
        }
        List<String> labels=new ArrayList<>(options);
        labels.add(0,language?"All languages":"All authors");
        sheetMenu(language?"Language":"Author",labels.toArray(new String[0]),
            Math.max(0,labels.indexOf(language?shelfLanguage:shelfAuthor)),i->{
                String value=i==0?"":labels.get(i);
                if(language)shelfLanguage=value;else shelfAuthor=value;
                showLibrary();
            });
    }
    private String folderLabel(){return showAllFolders?"All folders":libraryFolder.isEmpty()?"Unfiled":libraryFolder;}
    private boolean shelfFiltered(){
        return !shelfLanguage.isEmpty()||!shelfAuthor.isEmpty()||!showAllFolders||shelfStatus!=0;
    }
    private int shelfSize(){return Math.min(2,Math.max(0,prefs.getInt("library:size",1)));}
    private int shelfSort(){return Math.min(LibraryShelf.SORT.length-1,Math.max(0,prefs.getInt("library:sort",0)));}
    private void libraryFilters(){
        ToolMenu menu=new ToolMenu("Library options");
        menu.group("View");
        menu.item("library",(prefs.getBoolean("library:grid",true)?"Grid":"List")+" · Cover size",true,this::shelfLayout);
        menu.item("arrow-up-down","Sort by · "+LibraryShelf.SORT[shelfSort()],true,()->
            sheetMenu("Sort books",LibraryShelf.SORT,shelfSort(),n->{
                prefs.edit().putInt("library:sort",n).apply();showLibrary();
            }));
        menu.group("Filter");
        menu.item("languages",shelfLanguage.isEmpty()?"All languages":shelfLanguage,true,()->shelfFilter(true));
        menu.item("pencil",shelfAuthor.isEmpty()?"All authors":shelfAuthor,true,()->shelfFilter(false));
        menu.item("folders",folderLabel(),true,()->chooseFolder(true,v->{
            showAllFolders=v.equals("\u0001");libraryFolder=showAllFolders?"":v;showLibrary();
        }));
        if(shelfFiltered()||!libraryQuery.isEmpty())menu.item("rotate-ccw","Reset filters",false,this::resetShelf);
        menu.group("Organise");
        menu.item("folders","Browse folders",true,this::showFolders);
        menu.item("plus","Create a folder",true,this::newFolder);
        menu.show();
    }
    private void showFolders(){browseFolders=true;showLibrary();}
    private void selectShelf(){
        ToolMenu menu=new ToolMenu("Collection");
        for(int i=0;i<SHELVES.length;i++){
            int status=i;
            choiceRow(menu.rows,i==0?"All books":SHELVES[i],i==shelfStatus,()->{
                menu.dialog.dismiss();
                if(status==0){resetShelf();return;}
                shelfStatus=status;showLibrary();
            });
        }
        menu.group("Folders");
        menu.item("folders","Browse folders",true,this::showFolders);
        menu.item("folder-input","Unfiled",false,()->openCollection("",0));
        menu.show();
    }
    private boolean bookMatches(Book b,String q){
        return q.isEmpty()||(b.title+" "+b.author+" "+b.source+" "+b.target).toLowerCase(Locale.ROOT).contains(q);
    }
    private float shelfFrom=-1,dictionaryFrom=-1;
    private void shelfTabs(LinearLayout parent,String[] names,int selected,java.util.function.IntConsumer choose){
        SharedMotion.Tabs row=new SharedMotion.Tabs(this,accent,shelfFrom);
        if(shelfFrom>=0){
            int direction=Float.compare(selected,shelfFrom);
            row.post(()->{
                if(!row.isAttachedToWindow()||row.getParent()!=parent)return;
                for(int n=parent.indexOfChild(row)+2;n<parent.getChildCount();n++)
                    enter(parent.getChildAt(n),direction*10,true,SharedMotion.CHANGE);
            });
        }
        for(int i=0;i<names.length;i++){
            int index=i;TextView tab=link(names[i],()->{
                if(index==selected)return;
                shelfFrom=row.position;
                try{choose.accept(index);}finally{shelfFrom=-1;}
            });
            tab.setPadding(d(2),d(5),d(2),d(5));stripTab(tab,i==selected);
            weight(row,tab);
        }
        add(parent,row);divider(parent);
    }
    private String libraryOrigin="";
    private boolean coverTransition;
    private void openShelfBook(Book b){
        View focus=getCurrentFocus();
        if(focus!=null)getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(focus.getWindowToken(),0);
        View jacket=root.findViewWithTag(b);
        android.graphics.Rect bounds=ShelfMotion.bounds(root,jacket);
        Bitmap image=bounds==null?null:ShelfMotion.capture(jacket);
        Bitmap previous=image==null?null:ShelfMotion.capture(root);
        coverTransition=previous!=null;
        try{readBook(b);}finally{coverTransition=false;}
        if(previous!=null){
            ViewGroup target=root;
            androidx.core.view.OneShotPreDrawListener.add(target,()->{
                if(root==target)ShelfMotion.play(target,previous,image,bounds,true);
            });
        }
    }
    private void leaveBook(){
        Book b=current;
        boolean library=b!=null&&b.id.equals(libraryOrigin);
        Bitmap previous=ShelfMotion.capture(root);
        coverTransition=previous!=null;
        try{if(library)showLibrary();else showReadShelf();}finally{coverTransition=false;}
        if(previous==null||b==null)return;
        ViewGroup target=root;
        androidx.core.view.OneShotPreDrawListener.add(target,()->{
            if(root!=target)return;
            View cover=target.findViewWithTag(b);
            android.graphics.Rect bounds=ShelfMotion.bounds(target,cover);
            if(bounds!=null)ShelfMotion.play(target,previous,ShelfMotion.capture(cover),bounds,false);
        });
    }
    private FrameLayout bookArt(Book book,boolean menu,boolean preview){
        FrameLayout frame=new FrameLayout(this);
        View jacket=cover(book,!preview);
        if(!preview)jacket.setTag(book);
        frame.addView(jacket,-1,-1);
        if(menu&&!preview){
            FrameLayout button=new FrameLayout(this);
            FrameLayout badge=new FrameLayout(this);badge.setBackground(shape(0xd0212429,16));
            badge.addView(new Glyph("more",Color.WHITE),new FrameLayout.LayoutParams(d(18),d(18),Gravity.CENTER));
            button.addView(badge,new FrameLayout.LayoutParams(d(29),d(29),Gravity.CENTER));
            button.setContentDescription("Options for "+book.title);
            touch(button,Color.TRANSPARENT,Design.RADIUS,()->bookMenu(book));
            button.setOnLongClickListener(v->{bookMenu(book);return true;});
            frame.addView(button,new FrameLayout.LayoutParams(d(Design.TOUCH),d(Design.TOUCH),Gravity.TOP|Gravity.END));
        }
        return frame;
    }
    private void shelfActions(View row,Book book){
        row.setContentDescription(book.title+(book.author.isEmpty()?"":", "+book.author)+", "+book.source+
            ", "+bookProgress(book)+", "+progressOf(book)+"%");
        touch(row,Color.TRANSPARENT,Design.RADIUS,()->openShelfBook(book));
        row.setOnLongClickListener(v->{bookMenu(book);return true;});
    }
    private View bookRow(Book book,boolean manage){return bookRow(book,manage,shelfSize(),false);}
    private View bookRow(Book book,boolean manage,int preset,boolean preview){
        LinearLayout row=horizontal(),info=vertical();row.setPadding(0,d(12),0,d(12));
        int size=manage?54+14*preset:54;
        row.addView(bookArt(book,false,preview),d(size),d(size*1.44f));space(row,14);
        add(info,bookTitle(book,17));
        if(!book.author.isEmpty())add(info,text(book.author,Design.LABEL,muted,false));
        gap(info,4);add(info,text(book.source+" · "+bookProgress(book),Design.CAPTION,muted,false));
        gap(info,5);shelfProgress(info,book);weight(row,info);
        if(!preview){
            row.addView(iconButton("more","Options for "+book.title,()->bookMenu(book)));
            shelfActions(row,book);
        }
        return row;
    }
    private LinearLayout coverBook(Book book,int width,boolean authorLine,boolean preview){
        LinearLayout col=vertical();
        col.addView(bookArt(book,true,preview),-1,d(width*1.42f));gap(col,9);
        TextView title=bookTitle(book,width<110?14:16);
        title.setMaxLines(2);
        col.addView(title,new LinearLayout.LayoutParams(-1,-2,1));
        if(authorLine){
            TextView author=text(book.author,Design.CAPTION,muted,false);
            author.setMaxLines(1);author.setEllipsize(TextUtils.TruncateAt.END);add(col,author);
        }
        gap(col,3);
        TextView language=text(book.source,Design.LABEL,muted,false);
        language.setMaxLines(1);language.setEllipsize(TextUtils.TruncateAt.END);
        add(col,language);gap(col,4);shelfProgress(col,book);
        if(!preview)shelfActions(col,book);
        return col;
    }
    private LinearLayout shelfRow(List<Book> found,int start,int count,int width,boolean preview){
        LinearLayout row=horizontal();row.setGravity(Gravity.CENTER_HORIZONTAL|Gravity.TOP);
        int end=Math.min(start+count,found.size());
        boolean authors=false;
        for(int i=start;i<end;i++)if(!found.get(i).author.isEmpty())authors=true;
        for(int i=start;i<start+count;i++){
            View item=i<end?coverBook(found.get(i),width,authors,preview):new View(this);
            LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(d(width),-1);
            if(i>start)lp.setMarginStart(d(16));
            row.addView(item,lp);
        }
        return row;
    }
    private int visit(){
        long day=java.time.LocalDate.now().toEpochDay(),last=prefs.getLong("visit:last",-1);
        int count=Practice.streak(day,last,prefs.getInt("visit:days",0));
        if(day!=last)prefs.edit().putLong("visit:last",day).putInt("visit:days",count).apply();
        return count;
    }
    private int shelfWidth(){return Math.max(1,getResources().getConfiguration().screenWidthDp-2*Design.INSET);}
    private List<Book> shelfBooks(){
        String q=libraryQuery.toLowerCase(Locale.ROOT).trim();
        List<Book> found=new ArrayList<>();
        for(Book b:books){
            if(!showAllFolders&&!folderOf(b).equals(libraryFolder))continue;
            if(!shelfLanguage.isEmpty()&&!shelfLanguage.equalsIgnoreCase(b.source))continue;
            if(!shelfAuthor.isEmpty()&&!shelfAuthor.equalsIgnoreCase(b.author))continue;
            if(shelfStatus!=0&&bookState(b)!=shelfStatus)continue;
            if(bookMatches(b,q))found.add(b);
        }
        if(shelfSort()!=0)found.sort(LibraryShelf.order(shelfSort(),b->b.title,b->b.author,
            b->prefs.getLong("opened:"+b.id,0),this::progressOf));
        return found;
    }
    private void shelfLayout(){
        LinearLayout form=studioForm();
        int[] layout={prefs.getBoolean("library:grid",true)?0:1};
        LinearLayout tabs=vertical();add(form,tabs);
        SeekBar slider=new SeekBar(this);slider.setMax(2);slider.setProgress(shelfSize());
        slider.setContentDescription("Cover size");slider.setMinimumHeight(d(48));
        LinearLayout samples=vertical();
        samples.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
        TextView caption=text("",Design.BODY,ink,true);
        List<Book> preview=shelfBooks();
        if(preview.isEmpty())preview.addAll(books);
        Runnable draw=()->{
            int size=slider.getProgress();
            int count=LibraryShelf.columns(shelfWidth(),size,getResources().getConfiguration().fontScale);
            String description="Cover size · "+new String[]{"Small","Medium","Large"}[size]+
                (layout[0]==0?" · "+count+(count==1?" column":" columns"):"");
            caption.setText(description);slider.setContentDescription(description);
            samples.removeAllViews();
            if(preview.isEmpty()){add(samples,text("Add a book to preview this layout.",Design.BODY,muted,false));return;}
            if(layout[0]==0)add(samples,shelfRow(preview,0,count,LibraryShelf.width(shelfWidth(),count),true));
            else for(int i=0;i<Math.min(2,preview.size());i++){
                if(i>0)divider(samples);
                add(samples,bookRow(preview.get(i),true,size,true));
            }
        };
        java.util.function.IntConsumer select=new java.util.function.IntConsumer(){
            public void accept(int n){
                layout[0]=n;tabs.removeAllViews();shelfTabs(tabs,new String[]{"Grid","List"},n,this);draw.run();
            }
        };
        select.accept(layout[0]);gap(form,16);add(form,caption);add(form,slider);gap(form,8);add(form,samples);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar b,int value,boolean user){draw.run();}
            public void onStartTrackingTouch(SeekBar b){}
            public void onStopTrackingTouch(SeekBar b){}
        });
        formSheet("Library view",form,"Apply",dialog->{
            prefs.edit().putBoolean("library:grid",layout[0]==0).putInt("library:size",slider.getProgress()).apply();
            dialog.dismiss();showLibrary();
        });
    }
    private String folderOf(Book b){return prefs.getString("book:folder:"+b.id,"");}
    private String bookCount(int size){return getResources().getQuantityString(R.plurals.shelf_count,size,size);}
    private void folderRow(LinearLayout col,String title,List<Book> contents,Runnable open){
        LinearLayout row=horizontal();row.setPadding(0,d(16),0,d(16));
        FrameLayout fan=new FrameLayout(this);
        int n=Math.min(contents.size(),3);
        if(n==0)fan.addView(new Glyph("folders",muted),new FrameLayout.LayoutParams(d(32),d(32),Gravity.CENTER));
        for(int i=n-1;i>=0;i--){
            View sample=cover(contents.get(i),false);
            sample.setRotation((i-(n-1)*.5f)*7);
            FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(d(36),d(51),Gravity.CENTER);
            lp.leftMargin=d(i*11-(n-1)*5.5f);fan.addView(sample,lp);
        }
        row.addView(fan,d(68),d(58));space(row,14);
        LinearLayout info=vertical();add(info,text(title,Design.SECTION,ink,true));gap(info,4);
        add(info,text(contents.isEmpty()?"Empty":bookCount(contents.size()),Design.LABEL,muted,false));
        weight(row,info);row.addView(new Glyph("next",muted),d(17),d(17));
        touch(row,Color.TRANSPARENT,Design.RADIUS,open);add(col,row);divider(col);
    }
    private void folderShelf(LinearLayout col){
        LinearLayout header=horizontal();
        header.addView(iconButton("back","Return to library",()->{browseFolders=false;showLibrary();}));
        weight(header,heading("Folders"));header.addView(iconButton("plus","Create folder",this::newFolder));add(col,header);
        Map<String,List<Book>> groups=new LinkedHashMap<>();
        for(String folder:folders())groups.put(folder,new ArrayList<>());
        for(Book b:books)groups.computeIfAbsent(folderOf(b),k->new ArrayList<>()).add(b);
        List<Book> loose=groups.remove("");
        folderRow(col,"All books",books,this::resetShelf);
        for(String name:groups.keySet())folderRow(col,name,groups.get(name),()->openCollection(name,0));
        folderRow(col,"Unfiled",loose==null?Collections.emptyList():loose,()->openCollection("",0));
        if(groups.isEmpty()){
            gap(col,20);add(col,text("Create a folder to keep books on the same subject together.",Design.BODY,muted,false));
            add(col,link("Create a folder",this::newFolder));
        }
    }
    private void moveBook(Book book,String folder){
        if(folder.equals(folderOf(book)))return;
        prefs.edit().putString("book:folder:"+book.id,folder).apply();
        showLibrary();acknowledge(folder.isEmpty()?"Moved to Unfiled":"Moved to "+folder);
    }
    private void fillFolder(){
        List<Book> choices=new ArrayList<>();
        for(Book b:books)if(!libraryFolder.equals(folderOf(b)))choices.add(b);
        if(choices.isEmpty()){chooseAdd();return;}
        String[] titles=new String[choices.size()];
        for(int i=0;i<choices.size();i++){
            Book b=choices.get(i);String folder=folderOf(b);
            titles[i]=b.title+" · "+(folder.isEmpty()?"Unfiled":folder);
        }
        sheetMenu("Move a book here",titles,i->moveBook(choices.get(i),libraryFolder));
    }
    private void removeEmptyFolder(String name){
        confirmSheet("Remove empty folder?",name,"Remove",()->{
            for(Book b:books)if(name.equals(folderOf(b))){toast("Move the books out first.");return;}
            ArrayList<String> names=folders();names.remove(name);
            prefs.edit().putString("library:folders",new JSONArray(names).toString()).apply();
            libraryFolder="";showAllFolders=true;showFolders();
        });
    }
    private void firstBook(){
        LinearLayout header=horizontal();
        header.setPadding(d(20),d(8),d(20),0);
        TextView title=heading(ui(screen==READ_SHELF?"Read":"Library"));
        title.setMinHeight(d(48));title.setGravity(Gravity.CENTER_VERTICAL);
        weight(header,title);
        if(screen==0){
            visit();
            header.addView(iconButton("more","Library options",this::libraryFilters));
        }
        add(body,header);
        LinearLayout col=scroll();
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        int height=getResources().getConfiguration().screenHeightDp;
        gap(col,Math.max(12,Math.min(150,(height-440)/3)));
        ImageView book=new ImageView(this);
        book.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        book.setImageResource(R.drawable.first_book);
        col.addView(book,d(112),d(80));gap(col,20);
        TextView welcome=heading(ui("Start your library"));
        welcome.setGravity(Gravity.CENTER);add(col,welcome);gap(col,10);
        TextView hint=text(ui("Import a file, paste a passage or browse free books."),Design.BODY,muted,false);
        hint.setMaxWidth(d(228));hint.setGravity(Gravity.CENTER);
        col.addView(hint,-2,-2);gap(col,24);
        TextView button=action(ui("Add your first book"),true,this::chooseAdd);
        button.setPadding(d(22),d(8),d(22),d(8));col.addView(button,-2,-2);
    }
    private LinearLayout emptyShelf(){
        LinearLayout col=vertical();col.setGravity(Gravity.CENTER_HORIZONTAL);gap(col,32);
        col.addView(new Glyph(books.isEmpty()?"library":showAllFolders?"search":"folders",muted),d(38),d(38));gap(col,16);
        boolean bare=!showAllFolders&&libraryQuery.isEmpty()&&shelfLanguage.isEmpty()&&shelfAuthor.isEmpty()&&shelfStatus==0;
        if(bare&&!libraryFolder.isEmpty()){
            add(col,sectionTitle("This folder is empty"));gap(col,8);
            add(col,text("Move a book from your library or add a new one here.",Design.BODY,muted,false));gap(col,16);
            if(!books.isEmpty())add(col,action("Move a book here",true,this::fillFolder));
            add(col,link("Add a book",this::chooseAdd));
            String name=libraryFolder;add(col,link("Remove empty folder",()->removeEmptyFolder(name)));
        }else{
            col.addView(sectionTitle(bare?"All your books are in folders":"No matching books"));
            add(col,link("Show all books",this::resetShelf));
        }
        return col;
    }
    private boolean browseFolders,searchingLibrary;
    private void closeLibrarySearch(){
        View focus=getCurrentFocus();
        if(focus!=null)getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(focus.getWindowToken(),0);
        libraryQuery="";searchingLibrary=false;showLibrary();
    }
    private View streakArt(){
        return new View(this){
            final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
            final Path flame=new Path();
            {
                flame.moveTo(11,1);flame.cubicTo(13,8,3,9,4,16);flame.cubicTo(5,25,20,25,20,15);
                flame.quadTo(20,11,17,8);flame.quadTo(17,12,14,12);flame.quadTo(17,5,11,1);
                flame.close();setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
            }
            @Override protected void onDraw(Canvas canvas){
                canvas.scale(getWidth()/24f,getHeight()/24f);
                pen.setColor(0xffffb37b);canvas.drawPath(flame,pen);
                pen.setColor(0xff895437);canvas.drawOval(9,13,15,21,pen);
            }
        };
    }
    private View addBookButton(){
        FrameLayout button=new FrameLayout(this);
        FrameLayout badge=new FrameLayout(this);badge.setBackground(shape(accent,18));
        badge.addView(new Glyph("plus",buttonForeground()),new FrameLayout.LayoutParams(d(21),d(21),Gravity.CENTER));
        button.addView(badge,new FrameLayout.LayoutParams(d(32),d(32),Gravity.CENTER));
        button.setMinimumWidth(d(48));button.setMinimumHeight(d(48));button.setContentDescription("Add a book");
        touch(button,Color.TRANSPARENT,6,this::chooseAdd);return button;
    }
    private static final String FOLLOW_TABS="settings:fireflyFollowTabs",SHOW_WINGS="settings:fireflyWings";
    private static final String FIREFLY_COLOUR="settings:fireflyColour",SKY_SEED="ambient:skySeed";
    private enum AmbientMode {
        STILLNESS("Stillness","No ambient lights.","",1,0),
        FIREFLIES("Fireflies","Soft lights explore SerenReader and settle as you read.","firefly",Fireflies.DEFAULT_LEVEL,0),
        GALAXY("Galaxy","Stars glimmer as light drifts through the dust.","galaxy",Galaxy.DEFAULT_LEVEL,Galaxy.DEFAULT_TWINKLE),
        STARLIGHT("Starlight","Tiny lights fade and return in the same places.","starlight",Starlight.DEFAULT_LEVEL,Starlight.DEFAULT_TWINKLE),
        OLD_LIBRARY("The Old Library","Sunlight by day, warm lamplight after dusk.","oldLibrary",OldLibrary.DEFAULT_LEVEL,OldLibrary.DEFAULT_DUST),
        MOONLIGHT("Moonlight","Silver light moves across a quiet lake.","moonlight",Moonlight.DEFAULT_LEVEL,Moonlight.DEFAULT_BREEZE);
        final String label,description,enabled,intensity,reading,full,detail,matchText;
        final int defaultLevel,defaultDetail;
        AmbientMode(String name,String note,String key,int level,int amount){
            label=name;description=note;defaultLevel=level;defaultDetail=amount;
            String prefix="settings:"+key;
            // Preserve the original plural switch and singular Fireflies settings.
            enabled=key.equals("firefly")?"settings:fireflies":prefix;
            intensity=prefix+"Intensity";reading=prefix+"Reading";full=prefix+"FullRead";
            matchText=prefix+"MatchText";
            detail=prefix+(key.equals("oldLibrary")?"Dust":key.equals("moonlight")?"Breeze":"Twinkle");
        }
    }
    private static final AmbientMode[] ATMOSPHERES=AmbientMode.values();
    private AtmosphereLayer readerLights;
    private Fireflies shelfLights;
    private Galaxy nightSky;
    private Starlight starlight;
    private OldLibrary oldLibrary;
    private Moonlight moonlight;
    private AmbientMode atmosphereMode(){
        for(int i=ATMOSPHERES.length-1;i>0;i--)
            if(prefs.getBoolean(ATMOSPHERES[i].enabled,false))return ATMOSPHERES[i];
        return AmbientMode.STILLNESS;
    }
    private int detailLevel(AmbientMode mode){
        return Math.max(0,Math.min(100,prefs.getInt(mode.detail,mode.defaultDetail)));
    }
    private static void applyDetail(Atmosphere model,int percent){
        if(model instanceof Galaxy galaxy)galaxy.twinkle(percent);
        if(model instanceof Starlight lights)lights.twinkle(percent);
        if(model instanceof OldLibrary room)room.dust(percent);
        if(model instanceof Moonlight moon)moon.breeze(percent);
    }
    // The preview shares the controls, never the live page geometry or clock.
    private Atmosphere atmosphereModel(AmbientMode mode,boolean preview){
        Atmosphere model=switch(mode){
            case FIREFLIES -> {
                if(!preview&&shelfLights==null)shelfLights=new Fireflies(System.nanoTime());
                yield preview?new Fireflies(System.nanoTime()):shelfLights;
            }
            case GALAXY -> {
                if(!preview&&nightSky==null)nightSky=new Galaxy(skySeed());
                yield preview?new Galaxy(skySeed()):nightSky;
            }
            case STARLIGHT -> {
                if(!preview&&starlight==null)starlight=new Starlight(skySeed());
                yield preview?new Starlight(skySeed()):starlight;
            }
            case OLD_LIBRARY -> {
                if(!preview&&oldLibrary==null)oldLibrary=new OldLibrary(System.nanoTime());
                yield preview?new OldLibrary(System.nanoTime()):oldLibrary;
            }
            case MOONLIGHT -> {
                if(!preview&&moonlight==null)moonlight=new Moonlight(skySeed(),false);
                yield preview?new Moonlight(skySeed(),true):moonlight;
            }
            case STILLNESS -> null;
        };
        if(mode.defaultDetail>0)applyDetail(model,detailLevel(mode));
        if(model instanceof OldLibrary room)
            room.lighting(prefs.getInt(OldLibrary.BRIGHTNESS,OldLibrary.DEFAULT_LAMP),prefs.getBoolean(OldLibrary.LAMPS,true));
        if(model instanceof Moonlight moon)moon.follow(prefs.getBoolean(Moonlight.FOLLOW,true));
        return model;
    }
    private long skySeed(){
        if(!prefs.contains(SKY_SEED))prefs.edit().putLong(SKY_SEED,System.nanoTime()).apply();
        return prefs.getLong(SKY_SEED,0);
    }
    private int atmosphereLevel(AmbientMode mode){
        if(mode==AmbientMode.STILLNESS)return 1;
        int level=prefs.getInt(mode.intensity,mode.defaultLevel);
        return Math.max(1,Math.min(100,level));
    }
    private AtmosphereLayer.Scene atmosphereScene;
    private int glowChoice(){
        return Math.max(0,Math.min(2,prefs.getInt(FIREFLY_COLOUR,Fireflies.MIX)));
    }
    private float atmosphereFocus(int tab){
        if(tab==0||((tab==READ_SHELF||tab==1)&&prefs.getBoolean(atmosphereMode().full,false)))return .94f;
        if(tab==READ_SHELF)return .75f;
        if(tab==1)return .25f;
        if(tab==2)return dictionaryTab==3?.30f:dictionaryTab==2?.55f:.45f;
        return tab==3?.40f:.5f;
    }
    private void mountAtmosphere(int tab){
        atmosphereScene=null;
        AmbientMode mode=atmosphereMode();
        if(mode==AmbientMode.STILLNESS)return;
        atmosphereScene=new AtmosphereLayer.Scene(atmosphereModel(mode,false),atmosphereLevel(mode),glowChoice(),atmosphereFocus(tab));
        atmosphereScene.wings=prefs.getBoolean(SHOW_WINGS,true);
        AtmosphereLayer layer=new AtmosphereLayer(root,atmosphereScene);
        if(tab==1){
            readerLights=layer;atmosphereScene.reading=true;
            atmosphereScene.panel=appearanceFrame!=null?appearanceFrame:dictionaryFrame;
        }
        addContentView(layer,new ViewGroup.LayoutParams(-1,-1));
    }
    private void showLibrary(){
        base(0);
        if(browseFolders){LinearLayout col=scroll();rememberScroll(col,"folders");folderShelf(col);return;}
        if(books.isEmpty()&&(showAllFolders||libraryFolder.isEmpty())){
            searchingLibrary=false;libraryQuery=shelfLanguage=shelfAuthor="";shelfStatus=0;
            firstBook();return;
        }
        LinearLayout header=vertical();header.setPadding(d(20),d(8),d(20),0);
        LinearLayout head=horizontal();
        EditText search;
        if(searchingLibrary||!libraryQuery.isEmpty()){
            searchingLibrary=true;
            head.addView(iconButton("back","Close search",this::closeLibrarySearch));
            search=shelfSearch("Books or authors",libraryQuery);weight(head,clearableSearch(search));
        }else{
            search=null;
            weight(head,heading("Library"));
            head.addView(iconButton("search","Search library",()->{
                searchingLibrary=true;showLibrary();
            }));
            head.addView(addBookButton());
        }
        head.addView(iconButton("more","Library options",this::libraryFilters));add(header,head);
        LinearLayout tools=horizontal(),choose=horizontal();
        String name=shelfStatus==0?"All books":SHELVES[shelfStatus];
        if(!showAllFolders)name=folderLabel()+(shelfStatus==0?"":" · "+name);
        TextView label=text(name,Design.BODY,ink,true);
        label.setMaxLines(2);label.setEllipsize(TextUtils.TruncateAt.END);
        choose.addView(label,new LinearLayout.LayoutParams(-2,-2,1));
        Glyph down=new Glyph("next",accent);down.setRotation(90);
        space(choose,6);choose.addView(down,d(14),d(14));choose.setMinimumHeight(d(Design.TOUCH));
        choose.setContentDescription("Choose collection, "+name);
        touch(choose,Color.TRANSPARENT,6,this::selectShelf);
        LinearLayout left=horizontal();left.addView(choose);weight(tools,left);space(tools,8);
        TextView total=text("",Design.LABEL,muted,false);tools.addView(total);space(tools,12);
        int streak=visit();
        tools.addView(streakArt(),d(17),d(17));space(tools,2);
        TextView days=text(String.valueOf(streak),Design.LABEL,muted,true);
        days.setContentDescription(streak+" day streak, active today");tools.addView(days);
        add(header,tools);
        if(!shelfLanguage.isEmpty()||!shelfAuthor.isEmpty()){
            LinearLayout filters=horizontal();
            weight(filters,text(shelfLanguage+(!shelfAuthor.isEmpty()&&!shelfLanguage.isEmpty()?" · ":"")+shelfAuthor,Design.LABEL,accent,false));
            filters.addView(link("Reset",this::resetShelf));add(header,filters);
        }
        add(body,header);
        if(search==null)cacheMoonlightBar(header);
        RecyclerView shelf=new RecyclerView(this);
        shelf.setPadding(d(20),d(7),d(20),d(20));shelf.setClipToPadding(false);shelf.setItemAnimator(null);
        LinearLayoutManager manager=new LinearLayoutManager(this);shelf.setLayoutManager(manager);
        LinearLayout origin=body;
        body.addView(shelf,new LinearLayout.LayoutParams(-1,0,1));
        LibraryRows adapter=new LibraryRows();
        shelf.setAdapter(adapter);
        Runnable refresh=()->{
            adapter.update(shelfBooks());
            total.setText(bookCount(adapter.found.size()));
            int first=pagePositions.offset(adapter.key);
            manager.scrollToPositionWithOffset(first<adapter.getItemCount()?first:0,-pagePositions.offset(adapter.key+":y"));
        };
        shelf.addOnScrollListener(new RecyclerView.OnScrollListener(){
            @Override public void onScrolled(RecyclerView rv,int dx,int dy){
                int first=manager.findFirstVisibleItemPosition();
                View row=manager.findViewByPosition(first);
                if(body==origin&&atmosphereScene!=null)atmosphereScene.redraw();
                if(row==null||first<0||adapter.found.isEmpty()||body!=origin)return;
                pagePositions.remember(adapter.key,first);
                pagePositions.remember(adapter.key+":y",rv.getPaddingTop()-row.getTop());
            }
        });
        refresh.run();
        if(search!=null){
            watchField(search,v->{libraryQuery=v;refresh.run();});
            search.requestFocus();search.setSelection(search.length());
            search.post(()->{
                if(search.isAttachedToWindow()&&search.hasFocus())getSystemService(android.view.inputmethod.InputMethodManager.class)
                    .showSoftInput(search,android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
            });
            enter(search,8,true,SharedMotion.CHANGE);
        }
    }
    private final class LibraryRows extends RecyclerView.Adapter<LibraryRows.Holder>{
        final boolean grid=prefs.getBoolean("library:grid",true);
        final int columns=grid?LibraryShelf.columns(shelfWidth(),shelfSize(),getResources().getConfiguration().fontScale):1;
        final int width=LibraryShelf.width(shelfWidth(),columns);
        List<Book> found=Collections.emptyList();
        String key;
        void update(List<Book> items){
            int old=getItemCount();
            List<Book> previous=found;
            found=items;
            key="library:"+Objects.hash(shelfStatus,showAllFolders,libraryFolder,shelfLanguage,shelfAuthor,
                libraryQuery,shelfSort(),grid,columns,shelfSize());
            int size=getItemCount(),common=Math.min(old,size);
            for(int n=0;n<common;n++){
                int start=n*columns;
                if(!previous.subList(start,Math.min(previous.size(),start+columns))
                        .equals(items.subList(start,Math.min(items.size(),start+columns))))notifyItemChanged(n);
            }
            if(size>old)notifyItemRangeInserted(old,size-old);
            if(old>size)notifyItemRangeRemoved(size,old-size);
        }
        final class Holder extends RecyclerView.ViewHolder{
            final LinearLayout slot;
            Holder(LinearLayout slot){super(slot);this.slot=slot;}
        }
        @Override public int getItemCount(){return Math.max(1,(found.size()+columns-1)/columns);}
        @Override public Holder onCreateViewHolder(ViewGroup parent,int kind){
            LinearLayout slot=vertical();slot.setLayoutParams(new RecyclerView.LayoutParams(-1,-2));return new Holder(slot);
        }
        // An animated overlay otherwise makes RenderThread replay every
        // glyph, jacket and progress indicator on the shelf for each tick.
        @Override public void onViewAttachedToWindow(Holder holder){
            View row=holder.slot;
            if(atmosphereScene!=null&&row.isHardwareAccelerated()&&motion()&&
                    (long)row.getResources().getDisplayMetrics().widthPixels*
                    row.getResources().getDisplayMetrics().heightPixels<=1600000)
                row.setLayerType(View.LAYER_TYPE_HARDWARE,null);
        }
        @Override public void onViewDetachedFromWindow(Holder holder){
            holder.slot.setLayerType(View.LAYER_TYPE_NONE,null);
        }
        @Override public void onBindViewHolder(Holder holder,int position){
            LinearLayout slot=holder.slot;
            slot.removeAllViews();
            if(found.isEmpty()){add(slot,emptyShelf());return;}
            if(grid){
                add(slot,shelfRow(found,position*columns,columns,width,false));gap(slot,22);
            }else{
                add(slot,bookRow(found.get(position),true));
                if(position<found.size()-1)divider(slot);
            }
        }
    }

    private static final class SavedPassage extends android.text.style.BackgroundColorSpan {
        SavedPassage(int colour){super(colour);}
    }
    private String marksSource;
    private final Map<String,List<JSONObject>> highlights=new HashMap<>();
    private void markPassages(Book book,int index,String original,WordSpacing map,Spannable text){
        String raw=prefs.getString("reading:marks","[]");
        if(!raw.equals(marksSource)){
            marksSource=raw;highlights.clear();
            JSONArray marks=readingMarks();
            for(int i=0;i<marks.length();i++){
                JSONObject mark=marks.optJSONObject(i);
                if(mark==null||mark.optInt("end")<=mark.optInt("start"))continue;
                String key=mark.optString("book")+":"+mark.optInt("at");
                highlights.computeIfAbsent(key,k->new ArrayList<>()).add(mark);
            }
        }
        List<JSONObject> ranges=highlights.get(book.id+":"+index);
        if(ranges==null)return;
        for(JSONObject mark:ranges){
            int start=mark.optInt("start"),end=mark.optInt("end");
            if(original.hashCode()==mark.optInt("hash")&&start>=0&&end<=original.length())
                text.setSpan(new SavedPassage((roleColor("Highlighting")&0x00ffffff)|0x44000000),
                    map.start(start),map.end(end),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
    }
    private JSONArray readingMarks(){
        try{return new JSONArray(prefs.getString("reading:marks","[]"));}catch(JSONException e){return new JSONArray();}
    }
    private void markReading(Book b,int at,int a,int end){
        JSONArray marks=readingMarks();
        try{
            String original=b.paragraphs.get(at);
            for(int i=marks.length()-1;i>=0;i--){
                JSONObject old=marks.optJSONObject(i);
                if(old!=null&&b.id.equals(old.optString("book"))&&old.optInt("at")==at&&old.optInt("start")==a&&old.optInt("end")==end)marks.remove(i);
            }
            marks.put(new JSONObject().put("book",b.id).put("at",at).put("start",a).put("end",end)
                .put("hash",original.hashCode()).put("id",UUID.randomUUID().toString()));
            prefs.edit().putString("reading:marks",marks.toString()).apply();
            if(end>a)for(LiveRow row:liveRows)if(row.book==b&&row.index==at)setReaderText(row.original,b,at);
            acknowledge(end>a?"Highlight saved":"Bookmark saved");
        }catch(JSONException e){toast("Could not save this passage");}
    }
    private void removeReadingMark(String id){
        confirmSheet("Remove from bookmarks?","Your book and dictionary will stay unchanged.","Remove",()->{
            JSONArray marks=readingMarks();
            for(int i=marks.length()-1;i>=0;i--)if(marks.optJSONObject(i)!=null&&id.equals(marks.optJSONObject(i).optString("id")))marks.remove(i);
            prefs.edit().putString("reading:marks",marks.toString()).apply();showReadShelf();
        });
    }
    private void readMarks(LinearLayout col,Map<String,Book> library){
        JSONArray marks=readingMarks();int count=0;
        for(int i=marks.length()-1;i>=0;i--){
            JSONObject mark=marks.optJSONObject(i);if(mark==null)continue;
            Book book=library.get(mark.optString("book"));if(book==null)continue;
            int at=mark.optInt("at",-1),start=mark.optInt("start"),end=mark.optInt("end");
            String original=at>=0&&at<book.paragraphs.size()?book.paragraphs.get(at):"";
            boolean valid=!original.isEmpty()&&original.hashCode()==mark.optInt("hash")&&start>=0&&end>=start&&end<=original.length();
            if(count++>0)divider(col);
            LinearLayout row=horizontal(),body=vertical();body.setPadding(0,d(12),0,d(12));
            add(body,text(book.title+" · "+(end>start?"Highlight":"Bookmark"),Design.CAPTION,accent,true));
            gap(body,5);
            String excerpt=!valid?"This passage has changed":original.substring(start,Math.min(end>start?end:original.length(),start+350));
            TextView quote=text(excerpt,Design.BODY,ink,false);quote.setMaxLines(3);quote.setEllipsize(TextUtils.TruncateAt.END);add(body,quote);
            if(valid&&end>start){
                SpannableString highlight=new SpannableString(excerpt);
                highlight.setSpan(new android.text.style.BackgroundColorSpan((accent&0xffffff)|0x23000000),0,excerpt.length(),0);
                quote.setText(highlight);
            }
            weight(row,body);row.addView(iconButton("trash-2","Remove bookmark",()->removeReadingMark(mark.optString("id"))));
            if(valid)touch(body,Color.TRANSPARENT,6,()->openOccurrence(book,new BookOccurrences(at,start,end>start?end:Math.min(original.length(),60)),original));
            add(col,row);
        }
        if(count==0){
            gap(col,20);LinearLayout steps=horizontal();
            steps.addView(new Glyph("more",accent),d(21),d(21));space(steps,8);
            steps.addView(new Glyph("next",muted),d(14),d(14));space(steps,8);
            steps.addView(new Glyph("bookmark",accent),d(20),d(20));space(steps,12);
            weight(steps,sectionTitle("Save your place"));add(col,steps);gap(col,8);
            add(col,text("In a book, open Reading tools and tap Bookmark. To keep a passage, select the text and choose Save highlight.",Design.BODY,muted,false));
        }
    }
    private void readVocabulary(LinearLayout col,Map<String,Book> library){
        List<JSONObject> items=new ArrayList<>();
        for(int i=0;i<vocab.length();i++){
            JSONObject e=vocab.optJSONObject(i);
            if(e!=null&&library.containsKey(e.optString("bookId")))items.add(e);
        }
        items.sort((a,b)->Long.compare(b.optLong("addedAt"),a.optLong("addedAt")));
        if(items.isEmpty()){gap(col,16);add(col,text("Words you save in a book will appear here.",Design.BODY,muted,false));}
        for(JSONObject e:items.subList(0,Math.min(20,items.size()))){
            Book b=library.get(e.optString("bookId"));
            LinearLayout row=horizontal(),body=vertical();row.setPadding(0,d(12),0,d(12));
            add(body,text(b.title,Design.CAPTION,muted,false));gap(body,4);
            add(body,text(e.optString("word"),Design.WORD,ink,false));
            String sound=learnerSound(e);
            if(!sound.isEmpty())add(body,text(sound,Design.LABEL,muted,false));
            gap(body,3);add(body,equivalent(preferred(e),ResearchFile.role(e,preferred(e)),Design.BODY,qualifier(e,preferred(e))));
            weight(row,body);row.addView(new Glyph("next",muted),d(16),d(16));
            touch(row,Color.TRANSPARENT,6,()->{useDictionary(e.optString("source"),e.optString("target"));openSaved(e);});
            add(col,row);divider(col);
        }
    }
    private void showReadShelf(){
        base(READ_SHELF);
        if(books.isEmpty()){searchingBooks=false;readQuery="";firstBook();return;}
        LinearLayout col=scroll(),head=horizontal();weight(head,heading("Read"));
        if(!searchingBooks&&readQuery.isEmpty())rememberScroll(col,"read:"+readSection);
        head.addView(iconButton(searchingBooks?"close":"search",searchingBooks?"Close search":"Find a book",()->{
            searchingBooks=!searchingBooks;readQuery="";showReadShelf();
        }));
        add(col,head);
        String last=prefs.getString("last","");List<Book> ordered=new ArrayList<>(books);
        ordered.sort((a,b)->Long.compare(prefs.getLong("opened:"+b.id,0),prefs.getLong("opened:"+a.id,0)));
        Map<String,Book> library=new HashMap<>();for(Book book:ordered)library.put(book.id,book);
        if(searchingBooks||!readQuery.isEmpty()){
            searchingBooks=true;gap(col,10);
            EditText search=shelfSearch("Find a book",readQuery);add(col,clearableSearch(search));
            LinearLayout matches=vertical();add(col,matches);
            Runnable refresh=()->{
                matches.removeAllViews();
                for(Book b:ordered)if(bookMatches(b,readQuery.trim().toLowerCase(Locale.ROOT))){
                    add(matches,bookRow(b,false));divider(matches);
                }
                if(matches.getChildCount()==0){gap(matches,18);add(matches,text("No matching books",Design.BODY,muted,false));}
            };
            refresh.run();watchField(search,v->{readQuery=v;refresh.run();});search.requestFocus();return;
        }
        Book resume=library.getOrDefault(last,ordered.get(0));
        if(bookState(resume)==3)for(Book candidate:ordered)if(bookState(candidate)==2){resume=candidate;break;}
        Book book=resume;
        gap(col,10);add(col,featuredBook(book));
        activityStrip(col);divider(col);gap(col,8);
        shelfTabs(col,new String[]{"Recent","Bookmarks","Words"},readSection,i->{readSection=i;showReadShelf();});
        if(readSection==1)readMarks(col,library);
        else if(readSection==2)readVocabulary(col,library);
        else{
            int count=0;
            for(Book b:ordered){
                if(b==book||bookState(b)!=2)continue;
                if(count++>0)divider(col);add(col,bookRow(b,false));
            }
            if(count==0){gap(col,18);add(col,text("Open another book in Library to see it here.",Design.BODY,muted,false));}
            add(col,link("Browse library",this::showLibrary));
        }
    }
    private void readingProgress(){
        LinearLayout form=studioForm();
        for(Book b:books){
            if(bookState(b)==1)continue;
            int total=b.paragraphs.size(),seen=Math.min(total,reached(b.id).cardinality());
            gap(form,12);add(form,bookTitle(b,17));gap(form,6);
            add(form,text(bookProgress(b)+" · "+seen+" of "+total+" paragraphs visited",Design.LABEL,muted,false));
            gap(form,8);shelfProgress(form,b);gap(form,16);divider(form);
        }
        if(form.getChildCount()==0)add(form,text("Your reading progress will appear here.",Design.BODY,muted,false));
        formSheet("Reading progress",form,"Done",Dialog::dismiss);
    }

    private boolean immersive;
    private int previousProgress=-1,pageSlide;
    private void focusReading(){
        immersive=!immersive;redrawReader();
        if(immersive)enter(readerColumn,6,false,170);
        else enter(readerChrome,-8,false,180);
    }
    private void openReader(){
        if(current==null){showLibrary();return;}
        if(!returnAppearance)useDictionary(current.source,current.target);
        page=Math.max(0,Math.min(page,pageCount(current)-1));final int initial=Math.max(0,Math.min(current.paragraphs.size()-1,pendingParagraph>=0?pendingParagraph:page*PAGE));pendingParagraph=-1;page=initial/PAGE;base(1);if(!returnAppearance)position();final int token=generation;final Book book=current;
        LinearLayout chrome=vertical();readerChrome=chrome;chrome.setPadding(d(Design.X3),0,d(Design.X3),d(Design.X1));LinearLayout top=horizontal();top.addView(iconButton("back",book.id.equals(libraryOrigin)?"Library":"Read",this::leaveBook));space(top,8);
        LinearLayout info=vertical();TextView name=text(book.title,Design.BODY,ink,false);name.setGravity(Gravity.CENTER);name.setMaxLines(2);name.setEllipsize(TextUtils.TruncateAt.END);add(info,name);TextView lang=text(parallel?book.source+" · "+book.target:book.source,11,muted,false);lang.setGravity(Gravity.CENTER);add(info,lang);weight(top,info);space(top,8);
        top.addView(iconButton("more","Reading tools",()->readerTools(book)));TextView aa=link("Aa",this::appearance);aa.setContentDescription("Reading appearance");aa.setMinimumWidth(d(48));top.addView(aa);add(chrome,top);gap(chrome,0);
        autoStatus=text("",Design.CAPTION,muted,false);autoStatus.setPadding(d(8),0,d(8),d(4));autoStatus.setMaxLines(2);add(chrome,autoStatus);updateAutoStatus();add(body,chrome);
        if(immersive)chrome.setVisibility(View.GONE);else divider(body);
        LinearLayout col=scroll(new BookScroll());readerColumn=col;setReaderInsets();readerScroll=(ScrollView)col.getParent();refreshReaderWallpaper();
        boolean continuous=continuousReading();int start=ReaderWindow.initialStart(initial,PAGE,continuous);
        int end=ReaderWindow.initialEnd(start,book.paragraphs.size(),PAGE,continuous);
        // Keep only a bounded window of native paragraph views. Load adjacent sections on demand.
        readerLayoutBusy=true;for(int i=start;i<end;i++)insertReaderRow(book,i,false,token);
        LinearLayout footer=vertical();readerFooter=footer;footer.setBackgroundColor(paper);footer.setPadding(d(Design.X4),d(Design.X1),d(Design.X4),0);
        readerProgress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);readerProgress.setMax(100);readerProgress.setProgressTintList(ColorStateList.valueOf(accent));readerProgress.setProgressBackgroundTintList(ColorStateList.valueOf(line));footer.addView(readerProgress,new LinearLayout.LayoutParams(-1,d(2)));
        LinearLayout pages=horizontal();readerPrevious=link("‹  Previous",()->jumpParagraph(Math.max(0,page*PAGE-PAGE)));weight(pages,readerPrevious);readerPageLabel=text("",12,muted,false);readerPageLabel.setGravity(Gravity.CENTER);pages.addView(readerPageLabel,new LinearLayout.LayoutParams(d(78),-2));readerNext=link("Next  ›",()->jumpParagraph(Math.min(book.paragraphs.size()-1,(page+1)*PAGE)));weight(pages,readerNext);if(!continuous)add(footer,pages);
        if(immersive){
            LinearLayout restore=horizontal();restore.setMinimumHeight(d(48));restore.setGravity(Gravity.CENTER);
            restore.addView(new Glyph("minimize",accent),d(16),d(16));space(restore,9);
            restore.addView(text("Show controls",Design.LABEL,accent,false));
            touch(restore,Color.TRANSPARENT,6,this::focusReading);add(footer,restore);
        }
        add(root,footer);previousProgress=-1;updateReaderProgress(initial);
        if(pageSlide!=0){
            enter(readerColumn,24*pageSlide,true,200);
            if(atmosphereScene!=null&&atmosphereScene.model instanceof OldLibrary room&&motion())room.turnPage(pageSlide);
        }
        final ScrollView scroll=readerScroll;scroll.setOnScrollChangeListener((v,x,y,ox,oy)->{if(scroll!=readerScroll||readerLayoutBusy||token!=generation)return;ReaderAnchor a=captureAnchor();if(a==null)return;updateReaderProgress(a.index);schedulePrefetch();if(continuousReading()&&selectedIndex<0){if(y>oy&&readerColumn.getHeight()-y-scroll.getHeight()<d(300))extendReader(false);else if(y<oy&&y<d(120))extendReader(true);}});
        restoreAnchor(new ReaderAnchor(initial,-1,0),true);chrome.setBackgroundColor(paper);readerSky();mountAudio();if(audioPlaying)paintSpeech(true);schedulePrefetch();
    }
    private void insertReaderRow(Book book,int idx,boolean prepend,int token){
        String paragraph=book.paragraphs.get(idx);LinearLayout panel=vertical();TextView chapterLabel=null;int chapter=book.chapterStarts.indexOf(idx);
        if(chapter>=0&&chapter<book.chapterTitles.size()){chapterLabel=sectionTitle(book.chapterTitles.get(chapter));add(panel,chapterLabel);gap(panel,8);}
        LinearLayout content=horizontal();content.setGravity(Gravity.TOP);LinearLayout passage=vertical();content.addView(passage,new LinearLayout.LayoutParams(0,-2,1));
        TextView original=text("",readerSize,ink,false);original.setBreakStrategy(android.graphics.text.LineBreaker.BREAK_STRATEGY_SIMPLE);bindReaderSelection(original,book,idx);add(passage,original);
        TextView readingLine=text("",12,muted,false);readingLine.setPadding(0,d(2),0,d(2));add(passage,readingLine);
        TextView translation=text("",Design.TRANSLATION,muted,false);String existing=paragraphTranslation(book,idx);translation.setText(existing);translation.setVisibility(parallel&&!existing.isEmpty()?View.VISIBLE:View.GONE);translation.setPadding(0,d(4),0,0);add(passage,translation);ProgressBar progress=new ProgressBar(this,null,android.R.attr.progressBarStyleSmall);progress.setIndeterminateTintList(ColorStateList.valueOf(accent));progress.setVisibility(View.GONE);LinearLayout.LayoutParams pp=new LinearLayout.LayoutParams(d(18),d(18));pp.topMargin=d(4);passage.addView(progress,pp);
        LinearLayout actions=vertical();actions.setGravity(Gravity.TOP|Gravity.CENTER_HORIZONTAL);
        LinearLayout audio=iconButton("audio","Listen to paragraph "+(idx+1),()->{
            if(audioBook==book&&audioParagraph==idx&&clipStart==0&&clip==Clip.PARAGRAPH)resumeAudio();
            else listenClip(book,idx,0,paragraph.length(),Clip.PARAGRAPH);
        });
        add(actions,audio);
        LinearLayout targetAudio=iconButton("play","Listen to translation",()->speak(visibleTranslation(book,idx),book.target));add(actions,targetAudio);
        LinearLayout translate=iconButton("languages","Translate with Gemini",()->{
            for(LiveRow row:liveRows)if(row.translation==translation){toggleGemini(row);return;}
        });
        actions.addView(translate,0,new LinearLayout.LayoutParams(-1,-2));
        TextView phrase=readerIcon("Paragraph tools",()->paragraphTools(book,idx,translation,token));add(actions,phrase);content.addView(actions,new LinearLayout.LayoutParams(d(48),-2));add(panel,content);
        View separator=new View(this);boolean followed=idx<book.paragraphs.size()-1;LiveRow live=new LiveRow(book,idx,original,translation,chapterLabel,actions,audio,translate,phrase,panel,separator,followed);live.attribution=googleCredit();add(passage,live.attribution);live.inline=text("",Design.TRANSLATION,muted,false);live.inline.setPadding(0,d(8),0,d(4));
        live.inline.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);add(passage,live.inline);
        live.loading=progress;live.targetAudio=targetAudio;live.readingLine=readingLine;
        if(prepend){readerColumn.addView(panel,0,new LinearLayout.LayoutParams(-1,-2));if(followed)readerColumn.addView(separator,1,new LinearLayout.LayoutParams(-1,0));liveRows.add(0,live);}else{add(readerColumn,panel);if(followed)readerColumn.addView(separator,new LinearLayout.LayoutParams(-1,0));liveRows.add(live);}
        applyLiveRow(live,!existing.isEmpty());if(activeTranslation!=null&&activeTranslation.book==book&&activeTranslation.index==idx)showTranslationJob(activeTranslation,null,null);
    }
    private TextView readerIcon(String label,Runnable click){TextView v=text("⋯",16,accent,false);v.setGravity(Gravity.CENTER);v.setMinimumHeight(d(Design.TOUCH));v.setContentDescription(label);touch(v,Color.TRANSPARENT,8,click);return v;}
    private String visibleTranslation(Book b,int index){
        for(LiveRow row:liveRows)if(row.book==b&&row.index==index&&row.inlineOpen&&row.inlineReady)return row.inline.getText().toString();
        return paragraphTranslation(b,index);
    }
    private void toggleGemini(LiveRow row){
        ReaderAnchor anchor=captureAnchor();
        if(row.inlineOpen||row.inlineBusy||row.inlineReady){
            row.inlineOpen=!row.inlineOpen;applyLiveRow(row);restoreAnchor(anchor,false);
            if(row.inlineOpen)enter(row.inline,5,false,170);return;
        }
        Book b=row.book;int i=row.index,token=generation;
        Ai.Config profile=providerProfile("Gemini");
        String source=b.source,target=b.target,paragraph=b.paragraphs.get(i);
        String key="inline:"+cacheKey(profile,b,i,paragraph,false);
        String existing=cache.getString(key,"");
        if(existing.isEmpty()&&!profile.ready()){
            profileEditor("Gemini",()->{if(token==generation&&liveRows.contains(row)&&providerProfile("Gemini").ready())toggleGemini(row);});return;
        }
        row.inlineOpen=true;row.inlineReady=!existing.isEmpty();row.inlineBusy=!row.inlineReady;
        row.inline.setText(row.inlineReady?existing:"Translating with Gemini…");
        applyLiveRow(row);restoreAnchor(anchor,false);
        enter(row.inline,5,false,170);
        if(row.inlineReady)return;
        paragraphIo.execute(()->{
            if(token!=generation)return;
            String translated=cache.getString(key,"");
            try{
                if(translated.isEmpty()){
                    translated=Ai.translate(profile,source,target,paragraph,"",false).trim();
                    if(!translated.isEmpty())cache.edit().putString(key,translated).apply();
                }
            }catch(Exception failure){translated="";}
            String answer=translated;
            runOnUiThread(()->{
                if(isDestroyed()||isFinishing()||token!=generation||current!=b||!liveRows.contains(row))return;
                row.inlineBusy=false;
                if(!key.equals("inline:"+cacheKey(providerProfile("Gemini"),b,i,b.paragraphs.get(i),false))){
                    row.inlineOpen=false;applyLiveRow(row);return;
                }
                ReaderAnchor pos=captureAnchor();
                row.inlineReady=!answer.isEmpty();row.inline.setText(answer);
                if(!row.inlineReady&&row.inlineOpen){
                    row.inlineOpen=false;
                    toast(Ai.freeOnly.getAsBoolean()?"Gemini is disabled by Free models only.":"Gemini couldn’t translate this paragraph. Tap to retry.");
                }
                applyLiveRow(row);restoreAnchor(pos,false);
                if(row.inlineOpen)enter(row.inline,4,false,155);
            });
        });
    }
    private void paragraphTools(Book b,int i,TextView translation,int token){
        ToolMenu menu=new ToolMenu("Paragraph "+(i+1));
        if(!prefs.getBoolean("reader:hideTranslate",false)){
            menu.item("languages","Translate paragraph",false,()->{
                if(alternativeText(b,i))return;
                for(LiveRow row:liveRows)if(row.translation==translation){row.manuallyShown=true;row.inlineOpen=false;applyLiveRow(row);}
                translation.setVisibility(View.VISIBLE);styleReading(translation,b.target,true);requestParagraph(b,i,translation,token,true);
            });
            menu.item("sliders-horizontal","Compare translations",true,()->compareModels(b,i));
        }
        if(!prefs.getBoolean("reader:hidePhrase",false))menu.item("search","Look up a phrase",true,()->phraseSheet(b,i));
        if(!prefs.getBoolean("reader:hideAudio",false)){
            menu.group("Listen");
            menu.item("play","Play from here",false,()->startAudio(b,i));
            menu.item("audio","Read paragraph aloud",false,()->listenClip(b,i,0,b.paragraphs.get(i).length(),Clip.PARAGRAPH));
            String target=visibleTranslation(b,i);
            if(!target.isEmpty())menu.item("audio","Translation",false,()->speak(target,b.target));
        }
        menu.group("Corrections");
        menu.item("pencil","Edit paragraph",true,()->editParagraph(b,i));
        if(isThai(b.source))menu.item("pencil","Correct word boundaries",true,()->boundaryEditor(b,i));
        if(menu.rows.getChildCount()==0)toast("No paragraph actions enabled");else menu.show();
    }
    private boolean continuousReading(){return prefs.getBoolean("reader:continuous",true);}
    private ReaderAnchor pendingReflowAnchor;private int pendingParagraph=-1;private boolean readerLayoutBusy=false;private int anchorRevision=0;private ProgressBar readerProgress;private TextView readerPageLabel,readerPrevious,readerNext;
    private void jumpParagraph(int i){pendingParagraph=i;page=i/PAGE;openReader();}
    private void updateReaderProgress(int index){
        if(returnAppearance||current==null||previousProgress==index)return;
        boolean animate=previousProgress>=0||pageSlide!=0;
        previousProgress=index;recordVisit(current,index);page=index/PAGE;if(prefs.getBoolean("reader:bookmark",true)&&(prefs.getInt("paragraph:"+current.id,-1)!=index||!prefs.getString("last","").equals(current.id)))prefs.edit().putString("last",current.id).putInt("page:"+current.id,page).putInt("paragraph:"+current.id,index).apply();if(readerProgress!=null)readerProgress.setProgress(LibraryShelf.progress(index,current.paragraphs.size(),bookState(current)==3),animate&&motion());if(readerPageLabel!=null)readerPageLabel.setText((page+1)+" of "+pageCount(current));if(readerPrevious!=null){readerPrevious.setEnabled(page>0);readerPrevious.setAlpha(page>0?1f:.35f);}if(readerNext!=null){readerNext.setEnabled(page+1<pageCount(current));readerNext.setAlpha(page+1<pageCount(current)?1f:.35f);}}
    private static final class ReaderAnchor{final int index,offset,delta;ReaderAnchor(int i,int o,int d){index=i;offset=o;delta=d;}}
    private int withinColumn(View v){int y=0;while(v!=readerColumn&&v.getParent() instanceof View){y+=v.getTop();v=(View)v.getParent();}return y;}
    private ReaderAnchor captureAnchor(){if(readerScroll==null||liveRows.isEmpty())return null;int y=readerScroll.getScrollY();for(LiveRow r:liveRows){if(r.panel.getBottom()>y){TextView v=r.original;android.text.Layout l=v.getLayout();int top=withinColumn(v)+v.getTotalPaddingTop();if(l!=null&&v.getVisibility()==View.VISIBLE&&y>=top&&y<top+l.getHeight()){int ln=l.getLineForVertical(y-top);return new ReaderAnchor(r.index,sourceOffset(v,l.getLineStart(ln)),y-top-l.getLineTop(ln));}return new ReaderAnchor(r.index,-1,y-r.panel.getTop());}}return new ReaderAnchor(liveRows.get(liveRows.size()-1).index,-1,0);}
    private void restoreAnchor(ReaderAnchor a,boolean persist){if(a==null||readerScroll==null){readerLayoutBusy=false;return;}final ScrollView target=readerScroll;final int revision=++anchorRevision;readerLayoutBusy=true;pendingReflowAnchor=a;target.getViewTreeObserver().addOnPreDrawListener(new ViewTreeObserver.OnPreDrawListener(){public boolean onPreDraw(){if(target.getViewTreeObserver().isAlive())target.getViewTreeObserver().removeOnPreDrawListener(this);if(target!=readerScroll||revision!=anchorRevision)return true;int y=target.getScrollY();for(LiveRow r:liveRows)if(r.index==a.index){y=r.panel.getTop()+a.delta;android.text.Layout l=r.original.getLayout();if(a.offset>=0&&l!=null&&r.original.getVisibility()==View.VISIBLE){int ln=l.getLineForOffset(displayStart(r.original,a.offset));y=withinColumn(r.original)+r.original.getTotalPaddingTop()+l.getLineTop(ln)+a.delta;}break;}if(dictionaryFrame!=null&&selectedIndex>=0){for(LiveRow r:liveRows)if(r.index==selectedIndex&&r.original.getLayout()!=null){android.text.Layout l=r.original.getLayout();int ln=l.getLineForOffset(displayStart(r.original,selectedStart));int top=withinColumn(r.original)+r.original.getTotalPaddingTop()+l.getLineTop(ln);if(top<y||top+l.getLineBottom(ln)-l.getLineTop(ln)>y+target.getHeight())y=Math.max(0,top-d(12));break;}}target.scrollTo(0,Math.max(0,y));readerLayoutBusy=false;pendingReflowAnchor=null;if(persist)updateReaderProgress(a.index);
            if(continuousReading()&&selectedIndex<0&&ReaderWindow.needsMore(target.getHeight(),
                    readerColumn.getHeight()-target.getScrollY(),liveRows.size(),PAGE)){
                target.post(()->{
                    if(target!=readerScroll||revision!=anchorRevision||liveRows.isEmpty())return;
                    if(liveRows.get(liveRows.size()-1).index<current.paragraphs.size()-1)extendReader(false);
                    else if(!target.canScrollVertically(-1)&&!target.canScrollVertically(1))extendReader(true);
                });
            }
            return true;}});target.invalidate();}
    private void extendReader(boolean before){if(readerLayoutBusy||liveRows.isEmpty()||readerColumn==null)return;int first=liveRows.get(0).index,last=liveRows.get(liveRows.size()-1).index;if(before&&first==0||!before&&last>=current.paragraphs.size()-1)return;ReaderAnchor a=captureAnchor();readerLayoutBusy=true;if(before){for(int n=first-1;n>=ReaderWindow.precedingStart(first,PAGE);n--)insertReaderRow(current,n,true,generation);}else{for(int n=last+1;n<=ReaderWindow.followingEnd(last,current.paragraphs.size(),PAGE);n++)insertReaderRow(current,n,false,generation);}while(liveRows.size()>ReaderWindow.maxRows(PAGE)){LiveRow r=liveRows.remove(before?liveRows.size()-1:0);readerColumn.removeView(r.panel);readerColumn.removeView(r.separator);}restoreAnchor(a,false);}
    private Locale locale(String lang){return TranslationPolicy.locale(lang);}
    private int selectedIndex=-1,selectedStart=-1,selectedEnd=-1;
    private String wordSpacing(Book b){return isThai(b.source)?prefs.getString("thai:wordSpacing","Subtle"):"Natural";}
    private int sourceOffset(TextView view,int offset){Object tag=view.getTag();return tag instanceof WordSpacing?((WordSpacing)tag).source(offset):offset;}
    private int displayStart(TextView view,int offset){Object tag=view.getTag();return tag instanceof WordSpacing?((WordSpacing)tag).start(offset):Math.max(0,Math.min(offset,view.length()));}
    private int displayEnd(TextView view,int offset){Object tag=view.getTag();return tag instanceof WordSpacing?((WordSpacing)tag).end(offset):Math.max(0,Math.min(offset,view.length()));}
    private String indexedSnapshot;
    private JSONArray indexedVocab;
    private final Map<String,JSONObject> savedIndex=new HashMap<>();
    private String prepareIndex(Book book){
        String snapshot=prefs.getString("vocab","[]");
        if(indexedSnapshot!=snapshot||indexedVocab!=vocab){
            indexedSnapshot=snapshot;indexedVocab=vocab;savedIndex.clear();
            for(int i=0;i<vocab.length();i++){
                JSONObject entry=vocab.optJSONObject(i);
                if(entry!=null)savedIndex.putIfAbsent(identity(entry),entry);
            }
        }
        return personalIdentity(book.source,book.target,"");
    }
    private void setReaderText(TextView view,Book book,int idx){String p=book.paragraphs.get(idx);List<int[]> ranges=lexicalRanges(book,p);Map<Integer,String> glosses=new HashMap<>();
        String identityPrefix=prepareIndex(book),learnedPrefix=learnedKey(book,"");
        int learnedColor=roleColor("Learned words"),savedColor=roleColor("Saved words"),normalColor=roleColor("Text");
        boolean gloss=prefs.getBoolean("reader:gloss",false);
        Map<String,JSONObject> saved=new HashMap<>();
        for(int[] r:ranges){
            String token=p.substring(r[0],r[1]);
            if(!saved.containsKey(token))saved.put(token,savedIndex.get(identityPrefix+PersonalLexicon.spelling(token)));
            if(!gloss)continue;
            JSONObject entry=saved.get(token);
            if(entry==null)continue;
            String meaning=glossLabel(entry,preferred(entry));
            if(!meaning.isEmpty())glosses.put(r[1]," ("+meaning.substring(0,meaning.offsetByCodePoints(0,Math.min(80,meaning.codePointCount(0,meaning.length()))))+")");
        }
        BreakIterator chars=prefs.getBoolean("reader:bionic",false)?BreakIterator.getCharacterInstance(locale(book.source)):null;
        WordSpacing map=new WordSpacing(p,ranges,wordSpacing(book),glosses);view.setTag(map);SpannableString s=new SpannableString(map.text);
        markPassages(book,idx,p,map,s);
        for(int at=map.bars.nextSetBit(0);at>=0;at=map.bars.nextSetBit(at+1))
            s.setSpan(new ThaiBar(),at,at+1,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        int indent=d(prefs.getFloat("reader:indent",0));if(indent>0&&!p.isEmpty())s.setSpan(new android.text.style.LeadingMarginSpan.Standard(indent,0),0,s.length(),Spanned.SPAN_PARAGRAPH);for(int[] range:ranges){int start=range[0],end=range[1];String word=p.substring(start,end);if(!word.codePoints().anyMatch(Character::isLetterOrDigit))continue;if(chars!=null){
                chars.setText(word);int prefix=chars.following((word.length()-1)/2);
                if(prefix>0)s.setSpan(new android.text.style.StyleSpan(Typeface.BOLD),map.start(start),map.end(start+prefix),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            if(glosses.containsKey(end)){
                s.setSpan(new android.text.style.RelativeSizeSpan(.78f),map.end(end),map.start(end),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                s.setSpan(new android.text.style.ForegroundColorSpan(roleColor("Translation")),map.end(end),map.start(end),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            int c=prefs.getBoolean(learnedPrefix+word,false)?learnedColor:saved.get(word)!=null?savedColor:normalColor;s.setSpan(new android.text.style.ForegroundColorSpan(c),map.start(start),map.end(end),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);}if(idx==selectedIndex&&selectedStart>=0&&selectedEnd<=p.length()&&selectedEnd>selectedStart)s.setSpan(new android.text.style.BackgroundColorSpan(roleColor("Highlighting")),map.start(selectedStart),map.end(selectedEnd),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);view.setText(s,TextView.BufferType.SPANNABLE);}
    private void translateSelection(Book book,int index,String selection){
        int token=generation;
        String source=book.source,target=book.target;
        Ai.Config profile=providerProfile("Gemini");
        if(Ai.freeOnly.getAsBoolean()){
            toast("Gemini is disabled by Free models only.");return;
        }
        if(!profile.ready()){
            profileEditor("Gemini",()->{
                if(token==generation&&current==book&&providerProfile("Gemini").ready())
                    translateSelection(book,index,selection);
            });
            return;
        }
        LinearLayout form=studioForm(),tools=horizontal();
        String key="selection:"+cacheKey(profile,book,index,selection,false);
        TextView status=text("",Design.LABEL,muted,false);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(form,status);gap(form,8);
        TextView translation=text("",Design.SECTION,ink,false);
        translation.setTextIsSelectable(true);translation.setTextLocale(locale(target));
        translation.setLineSpacing(d(3),1f);add(form,translation);
        tools.addView(iconButton("audio","Listen to translation",()->speak(translation.getText().toString(),target)));
        tools.addView(iconButton("copy","Copy translation",()->{
            ClipData clip=ClipData.newPlainText("Translation",translation.getText());
            PersistableBundle options=new PersistableBundle();
            options.putBoolean("android.content.extra.IS_SENSITIVE",true);clip.getDescription().setExtras(options);
            getSystemService(android.content.ClipboardManager.class).setPrimaryClip(clip);
            toast("Translation copied");
        }));
        add(form,tools);
        ProgressBar progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        progress.setIndeterminate(true);add(form,progress);
        TextView retry=link("Try again",()->{});
        add(form,retry);gap(form,12);divider(form);gap(form,12);
        add(form,text("Selected text",Design.LABEL,accent,true));gap(form,6);
        TextView original=text(selection,Design.BODY,muted,false);
        original.setTextIsSelectable(true);original.setTextLocale(locale(source));original.setLineSpacing(d(3),1f);
        add(form,original);
        Dialog dialog=formSheet("Translation",form,"Done",Dialog::dismiss);
        class Request implements Runnable {
            java.util.concurrent.Future<?> pending;
            void display(String answer){
                boolean ok=!answer.isEmpty();
                progress.setVisibility(View.GONE);retry.setVisibility(ok?View.GONE:View.VISIBLE);
                status.setText(ok?target+" · Gemini":"Gemini couldn’t translate this selection. Check your connection or key.");
                translation.setText(answer);translation.setVisibility(ok?View.VISIBLE:View.GONE);
                tools.setVisibility(ok?View.VISIBLE:View.GONE);
                if(ok)enter(translation,6,false,180);
            }
            public void run(){
                String cached=cache.getString(key,"");
                if(!cached.isEmpty()){display(cached);return;}
                translation.setVisibility(View.GONE);tools.setVisibility(View.GONE);retry.setVisibility(View.GONE);
                status.setText("Translating selection with Gemini…");progress.setVisibility(View.VISIBLE);
                pending=paragraphIo.submit(()->{
                    if(token!=generation||Thread.currentThread().isInterrupted())return;
                    String result;
                    try{result=Ai.translate(profile,source,target,selection,"",false).trim();}
                    catch(Exception failure){result="";}
                    String answer=result;
                    runOnUiThread(()->{
                        if(!dialog.isShowing()||isDestroyed()||isFinishing()||generation!=token||current!=book)return;
                        Ai.Config active=providerProfile("Gemini");
                        if(!profile.model.equals(active.model)||!profile.key.equals(active.key)
                                ||!source.equals(book.source)||!target.equals(book.target)){dialog.dismiss();return;}
                        if(!answer.isEmpty())cache.edit().putString(key,answer).apply();
                        display(answer);
                    });
                });
            }
        }
        Request request=new Request();
        dialog.setOnDismissListener(dlg->{if(request.pending!=null)request.pending.cancel(true);});
        retry.setOnClickListener(v->request.run());request.run();
    }
    private static final int LOOK_UP_SELECTION=813, TRANSLATE_SELECTION=814, READ_SELECTION=815, READ_SENTENCE=816, SAVE_SELECTION=817, HIGHLIGHT_SELECTION=818, LOOP_SELECTION=819;
    private void bindReaderSelection(TextView view,Book b,int index){
        view.setTextIsSelectable(true);
        view.setHighlightColor(roleColor("Highlighting"));
        view.setCustomSelectionActionModeCallback(new ActionMode.Callback(){
            public boolean onCreateActionMode(ActionMode mode,Menu menu){
                menu.add(0,TRANSLATE_SELECTION,0,"Translate with Gemini").setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
                menu.add(0,HIGHLIGHT_SELECTION,4,"Save highlight").setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);
                menu.add(0,SAVE_SELECTION,1,"Save to dictionary").setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
                menu.add(0,LOOP_SELECTION,3,"Loop selection").setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);
                menu.add(0,READ_SENTENCE,3,"Read sentence").setShowAsAction(MenuItem.SHOW_AS_ACTION_NEVER);
                menu.add(0,READ_SELECTION,1,"Read selection").setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
                menu.add(0,LOOK_UP_SELECTION,2,"Look up").setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
                return true;
            }
            public boolean onPrepareActionMode(ActionMode mode,Menu menu){return false;}
            public void onDestroyActionMode(ActionMode mode){}
            public boolean onActionItemClicked(ActionMode mode,MenuItem item){
                int id=item.getItemId();
                if(id!=LOOP_SELECTION&&id!=HIGHLIGHT_SELECTION&&id!=SAVE_SELECTION&&id!=READ_SENTENCE&&id!=READ_SELECTION&&id!=LOOK_UP_SELECTION&&id!=TRANSLATE_SELECTION&&id!=android.R.id.copy)return false;
                if(screen!=1||current!=b||!view.isAttachedToWindow())return true;
                int start=view.getSelectionStart(),end=view.getSelectionEnd();
                if(start<0||end<0)return true;
                int a=sourceOffset(view,Math.min(start,end)),z=sourceOffset(view,Math.max(start,end));
                String paragraph=b.paragraphs.get(index);
                String selection=WordSpacing.selection(paragraph,a,z);
                if(selection.isEmpty()){toast("Select some original text first.");return true;}
                if(id==LOOK_UP_SELECTION&&selection.length()>300){
                    toast("Look up handles 300 characters. Use Translate with Gemini for longer passages.");return true;
                }
                if(id==HIGHLIGHT_SELECTION){mode.finish();markReading(b,index,a,z);return true;}
                if(id==SAVE_SELECTION){
                    String token=selection.trim();
                    if(token.isEmpty()||token.length()>300){toast("Select 1 to 300 characters to save.");return true;}
                    mode.finish();
                    if(audioPlaying)pauseAudio();
                    JSONObject saved=findEntry(b,token);
                    if(saved!=null)openSaved(saved);
                    else editEntry(b,index,token,"","","","",null,MainActivity.this::refreshSelection,a+selection.indexOf(token));
                    return true;
                }
                mode.finish();
                if(id==android.R.id.copy){
                    getSystemService(android.content.ClipboardManager.class).setPrimaryClip(ClipData.newPlainText("Text",selection));
                }else if(id==READ_SELECTION||id==LOOP_SELECTION)listenClip(b,index,a,z,Clip.SELECTION,id==LOOP_SELECTION);
                else if(id==READ_SENTENCE)listenSentence(b,index,a);
                else if(id==LOOK_UP_SELECTION)lookupSelection(b,index,a,z);
                else if(!selection.trim().isEmpty())translateSelection(b,index,selection);
                return true;
            }
        });
        final float[] down=new float[2];final long[] time={0};final boolean[] moved={false};final int slop=ViewConfiguration.get(this).getScaledTouchSlop();view.setOnTouchListener((v,event)->{switch(event.getActionMasked()){case MotionEvent.ACTION_DOWN:down[0]=event.getX();down[1]=event.getY();time[0]=event.getEventTime();moved[0]=false;break;case MotionEvent.ACTION_MOVE:if(Math.abs(event.getX()-down[0])>slop||Math.abs(event.getY()-down[1])>slop)moved[0]=true;break;case MotionEvent.ACTION_CANCEL:moved[0]=true;break;case MotionEvent.ACTION_UP:if(!moved[0]&&event.getEventTime()-time[0]<ViewConfiguration.getLongPressTimeout()&&view.getSelectionStart()==view.getSelectionEnd()){android.text.Layout layout=view.getLayout();float tx=event.getX()-view.getTotalPaddingLeft()+view.getScrollX(),ty=event.getY()-view.getTotalPaddingTop()+view.getScrollY();if(layout==null||ty<0||ty>=layout.getHeight())break;int ln=layout.getLineForVertical((int)ty);if(tx<layout.getLineLeft(ln)-d(4)||tx>layout.getLineRight(ln)+d(4))break;int at=tappedOffset(view,view.getOffsetForPosition(event.getX(),event.getY()));view.post(()->{if(screen==1&&current==b&&view.isAttachedToWindow())lookupWord(b,index,at);});}break;}return false;});}
    private int tappedOffset(TextView view,int displayOffset){
        Object tag=view.getTag();
        return tag instanceof WordSpacing?((WordSpacing)tag).tap(displayOffset):displayOffset;
    }
    private boolean lookupWord(Book b,int i,int at){
        String paragraph=b.paragraphs.get(i);
        if(at<0||at>=paragraph.length())return false;
        for(int[] r:lexicalRanges(b,paragraph))if(at>=r[0]&&at<r[1]){
            String word=paragraph.substring(r[0],r[1]);
            if(!word.codePoints().anyMatch(Character::isLetterOrDigit))return false;
            recordTap(b,word);
            if(wordAction().equals("Listen"))speak(word,b.source);
            else lookupSelection(b,i,r[0],r[1]);
            return true;
        }
        return false;
    }
    private void lookupSelection(Book b,int i,int a,int z){if(audioPlaying)pauseAudio();String word=b.paragraphs.get(i).substring(a,z).trim();if(word.isEmpty())return;if(prefs.getBoolean(study.key("settings:speakTap"),false))speak(word,b.source);selectedIndex=i;selectedStart=a;selectedEnd=z;updateLookupHighlight();if(readerColumn!=null)readerColumn.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);wordSheet(b,i,word);}
    private void updateLookupHighlight(){for(LiveRow row:liveRows){CharSequence t=row.original.getText();if(t instanceof Spannable){Spannable sp=(Spannable)t;for(android.text.style.BackgroundColorSpan span:sp.getSpans(0,sp.length(),android.text.style.BackgroundColorSpan.class))if(!(span instanceof SpeechHighlight)&&!(span instanceof SavedPassage))sp.removeSpan(span);if(row.index==selectedIndex&&selectedStart>=0&&selectedEnd<=row.book.paragraphs.get(row.index).length())sp.setSpan(new android.text.style.BackgroundColorSpan(roleColor("Highlighting")),displayStart(row.original,selectedStart),displayEnd(row.original,selectedEnd),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);}else setReaderText(row.original,row.book,row.index);}}
    private void refreshSelection(){for(LiveRow row:liveRows){setReaderText(row.original,row.book,row.index);row.original.setHighlightColor(roleColor("Highlighting"));}if(audioPlaying)paintSpeech(true);}
    private String context(Book b,int i){StringBuilder s=new StringBuilder();for(int n=Math.max(0,i-1);n<=Math.min(b.paragraphs.size()-1,i+1);n++){String p=b.paragraphs.get(n);if(p.length()>2400)p=p.substring(0,2400);s.append(n==i?"[Current] ":"[Nearby] ").append(p).append('\n');}return s.toString();}
    private static final String DEVICE_HINT="Free · Text stays on this device. First use downloads a language pack (about 30 MB per language).";
    private static final String DEVICE_WAIT="Preparing language pack and translating…";
    private Ai.Config config(String task){
        if(task.equals("research"))return cloudConfig(task);
        String parent=TranslationPolicy.parent(task);
        if(!task.equals(parent)&&!prefs.contains("settings:device:"+task)&&!prefs.contains(task+":provider"))return config(parent);
        return prefs.getBoolean("settings:device:"+task,true)?Ai.DEVICE:cloudConfig(task);
    }
    // Keep existing credentials, task-specific overrides and generative actions independent.
    private Ai.Config cloudConfig(String task){
        if(task.equals("research")&&!prefs.contains("research:provider"))return cloudConfig("word");
        String provider=prefs.getString(task+":provider","OpenAI");if(prefs.getBoolean(task+":shared",false)){Ai.Config profile=providerProfile(provider);return new Ai.Config(provider,prefs.getString(task+":modelOverride",profile.model),profile.key);}String model=prefs.getString(task+":model",Ai.MODELS[0]);return new Ai.Config(provider,model,readSecret(task+":key"));}
    private String cacheKey(Ai.Config c,Book b,int i,String selected,boolean word){try{String v="v1\n"+c.provider+"\n"+c.model+"\n"+b.source+"\n"+b.target+"\n"+word+"\n"+selected+"\n"+context(b,i);return android.util.Base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(v.getBytes(StandardCharsets.UTF_8)),android.util.Base64.NO_WRAP);}catch(Exception e){throw new IllegalStateException(e);}}
    private String paragraphTranslation(Book b,int i){Ai.Config c=config("paragraph");String value=cache.getString(cacheKey(c,b,i,b.paragraphs.get(i),false),"");if(value.isEmpty()&&(prefs.contains("automatic:provider")||prefs.contains("settings:device:automatic")))value=cache.getString(cacheKey(config("automatic"),b,i,b.paragraphs.get(i),false),"");if(value.isEmpty()&&i<b.translations.size())value=b.translations.get(i);if(value.isEmpty())value=offlineValue(b,i);return value;}
    private boolean isGoogleResult(Book b,int i,CharSequence value){
        String key=cacheKey(Ai.DEVICE,b,i,b.paragraphs.get(i),false);
        return value.length()>0&&cache.getString(key,"").contentEquals(value);
    }
    private void paragraphLoading(TextView view,boolean show){for(LiveRow row:liveRows)if(row.translation==view&&row.loading!=null){row.loading.setVisibility(show?View.VISIBLE:View.GONE);row.attribution.setVisibility(!show&&isGoogleResult(row.book,row.index,view.getText())?View.VISIBLE:View.GONE);}}
    // Phase 2: one paragraph network worker; automatic work is scheduled only when idle.
    private final ExecutorService paragraphIo=Executors.newSingleThreadExecutor();
    private final Handler mainHandler=new Handler(Looper.getMainLooper());
    private final LinkedHashMap<String,TranslationJob> manualQueue=new LinkedHashMap<>();
    private TranslationJob activeTranslation;
    private int autoAttempts=0,autoCompleted=0;private String autoNotice="";private TextView autoControl,autoStatus;
    private volatile boolean foreground=true;
    private final Runnable prefetchTick=this::pumpTranslations;
    private static final class TranslationJob {
        final Book book;final int index;final Ai.Config cfg;final String key,source,target,selected,nearby;final boolean manual;boolean userRequested;
        TranslationJob(Book b,int i,Ai.Config c,String k,String ctx,boolean m){book=b;index=i;cfg=c;key=k;source=b.source;target=b.target;selected=b.paragraphs.get(i);nearby=ctx;manual=m;userRequested=m;}
    }
    private void schedulePrefetch(){mainHandler.removeCallbacks(prefetchTick);mainHandler.postDelayed(prefetchTick,220);}
    private void stopAuto(){auto=false;mainHandler.removeCallbacks(prefetchTick);updateAutoStatus();}
    private void toggleAuto(){if(auto){autoNotice="Automatic translation stopped";stopAuto();return;}if(activeTranslation!=null&&!activeTranslation.manual){toast("An earlier automatic request is still finishing");return;}if(cachedOnly()){toast("Cached only is selected in Translation");return;}if(!config("automatic").ready()){toast("Set an automatic provider first in Settings.");return;}int limit=prefs.getInt("prefetch:limit",30),ahead=prefs.getInt("prefetch:ahead",3);confirmSheet("Automatic translation","Translate the current and up to "+ahead+" upcoming paragraphs as you read. Up to "+limit+" new requests this session. "+(config("automatic").device()?DEVICE_HINT:"Text and nearby context go to "+config("automatic").provider+" · "+config("automatic").model+". Charges may apply.")+" Stop at any time (an active request may finish).","Enable",()->{autoAttempts=0;autoCompleted=0;autoNotice="";auto=true;parallel=true;prefs.edit().putBoolean("parallel",true).apply();redrawReader();schedulePrefetch();});}
    private void updateAutoStatus(){if(autoControl!=null)autoControl.setText(auto?"Stop AI":"Auto AI");if(autoStatus!=null){String s=auto?autoCompleted+" ready · "+autoAttempts+"/"+prefs.getInt("prefetch:limit",30)+" requests"+(activeTranslation!=null?" · translating…":""):autoNotice;autoStatus.setText(s);autoStatus.setVisibility(s.isEmpty()?View.GONE:View.VISIBLE);}}
    private void prefetchSettings(){LinearLayout form=studioForm();EditText ahead=studioField(form,"Upcoming paragraphs (1–12)",""+prefs.getInt("prefetch:ahead",3),false),cap=studioField(form,"New requests per session (1–500)",""+prefs.getInt("prefetch:limit",30),false);ahead.setInputType(2);cap.setInputType(2);add(form,text("Only untranslated passages are requested. Cached and imported translations are reused. This is a request limit, not a spending limit.",Design.CAPTION,muted,false));formSheet("Automatic translation",form,dlg->{try{int a=Integer.parseInt(ahead.getText().toString()),c=Integer.parseInt(cap.getText().toString());if(a<1||a>12||c<1||c>500)throw new IllegalArgumentException();boolean running=auto;stopAuto();prefs.edit().putInt("prefetch:ahead",a).putInt("prefetch:limit",c).apply();dlg.dismiss();if(running)toast("Settings saved. Enable Auto AI to start a new session.");}catch(Exception e){toast("Enter a look-ahead of 1–12 and a limit of 1–500");}});}
    private void requestParagraph(Book b,int i,TextView view,int token,boolean explicit){
        if(!explicit){schedulePrefetch();return;}Ai.Config c=config("paragraph");if(!c.ready()){String local=paragraphTranslation(b,i);view.setText(local.isEmpty()?"Configure a paragraph provider in Settings.":local);return;}
        String key=cacheKey(c,b,i,b.paragraphs.get(i),false),cached=cache.getString(key,"");if(!cached.isEmpty()){view.setText(cached);paragraphLoading(view,false);return;}
        view.setText(c.device()?DEVICE_WAIT:"Translating…");paragraphLoading(view,true);
        if(activeTranslation!=null&&activeTranslation.key.equals(key)){activeTranslation.userRequested=true;return;}
        if(!manualQueue.containsKey(key))manualQueue.put(key,new TranslationJob(b,i,c,key,context(b,i),true));pumpTranslations();
    }
    private void pumpTranslations(){
        if(isFinishing()||isDestroyed()||!foreground||activeTranslation!=null)return;
        TranslationJob job=null;
        while(!manualQueue.isEmpty()&&job==null){Iterator<TranslationJob> it=manualQueue.values().iterator();TranslationJob next=it.next();it.remove();if(screen==1&&current==next.book&&cacheKey(config("paragraph"),next.book,next.index,next.book.paragraphs.get(next.index),false).equals(next.key))job=next;}
        if(job==null&&screen==1&&auto&&parallel&&current!=null){
            int cap=prefs.getInt("prefetch:limit",30);if(autoAttempts>=cap){autoNotice="Session request limit reached";stopAuto();return;}
            Ai.Config c=config("automatic");if(!c.ready()){autoNotice="Configure a paragraph provider";stopAuto();return;}
            ReaderAnchor a=captureAnchor();int at=a==null?Math.max(0,page*PAGE):a.index;
            for(int i:ReadingIntelligence.ahead(at,current.paragraphs.size(),prefs.getInt("prefetch:ahead",3))){if(!paragraphTranslation(current,i).isEmpty())continue;String key=cacheKey(c,current,i,current.paragraphs.get(i),false);job=new TranslationJob(current,i,c,key,context(current,i),false);autoAttempts++;break;}
        }
        if(job==null){updateAutoStatus();return;}final TranslationJob j=job;activeTranslation=j;showTranslationJob(j,null,null);updateAutoStatus();
        paragraphIo.execute(()->{String result="",error="";try{result=cache.getString(j.key,"");if(result.isEmpty()){result=Ai.translate(j.cfg,j.source,j.target,j.selected,j.nearby,false);cache.edit().putString(j.key,result).apply();}}catch(Exception e){error=e.getMessage()==null?"Request failed":e.getMessage();}final String value=result,failed=error;runOnUiThread(()->{activeTranslation=null;if(isDestroyed()||isFinishing())return;if(!j.manual){if(failed.isEmpty())autoCompleted++;else{autoNotice="Automatic translation stopped · "+failed;stopAuto();}}showTranslationJob(j,value,failed);updateAutoStatus();pumpTranslations();});});
    }
    private void showTranslationJob(TranslationJob j,String value,String error){if(screen!=1||current!=j.book||j.index>=j.book.paragraphs.size()||!cacheKey(config(j.manual?"paragraph":"automatic"),j.book,j.index,j.book.paragraphs.get(j.index),false).equals(j.key))return;
        for(LiveRow row:liveRows)if(row.index==j.index){if(value==null){if(j.userRequested||parallel){row.loading.setVisibility(View.VISIBLE);}return;}ReaderAnchor a=captureAnchor();row.loading.setVisibility(View.GONE);if(!value.isEmpty()){row.translation.setText(value);if(j.userRequested)row.manuallyShown=true;applyLiveRow(row);if(audioPlaying)paintSpeech(true);restoreAnchor(a,false);}else if(j.userRequested){row.translation.setText("Translation unavailable. "+error);row.translation.setVisibility(View.VISIBLE);}return;}}
    private void compareModels(Book b,int index){Ai.Config first=config("paragraph");if(!first.ready()){toast("Configure the paragraph provider first");return;}String[] labels=new String[Ai.PROVIDERS.length];for(int n=0;n<labels.length;n++){Ai.Config c=providerProfile(Ai.PROVIDERS[n]);labels[n]=c.provider+" · "+(c.ready()?c.model:"Not configured");}sheetMenu("Compare with…",labels,n->{Ai.Config other=providerProfile(Ai.PROVIDERS[n]);if(!other.ready()){toast("Configure this provider in AI Studio first");return;}LinearLayout form=studioForm();add(form,text("Current: "+first.provider+" · "+first.model,Design.BODY,ink,false));EditText model=studioField(form,"Second model ID",other.model,false);add(form,text(first.device()?DEVICE_HINT+" The second model receives the paragraph and nearby text. API charges may apply.":"Up to two new API requests. Both models receive the same paragraph and nearby text. Cached results are reused.",Design.CAPTION,muted,false));formSheet("Compare translations",form,dlg->{String id=model.getText().toString().trim();if(id.isEmpty()||(first.provider.equals(other.provider)&&first.model.equals(id))){model.setError("Choose a different model");return;}dlg.dismiss();runComparison(b,index,first,new Ai.Config(other.provider,id,other.key));});});}
    private void runComparison(Book b,int i,Ai.Config first,Ai.Config second){LinearLayout content=studioForm();add(content,text(b.paragraphs.get(i),Design.BODY,ink,false));gap(content,8);LinearLayout columns=horizontal();columns.setGravity(Gravity.TOP);TextView[] outputs=new TextView[2];Ai.Config[] models={first,second};for(int k=0;k<2;k++){LinearLayout col=vertical();add(col,text(models[k].provider+" · "+models[k].model,Design.LABEL,accent,true));gap(col,8);outputs[k]=text("Waiting…",Design.BODY,ink,false);outputs[k].setTextIsSelectable(true);add(col,outputs[k]);columns.addView(col,new LinearLayout.LayoutParams(0,-2,1));if(k==0)space(columns,12);}add(content,columns);Dialog dialog=new Dialog(this);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);LinearLayout shell=vertical();shell.setBackground(sheetShape());LinearLayout header=horizontal();weight(header,sectionTitle("Model comparison"));header.addView(link("Done",dialog::dismiss));header.setPadding(d(16),0,d(12),0);add(shell,header);shell.addView(studioScroll(content),new LinearLayout.LayoutParams(-1,0,1));dialog.setContentView(shell);showSheet(dialog,Math.round(getResources().getDisplayMetrics().heightPixels*.80f));java.util.concurrent.atomic.AtomicBoolean cancelled=new java.util.concurrent.atomic.AtomicBoolean(false);dialog.setOnDismissListener(v->cancelled.set(true));String selected=b.paragraphs.get(i),nearby=context(b,i);String[] keys={cacheKey(first,b,i,selected,false),cacheKey(second,b,i,selected,false)};io.execute(()->{for(int k=0;k<2;k++){if(cancelled.get()||Thread.currentThread().isInterrupted())break;String result;try{result=cache.getString(keys[k],"");if(result.isEmpty()){result=Ai.translate(models[k],b.source,b.target,selected,nearby,false);cache.edit().putString(keys[k],result).apply();}}catch(Exception e){result="Unavailable: "+e.getMessage();}final int column=k;final String answer=result;runOnUiThread(()->{if(dialog.isShowing()){outputs[column].setText(answer);if(models[column].device()&&!answer.startsWith("Unavailable:"))add((LinearLayout)outputs[column].getParent(),googleCredit());}});}});}
    // Thai lexical merging preserves original offsets for highlighting and selection.
    private volatile Set<String> segmentationLexicon=Collections.emptySet();
    private int segmentationRevision=0;
    private void reloadSegmentationLexicon(){dictionaryIo.execute(()->{try{Set<String> heads=localDictionaries.thaiHeadwords();runOnUiThread(()->{if(isDestroyed())return;segmentationLexicon=heads;segmentationRevision++;if(screen==1)refreshLiveReader();});}catch(Exception ignored){}});}
    private String boundaryKey(Book b,String p){try{return "boundary:"+b.id+":"+android.util.Base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(p.getBytes(StandardCharsets.UTF_8)),android.util.Base64.NO_WRAP);}catch(Exception e){throw new IllegalStateException(e);}}
    private Set<String> readerCompounds(String source,String target){
        Set<String> known=new HashSet<>(Arrays.asList("ภาษาไทย","คำศัพท์","ความหมาย","เข้าใจ","หน้าต่าง","เรื่องสั้น","มั่นใจ","ความสุข","ความสงบ","จิตใจ","สติ","สมาธิ","ปัญญา","พระพุทธเจ้า","หนังสือ","เรียนรู้","พระธรรม","พระสงฆ์","นิพพาน","อริยสัจ","ไตรลักษณ์","อานาปานสติ"));
        StudyProfile pair=new StudyProfile(source,target);
        if(!pair.thai())known.clear();
        for(int n=0;n<vocab.length();n++){
            JSONObject entry=vocab.optJSONObject(n);
            if(!pair.includes(entry))continue;
            String w=entry.optString("word");
            if(isExpression(entry)&&!w.isEmpty()&&w.length()<=300)known.add(w);
            else if(w.length()<=24&&ThaiSegmentation.thaiWord(w)&&entry.optString("thaiReadingWord").equals(w))known.add(w);
        }
        return known;
    }
    private List<int[]> lexicalRanges(Book b,String p){return lexicalRanges(b,p,null);}
    private List<int[]> lexicalRanges(Book b,String p,Set<String> compounds){
        BreakIterator it=BreakIterator.getWordInstance(locale(b.source));it.setText(p);ArrayList<Integer> bounds=new ArrayList<>();for(int n=it.first();n!=BreakIterator.DONE;n=it.next())bounds.add(n);
        Set<String> preferred=compounds==null?readerCompounds(b.source,b.target):compounds;
        if(!isThai(b.source))return ReadingIntelligence.merge(p,bounds,preferred);
        String correction=prefs.getString(boundaryKey(b,p),"");if(!correction.isEmpty()){List<int[]> r=ThaiSegmentation.correction(p,correction);if(r!=null)return r;}if(!prefs.getBoolean("thai:compounds",true))return ReadingIntelligence.merge(p,bounds,Collections.emptyList());
        List<int[]> spans=ThaiSegmentation.segment(p,bounds,segmentationLexicon,preferred);
        return ResearchPhrases.merge(p,bounds,spans,preferred);
    }
    private void boundaryEditor(Book b,int i){if(!isThai(b.source)){toast("Available for Thai passages");return;}String p=b.paragraphs.get(i);if(p.contains("|")||p.length()>6000){toast("This passage is not supported by the boundary editor");return;}LinearLayout form=studioForm();add(form,text("Move, add or remove | marks only. The original text is never edited.",13,muted,false));EditText field=studioField(form,"Word boundaries",ThaiSegmentation.annotated(p,lexicalRanges(b,p)),true);add(form,link("Restore automatic boundaries",()->{prefs.edit().remove(boundaryKey(b,p)).apply();field.setText(ThaiSegmentation.annotated(p,lexicalRanges(b,p)));segmentationRevision++;refreshLiveReader();}));formSheet("Word boundaries",form,dlg->{String marked=field.getText().toString();if(ThaiSegmentation.correction(p,marked)==null){toast("Keep every original character; change only the | marks");return;}prefs.edit().putString(boundaryKey(b,p),marked).apply();segmentationRevision++;dlg.dismiss();refreshLiveReader();});}
    private String pronunciationLine(Book b,int i){String prefix=prepareIndex(b);String p=b.paragraphs.get(i);StringJoiner out=new StringJoiner("  ");for(int[] range:lexicalRanges(b,p)){String w=p.substring(range[0],range[1]);if(!ThaiSegmentation.thaiWord(w))continue;out.add(LearnerReading.display(w,thaiDisplay(w,savedIndex.get(prefix+PersonalLexicon.spelling(w)))));}return out.toString();}
    private void thaiSettings(){
        ToolMenu menu=new ToolMenu("Thai reading assistance");
        menu.group("Word boundaries");
        groupRow(menu.rows,"Word spacing",prefs.getString("thai:wordSpacing","Subtle"),()->{
            menu.dialog.dismiss();
            sheetMenu("Thai word spacing",WordSpacing.MODES,java.util.Arrays.asList(WordSpacing.MODES).indexOf(prefs.getString("thai:wordSpacing","Subtle")),i->{
                prefs.edit().putString("thai:wordSpacing",WordSpacing.MODES[i]).apply();
                if(screen==1)refreshLiveReader();thaiSettings();
            });
        });
        flag(menu.rows,"Use dictionary suggestions","Keep recognised compounds together.","thai:compounds",true);
        menu.group("Pronunciation");
        flag(menu.rows,"Romanisation","Show readings in the reader dictionary.","thai:roman",true);
        flag(menu.rows,"Reading line","Unknown words appear in brackets.","thai:readingLine",false);
        groupRow(menu.rows,"Pronunciation dictionary",thaiDictionaryLabel(),()->{menu.dialog.dismiss();thaiDictionaryMenu();});
        menu.show();
    }
    // Foreground, sentence-sequenced bilingual TTS. No background service or hidden playback.
    private Book audioBook;private int audioParagraph,audioPart,audioGeneration;private boolean audioPlaying,audioRepeat;
    private String audioMode="Original";private float audioSpeed=.85f,readingSpeed=.85f,flowSpeed=.85f;private int audioPause=350;private ArrayList<SpeechPart> speechParts=new ArrayList<>();private LinearLayout audioBar;private TextView audioLabel;private LinearLayout audioPlay;private volatile String utterance="";
    private final ExecutorService pitchIo=Executors.newSingleThreadExecutor();
    private volatile VoicePitch pitch;
    private VoicePitch previousPitch;
    private ToneTimeline lastTimeline;
    private static final class VoiceSlice {
        final String id;
        final int start,end;
        volatile VoicePitch track;
        ToneAudio audio;
        boolean ready,failed,started;
        volatile int referenceBytes;
        String rateKey;
        Runnable timeout;
        VoiceSlice(String id,int start,int end){this.id=id;this.start=start;this.end=end;}
    }
    private volatile VoiceSlice activeSlice,nextSlice;
    private Bundle voiceParams;
    private VoiceSlice sliceFor(String id){
        VoiceSlice current=activeSlice,next=nextSlice;
        if(current!=null&&id.equals(current.id))return current;
        return next!=null&&id.equals(next.id)?next:null;
    }
    private final Map<String,Float> voiceRates=new HashMap<>();
    private boolean queueSlice(int offset,boolean first){
        int end=replayEnd>=0?replayEnd:flow.chunkEnd(offset,audioSpeed,first);
        VoiceSlice slice=new VoiceSlice("continuous-"+audioGeneration+"-"+offset,offset,end);
        float requested=audioSpeed;
        if(buffered){
            android.speech.tts.Voice voice=tts.getVoice();
            String key=voice==null||voice.isNetworkConnectionRequired()?null:
                    speechStyle+"|"+voice.getName()+"|"+requested;
            boolean measure=key!=null&&requested<.6f;
            if(measure&&!voiceRates.containsKey(key))slice.rateKey=key;
            slice.audio=new ToneAudio(measure?voiceRates.getOrDefault(key,1f):1f);
        }
        if(first){activeSlice=slice;utterance=slice.id;}else nextSlice=slice;
        String text=VoiceStyle.speech(speechStyle,speechParts.get(audioPart).text.substring(offset,end));
        if(buffered){
            slice.timeout=()->{
                if(sliceFor(slice.id)!=slice||slice.ready)return;
                slice.failed=true;
                if(activeSlice==slice)startBuffer(slice);
            };
            mainHandler.postDelayed(slice.timeout,12000);
            Bundle params=voiceParams;
            File cache=getCacheDir();
            TextToSpeech engine=tts;
            analyze(()->{
                if(slice.audio.cancelled)return;
                // Android snapshots the rate with each request. Measure the first
                // offline clip once per voice and speed, counting bytes only.
                if(slice.rateKey!=null){
                    engine.setSpeechRate(1f);
                    ToneAudio.synthesize(cache,engine,text,params,"reference-"+slice.id);
                    if(slice.audio.cancelled)return;
                    engine.setSpeechRate(requested);
                }
                if(!slice.audio.cancelled&&!ToneAudio.synthesize(cache,engine,text,params,slice.id))
                    mainHandler.post(slice.timeout);
            });
            return true;
        }
        return tts.speak(text,first?TextToSpeech.QUEUE_FLUSH:TextToSpeech.QUEUE_ADD,voiceParams,slice.id)!=TextToSpeech.ERROR;
    }
    private boolean buffered,held;
    private int replayEnd=-1,replaySyllable=-1;
    private long voiceStart,voiceTime;
    private void releaseSlice(VoiceSlice slice){
        if(slice==null||slice.audio==null)return;
        if(slice.timeout!=null)mainHandler.removeCallbacks(slice.timeout);
        slice.audio.cancelled=true;
        if(slice.ready)slice.audio.release();
    }
    private void clearSlices(){
        held=false;
        releaseSlice(activeSlice);releaseSlice(nextSlice);
        activeSlice=nextSlice=null;
    }
    private void analyze(Runnable action){
        try{pitchIo.execute(action);}catch(RejectedExecutionException stopped){}
    }
    private void finishBuffer(VoiceSlice slice){
        final ToneFlow model=flow;
        int syllable=replaySyllable;
        int count=1;
        if(syllable>=0)for(ToneFlow.Word w:model.words)if(w.start==slice.start){count=w.tones.length;break;}
        final int units=count;
        float volume=voiceParams.getFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME,1f);
        float requested=audioSpeed;
        analyze(()->{
            float correction=slice.audio.adjust(requested,slice.referenceBytes);
            boolean ok=slice.audio.prepare(model,slice.start,slice.end,slice.track,volume,syllable,units);
            mainHandler.post(()->{
                if(slice.audio.cancelled||sliceFor(slice.id)!=slice){slice.audio.release();return;}
                mainHandler.removeCallbacks(slice.timeout);
                if(ok&&slice.rateKey!=null&&slice.referenceBytes>0)voiceRates.put(slice.rateKey,correction);
                slice.ready=ok;slice.failed=!ok;
                if(slice==activeSlice)startBuffer(slice);
            });
        });
    }
    private void startBuffer(VoiceSlice slice){
        if(!audioPlaying||activeSlice!=slice||slice.started)return;
        if(slice.failed||slice.ready&&!slice.audio.play()){
            // The platform voice may not provide PCM or support static playback.
            if(replaySyllable>=0)toast("Syllable audio unavailable · Playing the word");
            int start=slice.start;clearSlices();tts.stop();audioGeneration++;buffered=false;tts.setSpeechRate(audioSpeed);
            if(!queueSlice(start,true)){pauseAudio();toast("Could not start speech");}
            return;
        }
        if(!slice.ready)return;
        slice.started=true;previousPitch=pitch;pitch=slice.track;voiceTime=0;
        flow.begin(android.os.SystemClock.uptimeMillis(),audioSpeed,slice.start,slice.end);
        lastTimeline=slice.audio.timeline;flow.timed=lastTimeline.marked;
        tickSpeech();
        if(activeSlice==slice&&replayEnd<0&&slice.end<flow.length)queueSlice(slice.end,false);
    }
    private void completeSlice(){
        stopTicks();
        releaseSlice(activeSlice);
        if(nextSlice!=null){
            activeSlice=nextSlice;nextSlice=null;utterance=activeSlice.id;
            if(activeSlice.audio!=null)startBuffer(activeSlice);
            return;
        }
        utterance="";activeSlice=null;
        if(replayEnd>=0){pauseAudio();return;}
        final int g=audioGeneration;
        mainHandler.postDelayed(()->{if(audioPlaying&&g==audioGeneration)advanceSpeech(1);},audioPause);
    }
    private boolean natural;
    private LinearLayout flowModes;
    private TextView learningMode,naturalMode;
    private void chooseFlow(boolean value){
        natural=value;
        prefs.edit().putBoolean("audio:natural",value).apply();
        updateAudio();
        if(audioPlaying)tickSpeech();
    }
    private boolean hasPitch(){
        return pitch!=null&&pitch.voiced&&(buffered||pitch.index(voiceTime)<pitch.count+8);
    }
    private void drawVoice(){
        if(ribbon==null||flow==null)return;
        boolean missing=flow!=null&&spokenWord>=0&&flow.words.get(spokenWord).tones[0]<0;
        boolean measured=natural&&hasPitch();
        VoiceSlice next=nextSlice;
        ribbon.timeline(measured?lastTimeline:null);
        ribbon.neighbors(previousPitch,next!=null&&next.ready?next.track:null);
        ribbon.pitch(measured?pitch:null,voiceTime);
        if(natural||missing){
            String status=replaySyllable>=0?"Syllable · Estimated":measured?(flow.timed?"Voice pitch":"Pitch · Timing estimated"):
                    missing&&!natural?"No tone guide":audioPlaying&&voiceTime<400?"Preparing…":missing?"No pitch":"Learning";
            if(!status.contentEquals(toneStatus.getText()))toneStatus.setText(status);
        }
    }
    private static final class SpeechPart{final String text,lang;final int start,end;final boolean translated;SpeechPart(String t,String l,int a,int z,boolean tr){text=t;lang=l;start=a;end=z;translated=tr;}}
    private static final class SpeechHighlight extends android.text.style.BackgroundColorSpan{SpeechHighlight(int c){super(c);}}
    private int clipStart=-1,clipEnd,spokenWord=-1,resumeOffset;
    private enum Clip { PARAGRAPH, SENTENCE, SELECTION }
    private Clip clip=Clip.PARAGRAPH;
    private boolean flowExpanded;
    private ToneFlow flow;
    private ToneRibbon ribbon;
    private LinearLayout toneHeader,repeatButton;
    private ScrollView toneDetail;
    private TextView playerTitle;
    private LinearLayout lastSpeaker;
    private TextView toneStatus,rateButton;
    private Glyph toneChevron;
    private ProgressBar audioProgress;

    private boolean speechMotion;
    private void setupAudio(){
        natural=prefs.getBoolean("audio:natural",true);loadPlaybackRates();audioPause=prefs.getInt("audio:pause",350);
        audioMode=prefs.getString("audio:mode","Original");audioRepeat=prefs.getBoolean("audio:repeat",false);
        speechListener(primarySpeech);
    }
    private void speechListener(TextToSpeech engine){
        engine.setOnUtteranceProgressListener(new android.speech.tts.UtteranceProgressListener(){
            @Override public void onBeginSynthesis(String id,int rate,int format,int channels){
                VoiceSlice slice=sliceFor(id);
                if(slice==null||rate<8000||rate>96000||channels<1||channels>2)return;
                int bytes=format==android.media.AudioFormat.ENCODING_PCM_16BIT?2:
                        format==android.media.AudioFormat.ENCODING_PCM_8BIT?1:
                        format==android.media.AudioFormat.ENCODING_PCM_FLOAT?4:0;
                if(slice.audio!=null)slice.audio.configure(rate,format,bytes,channels);
                if(bytes!=0)slice.track=new VoicePitch(rate,bytes,channels);
            }
            @Override public void onAudioAvailable(String id,byte[] pcm){
                if(id!=null&&id.startsWith("reference-")){
                    VoiceSlice ref=sliceFor(id.substring(10));
                    if(ref!=null&&pcm!=null)ref.referenceBytes+=pcm.length;
                    return;
                }
                VoiceSlice slice=sliceFor(id);
                VoicePitch capture=slice==null?null:slice.track;
                if(capture==null||pcm==null)return;
                analyze(()->{
                    if(sliceFor(id)!=slice)return;
                    if(slice.audio!=null)slice.audio.append(pcm);
                    capture.append(pcm);
                });
            }
            public void onStart(String id){
                if(lessonSpeech(id,0))return;
                VoiceSlice current=sliceFor(id);
                if(current==null||current.audio!=null)return;
                long start=android.os.SystemClock.uptimeMillis();
                runOnUiThread(()->{
                    if(audioPlaying&&id.equals(utterance)&&flow!=null){
                        VoiceSlice slice=activeSlice;
                        voiceStart=start;voiceTime=0;pitch=slice.track;
                        flow.begin(start,audioSpeed,slice.start,slice.end);
                        if(replayEnd<0&&slice.end<flow.length&&nextSlice==null&&!queueSlice(slice.end,false)){
                            pauseAudio();toast("Could not continue speech");return;
                        }
                        tickSpeech();
                    }
                });
            }
            @Override public void onRangeStart(String id,int start,int end,int frame){
                VoiceSlice current=sliceFor(id);
                if(current==null)return;
                if(current.audio!=null){
                    analyze(()->current.audio.range(start,end,frame));return;
                }
                long now=android.os.SystemClock.uptimeMillis();
                runOnUiThread(()->{
                    if(audioPlaying&&id.equals(utterance)&&flow!=null){
                        if(pitch!=null&&frame>=0&&(frame>0||start==0))
                            voiceStart=now-frame*1000L/pitch.rate;
                        flow.range(now,start+activeSlice.start,end+activeSlice.start);
                        tickSpeech();
                    }
                });
            }
            public void onDone(String id){
                if(lessonSpeech(id,1))return;
                runOnUiThread(()->{
                    VoiceSlice slice=sliceFor(id);
                    if(slice==null)return;
                    if(slice.audio!=null){finishBuffer(slice);return;}
                    if(audioPlaying&&id.equals(utterance))completeSlice();
                });
            }
            public void onError(String id){
                if(lessonSpeech(id,2))return;
                if(id!=null&&id.startsWith("lingua-")){
                    mainHandler.post(()->{previewPlaying=false;if(!isDestroyed())toast("Couldn’t play this voice. Check voice data in Speech settings.");});return;
                }
                VoiceSlice current=sliceFor(id);
                if(current!=null&&current.audio!=null){mainHandler.post(current.timeout);return;}
                runOnUiThread(()->{if(audioPlaying&&sliceFor(id)!=null){pauseAudio();toast("Speech playback unavailable. Check installed voices.");}});
            }
        });
    }
    private ToneFlow speechFlow(SpeechPart part){
        boolean thai=isThai(part.lang);
        List<int[]> ranges;
        if(!part.translated)ranges=lexicalRanges(audioBook,part.text);
        else{
            BreakIterator it=BreakIterator.getWordInstance(locale(part.lang));it.setText(part.text);
            ArrayList<Integer> bounds=new ArrayList<>();
            for(int i=it.first();i!=BreakIterator.DONE;i=it.next())bounds.add(i);
            ranges=ReadingIntelligence.merge(part.text,bounds,Collections.emptyList());
        }
        Map<String,ThaiReading.Reading> manual=new HashMap<>();
        if(thai)for(int i=0;i<vocab.length();i++){
            JSONObject e=vocab.optJSONObject(i);
            if(e==null||e.optString("thaiReading").isEmpty()||!e.optString("source").equals(part.lang))continue;
            String word=e.optString("word");
            ThaiReading.Reading r=userThaiReading(word,e);
            if(r!=null)manual.put(word,r);
        }
        java.util.function.Function<String,ThaiReading.Reading> lookup=w->
                !thai?null:manual.containsKey(w)?manual.get(w):ThaiTone.resolve(w,thaiAlternatives(w));
        if(thai&&!part.translated){
            BreakIterator it=BreakIterator.getWordInstance(locale(part.lang));it.setText(part.text);
            ArrayList<Integer> boundaries=new ArrayList<>();
            for(int n=it.first();n!=BreakIterator.DONE;n=it.next())boundaries.add(n);
            ranges=ToneFlow.components(part.text,ranges,boundaries,
                    w->lookup.apply(w)==null&&thaiAlternatives(w).isEmpty(),w->lookup.apply(w)!=null);
        }
        if(!thai)return new ToneFlow(part.text,ranges,lookup);
        List<int[]> tokens=ranges;
        Map<String,List<ThaiReading.Reading>> dictionary=thaiLexicon;
        return new ToneFlow(part.text,tokens,lookup,(word,start)->{
            if(manual.containsKey(word))return manual.get(word);
            ThaiReading.Reading match=ThaiTone.contextual(part.text,start,word,tokens,dictionary);
            if(match!=null)return match;
            ThaiReading.Reading resolved=lookup.apply(word);
            if(resolved!=null||word.endsWith("ๆ"))return resolved;
            LinkedHashSet<String> readings=new LinkedHashSet<>();
            for(ThaiReading.Reading candidate:thaiAlternatives(word)){
                if(!candidate.roman.isEmpty())readings.add(candidate.roman);
                if(readings.size()==2)break;
            }
            return readings.isEmpty()?null:new ThaiReading.Reading(String.join(" / ",readings),"","","");
        });
    }
    private final Runnable speechTick=this::tickSpeech;
    private final Choreographer.FrameCallback speechFrame=t->tickSpeech();
    private void stopTicks(){
        mainHandler.removeCallbacks(speechTick);
        Choreographer.getInstance().removeFrameCallback(speechFrame);
    }
    private void tickSpeech(){
        stopTicks();
        if(!audioPlaying||utterance.isEmpty()||flow==null||flow.words.isEmpty())return;
        long now=android.os.SystemClock.uptimeMillis();
        VoiceSlice slice=activeSlice;
        if(slice==null)return;
        float pos;
        if(slice.audio!=null){
            if(!slice.started)return;
            float ms=slice.audio.position(now);
            if(ms<0){completeSlice();return;}
            voiceTime=Math.round(ms);
            pos=slice.audio.timeline.position(ms);
        }else{
            pitch=slice.track;voiceTime=Math.max(voiceTime,now-voiceStart);
            pos=flow.position(now);
        }
        int index=(int)pos;
        if(index!=spokenWord){
            spokenWord=index;paintSpeech(true);ensureAudioVisible();
        }
        if(audioProgress!=null)audioProgress.setProgress((int)(1000*(audioPart+pos/flow.words.size())/speechParts.size()));
        if(ribbon!=null&&toneChevron.getVisibility()==View.VISIBLE){
            ribbon.move(pos,speechMotion);
            drawVoice();
            int[] tones=flow.words.get(index).tones;
            int tone=tones[Math.min(tones.length-1,(int)((pos-index)*tones.length))];
            String name=tone<0?"":ToneFlow.NAMES[tone];
            if(!flow.timed||replaySyllable>=0)name+=" · Estimated";
            if(!natural&&tone>=0&&!name.contentEquals(toneStatus.getText()))toneStatus.setText(name);
        }
        if(flowExpanded&&speechMotion&&ribbon!=null&&ribbon.isShown())Choreographer.getInstance().postFrameCallback(speechFrame);
        else mainHandler.postDelayed(speechTick,32);
    }
    private boolean loopSelection;
    private boolean repeating(){return clipStart>=0&&clip!=Clip.PARAGRAPH?loopSelection:audioRepeat;}
    private void setRepeating(boolean repeat){
        if(clipStart>=0&&clip!=Clip.PARAGRAPH)loopSelection=repeat;
        else{audioRepeat=repeat;prefs.edit().putBoolean("audio:repeat",repeat).apply();}
    }
    private String repeatLabel(){
        if(clipStart<0||clip==Clip.PARAGRAPH)return "Repeat paragraph";
        return clip==Clip.SENTENCE?"Repeat sentence":"Repeat selection";
    }
    private void listenSentence(Book b,int index,int offset){
        String p=b.paragraphs.get(index);
        BreakIterator it=BreakIterator.getSentenceInstance(locale(b.source));
        it.setText(p);
        if(offset<0||offset>=p.length())return;
        int end=it.following(offset);
        if(end!=BreakIterator.DONE)listenClip(b,index,it.previous(),end,Clip.SENTENCE);
    }
    private void listenClip(Book b,int paragraph,int start,int end,Clip scope){
        listenClip(b,paragraph,start,end,scope,false);
    }
    private void listenClip(Book b,int paragraph,int start,int end,Clip scope,boolean loop){
        if(!ttsReady){toast("Speech engine is not ready");return;}
        if(screen!=1||b!=current||start<0||end<=start||end>b.paragraphs.get(paragraph).length())return;
        closeDictionary();pauseAudio();
        loopSelection=loop;clipStart=start;clipEnd=end;clip=scope;audioBook=b;audioParagraph=paragraph;audioPart=0;
        buildSpeech();mountAudio();resumeAudio();
    }
    private void mountAudio(){
        if(screen!=1||audioBook==null||audioBook!=current||readerFooter==null)return;
        if(audioBar!=null&&audioBar.getParent()!=null){updateAudio();return;}
        audioBar=vertical();stylePlayer();
        LinearLayout inner=vertical();inner.setPadding(d(8),0,d(8),0);add(audioBar,inner);
        LinearLayout header=horizontal();
        toneHeader=horizontal();toneHeader.setPadding(d(8),0,0,0);toneHeader.setMinimumHeight(d(48));
        playerTitle=text("Tone Flow",Design.BODY,ink,true);toneHeader.addView(playerTitle);
        space(toneHeader,6);toneChevron=new Glyph("next",accent);toneHeader.addView(toneChevron,d(16),d(16));
        weight(header,toneHeader);
        rateButton=link("",this::playbackSpeedMenu);rateButton.setPadding(0,0,0,0);header.addView(rateButton);
        header.addView(iconButton("sliders-horizontal","Playback settings",this::audioSettings));
        header.addView(iconButton("close","Close audio player",this::closeAudio));add(inner,header);

        LinearLayout detail=vertical();
        flowModes=tabStrip();
        learningMode=link("Learning",()->chooseFlow(false));
        naturalMode=link("Natural speech",()->chooseFlow(true));
        weight(flowModes,learningMode);weight(flowModes,naturalMode);add(detail,flowModes);
        ribbon=new ToneRibbon(this,accent,muted,ink,index->{});
        ToneRibbon chart=ribbon;
        chart.controls(new ToneRibbon.Controls(){
            boolean wasPlaying;
            public void hold(){
                wasPlaying=audioPlaying;
                if(audioPlaying)resumeAudio();
            }
            public void cancel(){
                if(chart==ribbon&&wasPlaying&&!audioPlaying&&foreground)resumeAudio();
            }
            public void seek(int word,int syllable,boolean single){
                if(chart!=ribbon||audioBook!=current||flow==null||word>=flow.words.size()||!foreground)return;
                ToneFlow.Word w=flow.words.get(word);
                pauseAudio();resumeOffset=w.start;spokenWord=-1;
                if(single){
                    replayEnd=w.end;
                    if(w.tones.length>1)replaySyllable=syllable;
                }
                resumeAudio();
            }
        });
        add(detail,chart);
        LinearLayout caption=horizontal();caption.setPadding(d(8),0,d(8),d(8));
        weight(caption,text("Tap to hear · Drag to replay",Design.CAPTION,muted,false));
        toneStatus=text("",Design.CAPTION,accent,true);toneStatus.setGravity(Gravity.END);
        toneStatus.setMaxWidth(d(138));caption.addView(toneStatus);add(detail,caption);
        toneDetail=new ScrollView(this){
            @Override protected void onMeasure(int width,int height){
                int limit=d(Math.max(100,getResources().getConfiguration().screenHeightDp-305));
                if(MeasureSpec.getMode(height)==MeasureSpec.UNSPECIFIED||MeasureSpec.getSize(height)>limit)
                    height=MeasureSpec.makeMeasureSpec(limit,MeasureSpec.AT_MOST);
                super.onMeasure(width,height);
            }
        };
        toneDetail.addView(detail);add(inner,toneDetail);
        flowExpanded=prefs.getBoolean("audio:flow",true)&&getResources().getConfiguration().screenHeightDp>=560;
        touch(toneHeader,Color.TRANSPARENT,6,()->{
            flowExpanded=!flowExpanded;prefs.edit().putBoolean("audio:flow",flowExpanded).apply();
            SharedMotion.fold(toneDetail,toneChevron,flowExpanded);
            syncPlaybackRate();
            if(audioPlaying)ensureAudioVisible();
            chart.postDelayed(()->{if(chart==ribbon&&audioPlaying)ensureAudioVisible();},SharedMotion.CHANGE+15);
        });
        audioProgress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        audioProgress.setMax(1000);audioProgress.setProgressTintList(ColorStateList.valueOf(accent));
        audioProgress.setProgressBackgroundTintList(ColorStateList.valueOf(line));
        inner.addView(audioProgress,new LinearLayout.LayoutParams(-1,d(2)));
        LinearLayout row=horizontal();
        repeatButton=iconButton("repeat","Repeat",()->{
            setRepeating(!repeating());updateAudio();
            if(!repeating())toast("Repeat off");
        });
        row.addView(repeatButton);
        audioLabel=text("",Design.CAPTION,muted,false);audioLabel.setPadding(d(3),0,d(4),0);weight(row,audioLabel);
        row.addView(iconButton("skip-back","Previous sentence",()->advanceSpeech(-1)));
        audioPlay=iconButton("play","Play",this::resumeAudio);row.addView(audioPlay);
        row.addView(iconButton("skip-forward","Next sentence",()->advanceSpeech(1)));
        add(inner,row);
        int pos=root.indexOfChild(readerFooter);
        LinearLayout.LayoutParams dock=new LinearLayout.LayoutParams(-1,-2);
        dock.setMargins(d(10),d(5),d(10),d(6));
        root.addView(audioBar,Math.max(1,pos),dock);
        updateAudio();enter(audioBar,8,false,165);
    }
    private void stylePlayer(){
        GradientDrawable background=shape(paper,12);background.setStroke(1,line);audioBar.setBackground(background);
    }
    private static final int MIN_SPEED_PERCENT=25;
    private void loadPlaybackRates(){
        readingSpeed=prefs.getFloat(study.key("audio:speed"),.85f);
        flowSpeed=prefs.getFloat(study.key("audio:flowSpeed"),readingSpeed);
    }
    private boolean tonePlayback(){
        return flowExpanded&&audioBook!=null&&audioPart>=0&&audioPart<speechParts.size()&&isThai(speechParts.get(audioPart).lang);
    }
    private void playbackSpeedMenu(){
        if(tonePlayback())speedSheet("Tone Flow speed","audio:flowSpeed",flowSpeed);
        else speedSheet("Reading speed","audio:speed",readingSpeed);
    }
    private SeekBar playbackSlider(LinearLayout col,String label,int maximum,int start,java.util.function.IntConsumer change){
        SeekBar slider=new SeekBar(this);
        slider.setContentDescription(label);slider.setMax(maximum);slider.setProgress(start);
        slider.setThumbTintList(ColorStateList.valueOf(accent));slider.setProgressTintList(ColorStateList.valueOf(accent));
        slider.setProgressBackgroundTintList(ColorStateList.valueOf(line));
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar v){}
            public void onStopTrackingTouch(SeekBar v){}
            public void onProgressChanged(SeekBar v,int p,boolean user){change.accept(p);}
        });
        col.addView(slider,new LinearLayout.LayoutParams(-1,d(48)));
        return slider;
    }
    private SeekBar speedControl(LinearLayout form,String title,float initial){
        LinearLayout caption=horizontal();
        weight(caption,text(title,Design.BODY,ink,true));
        TextView amount=text(speedLabel(initial),Design.SECTION,accent,true);
        caption.addView(amount);add(form,caption);
        int[] rates={25,50,75,100,150,200};
        TextView[] choices=new TextView[rates.length];
        SeekBar seek=playbackSlider(form,title,200-MIN_SPEED_PERCENT,Math.round(initial*100)-MIN_SPEED_PERCENT,v->{
            int percent=v+MIN_SPEED_PERCENT;
            amount.setText(speedLabel(percent/100f));
            for(int i=0;i<rates.length;i++)styleTab(choices[i],rates[i]==percent);
        });
        int columns=shelfWidth()<330||getResources().getConfiguration().fontScale>1.08f?3:6;
        LinearLayout row=null;
        for(int i=0;i<rates.length;i++){
            if(i%columns==0){row=horizontal();add(form,row);}
            int rate=rates[i];
            TextView preset=link(speedLabel(rate/100f),()->seek.setProgress(rate-MIN_SPEED_PERCENT));
            preset.setPadding(0,0,0,0);preset.setTextSize(12);weight(row,preset);
            styleTab(preset,rate==Math.round(initial*100));choices[i]=preset;
        }
        return seek;
    }
    private void speedSheet(String title,String key,float initial){
        LinearLayout form=studioForm();
        SeekBar seek=speedControl(form,title,initial);gap(form,12);
        add(form,text(key.equals("audio:flowSpeed")?"Used while the Thai pitch graph is open.":
            key.equals("audio:speed")?"Used for reading with the graph closed.":"Used for individual words, including your personal dictionary.",Design.LABEL,muted,false));
        formSheet("Playback",form,"Apply",dialog->{
            dialog.dismiss();saveRate(key,(seek.getProgress()+MIN_SPEED_PERCENT)/100f);
            if(screen==3)showSettings();
        });
    }
    private void saveRate(String key,float value){
        SharedPreferences.Editor edit=prefs.edit();
        if(!prefs.contains(study.key("audio:flowSpeed")))edit.putFloat(study.key("audio:flowSpeed"),flowSpeed);
        edit.putFloat(study.key(key),value).apply();loadPlaybackRates();
        syncPlaybackRate();
    }
    private void syncPlaybackRate(){
        float wanted=tonePlayback()?flowSpeed:readingSpeed;
        if(audioSpeed!=wanted){
            boolean restart=audioPlaying;
            if(restart||held)pauseAudio();
            audioSpeed=wanted;
            if(restart)resumeAudio();
        }
        updateAudio();
    }
    private String speedLabel(float speed){
        return Float.toString(speed).replaceAll("[.]0$","")+"×";
    }
    private void updateAudio(){
        if(audioBar==null||audioBook==null)return;
        boolean thai=audioPart>=0&&audioPart<speechParts.size()&&isThai(speechParts.get(audioPart).lang);
        playerTitle.setText(thai?"Tone Flow":"Playback");
        toneHeader.setEnabled(thai);toneHeader.setClickable(thai);
        toneChevron.setVisibility(thai?View.VISIBLE:View.GONE);
        if(!SharedMotion.folding(toneDetail)){
            toneDetail.setVisibility(thai&&flowExpanded?View.VISIBLE:View.GONE);
            toneChevron.setRotation(flowExpanded?-90:90);
        }
        styleTab(learningMode,!natural);styleTab(naturalMode,natural);
        if(!natural&&flow!=null&&!flow.words.isEmpty()){
            int t=flow.words.get(Math.max(0,spokenWord)).tones[0];
            toneStatus.setText(t<0?"":ToneFlow.NAMES[t]);
        }
        toneHeader.setContentDescription(thai?(flowExpanded?"Collapse":"Expand")+" tone flow":"Playback");
        ribbon.setVisibility(thai&&flow!=null&&!flow.words.isEmpty()?View.VISIBLE:View.GONE);
        if(flow!=null){
            ribbon.bind(flow);
            if(spokenWord<0&&resumeOffset>0)ribbon.seek(resumeOffset);
            drawVoice();
        }
        if(!audioPlaying&&flow!=null&&!flow.words.isEmpty()&&toneStatus.length()==0){
            int t=flow.words.get(0).tones[0];
            toneStatus.setText(t<0?"":ToneFlow.NAMES[t]);
        }
        float speed=tonePlayback()?flowSpeed:readingSpeed;
        rateButton.setText(speedLabel(speed));
        rateButton.setContentDescription((tonePlayback()?"Tone Flow speed ":"Reading speed ")+speed);
        repeatButton.setAlpha(repeating()?1f:.55f);repeatButton.setSelected(repeating());
        repeatButton.setContentDescription(repeating()?"Turn repeat off":repeatLabel());
        String scope=clipStart<0||clip==Clip.PARAGRAPH?"Paragraph "+(audioParagraph+1):clip==Clip.SENTENCE?"Sentence":"Selection";
        audioLabel.setText(scope+(speechParts.size()>1?" · "+(audioPart+1)+"/"+speechParts.size():"")+(repeating()?" · Loop":""));
        audioLabel.setTextColor(repeating()?accent:muted);
        showSpeaker(audioPlaying&&clipStart==0&&clip==Clip.PARAGRAPH);
        audioPlay.setContentDescription(audioPlaying?"Pause":"Play");
        ((Glyph)audioPlay.getChildAt(0)).setKind(audioPlaying?"pause":"play");
    }
    private void showSpeaker(boolean playing){
        LinearLayout currentSpeaker=null;
        if(playing)for(LiveRow row:liveRows)if(row.index==audioParagraph&&row.book==audioBook)currentSpeaker=row.audio;
        if(lastSpeaker==currentSpeaker)return;
        if(lastSpeaker!=null){
            ((Glyph)lastSpeaker.getChildAt(0)).setKind("audio");lastSpeaker.setContentDescription("Listen to paragraph");
        }
        lastSpeaker=currentSpeaker;
        if(lastSpeaker!=null){
            ((Glyph)lastSpeaker.getChildAt(0)).setKind("pause");lastSpeaker.setContentDescription("Pause paragraph");
        }
    }
    private void appendSpeech(String p,String lang,boolean translated){appendSpeech(p,lang,translated,0);}
    private void appendSpeech(String p,String lang,boolean translated,int offset){if(p.isEmpty())return;BreakIterator it=BreakIterator.getSentenceInstance(locale(lang));it.setText(p);ArrayList<Integer> boundaries=new ArrayList<>();for(int n=it.first();n!=BreakIterator.DONE;n=it.next())boundaries.add(n);for(int[] r:ReadingIntelligence.chunks(p,boundaries,Math.min(1000,TextToSpeech.getMaxSpeechInputLength())))speechParts.add(new SpeechPart(p.substring(r[0],r[1]),lang,offset+r[0],offset+r[1],translated));}
    private void buildSpeech(){speechParts.clear();flow=null;spokenWord=-1;resumeOffset=0;if(audioBook==null)return;
        if(clipStart>=0){
            appendSpeech(audioBook.paragraphs.get(audioParagraph).substring(clipStart,clipEnd),audioBook.source,false,clipStart);return;
        }
        String original=audioBook.paragraphs.get(audioParagraph),translated=paragraphTranslation(audioBook,audioParagraph);if(!audioMode.equals("Translation"))appendSpeech(original,audioBook.source,false);if(!audioMode.equals("Original"))appendSpeech(translated,audioBook.target,true);}
    private void startAudio(Book b,int i){if(!ttsReady){toast("Speech engine is not ready");return;}closeDictionary();pauseAudio();clipStart=-1;audioBook=b;audioParagraph=i;audioPart=0;buildSpeech();mountAudio();if(speechParts.isEmpty()){updateAudio();toast("No translation available. Translate this paragraph first or select original audio.");return;}audioPlaying=true;scheduleSleep();playSpeech();}
    private android.media.AudioFocusRequest audioFocus;
    private boolean requestPlayback(){
        if(audioFocus!=null)return true;
        android.media.AudioManager manager=getSystemService(android.media.AudioManager.class);
        android.media.AudioFocusRequest request=new android.media.AudioFocusRequest.Builder(android.media.AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(new android.media.AudioAttributes.Builder().setUsage(android.media.AudioAttributes.USAGE_MEDIA)
                .setContentType(android.media.AudioAttributes.CONTENT_TYPE_SPEECH).build())
            .setWillPauseWhenDucked(true)
            .setOnAudioFocusChangeListener(change->{if(change<0&&audioPlaying)pauseAudio();},mainHandler).build();
        if(manager.requestAudioFocus(request)!=android.media.AudioManager.AUDIOFOCUS_REQUEST_GRANTED){
            toast("Audio is in use. Tap Play to try again.");return false;
        }
        audioFocus=request;return true;
    }
    private void releasePlayback(){
        if(audioFocus==null)return;
        getSystemService(android.media.AudioManager.class).abandonAudioFocusRequest(audioFocus);
        audioFocus=null;
    }
    private void resumeAudio(){
        if(audioBook==null)return;
        if(audioPlaying){
            if(activeSlice!=null&&activeSlice.started&&activeSlice.audio!=null&&activeSlice.audio.pause()){
                held=true;audioPlaying=false;releasePlayback();stopTicks();mainHandler.removeCallbacks(sleepStop);updateAudio();return;
            }
            pauseAudio();return;
        }
        if(held){
            if(!requestPlayback())return;
            held=false;
            if(activeSlice!=null&&activeSlice.audio.play()){
                audioPlaying=true;scheduleSleep();updateAudio();tickSpeech();return;
            }
            pauseAudio();
        }
        if(!ttsReady){toast("Speech engine is not ready");return;}if(speechParts.isEmpty())buildSpeech();if(speechParts.isEmpty()){toast("No available text for this audio mode");return;}audioPart=Math.max(0,Math.min(audioPart,speechParts.size()-1));audioPlaying=true;scheduleSleep();playSpeech();}
    private void pauseAudio(){
        stopTicks();releasePlayback();
        if((audioPlaying||held)&&flow!=null&&spokenWord>=0)resumeOffset=flow.words.get(spokenWord).start;
        replaySyllable=replayEnd=-1;mainHandler.removeCallbacks(sleepStop);audioGeneration++;audioPlaying=false;utterance="";clearSlices();if(tts!=null)tts.stop();paintSpeech(false);updateAudio();}
    private void closeAudio(){if(audioBook==null&&audioBar==null){if(tts!=null&&previewPlaying){tts.stop();previewPlaying=false;}return;}pauseAudio();lastTimeline=null;previousPitch=pitch=null;flowModes=null;toneDetail=null;playerTitle=null;lastSpeaker=null;learningMode=naturalMode=null;audioBook=null;flow=null;ribbon=null;clipStart=-1;speechParts.clear();if(audioBar!=null&&audioBar.getParent() instanceof ViewGroup)((ViewGroup)audioBar.getParent()).removeView(audioBar);audioBar=null;audioLabel=null;audioPlay=null;toneHeader=null;toneStatus=null;ribbon=null;rateButton=null;repeatButton=null;toneChevron=null;audioProgress=null;}
    private void playSpeech(){if(!audioPlaying||!requestPlayback()||audioBook==null||audioPart<0||audioPart>=speechParts.size()){pauseAudio();return;}SpeechPart p=speechParts.get(audioPart);int status=p.lang.equals(preparedLanguage)?TextToSpeech.LANG_AVAILABLE:selectVoice(p.lang);preparedLanguage=null;if(status==TextToSpeech.LANG_MISSING_DATA||status==TextToSpeech.LANG_NOT_SUPPORTED){pauseAudio();toast("Install a voice for "+p.lang+" in Android text-to-speech settings");return;}lastTimeline=null;previousPitch=pitch=null;voiceTime=0;voiceStart=android.os.SystemClock.uptimeMillis();audioGeneration++;voiceParams=speechParameters(p.lang);flow=speechFlow(p);spokenWord=-1;speechMotion=motion();
        if(toneStatus!=null)toneStatus.setText("");
        if(audioProgress!=null)audioProgress.setProgress(1000*audioPart/speechParts.size());
        audioSpeed=tonePlayback()?flowSpeed:readingSpeed;
        buffered=(isThai(p.lang)||audioSpeed<.6f)&&!flow.words.isEmpty();
        tts.setSpeechRate(audioSpeed);
        if(buffered)tts.stop();
        if(!queueSlice(resumeOffset,true)){pauseAudio();toast("Could not start speech");return;}if(clipStart<0)prefs.edit().putInt("audio:position:"+audioBook.id,audioParagraph).putInt("audio:part:"+audioBook.id,audioPart).apply();ensureAudioVisible();paintSpeech(true);updateAudio();}
    private void advanceSpeech(int direction){if(audioBook==null)return;boolean running=audioPlaying;replaySyllable=replayEnd=-1;audioGeneration++;utterance="";stopTicks();clearSlices();tts.stop();
        resumeOffset=0;spokenWord=-1;
        int n=audioPart+direction;
        if(clipStart>=0){
            if(speechParts.isEmpty()){pauseAudio();return;}
            if(n>=speechParts.size()&&!repeating()){
                if(audioProgress!=null)audioProgress.setProgress(1000);
                pauseAudio();audioPart=0;spokenWord=-1;resumeOffset=0;
                if(speechParts.size()>1){pitch=previousPitch=null;voiceTime=0;flow=speechFlow(speechParts.get(0));}
                updateAudio();return;
            }
            n=Math.max(0,n%speechParts.size());
        }
        if(direction>0&&n>=speechParts.size()){if(audioRepeat&&speechParts.size()>0)n=0;else if(audioParagraph+1<audioBook.paragraphs.size()){audioParagraph++;buildSpeech();n=0;}else{pauseAudio();return;}}else if(direction<0&&n<0){if(audioParagraph>0){audioParagraph--;buildSpeech();n=Math.max(0,speechParts.size()-1);}else n=0;}audioPart=n;if(speechParts.isEmpty()){pauseAudio();toast("Missing translation at paragraph "+(audioParagraph+1));return;}audioPlaying=running;ensureAudioVisible();if(running)playSpeech();else{pitch=null;voiceTime=0;flow=speechFlow(speechParts.get(audioPart));toneStatus.setText("");paintSpeech(false);updateAudio();}}
    private void ensureAudioVisible(){if(screen!=1||current!=audioBook)return;boolean found=false;for(LiveRow r:liveRows)if(r.index==audioParagraph){found=true;break;}if(!found){pendingParagraph=audioParagraph;openReader();}if(readerScroll!=null&&dictionaryFrame==null&&appearanceFrame==null){final Book b=audioBook;final int i=audioParagraph;readerScroll.post(()->{if(current!=b||audioBook!=b||audioParagraph!=i||!audioPlaying||readerScroll==null)return;for(LiveRow r:liveRows)if(r.index==i){int top=r.panel.getTop(),bottom=r.panel.getBottom(),y=readerScroll.getScrollY();if(audioPart>=0&&audioPart<speechParts.size()){SpeechPart part=speechParts.get(audioPart);TextView v=part.translated?r.translation:r.original;android.text.Layout l=v.getLayout();if(v.getVisibility()==View.VISIBLE&&l!=null&&part.start<v.length()){int ln=l.getLineForOffset(displayStart(v,part.start+(spokenWord>=0&&flow!=null?flow.words.get(spokenWord).start:0)));top=withinColumn(v)+v.getTotalPaddingTop()+l.getLineTop(ln);bottom=withinColumn(v)+v.getTotalPaddingTop()+l.getLineBottom(ln);}}if(top<y||bottom>y+readerScroll.getHeight())readerScroll.smoothScrollTo(0,Math.max(0,top-d(8)));break;}});}}
    private int highlightedParagraph=-1;
    private void paintSpeech(boolean highlight){for(LiveRow r:liveRows){if(r.index!=audioParagraph&&r.index!=highlightedParagraph)continue;for(TextView view:new TextView[]{r.original,r.translation}){CharSequence old=view.getText();Spannable sp=old instanceof Spannable?(Spannable)old:new SpannableString(old);for(SpeechHighlight span:sp.getSpans(0,sp.length(),SpeechHighlight.class))sp.removeSpan(span);if(highlight&&r.book==audioBook&&r.index==audioParagraph&&audioPart>=0&&audioPart<speechParts.size()){SpeechPart p=speechParts.get(audioPart);if((p.translated?view==r.translation:view==r.original)&&p.start>=0&&p.end>p.start&&p.end<=(p.translated?sp.length():r.book.paragraphs.get(r.index).length())&&(p.translated?sp.subSequence(p.start,p.end).toString():r.book.paragraphs.get(r.index).substring(p.start,p.end)).equals(p.text)){
                    if(flow!=null&&spokenWord>=0){
                        ToneFlow.Word w=flow.words.get(spokenWord);
                        sp.setSpan(new SpeechHighlight(roleColor("Highlighting")),displayStart(view,p.start+w.start),displayEnd(view,p.start+w.end),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                    }
                }}if(old!=sp)view.setText(sp,TextView.BufferType.SPANNABLE);}}highlightedParagraph=highlight?audioParagraph:-1;}
    private void playbackVoice(String language){
        if(!ttsReady){toast("Speech engine is not ready");return;}
        String code=locale(language).getLanguage();
        int token=generation;TextToSpeech engine=primarySpeech;
        io.execute(()->{
            ArrayList<String> names=new ArrayList<>();
            Set<android.speech.tts.Voice> voices=engine.getVoices();
            if(voices!=null)for(android.speech.tts.Voice voice:voices){
                if(voice.getLocale().getLanguage().equals(code)&&!voice.isNetworkConnectionRequired()
                    &&(voice.getFeatures()==null||!voice.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)))names.add(voice.getName());
            }
            runOnUiThread(()->{
                if(foreground&&!isDestroyed()&&token==generation&&engine==primarySpeech)voiceChoices(code,names);
            });
        });
    }
    private String pauseLabel(int ms){
        if(ms==0)return "None";
        String length=ms<=250?"Brief":ms<=600?"Short":ms<=1200?"Medium":"Long";
        return length+" · "+java.math.BigDecimal.valueOf(ms,3).stripTrailingZeros().toPlainString()+" s";
    }
    private void audioSettings(){
        LinearLayout form=studioForm();
        boolean tone=tonePlayback();
        SeekBar speed=speedControl(form,tone?"Tone Flow speed":"Reading speed",tone?flowSpeed:readingSpeed);
        gap(form,10);divider(form);
        groupRow(form,"Voice",study.source,()->playbackVoice(study.source));
        if(!study.source.equals(study.target))groupRow(form,"Translation voice",study.target,()->playbackVoice(study.target));
        divider(form);gap(form,14);add(form,sectionTitle("Playback sequence"));
        String[] sequence={"Original","Translation","Bilingual"};
        LinearLayout tabs=tabStrip();
        int[] chosen={Math.max(0,Arrays.asList(sequence).indexOf(audioMode))};
        for(int i=0;i<sequence.length;i++){
            int index=i;TextView entry=link(sequence[i],()->{
                chosen[0]=index;
                for(int n=0;n<tabs.getChildCount();n++)styleTab((TextView)tabs.getChildAt(n),n==index);
            });
            entry.setPadding(0,0,0,0);weight(tabs,entry);styleTab(entry,i==chosen[0]);
        }
        add(form,tabs);gap(form,6);
        add(form,text("Play from here follows this order. Selected text plays in the original language.",Design.LABEL,muted,false));
        gap(form,14);
        LinearLayout pause=horizontal();weight(pause,text("Sentence pause",Design.BODY,ink,true));
        TextView duration=text(pauseLabel(audioPause),Design.LABEL,accent,false);
        pause.addView(duration);add(form,pause);
        SeekBar delay=playbackSlider(form,"Sentence pause",5000,audioPause,v->duration.setText(pauseLabel(v)));
        CheckBox repeat=studyCheck(repeatLabel(),repeating());add(form,repeat);
        formSheet("Playback",form,"Apply",dlg->{
            dlg.dismiss();
            boolean rebuild=!audioMode.equals(sequence[chosen[0]])&&audioBook!=null&&clipStart<0;
            boolean resume=rebuild&&audioPlaying;
            if(rebuild)pauseAudio();
            audioMode=sequence[chosen[0]];audioPause=delay.getProgress();
            prefs.edit().putString("audio:mode",audioMode).putInt("audio:pause",audioPause).apply();
            setRepeating(repeat.isChecked());
            if(rebuild){audioPart=0;buildSpeech();}
            saveRate(tone?"audio:flowSpeed":"audio:speed",(speed.getProgress()+MIN_SPEED_PERCENT)/100f);
            if(resume)resumeAudio();
            if(screen==3)showSettings();
        });
    }
    private void audioMenu(Book b,int i){
        int saved=Math.max(0,Math.min(b.paragraphs.size()-1,prefs.getInt("audio:position:"+b.id,i)));
        ToolMenu menu=new ToolMenu("Listen");
        menu.item("audio","Read just this paragraph",false,()->listenClip(b,i,0,b.paragraphs.get(i).length(),Clip.PARAGRAPH));
        menu.item("play","Play from this paragraph",false,()->startAudio(b,i));
        menu.item("history","Resume at paragraph "+(saved+1),false,()->{
            int part=prefs.getInt("audio:part:"+b.id,0);closeDictionary();pauseAudio();clipStart=-1;audioBook=b;audioParagraph=saved;
            buildSpeech();audioPart=Math.max(0,Math.min(part,speechParts.size()-1));mountAudio();resumeAudio();
        });
        menu.item("sliders-horizontal","Playback settings",true,this::audioSettings);menu.show();
    }
    // Keep a single current-minute painting warm while the dictionary is open,
    // including Lookup and Study. Outside Dictionary, warm once on foreground entry.
    private final Runnable valleyClock=this::warmDictionary;
    private void warmDictionary(){
        mainHandler.removeCallbacks(valleyClock);
        if(!foreground||isFinishing()||isDestroyed())return;
        requestIndex(null,0);
        if(screen==2)mainHandler.postDelayed(valleyClock,60020-System.currentTimeMillis()%60000);
    }
    @Override protected void onResume(){
        super.onResume();
        warmDictionary();
    }
    @Override protected void onStop(){mainHandler.removeCallbacks(valleyClock);flushDraft();mainHandler.removeCallbacks(releaseTimer);if(alphabet!=null)alphabet.stop();foreground=false;mainHandler.removeCallbacks(autoPilot);stopAuto();pauseAudio();
        try{getSystemService(android.net.ConnectivityManager.class).unregisterNetworkCallback(syncNetwork);}catch(RuntimeException ignored){}
        super.onStop();}
    @Override protected void onStart(){super.onStart();foreground=true;visit();optionalEngine();
        UpdateJob.schedule(this,prefs.getBoolean("settings:autoUpdates",true));
        UpdateJob.announce(this,prefs,prefs.getLong("release:latest",0));
        if(updateDot!=null)updateDot.setVisibility(hasUpdate()?View.VISIBLE:View.GONE);
        if(screen==3&&section==SettingsDirectory.ABOUT)settingsPage(section);
        boolean updateOpened=UpdateJob.OPEN.equals(getIntent().getAction());
        openUpdateNotice(getIntent());
        if(!updateOpened)showReleaseNotes(true);
        automaticUpdate();schedulePrefetch();
        prefs.registerOnSharedPreferenceChangeListener(pilotListener);
        requestSync(false);
        try{getSystemService(android.net.ConnectivityManager.class).registerDefaultNetworkCallback(syncNetwork);}catch(RuntimeException ignored){}
    }
    private boolean previewPlaying;
    private void speak(String value,String lang){speak(value,lang,prefs.getFloat(study.key("audio:pronunciation"),1f));}
    private void speak(String value,String lang,float speed){if(!ttsReady){toast("Speech engine is not ready.");return;}pauseAudio();preparedLanguage=null;int status=selectVoice(lang);if(status==TextToSpeech.LANG_MISSING_DATA||status==TextToSpeech.LANG_NOT_SUPPORTED){voiceChoices(locale(lang).getLanguage(),new ArrayList<>());return;}previewPlaying=true;tts.setSpeechRate(speed);Bundle params=speechParameters(lang);
        int max=TextToSpeech.getMaxSpeechInputLength();
        if(!speechStyle.isEmpty())max=(max-80)/5;
        for(int start=0;start<value.length();){
            int end=Math.min(start+max,value.length());
            if(end<value.length()&&Character.isLowSurrogate(value.charAt(end)))end--;
            if(tts.speak(VoiceStyle.speech(speechStyle,value.substring(start,end)),start==0?TextToSpeech.QUEUE_FLUSH:TextToSpeech.QUEUE_ADD,params,"lingua-"+start)==TextToSpeech.ERROR){toast("Could not start speech");return;}
            start=end;
        }}
    private void wordSheet(Book b,int i,String word){studioSheet(b,i,word,geminiOnTap()?providerProfile("Gemini"):config("word"),true);}
    private void saveWord(Book b,int i,String word,String meaning){editEntry(b,i,word,meaning,"","",null,()->{if(screen==1)redrawReader();});}
    private int dictionaryTab=1;
    private String lookupQuery="", savedLanguage="", savedBook="";
    private boolean alphabetical;

    private int dictionaryPosition(int tab){return tab==3?2:tab==2?3:tab;}
    private void revealTab(int slide){
        if(slide==0||!motion())return;
        for(int i=2;i<body.getChildCount();i++)enter(body.getChildAt(i),slide*10,true,SharedMotion.CHANGE);
    }
    private volatile StudyProfile study=StudyProfile.THAI;

    private void useDictionary(String source,String target){
        if(study.matches(source,target))return;
        StudyProfile next=new StudyProfile(source,target);
        study=next;
        loadPlaybackRates();
        Set<String> pairs=new LinkedHashSet<>(prefs.getStringSet("studyPairs",Collections.emptySet()));
        pairs.add(next.id);
        prefs.edit().putStringSet("studyPairs",pairs).putString("studySource",next.source)
            .putString("studyTarget",next.target).apply();
        clearWordFilters();batchScope=-1;lookupQuery="";currentResearchKeys=null;
        waitingMeanings=Collections.emptyMap();
        mainHandler.removeCallbacks(autoPilot);
        requestSync(false);
    }

    private void switchDictionary(String source,String target){
        useDictionary(source,target);
        if(screen==3)showSettings();else showWords();
    }

    private int dictionarySize(){
        int count=0;
        for(int i=0;i<vocab.length();i++)if(study.includes(vocab.optJSONObject(i)))count++;
        return count;
    }

    private void chooseDictionary(){
        ToolMenu menu=new ToolMenu("Personal dictionaries");
        Map<String,StudyProfile> choices=new LinkedHashMap<>();
        choices.put(study.id,study);
        choices.put(StudyProfile.THAI.id,StudyProfile.THAI);
        for(String id:new TreeSet<>(prefs.getStringSet("studyPairs",Collections.emptySet()))){
            String[] pair=id.split(":");
            if(pair.length==2)choices.put(id,new StudyProfile(pair[0],pair[1]));
        }
        Map<String,Set<String>> counts=new HashMap<>();
        for(int i=0;i<vocab.length();i++){
            JSONObject entry=vocab.optJSONObject(i);if(entry==null)continue;
            String from=entry.optString("source"),to=entry.optString("target");
            String id=StudyProfile.code(from)+":"+StudyProfile.code(to);
            choices.computeIfAbsent(id,k->new StudyProfile(from,to));
            counts.computeIfAbsent(id,k->new HashSet<>()).add(PersonalLexicon.spelling(entry.optString("word")));
        }
        for(StudyProfile pair:choices.values()){
            int n=counts.getOrDefault(pair.id,Collections.emptySet()).size();
            menu.item(pair.id.equals(study.id)?"check":"book",pair.label()+"  ·  "+n+(n==1?" word":" words"),false,
                ()->switchDictionary(pair.source,pair.target));
        }
        menu.group("Add a dictionary");
        for(String source:new String[]{"Sinhala","Pāli"}){
            if(!choices.containsKey(new StudyProfile(source,"English").id))
                menu.item("plus",source+" → English",false,()->switchDictionary(source,"English"));
        }
        menu.item("languages","Choose languages",true,()->pickLanguage("Language you’re learning",
            from->pickLanguage("Translate into",to->switchDictionary(from,to))));
        gap(menu.rows,8);
        add(menu.rows,text("Opening a book selects its dictionary. Each dictionary has its own flashcards, research and spreadsheet.",Design.LABEL,muted,false));
        menu.show();
    }

    private View searchShortcut;
    private void showWords(){showWords(0);}
    private void showWords(int slide){
        if(screen!=2)requestSync(false);
        if(screen!=2||dictionaryTab!=3||batchScope<0)currentBatch=null;
        overviewPanel=null;
        if(dictionaryTab!=2)cardsOpen=false;
        if(slide!=0&&screen==2&&!showingReport){
            // Retain the window, insets and navigation bar. Retire callbacks from the old body.
            generation++;readingBindings.clear();visibleWordRows=null;visibleWordCount=null;
            waitingMeanings=Collections.emptyMap();
            body.animate().cancel();root.removeView(body);body=vertical();
            root.addView(body,0,new LinearLayout.LayoutParams(-1,0,1));
        }else base(2);
        if(atmosphereScene!=null){atmosphereScene.focus=atmosphereFocus(2);atmosphereScene.redraw();}
        warmDictionary();
        LinearLayout top=vertical();
        top.setPadding(d(Design.INSET),d(8),d(Design.INSET),0);
        LinearLayout title=horizontal();
        weight(title,heading(dictionaryTab==2?"Study":dictionaryTab==3?"Research":dictionaryTab==1?"Personal dictionary":"Dictionary"));
        searchShortcut=null;
        if(dictionaryTab==1&&dictionarySize()>0){
            searchShortcut=iconButton("search","Search personal dictionary",()->{});
            searchShortcut.setVisibility(View.GONE);
            title.addView(iconButton("download","Export dictionary",this::exportMenu));
        }
        if(dictionaryTab==3){
            title.addView(iconButton("history","Research history",()->researchHistory(currentResearchKeys)));
            title.addView(iconButton("more","Research tools",this::researchMenu));
        }else title.addView(iconButton("more","Dictionary tools",this::personalTools));
        add(top,title);
        TextView languages=link(study.label()+"  ▾",this::chooseDictionary);
        languages.setContentDescription("Switch personal dictionary, "+study.label());
        languages.setTextSize(Design.LABEL);
        languages.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        languages.setPadding(0,0,0,0);
        LinearLayout pair=horizontal();weight(pair,languages);
        if(searchShortcut!=null)pair.addView(searchShortcut);
        if(dictionaryTab==0){
            ImageView swap=new ImageView(this);
            swap.setImageResource(R.drawable.dictionary_swap);
            swap.setColorFilter(muted);swap.setScaleType(ImageView.ScaleType.CENTER);
            swap.setContentDescription("Swap languages");
            touch(swap,Color.TRANSPARENT,Design.RADIUS,()->switchDictionary(study.target,study.source));
            pair.addView(swap,new LinearLayout.LayoutParams(d(48),d(48)));
        }
        add(top,pair);
        SharedMotion.Tabs tabs=new SharedMotion.Tabs(this,accent,dictionaryFrom);
        String[] names={"Look up","Personal","Study","Research"};
        for(int i:new int[]{1,3,2}){
            final int index=i;
            TextView tab=link(names[i],()->{
                if(dictionaryTab!=index||index==3&&batchScope>=0||index==2&&cardsOpen){
                    cardsOpen=false;
                    int previous=dictionaryTab;
                    batchScope=-1;dictionaryTab=index;
                    dictionaryFrom=tabs.position;
                    try{showWords(Integer.compare(dictionaryPosition(index),dictionaryPosition(previous)));}
                    finally{dictionaryFrom=-1;}
                }
            });
            tab.setTextSize(Design.LABEL);
            tab.setPadding(0,d(4),0,d(4));
            stripTab(tab,i==dictionaryTab);
            if(i==3){researchTab=tab;updateResearchTab();}
            weight(tabs,tab);
        }
        add(top,tabs);
        add(body,top);
        divider(body);
        if(dictionaryTab==0)new LookupScreen().show();
        else if(dictionaryTab==1||dictionaryTab==3){currentResearchKeys=null;requestIndex(body,slide);return;}
        else if(cardsOpen)showReviewHome();else studyHome();
        revealTab(slide);
    }

    private ArrayList<Integer> researchScope(int scope){
        if(scope==1)return matchingWords();
        ArrayList<Integer> indices=new ArrayList<>();
        for(int i=0;i<vocab.length();i++){
            JSONObject e=vocab.optJSONObject(i);
            if(study.includes(e)&&(scope==0||"Needs research".equals(e.optString("researchStatus"))))indices.add(i);
        }
        return indices;
    }
    private int batchScope=-1;
    private JSONArray batchHistory(){
        try{return new JSONArray(prefs.getString(study.key("batchHistory"),"[]"));}catch(JSONException e){return new JSONArray();}
    }
    private void promptOption(LinearLayout form,CheckBox box,String description){
        LinearLayout row=horizontal();
        weight(row,box);
        row.addView(iconButton("info","About "+box.getText(),()->{
            LinearLayout help=studioForm();
            add(help,text(description,Design.BODY,ink,false));
            formSheet(box.getText().toString(),help,"Done",Dialog::dismiss);
        }));
        add(form,row);
    }
    private SharedPreferences promptArchive(){
        return getSharedPreferences("research-prompts",MODE_PRIVATE);
    }
    private void sentPrompt(String table,String action,boolean direct,String delivery,String id,String level,boolean compare,String prompt){
        try{
            String key=UUID.randomUUID().toString();
            JSONObject event=new JSONObject().put("promptKey",key).put("level",level);
            if(direct)event.put("delivery",delivery).put("workbook",id).put("compare",compare);
            promptArchive().edit().putString(key,prompt).apply();
            recordBatch(table,action,0,event);
        }catch(JSONException e){toast("Could not record the batch");}
    }
    private void recopyPrompt(){
        JSONArray history=batchHistory();
        List<JSONObject> batches=new ArrayList<>();
        List<String> labels=new ArrayList<>();
        Set<String> active=currentResearchKeys;
        if(active==null)return;
        for(int i=history.length()-1;i>=0;i--){
            JSONObject event=history.optJSONObject(i);
            if(event==null)continue;
            List<String> keys=ResearchInbox.active(event,active);
            if(keys.isEmpty())continue;
            batches.add(event);
            String when=java.text.DateFormat.getDateTimeInstance(3,3).format(new Date(event.optLong("when")));
            labels.add(when+" · "+keys.size()+" awaiting · "+event.optString("action"));
        }
        if(batches.isEmpty()){showWords();toast("No prompts are waiting");return;}
        java.util.function.IntConsumer choose=i->recopyBatch(batches.get(i));
        if(batches.size()==1)choose.accept(0);
        else sheetMenu("Recopy prompt",labels.toArray(new String[0]),choose);
    }
    private void recopyBatch(JSONObject batch){
        if(currentResearchKeys==null)return;
        List<String> keys=ResearchInbox.active(batch,currentResearchKeys);
        String exact=promptArchive().getString(batch.optString("promptKey"),"");
        if(!exact.isEmpty()){
            Runnable copy=()->copyBatch(exact,"Original prompt copied");
            if(keys.size()<batch.optJSONArray("keys").length())
                confirmSheet("Copy the whole batch?","This includes words that have already been processed.","Copy original",copy);
            else copy.run();
            return;
        }
        confirmSheet("Rebuild this prompt?","The original prompt was not saved. Use today's instructions for the remaining words, without saved translations, book passages or Google Sheets access.","Copy rebuilt prompt",()->{
            String snapshot=prefs.getString("vocab","[]"),standard=researchStandard();
            LinearLayout origin=body;StudyProfile pair=study;
            io.execute(()->{
                try{
                    ResearchLevel level=ResearchLevel.STANDARD;
                    for(ResearchLevel option:ResearchLevel.values())if(option.prefix.equals(batch.optString("level")))level=option;
                    String prompt=ResearchInbox.rebuild(new JSONArray(snapshot),keys,pair,level,standard);
                    runOnUiThread(()->{if(body==origin&&study==pair&&researchCurrent(snapshot))copyBatch(prompt,"Rebuilt prompt copied");});
                }catch(Exception error){runOnUiThread(()->{if(body==origin)toast("Could not rebuild this batch. Prepare a new one.");});}
            });
        });
    }
    private void receiveDelivery(String token,String id,SharedPreferences state){
        if(state!=pilotPrefs()||!state.getBoolean("notes",false)||!fullSync())return;
        try{
            JSONArray requests=new JSONArray(prefs.getString(study.key("batchHistory"),"[]"));
            JSONArray inbox=null;
            for(int i=requests.length()-1;i>=0;i--){
                JSONObject event=requests.getJSONObject(i);
                if(event.optBoolean("closed")||event.optBoolean("imported")||!id.equals(event.optString("workbook"))||event.optBoolean("received"))continue;
                String batch=event.getString("delivery");
                if(!batch.matches("[a-f0-9]{16}"))continue;
                if(inbox==null)inbox=ResearchSheets.delivery(token,id);
                String raw;
                try{raw=ResearchDelivery.collect(inbox,event);}
                catch(Exception bad){
                    if(!state.getBoolean("warned."+batch,false)){
                        state.edit().putBoolean("warned."+batch,true).apply();
                        runOnUiThread(()->{if(foreground&&!isDestroyed())toast("Check the batch in Research results or paste the JSON reply");});
                    }
                    continue;
                }
                if(raw.isEmpty())continue;
                String snapshot=prefs.getString("vocab","[]");
                ResearchBatch.Result result=ResearchBatch.review(raw,new JSONArray(snapshot));
                result.delivery=batch;
                runOnUiThread(()->{
                    if(!foreground||isDestroyed()||isFinishing()||state!=pilotPrefs()||!state.getBoolean("notes",false)
                            ||!id.equals(pilotPrefs().getString("id",""))||!snapshot.equals(prefs.getString("vocab","[]")))return;
                    JSONArray history=batchHistory();
                    for(int j=0;j<history.length();j++){
                        JSONObject current=history.optJSONObject(j);
                        if(current==null||!batch.equals(current.optString("delivery"))||current.optBoolean("closed")||current.optBoolean("imported")||current.optBoolean("received"))continue;
                        try{
                            current.put("received",true).put("action","Research received from Google Sheets")
                                .put("receivedAt",System.currentTimeMillis());
                            state.edit().putString("reply."+batch,raw).apply();
                            prefs.edit().putString(study.key("batchHistory"),history.toString()).apply();
                            updateResearchTab();
                            toast("Research received from Google Sheets · Open Research");
                            if(screen==2&&dictionaryTab==3&&batchScope<0&&!showingReport)showWords();
                        }catch(JSONException ignored){toast("Check research history");}
                        return;
                    }
                });
            }
        }catch(Exception e){
            runOnUiThread(()->{if(foreground&&!isDestroyed())toast("Check Research results in Sheets or paste the JSON reply");});
        }
    }
    private TextView researchTab;
    private void updateResearchTab(){
        if(researchTab==null||screen!=2)return;
        SharedPreferences state=pilotPrefs();
        String workbook=state.getString("id","");
        boolean ready=false;
        JSONArray history=batchHistory();
        for(int i=history.length()-1;i>=0;i--){
            JSONObject event=history.optJSONObject(i);
            if(event!=null&&ResearchSessions.available(event,workbook,id->state.contains("reply."+id))){ready=true;break;}
        }
        researchTab.setText(ready?"Research •":"Research");
        researchTab.setContentDescription(ready?"Research, results ready to review":"Research");
    }
    private String batchLabel(ResearchSessions.Batch batch){
        return unit(batch.words,"word","words")+(batch.level.isEmpty()?"":" · "+batch.level);
    }
    private void reviewReply(ResearchSessions.Batch batch){
        SharedPreferences sync=pilotPrefs();
        String delivery=batch.event.optString("delivery");
        if(!batch.event.optString("workbook").equals(sync.getString("id",""))){showWords();return;}
        String raw=sync.getString("reply."+delivery,"");
        if(raw.isEmpty()){showWords();return;}
        reviewBatch(raw,false,delivery);
    }
    private void viewBatch(ResearchSessions.Batch batch){
        JSONObject event=batch.event;
        boolean sheets=event.has("delivery");
        ToolMenu menu=new ToolMenu(event.has("applied")?"Partly imported":"Awaiting results");
        LinearLayout col=menu.rows;
        gap(col,10);
        LinearLayout row=horizontal();weight(row,sectionTitle(batchLabel(batch)));
        if(!batch.inbox)row.addView(link("Copy again",()->recopyBatch(event)));
        add(col,row);
        String hint="Return with the ChatGPT reply when it’s ready. You can leave this page.";
        if(batch.inbox)hint="Check the research inbox for your reply.";
        else if(sheets){
            String id=event.optString("workbook");
            SharedPreferences sync=pilotPrefs();
            hint=!id.equals(sync.getString("id",""))?"Reconnect the original spreadsheet "+bookLabel(id)+" to receive this reply.":
                !sync.getBoolean("notes",false)?"Turn on Receive changes in Dictionary sync to receive this reply.":
                !sync.getBoolean("auto",false)?"Use Sync now in Dictionary sync to check for results.":
                "SerenReader will check for results when it syncs. You can keep reading.";
        }
        add(col,text(hint,13,muted,false));gap(col,14);
        if(!batch.headwords.isEmpty()){
            TextView names=text(TextUtils.join("  ·  ",batch.headwords),16,ink,false);
            names.setTextIsSelectable(true);add(col,names);gap(col,14);
        }
        if(batch.inbox){
            String link=event.optString("inbox",prefs.getString(study.key("researchWorkbook"),""));
            menu.item("table-2","Check research inbox",true,()->sheetConnection(null,false,link));
        }else if(sheets){
            menu.item("table-2","Dictionary sync",true,this::dictionarySync);
            menu.item("info","Delivery help",true,()->{
                LinearLayout form=studioForm();
                add(form,text("ChatGPT writes to Research results in spreadsheet "+bookLabel(event.optString("workbook"))+". Review the reply in SerenReader before saving changes.",14,ink,false));
                gap(form,12);
                add(form,text("If ChatGPT could not write to Sheets, paste its JSON reply instead.",13,muted,false));
                Dialog[] box=new Dialog[1];
                toolRow(form,"clipboard-paste","Paste results instead",true,()->{box[0].dismiss();pasteResearch("",batch);});
                box[0]=formSheet("Google Sheets delivery",form,"Dictionary sync",d->{d.dismiss();dictionarySync();});
            });
        }else add(col,action("Paste results",true,()->{menu.dialog.dismiss();pasteResearch("",batch);}));
        if(batch.inbox||sheets)menu.item("clipboard-paste","Paste results instead",true,()->pasteResearch("",batch));
        menu.item("history","Manage batches",true,()->researchHistory(currentResearchKeys));
        menu.item("circle-dashed","Clear this batch",false,()->clearBatch(event));
        menu.show();
    }

    private void finishDelivery(String batch){finishDelivery(batch,false);}
    private void finishDelivery(String batch,boolean imported){
        if(batch.isEmpty())return;
        JSONArray history=batchHistory();
        try{
            if(!ResearchInbox.close(history,batch))return;
            if(imported)for(int i=0;i<history.length();i++){
                JSONObject event=history.optJSONObject(i);
                if(event!=null&&batch.equals(event.optString("delivery")))event.put("imported",true);
            }
            prefs.edit().putString(study.key("batchHistory"),history.toString()).apply();
            pilotPrefs().edit().remove("reply."+batch).apply();
        }catch(JSONException ignored){toast("Check research history");}
    }
    private void recordBatch(String table,String action,int count){recordBatch(table,action,count,new JSONObject());}
    private void recordBatch(String table,String action,int count,JSONObject event){
        try{
            JSONArray history=batchHistory();
            event.put("when",System.currentTimeMillis()).put("action",action);
            if("Google Sheets".equals(action))event.put("inbox",prefs.getString(study.key("researchWorkbook"),""));
            if(table!=null){
                List<String> keys=ResearchProgress.keys(table);
                if(keys.isEmpty())return;
                Set<String> words=new LinkedHashSet<>();
                for(String row:table.split("\n")){
                    String[] parts=row.split("\t",3);
                    if(parts.length>1&&parts[0].length()==21&&parts[0].startsWith("L"))words.add(parts[1]);
                }
                event.put("keys",new JSONArray(keys)).put("words",words.size());count=keys.size();
            }
            history.put(event.put("count",count));
            while(history.length()>100){
                JSONObject expired=history.optJSONObject(0);
                if(expired!=null&&expired.has("promptKey"))promptArchive().edit().remove(expired.optString("promptKey")).apply();
                if(expired!=null&&expired.has("delivery"))pilotPrefs().edit().remove("reply."+expired.optString("delivery")).apply();
                history.remove(0);
            }
            prefs.edit().putString(study.key("batchHistory"),history.toString()).apply();
            if(table!=null&&screen==2&&dictionaryTab==3){
                pagePositions.remember("research:"+study.id,0);batchScope=-1;showWords();
            }
        }catch(JSONException e){toast("Could not record batch");}
    }
    private void clearBatch(JSONObject event){
        String key=study.key("batchHistory");
        confirmSheet("Clear this batch?","Return these words to the research queue. Saved words and batch history will stay.","Clear batch",()->{
            // A reply may have landed, or a second batch may have been created, with this sheet open.
            JSONArray latest=batchHistory();
            for(int i=latest.length()-1;i>=0;i--){
                JSONObject match=latest.optJSONObject(i);
                if(match==null||!event.toString().equals(match.toString()))continue;
                try{match.put("closed",true);}catch(JSONException e){return;}
                prefs.edit().putString(key,latest.toString()).apply();
                showWords();toast("Batch released");return;
            }
            showWords();toast("This batch changed. Check Recent batches.");
        });
    }
    private void researchHistory(Set<String> pending){
        if(pending==null){toast("Loading research…");return;}
        JSONArray history=batchHistory();LinearLayout form=studioForm();Dialog[] dialog=new Dialog[1];
        ResearchIndex index=lastIndex;
        Map<JSONObject,ResearchSessions.Batch> openBatches=new IdentityHashMap<>();
        if(index!=null&&index.profile==study&&pending==index.active){
            for(ResearchSessions.Batch b:openBatches(history,index))openBatches.put(b.event,b);
        }
        if(history.length()==0)add(form,text("Create your first batch in Research to see its history here.",Design.BODY,muted,false));
        for(int i=history.length()-1;i>=0;i--){
            JSONObject event=history.optJSONObject(i);if(event==null)continue;
            String state=ResearchInbox.state(event,pending,currentReceipts);
            gap(form,12);
            LinearLayout heading=horizontal();
            String icon=state.equals("Imported")?"circle-check":state.equals("Ready to review")?"clipboard-paste":
                state.equals("Partially imported")?"circle-dot":state.equals("Awaiting results")?"clock":"circle-dashed";
            heading.addView(new Glyph(icon,state.equals("Closed")?muted:accent),d(18),d(18));space(heading,10);
            weight(heading,text(state,Design.BODY,ink,true));
            heading.addView(text(String.valueOf(event.optInt("count")),Design.BODY,muted,false));add(form,heading);
            String action=event.optString("action");
            if(!state.equals(action)&&!state.equals("Closed")){
                gap(form,4);add(form,text("Earlier · "+action+(event.has("delivery")?" · via Sheets":""),Design.LABEL,muted,false));
            }
            add(form,text(java.text.DateFormat.getDateTimeInstance().format(new Date(event.optLong("when"))),Design.LABEL,muted,false));
            ResearchSessions.Batch current=openBatches.get(event);
            if(current!=null&&!current.preview.isEmpty()){gap(form,6);add(form,text(current.preview,15,ink,false));}
            if(current!=null&&!current.ready){
                toolRow(form,"clock","View batch",true,()->{dialog[0].dismiss();viewBatch(current);});
            }else{
                if(ResearchSessions.available(event,pilotPrefs().getString("id",""),id->pilotPrefs().contains("reply."+id))){
                    String batch=event.optString("delivery");
                    toolRow(form,"list-checks","View results",true,()->{
                        dialog[0].dismiss();reviewBatch(pilotPrefs().getString("reply."+batch,""),false,batch);
                    });
                }
                if(!ResearchInbox.active(event,pending).isEmpty()){
                    toolRow(form,"copy","Copy original prompt",false,()->recopyBatch(event));
                    if(!event.optBoolean("received"))toolRow(form,"clipboard-paste","Paste reply",true,()->{dialog[0].dismiss();pasteResearch();});
                    toolRow(form,"circle-dashed","Clear this batch",false,()->{dialog[0].dismiss();clearBatch(event);});
                }
            }
            gap(form,12);divider(form);
        }
        dialog[0]=formSheet("Research history",form,"Done",Dialog::dismiss);
    }
    private Set<String> currentResearchKeys=null,currentReceipts=Collections.emptySet();
    private Map<Integer,List<String>> waitingMeanings=Collections.emptyMap();
    private final ExecutorService statusIo=Executors.newSingleThreadExecutor();
    private volatile ResearchIndex lastIndex;

    private int researchInset(){
        return d(Math.max(0,(getResources().getConfiguration().screenWidthDp-530)/2));
    }
    private void prepareValley(ResearchIndex index){
        if(!foreground||isFinishing()||isDestroyed()||study!=index.profile)return;
        int width=body!=null&&body.getWidth()>0?body.getWidth():getResources().getDisplayMetrics().widthPixels;
        ThaiLandscape.warm(width-2*researchInset(),index.total);
    }
    private void requestIndex(LinearLayout origin,int slide){
        StudyProfile pair=study;
        String snapshot=prefs.getString("vocab","[]"),events=prefs.getString(study.key("batchHistory"),"[]");
        ResearchIndex ready=lastIndex;
        if(ready!=null&&ready.profile==pair&&ready.matches(snapshot,events)){
            if(origin!=null)displayIndex(ready,slide);else prepareValley(ready);
            return;
        }
        if(origin!=null){
            ProgressBar loading=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
            loading.setIndeterminate(true);
            loading.setContentDescription("Loading vocabulary");
            loading.setIndeterminateTintList(ColorStateList.valueOf(accent));
            origin.addView(loading,-1,d(4));
        }
        statusIo.execute(()->{
            try{
                // A rapid switch may already have queued the exact same work.
                ResearchIndex cached=lastIndex;
                if(cached==null||cached.profile!=pair||!cached.matches(snapshot,events))
                    lastIndex=new ResearchIndex(snapshot,events,this::identity,pair);
                ResearchIndex result=lastIndex;
                runOnUiThread(()->{
                    if(origin==null){
                        if(result==lastIndex&&snapshot.equals(prefs.getString("vocab","[]")))prepareValley(result);
                        return;
                    }
                    if(pair!=study||body!=origin||isFinishing()||isDestroyed())return;
                    if(origin.getChildCount()>2)origin.removeViewAt(2);
                    if(!researchCurrent(snapshot)||!events.equals(prefs.getString(study.key("batchHistory"),"[]"))){
                        requestIndex(origin,slide);return;
                    }
                    displayIndex(result,slide);
                });
            }catch(Exception e){
                if(origin!=null)runOnUiThread(()->{
                    if(body!=origin||isFinishing()||isDestroyed())return;
                    if(origin.getChildCount()>2)origin.removeViewAt(2);
                    if(dictionaryTab==1)showSaved();
                    else add(origin,link("Retry loading research",this::showWords));
                    toast("Could not read research history");
                });
            }
        });
    }
    private void displayIndex(ResearchIndex index,int slide){
        prepareValley(index);
        waitingMeanings=index.byScope.get(ResearchProgress.WAITING);
        if(dictionaryTab==1){
            showSaved();
        }else{
            currentResearchKeys=index.active;currentReceipts=index.receipts;
            if(batchScope>=0){new BatchSheet(index.byScope,index.pending).open();return;}
            researchOverview(index);
        }
        revealTab(slide);
    }
    private void clearAwaiting(int count,String events){
        String message="Stop waiting for "+count+(count==1?" word?":" words?")+
            " Saved words, completed research and batch history will stay. You can still import replies later.";
        alert().setTitle("Clear awaiting results?").setMessage(message).setNegativeButton("Cancel",null)
            .setPositiveButton("Clear list",(dialog,which)->{
                LinearLayout origin=body;
                io.execute(()->{
                    try{
                        JSONArray history=new JSONArray(events);
                        ResearchProgress.closeAll(history);
                        String updated=history.toString();
                        runOnUiThread(()->{
                            if(body!=origin||isFinishing()||isDestroyed())return;
                            if(!events.equals(prefs.getString(study.key("batchHistory"),"[]"))){
                                showWords();toast("The list changed. Please check it again.");return;
                            }
                            prefs.edit().putString(study.key("batchHistory"),updated).apply();
                            showWords();toast("Awaiting results cleared");
                        });
                    }catch(JSONException ex){runOnUiThread(()->{if(body==origin)toast("Could not clear the list");});}
                });
            }).show();
    }
    private void startResearch(){
        batchScope=ResearchProgress.NEW;
        showWords();
    }
    private void researchMenu(){
        ToolMenu menu=new ToolMenu("Research tools");
        if(dictionarySize()>0)menu.item("plus","Create batch",true,this::startResearch);
        menu.item("table-2","Dictionary sync",true,this::dictionarySync);
        menu.item("notebook-pen","Research prompts",true,this::researchStandardSettings);
        menu.item("search","Shared translations",true,this::checkGlosses);
        menu.item("book-marked","Dictionary language",true,this::chooseDictionary);
        if(dictionarySize()>0)menu.item("file-up","Export research",true,this::researchTools);
        if(prefs.contains(study.key("researchUndo"))){
            divider(menu.rows);
            menu.item("undo-2","Undo last research import",true,this::undoResearch);
        }
        menu.show();
    }
    private void importResults(){
        ToolMenu menu=new ToolMenu("Import results");
        menu.item("clipboard-paste","Paste ChatGPT reply",true,this::pasteResearch);
        menu.item("file-up","Choose a file",true,()->dataPicker(196,false,"*/*",""));
        String researchId=ResearchSheets.id(prefs.getString(study.key("researchWorkbook"),""));
        menu.item("table-2","Research inbox · "+bookLabel(researchId),true,()->sheetConnection(null));
        menu.show();
    }
    private void researchRow(LinearLayout col,String icon,String title,String detail,Runnable action){
        divider(col);
        LinearLayout row=horizontal(),copy=vertical();
        row.setMinimumHeight(d(detail.isEmpty()?54:66));row.setPadding(0,d(8),0,d(8));
        row.addView(new Glyph(icon,accent),d(20),d(20));space(row,12);
        add(copy,text(title,15,ink,false));
        if(!detail.isEmpty()){gap(copy,3);add(copy,text(detail,13,muted,false));}
        weight(row,copy);space(row,8);
        row.addView(new Glyph("next",muted),d(16),d(16));
        touch(row,Color.TRANSPARENT,Design.RADIUS,action);add(col,row);
    }
    private void researchOverview(ResearchIndex index){
        LinearLayout page=scroll();rememberScroll(page,"research:"+study.id);
        // Keep the original panorama aspect and a comfortable line length in landscape.
        int side=researchInset();
        page.setPadding(side,0,side,0);
        add(page,new ThaiLandscape(this,index.total));
        LinearLayout col=vertical();col.setPadding(d(20),d(14),d(20),d(4));add(page,col);
        overviewPanel=new SyncPanel(true);add(col,overviewPanel.box);
        overviewPanel.home=new ResearchLead(index,overviewPanel.box);
        overviewPanel.render();
        researchRow(col,"book-marked","Your words",overviewPanel.home.complete+" of "+index.total+" researched",()->researchWords(index));
        researchRow(col,"clipboard-paste","Import results","",this::importResults);
        researchRow(col,"history","Recent batches","",()->researchHistory(index.active));
    }
    private List<ResearchSessions.Batch> openBatches(JSONArray history,ResearchIndex index){
        SharedPreferences state=pilotPrefs();
        return ResearchSessions.list(history,index.activeWords,index.receipts,state.getString("id",""),id->state.contains("reply."+id));
    }
    /** Keep the landscape, scroll position and action stable during a background sync. */
    private final class ResearchLead {
        final LinearLayout area=vertical();
        final int total,complete;
        final ResearchSessions.Batch batch;
        int changes=-1,words=-1,conflicts=-1;
        ResearchLead(ResearchIndex index,LinearLayout parent){
            total=index.total;
            complete=index.groups.getOrDefault(ResearchProgress.DONE,Collections.emptyList()).size();
            List<ResearchSessions.Batch> open=openBatches(index.history,index);
            batch=open.isEmpty()?null:open.get(0);
            parent.addView(area,0,new LinearLayout.LayoutParams(-1,-2));
        }
        void render(int pending,int count,int clash){
            if(changes==pending&&words==count&&conflicts==clash)return;
            conflicts=clash;
            changes=pending;words=count;
            ResearchHome cue=ResearchHome.next(total,complete,batch==null?0:batch.words,batch!=null&&batch.ready,pending,count,clash);
            area.removeAllViews();
            int highlight=clash>0?(0xffffbf80):accent;
            LinearLayout tag=horizontal();
            tag.addView(new Glyph(clash>0?"arrow-up-down":cue.action==ResearchHome.Action.PERSONAL?"circle-check":"research-spark",highlight),d(16),d(16));
            space(tag,6);
            TextView label=text(cue.tag.toUpperCase(Locale.ROOT),11,highlight,true);label.setLetterSpacing(.075f);
            weight(tag,label);add(area,tag);gap(area,7);
            TextView headline=sectionTitle(cue.title);headline.setTextSize(20);headline.setLetterSpacing(-.02f);
            add(area,headline);gap(area,3);add(area,text(cue.hint,13,muted,false));gap(area,16);
            LinearLayout button=new AtmosphereLayer.SolidButton(MainActivity.this);button.setGravity(Gravity.CENTER);
            button.setMinimumHeight(d(48));button.setPadding(d(12),d(6),d(12),d(6));
            button.addView(new Glyph(cue.icon,buttonForeground()),d(18),d(18));space(button,9);
            button.addView(text(cue.button,14,buttonForeground(),true));
            touch(button,accent,Design.RADIUS,()->{
                switch(cue.action){
                    case CHANGES:openSheetReview();break;
                    case RESULTS:reviewReply(batch);break;
                    case WAIT:viewBatch(batch);break;
                    case CREATE:startResearch();break;
                    case PERSONAL:dictionaryTab=1;showWords(-1);break;
                    case READ:showReadShelf();break;
                }
            });
            add(area,button);gap(area,5);
        }
    }
    private void researchWords(ResearchIndex index){
        base(2);dictionaryTab=3;batchScope=-1;showingReport=true;
        waitingMeanings=index.byScope.get(ResearchProgress.WAITING);
        LinearLayout col=scroll();
        topTitle(col,"Your words","Back to Research",this::showWords);
        Map<Integer,List<ResearchProgress.Word>> groups=index.groups;
        String events=index.events;
        int complete=groups.getOrDefault(ResearchProgress.DONE,Collections.emptyList()).size();
        add(col,text(complete+" of "+index.total+" researched",13,muted,false));gap(col,10);
        progressLine(col,complete,index.total);gap(col,16);
        if(index.total>0){add(col,action("Create batch",true,this::startResearch));gap(col,12);}
        for(int status:new int[]{ResearchProgress.NEW,ResearchProgress.PARTIAL,ResearchProgress.WAITING,ResearchProgress.DONE}){
            List<ResearchProgress.Word> list=groups.getOrDefault(status,Collections.emptyList());
            String label=status==ResearchProgress.DONE?"Fully researched":status==ResearchProgress.PARTIAL?"Partly researched":ResearchProgress.FILTERS[status];
            String icon=status==ResearchProgress.NEW?"circle-dashed":status==ResearchProgress.PARTIAL?"circle-dot":status==ResearchProgress.WAITING?"clock":"circle-check";
            if(list.isEmpty()&&status==ResearchProgress.PARTIAL)continue;
            reportSection(col,label,list.size(),false,i->{
                List<Integer> records=list.get(i).records;int first=records.get(0);
                return vocabularyRow(first,vocab.optJSONObject(first),records,null);
            },icon,status==ResearchProgress.WAITING?()->clearAwaiting(list.size(),events):null);
        }
        gap(col,10);
        toolRow(col,"search","Shared translations",true,this::checkGlosses);
    }
    private void researchSteps(LinearLayout parent,int step){researchSteps(parent,step,true);}
    private void researchSteps(LinearLayout parent,int step,boolean animate){researchSteps(parent,step,animate,false);}
    private void researchSteps(LinearLayout parent,int step,boolean animate,boolean sheets){
        LinearLayout strip=vertical(),labels=horizontal();
        strip.setPadding(d(Design.X3),d(4),d(Design.X3),d(8));
        String[] names={"Select","Prepare","Research",sheets?"Review":"Import"};
        for(int i=0;i<names.length;i++){
            TextView label=text((i<step?"✓":String.valueOf(i+1))+"\n"+names[i],Design.CAPTION,i==step?ink:i<step?accent:muted,i==step);
            label.setContentDescription(names[i]+(i<step?", completed":i==step?", current step":", upcoming"));
            label.setGravity(Gravity.CENTER);label.setSelected(i==step);weight(labels,label);
        }
        add(strip,labels);gap(strip,6);
        ProgressBar track=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        track.setProgressTintList(ColorStateList.valueOf(accent));
        track.setProgressBackgroundTintList(ColorStateList.valueOf(line));
        track.setProgress((step+(animate?0:1))*25);
        track.setContentDescription("Step "+(step+1)+" of 4 · "+names[step]);
        strip.addView(track,-1,d(3));add(parent,strip);
        if(animate)track.post(()->track.setProgress((step+1)*25,motion()));
    }
    private final class BatchSheet {
        List<Map<Integer,List<String>>> byScope;
        Set<String> pending;
        final LinearLayout held=vertical();
        String snapshot=prefs.getString("vocab","[]");
        boolean manual;
        void refreshHeld(){
            if(currentBatch!=this||screen!=2||!form.isAttachedToWindow())return;
            String now=prefs.getString("vocab","[]");
            if(snapshot.equals(now)&&shownHeld.equals(pausedWords()))return;
            if(snapshot.equals(now)){reset(true);return;}
            String events=prefs.getString(study.key("batchHistory"),"[]");
            StudyProfile pair=study;
            statusIo.execute(()->{
                try{
                    ResearchIndex fresh=new ResearchIndex(now,events,MainActivity.this::identity,pair);
                    runOnUiThread(()->{
                        if(currentBatch!=this||study!=pair||!researchCurrent(now)||!form.isAttachedToWindow())return;
                        snapshot=now;byScope=fresh.byScope;pending=fresh.pending;
                        currentResearchKeys=fresh.active;currentReceipts=fresh.receipts;
                        matches.clear();matches.addAll(matchingWords());reset(true);
                    });
                }catch(Exception ignored){}
            });
        }
        BatchSheet(List<Map<Integer,List<String>>> byScope,Set<String> pending){this.byScope=byScope;this.pending=pending;}
        final ArrayList<Integer> matches=matchingWords(),pool=new ArrayList<>();
        final Set<Integer> chosen=new LinkedHashSet<>();
        final Map<String,Integer> counts=new HashMap<>();
        final LinearLayout form=vertical(),list=vertical(),sizes=tabStrip();
        final TextView scope=link("",()->{}),order=link("",()->{}),summary=text("",Design.LABEL,muted,true);
        final CheckBox context=studyCheck("Include a short book excerpt",false);
        final String[] orders={"Oldest first","Newest first","Most tapped before saving","Alphabetical"};
        final int activeScope=batchScope;
        int limit=10,sorting=0,page=0;
        boolean marked=false;
        TextView prepare;
        void open(){
            BatchSheet prior=currentBatch;
            boolean resume=prior!=null&&prior.activeScope==batchScope&&prior.snapshot.equals(snapshot);
            if(resume){
                limit=prior.limit;sorting=prior.sorting;marked=prior.marked;manual=prior.manual;
                context.setChecked(prior.context.isChecked());
                if(manual)chosen.addAll(prior.chosen);
            }
            currentBatch=this;
            JSONArray history=taps();
            for(int i=0;i<history.length();i++){
                JSONObject tap=history.optJSONObject(i);
                if(tap!=null)counts.put(tap.optString("id"),tap.optInt("count"));
            }
            LinearLayout bar=horizontal();
            bar.addView(iconButton("back","Research overview",()->{batchScope=-1;showWords();}));
            weight(bar,text("Create research batch",Design.SECTION,ink,true));add(body,bar);
            researchSteps(body,0);
            form.setPadding(d(20),0,d(20),d(16));
            body.addView(studioScroll(form),new LinearLayout.LayoutParams(-1,0,1));
            LinearLayout stages=horizontal();
            TextView status=link(ResearchProgress.FILTERS[batchScope]+" ▾",()->sheetMenu("Research status",
                java.util.Arrays.copyOf(ResearchProgress.FILTERS,3),batchScope,i->{batchScope=i;showWords();}));
            status.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);status.setPadding(0,0,0,0);
            weight(stages,status);
            stages.addView(link("Filters",MainActivity.this::savedFilters));
            add(form,stages);
            LinearLayout choices=horizontal();
            scope.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);scope.setPadding(0,0,0,0);
            order.setGravity(Gravity.END|Gravity.CENTER_VERTICAL);order.setPadding(0,0,0,0);
            scope.setTextSize(13);order.setTextSize(13);
            weight(choices,scope);weight(choices,order);add(form,choices);
            String filters=activeFilters();
            if(!filters.isEmpty()){add(form,text(filters,Design.LABEL,muted,false));gap(form,8);}
            scope.setOnClickListener(v->sheetMenu("Choose words",new String[]{"Marked for research","All matching words"},marked?0:1,i->{marked=i==0;reset();}));
            order.setOnClickListener(v->sheetMenu("Choose order",orders,sorting,n->{sorting=n;reset(true);}));
            divider(form);
            for(int size:new int[]{5,10,20,0}){
                TextView tab=link(size==0?"Custom":String.valueOf(size),()->{
                    if(size>0){limit=size;reset();return;}
                    if(pool.isEmpty()){toast("Choose a group with matching words first");return;}
                    LinearLayout box=studioForm();
                    int max=0;
                    for(int id:pool)if(batchScope!=ResearchProgress.ALL||!byScope.get(ResearchProgress.WAITING).containsKey(id))max++;
                    if(max==0){toast("These words are already awaiting results");return;}
                    max=Math.min(5000,max);
                    int theme=android.R.style.Theme_Material;
                    NumberPicker wheel=new NumberPicker(new android.view.ContextThemeWrapper(MainActivity.this,theme));
                    if(Build.VERSION.SDK_INT>=29)wheel.setTextColor(ink);
                    for(int i=0;i<wheel.getChildCount();i++)if(wheel.getChildAt(i) instanceof TextView){
                        TextView value=(TextView)wheel.getChildAt(i);value.setTextColor(ink);
                    }
                    wheel.setDescendantFocusability(ViewGroup.FOCUS_BLOCK_DESCENDANTS);
                    wheel.setMinValue(1);wheel.setMaxValue(max);wheel.setValue(Math.min(max,limit));
                    wheel.setWrapSelectorWheel(false);
                    wheel.setContentDescription("Number of words");
                    TextView available=text(max==1?"1 word available":max+" words available",Design.LABEL,muted,false);
                    available.setGravity(Gravity.CENTER);add(box,available);
                    box.addView(wheel,new LinearLayout.LayoutParams(-1,d(180)));
                    formSheet("Custom batch",box,"Select",dialog->{
                        limit=wheel.getValue();dialog.dismiss();reset();
                    });
                });
                tab.setPadding(0,0,0,0);weight(sizes,tab);
            }
            add(form,sizes);
            gap(form,6);add(form,context);add(form,held);gap(form,6);
            add(form,list);
            divider(body);
            LinearLayout footer=horizontal();footer.setPadding(d(20),d(8),d(20),d(8));
            weight(footer,summary);
            prepare=action("Continue  →",true,()->{
                if(!snapshot.equals(prefs.getString("vocab","[]"))){refreshHeld();toast("Check the refreshed selection");return;}
                if(!chosen.isEmpty())prepareBatch(new ArrayList<>(chosen),context.isChecked(),batchScope,pending);
            });
            footer.addView(prepare);add(body,footer);
            reset(resume&&manual);
        }
        boolean needs(int i){return "Needs research".equals(vocab.optJSONObject(i).optString("researchStatus"));}
        Set<String> shownHeld=Collections.emptySet();
        Set<String> pausedWords(){
            return currentQueue(pilotPrefs())?pilotPrefs().getStringSet("heldWords",Collections.emptySet()):Collections.emptySet();
        }
        void reset(){manual=false;reset(false);}
        void reset(boolean preserve){
            pool.clear();held.removeAllViews();
            shownHeld=pausedWords();
            int count=0;
            for(int i:matches)if(byScope.get(batchScope).containsKey(i)&&(!marked||needs(i))){
                if(batchScope==ResearchProgress.NEW&&shownHeld.contains(vocab.optJSONObject(i).optString("word"))){count++;continue;}
                pool.add(i);
            }
            if(count>0)add(held,link(unit(count,"word","words")+" set aside · Review Sheets",MainActivity.this::openSheetReview));
            if(!preserve||page>=pool.size())page=0;
            Comparator<Integer> age=Comparator.comparingLong(i->vocab.optJSONObject(i).optLong("addedAt"));
            age=age.thenComparingInt(i->i);
            if(sorting==3)pool.sort(Comparator.comparing(i->vocab.optJSONObject(i).optString("word"),java.text.Collator.getInstance()));
            else if(sorting==2)pool.sort(Comparator.<Integer>comparingInt(i->counts.getOrDefault(identity(vocab.optJSONObject(i)),0)).reversed().thenComparing(age));
            else pool.sort(sorting==0?age:age.reversed());
            if(batchScope==0)pool.sort(Comparator.comparing(i->!needs(i)));
            if(preserve){
                chosen.retainAll(new HashSet<>(pool));
                if(batchScope==ResearchProgress.ALL)chosen.removeAll(byScope.get(ResearchProgress.WAITING).keySet());
            }
            else chosen.clear();
            if(!preserve||!manual&&chosen.size()<limit)for(int i:pool){
                if(chosen.size()>=limit)break;
                if(batchScope==ResearchProgress.ALL&&byScope.get(ResearchProgress.WAITING).containsKey(i))continue;
                chosen.add(i);
            }
            scope.setText(getString(R.string.research_scope,marked?"Marked":"All matches",pool.size()));
            order.setText(getString(R.string.research_sort,orders[sorting]));
            int tab=limit==5?0:limit==10?1:limit==20?2:3;
            for(int n=0;n<4;n++)styleTab((TextView)sizes.getChildAt(n),tab==n);
            ((TextView)sizes.getChildAt(3)).setText(tab==3?String.valueOf(limit):"Custom");
            render();
        }
        void count(){
            summary.setText(getString(R.string.research_count,chosen.size()));
            prepare.setEnabled(!chosen.isEmpty());prepare.setAlpha(chosen.isEmpty()?.42f:1f);
        }
        void render(){
            list.removeAllViews();count();
            if(pool.isEmpty())add(list,text("No matches. Change the filters or tap the selection above.",Design.BODY,muted,false));
            int end=Math.min(pool.size(),page+5);
            for(int k=page;k<end;k++){
                int index=pool.get(k);JSONObject entry=vocab.optJSONObject(index);divider(list);
                String sound=learnerSound(entry);
                String label=entry.optString("word");
                String meaning=String.join(" · ",glossChoices(entry,byScope.get(batchScope).get(index)));
                boolean waiting=byScope.get(ResearchProgress.WAITING).containsKey(index)&&batchScope==ResearchProgress.ALL;
                LinearLayout row=horizontal(),copy=vertical(),heading=horizontal();
                row.setPadding(0,d(9),0,d(9));row.setMinimumHeight(d(62));
                if(label.length()>15||sound.length()>18)heading.setOrientation(LinearLayout.VERTICAL);
                heading.addView(text(label,18,ink,false));
                if(!sound.isEmpty()){
                    if(heading.getOrientation()==LinearLayout.VERTICAL)add(heading,text(sound,13,muted,false));
                    else{space(heading,12);weight(heading,text(sound,13,muted,false));}
                }
                add(copy,heading);add(copy,text(waiting?"Awaiting results":meaning,13,muted,false));weight(row,copy);
                CheckBox check=studyCheck("",chosen.contains(index));check.setEnabled(!waiting);row.addView(check,d(48),d(48));
                check.setContentDescription(label+" · "+meaning);
                check.setOnCheckedChangeListener((b,on)->{manual=true;if(on)chosen.add(index);else chosen.remove(index);count();});
                if(!waiting)touch(row,Color.TRANSPARENT,6,check::toggle);else row.setAlpha(.6f);
                add(list,row);
            }
            if(pool.size()>5){
                LinearLayout nav=horizontal();
                if(page>0)nav.addView(link("Previous",()->{page-=5;render();}));
                TextView range=text((page+1)+"–"+end+" of "+pool.size(),Design.CAPTION,muted,false);
                range.setGravity(Gravity.CENTER);weight(nav,range);
                if(end<pool.size())nav.addView(link("Next",()->{page+=5;render();}));
                add(list,nav);
            }
        }
    }

    private void externalResearch(){dictionaryTab=3;showWords();}
    private void prepareBatch(ArrayList<Integer> indices,boolean context,int scope,Set<String> pending){
        LinearLayout origin=body;
        if(!ensureResearchIds())return;
        Dialog progress=bookBusy("Preparing research…");progress.setCancelable(true);int token=generation;
        String snapshot=prefs.getString("vocab","[]");
        io.execute(()->{
            try{
                JSONArray entries=new JSONArray(snapshot);List<JSONObject> selected=new ArrayList<>();
                for(int index:indices)selected.add(entries.getJSONObject(index));
                String table=ResearchBatch.table(selected,context,scope,pending);
                String independent=ResearchLevel.withoutTranslations(table);
                runOnUiThread(()->{
                    if(!activeImport(progress,token)||body!=origin||!researchCurrent(snapshot))return;
                    LinearLayout form=studioForm();
                    LinearLayout steps=vertical();add(form,steps);researchSteps(steps,1);
                    add(form,text(indices.size()+(indices.size()==1?" word":" words"),Design.TITLE,ink,false));
                    gap(form,5);add(form,text(context?"Includes short book excerpts":"No book excerpts included",Design.LABEL,muted,false));
                    gap(form,12);divider(form);
                    ResearchLevel[] level={ResearchLevel.STANDARD};
                    LinearLayout levels=vertical();
                    gap(form,6);
                    for(ResearchLevel choice:ResearchLevel.values()){
                        LinearLayout row=horizontal();
                        RadioButton option=new RadioButton(MainActivity.this);
                        option.setContentDescription(choice.label+" · "+choice.recommendation());
                        option.setMinHeight(d(48));option.setChecked(choice==level[0]);
                        option.setButtonTintList(ColorStateList.valueOf(accent));
                        option.setOnClickListener(v->{
                            level[0]=choice;
                            for(int i=0;i<levels.getChildCount();i++)
                                ((RadioButton)((LinearLayout)levels.getChildAt(i)).getChildAt(0)).setChecked(i==choice.ordinal());
                        });
                        row.addView(option,d(44),d(56));
                        row.addView(new Glyph(choice==ResearchLevel.QUICK?"feather":choice==ResearchLevel.STANDARD?"book-open":"search",accent),d(21),d(21));
                        space(row,12);
                        LinearLayout description=vertical();
                        add(description,text(choice.label,Design.BODY,ink,true));
                        add(description,text(choice.recommendation(),Design.CAPTION,muted,false));
                        weight(row,description);row.setOnClickListener(v->option.performClick());
                        row.addView(iconButton("info","About "+choice.label+" research",()->{
                            LinearLayout help=studioForm();
                            add(help,text(choice.recommendation(),Design.SECTION,ink,true));
                            gap(help,10);add(help,text(choice.summary,Design.BODY,ink,false));
                            gap(help,12);add(help,text("Use fewer words for long entries or expressions. This is a guide, not a limit.",Design.LABEL,muted,false));
                            formSheet(choice.label+" research",help,"Done",Dialog::dismiss);
                        }));
                        add(levels,row);
                    }
                    add(form,levels);gap(form,8);
                    String standard=researchStandard();
                    EditText instruction=field("Extra instructions (optional)","");
                    instruction.setSingleLine(false);
                    instruction.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
                    instruction.setMinLines(2);instruction.setMaxLines(4);
                    instruction.setFilters(new InputFilter[]{new InputFilter.LengthFilter(2000)});
                    LinearLayout extras=vertical();
                    add(extras,instruction);
                    add(extras,link("Choose a focus",()->researchFocus("Research focus",n->{
                        instruction.setText(study.goal(n));
                        if(n>=2)((LinearLayout)levels.getChildAt(ResearchLevel.DEEP.ordinal())).getChildAt(0).performClick();
                        else if(level[0]==ResearchLevel.QUICK)((LinearLayout)levels.getChildAt(ResearchLevel.STANDARD.ordinal())).getChildAt(0).performClick();
                    })));
                    CheckBox hints=studyCheck("Include saved translations",false);
                    divider(form);
                    promptOption(form,hints,"Include saved meanings and qualifiers in the starting list. Leave this off for an independent first translation.");
                    String dictionaryId=fullSync()?pilotPrefs().getString("id",""):"";
                    boolean linked=!dictionaryId.isEmpty();
                    CheckBox compare=studyCheck("Check against my dictionary",linked&&prefs.getBoolean(study.key("compareDictionary"),true));
                    compare.setEnabled(linked);
                    compare.setOnCheckedChangeListener((v,on)->prefs.edit().putBoolean(study.key("compareDictionary"),on).apply());
                    promptOption(form,compare,"After drafting, ChatGPT searches your linked sheet for matching words and translations. It may then see saved meanings. This shares a private link without changing permissions.");
                    CheckBox direct=studyCheck("Save results directly to Google Sheets",false);
                    direct.setEnabled(linked);
                    String batch=UUID.randomUUID().toString().replace("-","").substring(0,16);
                    promptOption(form,direct,"Allow ChatGPT to write this batch to Research results using your Google Drive access. SerenReader brings it into Research on the next sync. Review the reply before saving changes. If writing fails, paste the JSON reply instead.");
                    if(!linked)add(form,text("Link your dictionary in Dictionary sync first.",Design.LABEL,muted,false));
                    else if(!pilotPrefs().getBoolean("auto",false)||!pilotPrefs().getBoolean("notes",false))
                        add(form,text("Turn on Automatic sync and Receive changes to receive results automatically.",Design.LABEL,muted,false));
                    divider(form);
                    java.util.function.Supplier<String> rules=()->level[0].instructions(standard,instruction.getText().toString().trim(),study)
                        +(hints.isChecked()?"":"\nSaved meanings are withheld. Infer the meaning independently. Use distinct attested senses, matching grammar and context. Never infer a duplicate from hidden translations.")
                        +ResearchDelivery.options(compare.isChecked(),direct.isChecked(),dictionaryId,batch);

                    LinearLayout inspect=horizontal();
                    weight(inspect,link("Full instructions",()->previewStandard(rules.get(),false)));
                    add(extras,inspect);
                    TextView preview=text("",Design.LABEL,muted,false);
                    StringBuilder details=new StringBuilder(),neutral=new StringBuilder();
                    for(String row:table.split("\n")){
                        if(row.equals(ResearchBatch.HEADER))continue;
                        String[] values=row.split("\t");
                        neutral.append(values[1]);
                        if(!values[8].equals("-"))neutral.append("  [").append(values[8]).append("]");
                        if(!values[5].equals("-"))neutral.append("  ·  ").append(values[5]);
                        neutral.append("\n");
                        if(!values[14].equals("-"))neutral.append(values[14]).append("\n");
                        details.append(values[1]);
                        if(!values[8].equals("-"))details.append("  [").append(values[8]).append("]");
                        details.append("  ·  ").append(values[4]).append(EntryText.suffix(values[35])).append("\n");
                        if(!values[14].equals("-"))details.append(values[14]).append("\n");
                    }
                    preview.setText(neutral);preview.setVisibility(View.GONE);
                    hints.setOnCheckedChangeListener((button,include)->preview.setText(include?details:neutral));
                    TextView words=link("Show words",()->{});
                    weight(inspect,words);
                    words.setOnClickListener(v->{
                        boolean open=preview.getVisibility()!=View.VISIBLE;
                        words.setText(open?"Hide words":"Show words");
                        preview.setVisibility(open?View.VISIBLE:View.GONE);
                    });
                    add(extras,preview);divider(form);gap(form,10);
                    java.util.function.Supplier<String> prompt=()->level[0].prompt(rules.get(),hints.isChecked()?table:independent,study);

                    TextView nextStep=text("Copy the prompt into ChatGPT, then paste the whole reply back into SerenReader.",Design.BODY,muted,false);
                    String pasteStep=nextStep.getText().toString();
                    direct.setOnCheckedChangeListener((button,on)->{
                        steps.removeAllViews();researchSteps(steps,1,false,on);
                        nextStep.setText(on?"Send the prompt to ChatGPT. Your reply will be ready to review after Sheets syncs.":pasteStep);
                    });
                    add(form,nextStep);
                    add(extras,link("Share prompt",()->{
                        String outgoing=prompt.get();
                        Intent share=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,outgoing);
                        startActivity(Intent.createChooser(share,"Share research prompt"));sentPrompt(table,"Share opened",direct.isChecked(),batch,dictionaryId,level[0].prefix,compare.isChecked(),outgoing);
                    }));
                    divider(extras);gap(extras,14);add(extras,text("Google Sheets",Design.SECTION,ink,true));
                    add(extras,text("Sending or copying rows includes saved translations and any selected excerpts.",Design.LABEL,muted,false));
                    LinearLayout sheets=horizontal();
                    weight(sheets,link("Send to inbox",()->sheetConnection(table)));
                    weight(sheets,link("Copy rows",()->{if(copyBatch(table,"Copied"))recordBatch(table,"Rows copied",0);}));add(extras,sheets);
                    gap(form,8);disclosureRow(form,extras,"More options",false,ignored->{});
                    formSheet("Ready to research",form,"Copy prompt",dialog->{
                        String outgoing=prompt.get();
                        if(!copyBatch(outgoing,""))return;
                        dialog.dismiss();
                        sentPrompt(table,"Prompt copied",direct.isChecked(),batch,dictionaryId,level[0].prefix,compare.isChecked(),outgoing);
                        LinearLayout receipt=studioForm();
                        LinearLayout done=horizontal();
                        done.addView(new CompletionMark(this,CompletionMark.Kind.COPY,accent,paper),d(34),d(34));space(done,12);
                        weight(done,sectionTitle(unit(indices.size(),"word","words")+" · "+level[0].label));add(receipt,done);
                        gap(receipt,14);researchSteps(receipt,2,true,direct.isChecked());gap(receipt,6);
                        add(receipt,text(direct.isChecked()?
                            "Send the prompt in ChatGPT. When results arrive through Sheets, look for the dot on Research.":
                            "Send the prompt in ChatGPT. You can leave SerenReader and return to Research to paste the results whenever you’re ready.",14,muted,false));
                        gap(receipt,12);
                        Dialog[] box=new Dialog[1];
                        add(receipt,link("Continue using SerenReader",()->box[0].dismiss()));
                        box[0]=formSheet("Research prompt copied",receipt,"Open ChatGPT",d->{d.dismiss();openUrl("https://chatgpt.com/");});
                    });
                });
            }catch(Exception ex){runOnUiThread(()->{if(activeImport(progress,token)&&body==origin)toast("Could not prepare this batch. Try fewer words.");});}
        });
    }
    private void copyBatch(String value){copyBatch(value,"Copied");}
    private boolean copyBatch(String value,String message){
        ClipData clip=ClipData.newPlainText("SerenReader research",value);
        PersistableBundle options=new PersistableBundle();options.putBoolean("android.content.extra.IS_SENSITIVE",true);
        clip.getDescription().setExtras(options);
        try{getSystemService(android.content.ClipboardManager.class).setPrimaryClip(clip);}
        catch(RuntimeException failure){toast("Couldn’t copy. Try a smaller batch.");return false;}
        if(!message.isEmpty())acknowledge(message,CompletionMark.Kind.COPY);
        return true;
    }
    private void pasteResearch(){pasteResearch("");}
    private void pasteResearch(String reply){pasteResearch(reply,null);}
    private void pasteResearch(String reply,ResearchSessions.Batch batch){
        LinearLayout form=studioForm();
        researchSteps(form,3);
        if(batch!=null){
            add(form,text(batchLabel(batch),14,ink,true));
            if(!batch.preview.isEmpty())add(form,text(batch.preview,14,muted,false));
        }
        EditText input=field("Copy the whole reply from ChatGPT",reply);
        input.setSingleLine(false);
        input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                |android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);
        input.setGravity(Gravity.TOP|Gravity.START);
        input.setMinLines(6);input.setMaxLines(9);input.setSaveEnabled(false);
        LinearLayout heading=horizontal();
        weight(heading,text("ChatGPT reply",Design.BODY,ink,true));
        LinearLayout paste=horizontal();
        paste.setMinimumHeight(d(Design.TOUCH));paste.setPadding(d(12),0,d(4),0);
        paste.addView(new Glyph("clipboard-paste",accent),d(18),d(18));space(paste,8);
        paste.addView(text("Paste",Design.BODY,accent,true));
        paste.setContentDescription("Paste ChatGPT reply from clipboard");
        touch(paste,Color.TRANSPARENT,Design.RADIUS,()->pasteReply(input));
        heading.addView(paste);add(form,heading);
        add(form,input);gap(form,Design.X3);
        add(form,text("Review the results before saving. Words with conflicts are shown separately.",Design.LABEL,muted,false));
        formSheet("Paste research results",form,"Review",d->{
            String raw=input.getText().toString();
            if(raw.trim().isEmpty()){input.setError("Paste research results first");return;}
            d.dismiss();reviewBatch(raw,true,"",batch);
        });
    }
    private void pasteReply(EditText input){
        ClipData data;
        try{
            data=getSystemService(android.content.ClipboardManager.class).getPrimaryClip();
        }catch(RuntimeException unavailable){
            toast("Clipboard unavailable. Try pasting into the text field.");return;
        }
        // Only accept direct text. Never resolve a clipboard URI or copy rich spans into the editor.
        CharSequence text=data==null||data.getItemCount()==0?null:data.getItemAt(0).getText();
        if(text==null||text.toString().trim().isEmpty()){toast("Copy the ChatGPT reply first.");return;}
        if(text.length()>ResearchFile.LIMIT){toast("This reply is too long. Try a smaller batch.");return;}
        String reply=text.toString();
        if(reply.contentEquals(input.getText())){toast("This reply is already pasted.");return;}
        Runnable insert=()->{
            if(!input.isAttachedToWindow())return;
            input.setError(null);input.setText(reply);input.setSelection(0);input.scrollTo(0,0);
            input.announceForAccessibility("Reply pasted");
        };
        if(input.getText().toString().trim().isEmpty())insert.run();
        else confirmSheet("Replace this reply?","This will replace the text in the box. Your dictionary stays unchanged.","Replace",insert);
    }
    private void reviewBatch(String raw){reviewBatch(raw,false);}
    private void reviewBatch(String raw,boolean pasted){reviewBatch(raw,pasted,"");}
    private void reviewBatch(String raw,boolean pasted,String delivery){reviewBatch(raw,pasted,delivery,null);}
    private void reviewBatch(String raw,boolean pasted,String delivery,ResearchSessions.Batch batch){
        Dialog progress=bookBusy("Checking results…");progress.setCancelable(true);int token=generation;
        LinearLayout origin=body;
        String snapshot=prefs.getString("vocab","[]");
        io.execute(()->{
            try{
                String previous=prefs.getString(study.key("researchUndo"),null);
                ResearchBatch.Result result=ResearchBatch.review(raw,new JSONArray(snapshot),
                    previous!=null&&researchHash(snapshot).equals(prefs.getString(study.key("researchAfter"),""))?new JSONArray(previous):null);
                runOnUiThread(()->{
                    if(!activeImport(progress,token)||body!=origin||!researchCurrent(snapshot))return;
                    if(batch!=null&&!result.retryKeys.isEmpty()&&!batch.matches(result)){
                        confirmSheet("Different batch","These results match other saved words. You can review them separately. This batch will stay open.","Review separately",()->{
                            if(body==origin&&researchCurrent(snapshot))reviewResearch(snapshot,result);
                        });
                        return;
                    }
                    result.delivery=delivery;
                    reviewResearch(snapshot,result);
                });
            }catch(Exception e){
                runOnUiThread(()->{
                    if(!activeImport(progress,token)||body!=origin||!researchCurrent(snapshot))return;
                    if(pasted&&raw.length()<=ResearchBatch.SHARE_LIMIT)pasteResearch(raw,batch);
                    toast(e instanceof IOException?e.getMessage():"Copy the complete reply, including the closing braces.");
                });
            }
        });
    }
    private void resultActions(LinearLayout col,ResearchBatch.Result result,Runnable leave){
        if(!result.issues.isEmpty()){
            fixResearch(col,result);
            toolRow(col,"clipboard-paste","Paste corrected results",true,()->{leave.run();pasteResearch();});
        }
        String batch=result.delivery;
        if(!batch.isEmpty()&&pilotPrefs().contains("reply."+batch)){
            toolRow(col,"x","Clear results",false,()->confirmSheet("Clear these results?",
                "This removes the reply from SerenReader and stops waiting for this batch. Saved entries, other batches and Google Sheets stay unchanged.",
                "Clear results",()->{
                    finishDelivery(batch);leave.run();showWords();toast("Results cleared");
                }));
        }
    }
    private void issueGroup(LinearLayout form,List<ResearchBatch.Issue> group,ResearchBatch.Result result){
        ResearchBatch.Issue first=group.get(0);
        String label=first.word+(first.reading.isEmpty()?"":"  ["+LearnerReading.display(first.word,first.reading)+"]");
        add(form,text(label,Design.WORD,ink,true));
        if(group.size()>1)add(form,text(group.size()+" results",Design.LABEL,muted,false));
        Set<String> seen=new HashSet<>();
        for(ResearchBatch.Issue issue:group){
            if(seen.add(issue.reason+"\n"+issue.saved+"\n"+issue.proposed))issueDetails(form,issue);
            if(result!=null&&!issue.corrections.isEmpty())add(form,link("Correct meanings",()->correctResearch(result,issue)));
        }
        gap(form,12);
    }
    private void issueDetails(LinearLayout form,ResearchBatch.Issue issue){

            gap(form,6);add(form,text(issue.reason,Design.BODY,muted,false));
            LinearLayout compare=horizontal();
            compare.setGravity(Gravity.TOP);
            LinearLayout before=vertical(),after=vertical();
            before.setPadding(0,0,d(12),0);
            researchNote(before,"Saved",issue.saved);
            researchNote(after,"Researched",issue.proposed);
            weight(compare,before);weight(compare,after);add(form,compare);
    }
    private void researchReport(ResearchBatch.Result result,List<Integer> created,List<Integer> revised,int skipped){
        base(2);dictionaryTab=3;batchScope=-1;showingReport=true;
        LinearLayout col=scroll();gap(col,16);
        boolean saved=!created.isEmpty()||!revised.isEmpty();
        int green=Color.parseColor("#49C984");
        if(saved){
            LinearLayout center=horizontal();center.setGravity(Gravity.CENTER);
            View check=new CompletionMark(this,CompletionMark.Kind.CHECK,green,bg);
            center.addView(check,d(46),d(46));add(col,center);gap(col,12);
            check.post(()->check.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY));
        }
        TextView title=text(saved?"Research imported":"Research results",24,ink,true);
        title.setGravity(Gravity.CENTER);add(col,title);gap(col,6);
        String note=!saved?"No changes were made.":!result.issues.isEmpty()?"Some words need your attention.":
            skipped>0||!result.pending.isEmpty()?"Selected changes saved.":"Your dictionary is up to date.";
        TextView subtitle=text(note,13,muted,false);subtitle.setGravity(Gravity.CENTER);add(col,subtitle);gap(col,24);
        LinearLayout counts=horizontal();counts.setGravity(Gravity.TOP);
        int[] totals=saved?new int[]{created.size(),revised.size(),ResearchInbox.groups(result.issues).size()}:new int[]{0,result.imported.size()+result.unchanged.size(),ResearchInbox.groups(result.issues).size()};
        String[] labels=saved?new String[]{"New entries","Updated","Issues"}:new String[]{"Ready","Already saved","Needs attention"};
        for(int n=0;n<3;n++){
            LinearLayout cell=vertical();cell.setGravity(Gravity.CENTER);
            TextView number=text(""+totals[n],28,n==0&&totals[n]>0?green:ink,true);
            number.setGravity(Gravity.CENTER);add(cell,number);
            if(motion()){
                number.setAlpha(0);number.setTranslationY(d(6));
                number.animate().alpha(1).translationY(0).setStartDelay(90+n*45).setDuration(210).setInterpolator(SharedMotion.EASE).start();
            }
            TextView label=text(labels[n],13,muted,false);label.setGravity(Gravity.CENTER);cell.addView(label);weight(counts,cell);
        }
        add(col,counts);gap(col,22);divider(col);
        if(saved){
            List<Integer> originals=new ArrayList<>(),related=new ArrayList<>(),expressions=new ArrayList<>(),other=new ArrayList<>();
            List<String> functions=new ArrayList<>(),changed=new ArrayList<>(),contrasts=new ArrayList<>();
            for(int index:created)(isExpression(vocab.optJSONObject(index))?expressions:other).add(index);
            for(ResearchFile.Proposal item:result.changes)if(revised.contains(item.index)){
                (result.related.contains(item.index)?related:originals).add(item.index);
                String word=item.after.optString("word");
                if(result.clarified.contains(item.index))contrasts.add(word);
                for(String use:GrammarUses.uses(item.after)){
                    String label=GrammarUses.function(item.after,use);
                    if(!label.equals(GrammarUses.function(item.before,use)))functions.add(word+"  ·  "+label+"  ·  "+use);
                }
                List<String> prior=ResearchFile.senses(item.before),current=ResearchFile.senses(item.after);
                List<String> additions=new ArrayList<>(current);additions.removeAll(prior);
                for(String sense:prior)if(!current.contains(sense))changed.add(word+"  ·  "+sense+
                    (additions.isEmpty()?"  ·  removed":"  →  "+String.join(", ",additions)));
            }
            reportSection(col,"Original entries updated",originals.size(),created.isEmpty(),i->reportRow(originals.get(i)));
            reportSection(col,"New expressions",expressions.size(),true,i->reportRow(expressions.get(i)));
            reportSection(col,"Other new entries",other.size(),true,i->reportRow(other.get(i)));
            reportSection(col,"Meanings revised or removed",changed.size(),false,i->reportLine(changed.get(i)));
            reportSection(col,"Grammatical uses identified",functions.size(),false,i->reportLine(functions.get(i)));
            reportSection(col,"Related entries updated",related.size(),false,i->reportRow(related.get(i)));
            reportSection(col,"Distinctions clarified",contrasts.size(),false,i->reportLine(contrasts.get(i)));
        }
        resultActions(col,result,()->{});
        List<List<ResearchBatch.Issue>> grouped=ResearchInbox.groups(result.issues);
        reportSection(col,"Needs attention",grouped.size(),!saved,i->{
            LinearLayout row=vertical();issueGroup(row,grouped.get(i),result);
            divider(row);return row;
        });
        reportSection(col,"Pending meanings",result.pending.size(),!saved&&result.issues.isEmpty(),i->{
            ResearchBatch.Pending p=result.pending.get(i);LinearLayout row=vertical();
            add(row,text(vocab.optJSONObject(p.index).optString("word"),Design.WORD,ink,false));
            add(row,text(glossLabel(vocab.optJSONObject(p.index),p.meaning),14,muted,false));gap(row,12);divider(row);return row;
        });
        alreadySaved(col,result);
        if(skipped>0)add(col,text("Not selected · "+skipped,13,muted,false));
        divider(body);LinearLayout footer=horizontal();footer.setPadding(d(20),d(8),d(20),d(8));
        if(saved)weight(footer,link("View in Personal",()->{
            justImported=new ArrayList<>(created);justImported.addAll(revised);dictionaryTab=1;showWords();
        }));
        weight(footer,action("Done",true,this::showWords));add(body,footer);
    }
    private View reportLine(String value){
        TextView line=text(value,Design.BODY,ink,false);
        line.setPadding(0,d(10),0,d(10));line.setTextIsSelectable(true);return line;
    }
    private View reportRow(int index){return vocabularyRow(index,vocab.optJSONObject(index),Collections.singletonList(index),null);}
    private void reportSection(LinearLayout col,String name,int count,boolean open,java.util.function.IntFunction<View> build){
        if(count>0)reportSection(col,name,count,open,build,null,null);
    }
    private void reportSection(LinearLayout col,String name,int count,boolean open,java.util.function.IntFunction<View> build,String icon,Runnable clear){
        LinearLayout head=horizontal(),rows=vertical();head.setMinimumHeight(d(48));
        if(icon!=null){head.addView(new Glyph(icon,count==0?muted:accent),d(18),d(18));space(head,12);}
        weight(head,text(name,14,count==0?muted:ink,icon==null));space(head,8);
        head.addView(text(""+count,14,count==0?muted:ink,true));space(head,10);
        if(count==0){space(head,18);add(col,head);divider(col);return;}
        Glyph arrow=new Glyph("next",muted);head.addView(arrow,d(18),d(18));add(col,head);add(col,rows);
        class Section implements Runnable {
            int start;
            public void run(){
                rows.removeAllViews();int end=Math.min(count,start+10);
                if(clear!=null){
                    LinearLayout pair=horizontal();
                    weight(pair,link("Clear awaiting results",clear));
                    View rule=new View(MainActivity.this);rule.setBackgroundColor(line);pair.addView(rule,1,d(26));
                    weight(pair,link("Recopy prompt",MainActivity.this::recopyPrompt));
                    add(rows,pair);divider(rows);
                }
                for(int i=start;i<end;i++)add(rows,build.apply(i));
                if(count>10){
                    LinearLayout nav=horizontal();
                    if(start>0)weight(nav,link("Previous",()->{start-=10;run();focusHeader();}));
                    if(end<count)weight(nav,link("Next",()->{start=end;run();focusHeader();}));
                    add(rows,nav);
                }
            }
            void focusHeader(){head.post(()->((ScrollView)col.getParent()).smoothScrollTo(0,head.getTop()));}
            void expand(boolean show){
                if(show&&rows.getChildCount()==0)run();
                SharedMotion.fold(rows,arrow,show);
                head.setContentDescription(name+", "+count+(show?", collapse":", expand"));
            }
        }
        Section section=new Section();section.expand(open);
        touch(head,Color.TRANSPARENT,0,()->section.expand(SharedMotion.closed(rows)));divider(col);
    }
    private void correctResearch(ResearchBatch.Result prior,ResearchBatch.Issue issue){
        String snapshot=prefs.getString("vocab","[]");LinearLayout origin=body,form=studioForm();
        researchNote(form,"Saved",issue.saved);
        Map<Integer,EditText> inputs=new TreeMap<>();
        issue.corrections.forEach((slot,row)->inputs.put(slot,studioField(form,"Meaning "+slot,row.optString("translation"),false)));
        formSheet(issue.word,form,"Review",dialog->{
            Map<Integer,String> edits=new TreeMap<>();
            inputs.forEach((k,v)->edits.put(k,PersonalLexicon.spelling(v.getText().toString())));
            if(edits.containsValue("")){toast("Enter each meaning");return;}
            io.execute(()->{
                try{
                    Map<Integer,JSONObject> rows=new TreeMap<>();
                    for(int k:edits.keySet()){
                        JSONObject row=new JSONObject(issue.corrections.get(k).toString()).put("translation",edits.get(k));
                        ResearchFile.validateRow(row);rows.put(k,row);
                    }
                    ResearchBatch.Result retry=new ResearchBatch.Result();
                    retry.compare(issue.index,new JSONArray(snapshot).getJSONObject(issue.index),rows);
                    if(!retry.issues.isEmpty())throw new IOException();
                    for(ResearchBatch.Issue other:prior.issues)if(other!=issue)retry.issues.add(other);
                    retry.pending.addAll(prior.pending);
                    runOnUiThread(()->{
                        if(!dialog.isShowing()||body!=origin||!researchCurrent(snapshot))return;
                        dialog.dismiss();reviewResearch(snapshot,retry);
                    });
                }catch(Exception ex){runOnUiThread(()->{if(dialog.isShowing())toast("Check that each meaning is distinct.");});}
            });
        });
    }
    private void researchIssues(List<ResearchBatch.Issue> issues,int start){
        LinearLayout form=studioForm();
        add(form,text("These words stay unchanged. You can apply the other results and return with corrected rows later.",Design.BODY,muted,false));
        List<List<ResearchBatch.Issue>> grouped=ResearchInbox.groups(issues);
        int end=Math.min(start+10,grouped.size());
        for(int i=start;i<end;i++){

            gap(form,16);divider(form);gap(form,16);
            issueGroup(form,grouped.get(i),null);
        }
        Dialog[] page=new Dialog[1];
        if(start>0)add(form,link("Previous",()->{page[0].dismiss();researchIssues(issues,start-10);}));
        if(end<grouped.size())add(form,link("Next",()->{page[0].dismiss();researchIssues(issues,end);}));
        page[0]=formSheet("Needs attention",form,"Done",Dialog::dismiss);
    }
    private String researchStandard(){
        return ResearchStandard.withQualifiers(prefs.getString(study.key("researchStandardV2"),study.standard()));
    }
    private void previewStandard(String standard,boolean updating){
        LinearLayout form=studioForm();
        if(updating){
            add(form,text("Review these instructions before using them in future prompts. Your personal dictionary and custom prompts stay unchanged.",Design.BODY,muted,false));
            gap(form,16);
        }
        TextView body=text(study.adapt(standard),Design.BODY,ink,false);
        body.setLineSpacing(d(3),1);body.setTextIsSelectable(true);add(form,body);
        formSheet(updating?"Review update":"Research instructions",form,updating?"Use this standard":"Done",d->{
            if(updating){
                prefs.edit().putString(study.key("researchStandardV2"),standard).apply();
                if(screen==3&&section==SettingsDirectory.RESEARCH)showSettings();
                toast("Research prompt saved for offline use");
            }
            d.dismiss();
        });
    }
    private void researchStandardSettings(){
        ToolMenu menu=new ToolMenu("Research prompt");
        boolean custom=!researchStandard().equals(ResearchStandard.withQualifiers(study.standard()));
        menu.group(custom?"Custom instructions":"Built-in instructions");
        menu.item("file-text","Read current prompt",true,()->previewStandard(researchStandard(),false));
        menu.item("copy","Specialist prompts",true,()->{if(screen==3)externalResearch();researchFocus("Research prompts",this::researchPrompt);});
        menu.group("Update instructions");
        menu.item("table-2","Load from Google Sheets",true,()->sheetConnection(null,true));
        menu.item("clipboard-paste","Paste instructions",true,()->{
            LinearLayout box=studioForm();
            EditText input=studioField(box,"Paste editorial instructions only. Leave out spreadsheet actions and output formatting.","",true);
            input.setSaveEnabled(false);
            formSheet("Paste standard",box,"Preview",d->{
                try{
                    String rules=ResearchStandard.validate(input.getText().toString());
                    d.dismiss();previewStandard(rules,true);
                }catch(IOException e){input.setError(e.getMessage());}
            });
        });
        if(custom)menu.item("rotate-ccw","Restore built-in prompt",true,()->previewStandard(study.standard(),true));
        gap(menu.rows,12);
        add(menu.rows,text("Changes apply to future batches. SerenReader adds the return format automatically.",13,muted,false));
        menu.show();
    }
    private boolean pilotBusy,pilotManual,pilotDirty,installingSync;
    private StudyProfile syncStudy;
    private SharedPreferences syncState;
    private static final int SYNC_AUTH=6104;
    private boolean fullSync(){return !study.original()||prefs.getBoolean("fullSync",false);}
    private SharedPreferences pilotPrefs(){return getSharedPreferences(android.net.Uri.encode(study.key(fullSync()?"fullDictionary":"expandedPilot")),MODE_PRIVATE);}
    private final ExecutorService syncIo=Executors.newSingleThreadExecutor();
    private String validating="",syncPhase="";
    private long startedCheck;
    private SharedPreferences lastChecked;
    private final android.net.ConnectivityManager.NetworkCallback syncNetwork=new android.net.ConnectivityManager.NetworkCallback(){
        @Override public void onAvailable(android.net.Network n){mainHandler.post(()->{if(foreground&&!isDestroyed())requestSync(false);});}
    };
    private void requestSync(boolean changed){
        if(!foreground||isDestroyed())return;
        SharedPreferences state=pilotPrefs();
        if(!state.contains("id"))return;
        if(changed&&!pilotBusy){
            state.edit().putString("status","Changes on this phone").apply();
            refreshSyncStatus("");
        }
        if(!state.getBoolean("auto",false))return;
        if(pilotBusy){if(changed||state!=syncState)pilotDirty=true;return;}
        long wait=changed?1450:Math.max(300,lastChecked==state?4000-(SystemClock.elapsedRealtime()-startedCheck):0);
        mainHandler.removeCallbacks(autoPilot);
        mainHandler.postDelayed(autoPilot,wait);
    }
    private final Runnable autoPilot=new Runnable(){
        public void run(){
            mainHandler.removeCallbacks(this);
            if(!foreground||!pilotPrefs().getBoolean("auto",false))return;
            mainHandler.postDelayed(this,60000);
            if(!pilotBusy)preparePilot(true);
        }
    };
    private final SharedPreferences.OnSharedPreferenceChangeListener pilotListener=(store,key)->{
        if(study.key("batchHistory").equals(key))updateResearchTab();
        if("vocab".equals(key)||study.key("batchHistory").equals(key))requestIndex(null,0);
        if("vocab".equals(key)&&!installingSync)requestSync(true);
    };
    private LinearLayout pilotOrigin;
    private JSONArray pilotSelection,pilotRows;
    private SyncPanel syncPanel,overviewPanel;
    private BatchSheet currentBatch;
    private void refreshSyncStatus(String message){
        syncPhase=message;
        if(syncPanel!=null)syncPanel.render();
        if(overviewPanel!=null&&overviewPanel.box.isAttachedToWindow())overviewPanel.render();
    }
    private void syncing(String stage){
        runOnUiThread(()->{if(pilotBusy&&pilotPrefs()==syncState&&!isDestroyed())refreshSyncStatus(stage);});
    }
    private boolean currentQueue(SharedPreferences state){
        return study.id.equals(state.getString("queuePair",""))&&state.getString("id","").equals(state.getString("queueBook",""));
    }
    private int reviewCount(SharedPreferences state){return currentQueue(state)?state.getInt("changes",0):0;}
    private String stamp(long time){
        if(time==0)return "Not yet";
        if(Math.abs(System.currentTimeMillis()-time)<60000)return "Just now";
        return android.text.format.DateUtils.getRelativeTimeSpanString(time,System.currentTimeMillis(),60000).toString();
    }
    private String bookLabel(String id){return id.isEmpty()?"Not linked":"…"+id.substring(Math.max(0,id.length()-7));}
    private final class SyncPanel {
        final SharedPreferences state=pilotPrefs();
        final String id=state.getString("id","");
        final LinearLayout box=vertical(),review=horizontal();
        final TextView status=text("",Design.LABEL,muted,false),time=text("",Design.LABEL,muted,false);
        final TextView count=text("",Design.BODY,accent,true),check,undo;
        final SyncSignal signal;
        final boolean compact;
        ResearchLead home;
        Glyph mark;
        ProgressBar checking;
        SyncPanel(boolean compact){
            this.compact=compact;
            signal=compact?null:new SyncSignal(MainActivity.this,ink,accent,line);
            status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            if(compact){
                LinearLayout open=horizontal();
                mark=new Glyph("table-2",accent);
                open.addView(mark,d(16),d(16));
                checking=new ProgressBar(MainActivity.this,null,android.R.attr.progressBarStyleSmall);
                checking.setIndeterminateTintList(ColorStateList.valueOf(accent));
                checking.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                open.addView(checking,d(16),d(16));space(open,8);
                weight(open,status);space(open,8);open.addView(new Glyph("next",accent),d(16),d(16));
                open.setMinimumHeight(d(48));open.setPadding(0,d(6),d(4),d(6));
                touch(open,Color.TRANSPARENT,6,MainActivity.this::dictionarySync);add(box,open);
                check=undo=null;
            }else{
                box.addView(signal,-1,d(62));gap(box,6);
                status.setTextSize(16);status.setGravity(Gravity.CENTER);add(box,status);
                gap(box,6);time.setGravity(Gravity.CENTER);add(box,time);gap(box,16);
                check=action("Sync now",true,()->{if(!pilotBusy)preparePilot(false);});
                undo=link("Undo last spreadsheet edit",()->undoSync(state));
            }
            review.setMinimumHeight(d(50));review.setPadding(d(12),d(6),d(12),d(6));
            review.addView(new Glyph("list-checks",accent),d(18),d(18));space(review,10);
            weight(review,count);review.addView(new Glyph("next",accent),d(18),d(18));
            touch(review,tint,6,MainActivity.this::openSheetReview);if(!compact)add(box,review);
            if(!compact){
                gap(box,8);add(box,check);gap(box,18);
                groupRow(box,"Dictionary · "+bookLabel(id),"Open sheet",()->openUrl("https://docs.google.com/spreadsheets/d/"+id+"/edit"));
                divider(box);
                syncSwitch(box,"Automatic sync","Check when you open SerenReader or Dictionary, after edits, on reconnect and every minute while open.","auto",state);
                syncSwitch(box,"Receive changes","Bring in routine details automatically. Review new meanings, replacements and removals first.","notes",state);
                gap(box,14);
                add(box,text("Only the active dictionary syncs. ChatGPT replies are reviewed separately.",13,muted,false));
                add(box,undo);
            }
            render();
        }
        void render(){
            if(state!=pilotPrefs())return;
            boolean busy=pilotBusy&&state==syncState;
            int pending=reviewCount(state),words=state.getInt("reviewWords",0);
            String label=id.isEmpty()?"Connect Google Sheets":busy?syncPhase:state.getString("status","Check both copies");
            if(!busy&&label.startsWith("Review changes with"))label="Check for changes";
            if(!busy&&!state.getBoolean("auto",false)&&!id.isEmpty())label+=" · Manual";
            if(compact){
                int conflicts=pending>0?state.getInt("reviewConflicts",0):0;
                if(home!=null)home.render(pending,words,conflicts);
                boolean matched=!busy&&pending==0&&label.startsWith("Up to date")&&state.getLong("agreement",0)>0;
                boolean manual=!state.getBoolean("auto",false);
                if(matched){
                    String when=stamp(state.getLong("agreement",0));
                    label="Synced with Sheets · "+("Just now".equals(when)?"just now":when)+(manual?" · Manual":"");
                }else if(!busy&&conflicts>0)label="Google Sheets · "+unit(conflicts,"conflict","conflicts");
                else if(!busy&&pending>0)label="Dictionary sync · Review needed";
                boolean spin=busy&&motion();
                checking.setVisibility(spin?View.VISIBLE:View.GONE);
                mark.setVisibility(spin?View.GONE:View.VISIBLE);
                String icon=matched?"circle-check":busy?"clock":conflicts>0?"arrow-up-down":"table-2";
                mark.color=matched?(0xff76d6bc):accent;
                if(!icon.equals(mark.kind))mark.setKind(icon);
                status.setText(label);
                status.setContentDescription("Dictionary sync, "+label);
                return;
            }
            status.setText(label);
            review.setVisibility(pending>0?View.VISIBLE:View.GONE);
            count.setText("Review "+unit(pending,"change","changes")+" · "+unit(words,"word","words"));
            time.setText("Checked · "+stamp(state.getLong("checked",0))+"\nLast matched · "+stamp(state.getLong("agreement",0)));
            if(state.contains("activity"))time.append("\n"+state.getString("activity","")+" · "+stamp(state.getLong("activityTime",0)));
            signal.show(busy,label.startsWith("Up to date"));
            check.setText(busy?"Syncing…":label.contains("reconnect")?"Reconnect":label.contains("Offline")?"Try again":"Sync now");
            check.setEnabled(!busy);check.setAlpha(busy?.62f:1);
            undo.setVisibility(state.contains("undoNotes")?View.VISIBLE:View.GONE);
        }
    }
    private void syncSwitch(LinearLayout parent,String label,String detail,String key,SharedPreferences state){
        LinearLayout row=horizontal(),copy=vertical();
        row.setPadding(0,d(14),0,d(14));row.setMinimumHeight(d(54));
        Switch toggle=new Switch(this);toggle.setChecked(state.getBoolean(key,false));
        toggle.setClickable(false);toggle.setFocusable(false);toggle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        int[][] states={{android.R.attr.state_checked},{}};
        toggle.setThumbTintList(new ColorStateList(states,new int[]{accent,muted}));
        toggle.setTrackTintList(new ColorStateList(states,new int[]{tint,line}));
        add(copy,text(label,15,ink,true));gap(copy,3);add(copy,text(detail,13,muted,false));
        weight(row,copy);space(row,16);row.addView(toggle);
        row.setAccessibilityDelegate(new View.AccessibilityDelegate(){
            @Override public void onInitializeAccessibilityNodeInfo(View v,android.view.accessibility.AccessibilityNodeInfo info){
                super.onInitializeAccessibilityNodeInfo(v,info);info.setClassName(Switch.class.getName());info.setCheckable(true);info.setChecked(toggle.isChecked());
            }
        });
        touch(row,Color.TRANSPARENT,6,()->{
            if(pilotBusy){toast("Wait for this check to finish");return;}
            toggle.toggle();state.edit().putBoolean(key,toggle.isChecked()).apply();
            mainHandler.removeCallbacks(autoPilot);requestSync(false);refreshSyncStatus("");
        });
        add(parent,row);divider(parent);
    }
    private void dictionarySync(){
        SharedPreferences state=pilotPrefs();
        if(state.getString("id","").isEmpty()){
            if(pilotBusy){toast("Connecting…");return;}
            if(dictionarySize()==0){toast("Save a word in "+study.label()+" before linking a spreadsheet.");return;}
            if(ensureResearchIds())preparePilot(false);
            return;
        }
        LinearLayout form=studioForm();
        SyncPanel panel=new SyncPanel(false);syncPanel=panel;
        add(form,text(fullSync()?study.label():"Five-word test",13,muted,true));add(form,panel.box);
        Dialog sheet=formSheet("Dictionary sync",form,"Done",Dialog::dismiss);
        sheet.setOnDismissListener(d->{if(syncPanel==panel)syncPanel=null;if(!isDestroyed()&&screen==3&&section==SettingsDirectory.RESEARCH)showSettings();});
        if(!fullSync()&&state.getLong("verified",0)>0)add(form,link("Sync whole Thai dictionary",()->{
            if(pilotBusy)return;
            sheet.dismiss();if(ensureResearchIds())preparePilot(false,true);
        }));
        gap(form,12);divider(form);
        add(form,link("Disconnect spreadsheet",()->confirmSheet("Disconnect spreadsheet?",
            "This stops sync and clears local review choices and spreadsheet undo. Your entries and Google file stay intact.","Disconnect",()->{
                if(pilotBusy){toast("Wait for this check to finish");return;}
                state.edit().clear().apply();if(study.original())prefs.edit().remove("fullSync").apply();
                sheet.dismiss();refreshSyncedWords();toast("Disconnected · Spreadsheet kept in Drive");
            })));
    }
    private void undoSync(SharedPreferences state){
        confirmSheet("Undo last spreadsheet edit?","Restore the previous values on this phone. The next sync will send them to Sheets.","Restore",()->{
            if(pilotBusy||state!=pilotPrefs()){toast("Wait for this check to finish");return;}
            String original=prefs.getString("vocab","[]"),undo=state.getString("undoNotes","[]");
            StudyProfile pair=study;
            syncIo.execute(()->{
                try{
                    String snapshot=state.getString("undoRemoval",null);
                    if(snapshot!=null){
                        if(!researchHash(original).equals(state.getString("undoBase","")))throw new IOException();
                        JSONArray restored=new JSONArray(snapshot);
                        runOnUiThread(()->{
                            if(isDestroyed()||!foreground||pair!=study||pilotBusy||!original.equals(prefs.getString("vocab","[]"))||
                                    !snapshot.equals(state.getString("undoRemoval",null)))return;
                            vocab=restored;prefs.edit().putString("vocab",snapshot).apply();
                            state.edit().remove("undoRemoval").remove("undoNotes").remove("undoBase").apply();
                            refreshSyncedWords();toast("Previous entries restored");
                        });
                        return;
                    }
                    JSONArray ids=new JSONArray(state.getString("ids","[]")),copy=new JSONArray(original);
                    if(!DictionarySync.aligned(DictionarySync.upgrade(new JSONArray(state.getString("base","[]"))),DictionarySync.rows(copy,ids,pair),ids.length()).toString().equals(state.getString("undoBase","")))throw new Exception();
                    DictionarySync.applyNotes(copy,ids,new JSONArray(undo),true);DictionarySync.rows(copy,ids,pair);
                    SyncCopy restored=new SyncCopy(original,copy,"Undo spreadsheet edit");
                    runOnUiThread(()->{
                        if(isDestroyed()||!foreground||pair!=study||pilotBusy||!original.equals(prefs.getString("vocab","[]"))||!undo.equals(state.getString("undoNotes","")))return;
                        try{
                            restored.install();state.edit().remove("undoNotes").remove("undoBase").apply();
                            refreshSyncStatus("");refreshSyncedWords();toast("Previous fields restored");
                        }catch(Exception ex){toast("Entries changed since the import");}
                    });
                }catch(Exception ex){runOnUiThread(()->toast("Entries changed since the import"));}
            });
        });
    }
    private void refreshSyncedWords(){
        if(screen==2&&!showingReport&&batchScope<0&&dictionaryTab==3)showWords();
        else{
            requestIndex(null,0);
            if(screen==2&&dictionaryTab==1&&visibleWordRows!=null&&visibleWordCount!=null)
                wordRows(visibleWordRows,visibleWordCount);
        }
    }
    // Prepare revisions and encode the dictionary on the worker. Applying an
    // unchanged snapshot must not recreate all the objects used by open editors.
    private final class SyncCopy {
        final JSONArray next;
        final Map<Integer,Integer> untouched=new HashMap<>();
        final String encoded;
        SyncCopy(String before,JSONArray copy,String reason)throws Exception{
            next=copy;
            JSONArray previous=new JSONArray(before);
            // Removals shift positions. Never copy another word's history or live editor.
            Map<String,Integer> prior=new HashMap<>();
            for(int i=0;i<previous.length();i++){
                String id=previous.getJSONObject(i).optString("researchId");
                if(!id.isEmpty())prior.put(id,i);
            }
            for(int i=0;i<copy.length();i++){
                JSONObject row=copy.getJSONObject(i);
                Integer at=prior.get(row.optString("researchId"));
                if(at==null)continue;
                JSONObject old=previous.getJSONObject(at);
                if(!row.optString("meaning").equals(old.optString("meaning"))){
                    String updated=row.getString("meaning");
                    row.put("meaning",old.getString("meaning"));
                    recordRevision(row,updated,reason);
                    row.put("meaning",updated);
                }else if(row.toString().equals(old.toString()))untouched.put(i,at);
            }
            encoded=next.toString();
        }
        void install()throws JSONException{
            for(Map.Entry<Integer,Integer> same:untouched.entrySet())next.put(same.getKey(),vocab.getJSONObject(same.getValue()));
            vocab=next;
            prefs.edit().putString("vocab",encoded).apply();
        }
    }
    private void preparePilot(boolean automatic){preparePilot(automatic,false);}
    private void preparePilot(boolean automatic,boolean expand){
        if(pilotBusy)return;
        SharedPreferences state=pilotPrefs();
        boolean create=expand||state.getString("id","").isEmpty();
        if(automatic&&create)return;
        if(!create&&fullSync()&&!ensureResearchIds()){validating="";return;}
        pilotDirty=false;pilotManual=!automatic;pilotOrigin=body;
        lastChecked=state;startedCheck=SystemClock.elapsedRealtime();syncStudy=study;syncState=state;
        if(!create){authorizePilot(new JSONArray(),new JSONArray(),!automatic);return;}
        pilotBusy=true;
        refreshSyncStatus("Preparing dictionary…");
        StudyProfile pair=study;boolean full=fullSync();
        String snapshot=prefs.getString("vocab","[]");
        LinearLayout origin=body;
        syncIo.execute(()->{
            try{
                JSONArray entries=new JSONArray(snapshot);
                String prior=getSharedPreferences("dictionarySync",MODE_PRIVATE).getString("ids","");
                JSONArray ids=expand||full?DictionarySync.all(entries,pair):prior.isEmpty()?DictionarySync.choose(entries):new JSONArray(prior);
                if(!expand&&!full&&ids.length()!=5)throw new Exception();
                JSONArray rows=DictionarySync.rows(entries,ids,pair);
                runOnUiThread(()->{
                    pilotBusy=false;
                    if(pair!=study||!foreground||isDestroyed()||isFinishing()||origin!=body)return;
                    refreshSyncStatus("");
                    if(!snapshot.equals(prefs.getString("vocab","[]"))){toast("Dictionary changed · Try again");return;}
                    LinearLayout form=studioForm();
                    add(form,sectionTitle(ids.length()+" "+pair.source+" words · "+(rows.length()-1)+" meanings"));
                    gap(form,8);
                    add(form,text("Create a separate Google spreadsheet. Each meaning gets a row with its reading, translation, examples and research. Private notes, book excerpts and pictures stay here.",Design.BODY,muted,false));
                    gap(form,12);
                    String last="";
                    for(int i=1;i<rows.length();i++){
                        JSONArray row=rows.optJSONArray(i);
                        if(!last.equals(row.optString(0))){
                            last=row.optString(0);gap(form,8);divider(form);gap(form,8);
                            add(form,text(last,20,ink,false));
                        }
                        add(form,text(row.optString(2),Design.BODY,muted,false));
                    }
                    gap(form,12);
                    add(form,text("Two-way sync includes research details. Word and meaning changes need approval. You can pause sync at any time.",Design.LABEL,muted,false));
                    formSheet("Dictionary sync",form,(expand||full)?"Create dictionary sheet":"Create test sheet",d->{
                        d.dismiss();
                        if(pair==study&&!pilotBusy&&(expand||!state.contains("id"))&&snapshot.equals(prefs.getString("vocab","[]"))){
                            if(expand)prefs.edit().putBoolean("fullSync",true).apply();
                            authorizePilot(ids,rows,true);
                        }
                        else dictionarySync();
                    });
                });
            }catch(Exception ex){runOnUiThread(()->pilotEnd(ex instanceof DictionarySync.Conflict?ex.getMessage():create&&!full?"Five distinct saved Thai words are needed.":"Could not prepare the linked dictionary.",false));}
        });
    }
    private void authorizePilot(JSONArray ids,JSONArray rows,boolean manual){
        if(pilotBusy)return;
        pilotBusy=true;pilotManual=manual;pilotSelection=ids;pilotRows=rows;
        syncStudy=study;syncState=pilotPrefs();
        refreshSyncStatus("Checking both copies…");
        AuthorizationRequest request=AuthorizationRequest.builder().setRequestedScopes(Collections.singletonList(
            new com.google.android.gms.common.api.Scope("https://www.googleapis.com/auth/drive.file"))).build();
        Identity.getAuthorizationClient(this).authorize(request).addOnSuccessListener(result->{
            if(syncStudy!=study||isDestroyed()||isFinishing()||!foreground){pilotEnd("Check again",false);return;}
            try{
                if(!result.hasResolution())pilotAccess(result.getAccessToken());
                else if(manual)startIntentSenderForResult(result.getPendingIntent().getIntentSender(),SYNC_AUTH,null,0,0,0);
                else pilotEnd("Tap Sync now to reconnect Google Sheets.",false);
            }catch(Exception ex){pilotEnd("Check your Google connection.",false);}
        }).addOnFailureListener(this::pilotAuthFailure);
    }
    private void pilotAuthFailure(Exception failure){
        int code=failure instanceof com.google.android.gms.common.api.ApiException
            ?((com.google.android.gms.common.api.ApiException)failure).getStatusCode():-1;
        String message;
        switch(code){
            case 7:case 15:message="Check your internet connection and try again.";break;
            case 10:message="Google could not verify SerenReader. Check the app’s registration in Google Cloud.";break;
            case 16:case 12501:message="Google sign-in did not finish. No data was sent.";break;
            default:message="Google did not grant access. Check the account and SerenReader’s Google Cloud setup.";
        }
        if(code>=0)message+=" (Google "+code+")";
        boolean show=pilotManual&&foreground&&!isDestroyed()&&!isFinishing()&&pilotOrigin==body;
        pilotEnd(message,false);
        if(show){
            LinearLayout form=studioForm();
            add(form,text(message,Design.BODY,ink,false));
            formSheet("Google Sheets connection",form,"Done",Dialog::dismiss);
        }
    }
    private void pilotAccess(String token){
        if(!pilotBusy||pilotRows==null||isDestroyed())return;
        if(syncStudy!=study){pilotEnd("Check again",false);return;}
        SharedPreferences state=syncState;
        StudyProfile pair=syncStudy;
        JSONArray prepared=pilotRows,selection=pilotSelection;
        boolean manual=pilotManual,full=fullSync();
        String original=prefs.getString("vocab","[]"),decisions=validating;
        boolean create=state.getString("id","").isEmpty();
        syncIo.execute(()->{
            try{
                synchronized(DictionarySync.class){
                    if(!foreground||isDestroyed()||pair!=study)throw new SyncExchange.Changed();
                    if(create){
                        String created=ResearchSheets.pilot(token,"",DictionarySync.create(prepared)).getString("spreadsheetId");
                        if(!created.matches("[a-zA-Z0-9_-]{20,120}"))throw new IOException();
                        state.edit().putString("id",created).putString("ids",selection.toString()).putString("base",prepared.toString())
                            .putString("status","Waiting for verification").putBoolean("notes",true).putBoolean("auto",true).commit();
                    }
                    String id=state.getString("id",""),source=state.getString("base","[]"),linked=state.getString("ids","[]");
                    JSONArray previous=DictionarySync.upgrade(new JSONArray(source));
                    boolean receive=state.getBoolean("notes",false);
                    if(!id.equals(state.getString("deliveryWorkbook",""))){
                        ResearchSheets.prepareWorkbook(token,id);
                        state.edit().putString("deliveryWorkbook",id).apply();
                    }
                    SyncExchange.Transport wire=new SyncExchange.Transport(){
                        public void check()throws Exception{
                            if(Thread.currentThread().isInterrupted()||isDestroyed()||isFinishing()||!foreground||study!=pair||
                                !id.equals(state.getString("id",""))||!source.equals(state.getString("base",""))||
                                !linked.equals(state.getString("ids",""))||!prefs.getString("vocab","[]").equals(original)||
                                receive!=state.getBoolean("notes",false)||(!manual&&!state.getBoolean("auto",false)))
                                throw new SyncExchange.Changed();
                        }
                        public JSONArray read()throws Exception{return ResearchSheets.pilot(token,id,null).getJSONArray("values");}
                        public void archive(JSONArray rows)throws Exception{ResearchSheets.archive(token,id,rows);}
                        public void send(JSONObject data)throws Exception{ResearchSheets.pilot(token,id,data);}
                        public void append(JSONArray rows)throws Exception{ResearchSheets.appendDictionary(token,id,rows,1);}
                    };
                    wire.check();
                    SyncExchange plan=new SyncExchange(id,pair,full,receive,original,new JSONArray(linked),previous,wire.read(),
                        new JSONObject(state.getString("skips","{}")),new JSONObject(decisions.isEmpty()?"{}":decisions),
                        new JSONObject(state.getString("pendingMoves","{}")));
                    if(plan.downloaded>0)syncing("Receiving "+plan.downloaded+(plan.downloaded==1?" change":" changes"));
                    if(plan.hasWrites())syncing("Sending "+plan.sent+(plan.sent==1?" change":" changes"));
                    if(plan.moves.length()>0){
                        wire.check();
                        if(!state.edit().putString("pendingMoves",plan.moves.toString()).commit())throw new IOException();
                    }
                    plan.transfer(wire);
                    wire.check();
                    String queue=plan.review.encode(id,pair.id),baseline=plan.base.toString(),ids=plan.ids.toString();
                    String undo=plan.undo.toString(),skips=plan.skipped.toString();
                    String undoBase=plan.downloaded>0&&!plan.newWords&&plan.removed==0?DictionarySync.aligned(plan.base,DictionarySync.rows(plan.entries,plan.ids,pair),plan.ids.length()).toString():"";
                    SyncCopy incoming=plan.downloaded>0?new SyncCopy(original,plan.entries,"Google Sheets"):null;
                    String afterRemoval=plan.removed>0&&!plan.newWords?researchHash(incoming.encoded):"";
                    int total=DictionarySync.wordCount(plan.ids),count=plan.review.changes.size();
                    int conflicts=(int)plan.review.changes.stream().filter(change->change.conflict).count();
                    java.util.HashSet<String> pending=new java.util.HashSet<>(plan.review.words);
                    for(ReviewQueue.Change c:plan.review.changes)if(!c.added())pending.add(c.phone.optString(0));
                    long now=System.currentTimeMillis();
                    runOnUiThread(()->{
                        try{
                            wire.check();
                            SharedPreferences.Editor save=state.edit().putLong("checked",now).putString("ids",ids).putString("base",baseline)
                                .putString("queueBook",id).putString("queuePair",pair.id).putString("skips",skips)
                                .putStringSet("heldWords",pending).putInt("reviewWords",plan.review.words.size())
                                .putInt("reviewConflicts",conflicts).putInt("changes",count).putString("queue",queue).putString("pendingMoves",plan.outstanding.toString());
                            if(incoming!=null){
                                installingSync=true;
                                try{incoming.install();}finally{installingSync=false;}
                                save.remove("undoRemoval");
                                if(!afterRemoval.isEmpty())save.putString("undoBase",afterRemoval).putString("undoNotes","[]").putString("undoRemoval",original);
                                else if(!plan.newWords)save.putString("undoBase",undoBase).putString("undoNotes",undo);
                                else save.remove("undoBase").remove("undoNotes");
                            }
                            if(plan.agreement())save.putLong("agreement",now).putLong("verified",now);
                            if(plan.downloaded>0||plan.sent>0)save.putString("activity",plan.downloaded+" received · "+plan.sent+" sent").putLong("activityTime",now);
                            if(count==0)save.remove("draft8");
                            save.apply();
                            String message=!plan.problem().isEmpty()?"Check a row in Review changes":plan.stale>0&&count>0?"Some changes need a fresh review":plan.held?"Receiving is off · Changes in Sheets":
                                count>0?"Waiting for review":plan.ignored>0?"Checked · "+plan.ignored+" skipped":
                                "Up to date · "+total+(total==1?" word":" words");
                            pilotEnd(message,true);
                            if(plan.downloaded>0||create)refreshSyncedWords();
                            if(currentBatch!=null)currentBatch.refreshHeld();
                            if(!decisions.isEmpty()&&pair==study&&foreground&&!isDestroyed()&&screen==2&&dictionaryTab==3){
                                LinearLayout receipt=studioForm(),lineup=horizontal();
                                if(plan.decided>0){
                                    lineup.addView(new CompletionMark(MainActivity.this,CompletionMark.Kind.COPY,accent,paper),d(34),d(34));
                                    space(lineup,12);
                                }
                                weight(lineup,sectionTitle(plan.decided>0?unit(plan.decided,"decision","decisions")+" saved":
                                    count>0?"Review needed":"Already up to date"));add(receipt,lineup);gap(receipt,16);
                                add(receipt,text(plan.downloaded+" received · "+plan.sent+" sent · "+count+" left to review",14,ink,false));
                                if(!plan.problem().isEmpty()){gap(receipt,12);add(receipt,text(plan.problem(),14,ink,false));}
                                else if(plan.stale>0&&count>0){gap(receipt,12);add(receipt,text("Some values changed during review. Compare the latest versions.",14,muted,false));}
                                formSheet("Dictionary sync",receipt,count>0?"Review remaining":"Done",d->{d.dismiss();if(count>0)openSheetReview();});
                            }
                        }catch(Exception stale){retryPilot();}
                    });
                    if(foreground&&!isDestroyed()&&pair==study&&id.equals(state.getString("id","")))receiveDelivery(token,id,state);
                }
            }catch(SyncExchange.Changed ex){runOnUiThread(this::retryPilot);}
            catch(DictionarySync.Conflict ex){runOnUiThread(()->pilotEnd("Check Sheets · "+ex.getMessage(),false));}
            catch(Exception ex){
                String reason=String.valueOf(ex.getMessage());
                String message=ex instanceof java.net.UnknownHostException||ex instanceof java.net.NoRouteToHostException?
                    "Offline · Will retry when connected":reason.startsWith("Sheets returned 401")||reason.startsWith("Sheets returned 403")?
                    "Tap to reconnect Google Sheets":create?"Creation unconfirmed · Check Drive before retrying":
                    "Couldn’t verify · Try again";
                runOnUiThread(()->pilotEnd(message,false));
            }
        });
    }
    private void retryPilot(){
        pilotDirty=true;pilotEnd("Changes detected · Check again",false);
    }
    private void pilotEnd(String message,boolean success){
        if(!isDestroyed()&&syncState!=null)syncState.edit().putString("status",message).apply();
        boolean applying=!validating.isEmpty();
        pilotBusy=false;pilotRows=null;pilotSelection=null;validating="";
        if(isDestroyed()||isFinishing()||!foreground)return;
        refreshSyncStatus("");
        if(pilotDirty||syncState!=pilotPrefs())requestSync(false);
        else if(syncState.getBoolean("auto",false)){
            mainHandler.removeCallbacks(autoPilot);mainHandler.postDelayed(autoPilot,60000);
        }
        if(syncState!=pilotPrefs())return;
        if(applying&&!success)toast(message+" · Your choices are saved");
        else if(pilotManual&&pilotOrigin==body&&syncPanel==null&&!success)toast(message);
    }

    private void openSheetReview(){
        SharedPreferences state=pilotPrefs();
        String id=state.getString("id",""),scope=study.id,encoded=state.getString("queue","");
        LinearLayout origin=body;
        statusIo.execute(()->{
            try{
                ReviewQueue review=ReviewQueue.read(encoded,id,scope);
                JSONObject draft=review.retain(new JSONObject(state.getString("draft8","{}")));
                runOnUiThread(()->{
                    if(!foreground||isDestroyed()||origin!=body||state!=pilotPrefs()||!id.equals(state.getString("id","")))return;
                    if(!encoded.equals(state.getString("queue",""))){openSheetReview();return;}
                    if(review.changes.isEmpty()){toast("No changes left to review");return;}
                    new SheetDecisions(review,draft).open();
                });
            }catch(Exception error){runOnUiThread(()->toast("Check Sheets again to refresh this review"));}
        });
    }
    private static String unit(int n,String one,String many){return n+" "+(n==1?one:many);}
    private final class SheetDecisions {
        final ReviewQueue queue;
        final JSONObject draft;
        final SharedPreferences state=pilotPrefs();
        final String id=state.getString("id","");
        final LinearLayout form=studioForm(),rows=vertical();
        final TextView summary=text("",13,muted,false),all=link("",this::selectAll);
        final Map<ReviewQueue.Change,TextView> badges=new HashMap<>();
        final Map<ReviewQueue.Change,CheckBox> boxes=new HashMap<>();
        int start,phone,sheet,skipped,later,removeHere,removeThere;
        Dialog dialog;
        SheetDecisions(ReviewQueue queue,JSONObject draft){this.queue=queue;this.draft=draft;}
        void open(){
            int size=queue.changes.size();
            int removals=(int)queue.changes.stream().filter(c->c.removal).count();
            LinearLayout head=horizontal(),counts=vertical();
            add(counts,sectionTitle(unit(queue.words.size(),"word","words")));
            add(counts,text(unit(queue.additions,"new meaning","new meanings")+" · "+unit(size-queue.additions-removals,"edit","edits")+(removals>0?" · "+unit(removals,"removal","removals"):""),13,muted,false));
            weight(head,counts);if(size>removals)head.addView(all);add(form,head);gap(form,8);
            if(removals>0){
                add(form,text("Tap a row to compare. Ticks use Sheets. Selecting edits excludes removals. Nothing changes until you confirm.",13,muted,false));
                if(queue.changes.stream().filter(c->c.fromSheet()&&!c.conflict).count()>1){
                    add(form,link("Select removals without conflicts",()->{
                        for(ReviewQueue.Change c:queue.changes)if(c.fromSheet()&&!c.conflict&&c.choice(draft).isEmpty())c.decide(draft,ReviewQueue.USE,null);
                        save();
                    }));
                }
            }
            if(removals==0)add(form,text("Tap a row to compare. A tick uses the Sheets version. Nothing changes until you confirm.",13,muted,false));
            gap(form,10);add(form,summary);gap(form,10);add(form,rows);page();
            dialog=formSheet("Review changes",form,"Review choices",d->confirm());
        }
        boolean valid(){return state==pilotPrefs()&&id.equals(state.getString("id",""));}
        boolean selected(ReviewQueue.Change c){return ReviewQueue.USE.equals(c.choice(draft));}
        boolean allSelected(){return queue.changes.stream().filter(c->!c.removal).allMatch(this::selected);}
        void selectAll(){
            String choice=allSelected()?"":ReviewQueue.USE;
            for(ReviewQueue.Change c:queue.changes)if(!c.removal)c.decide(draft,choice,null);
            save();
        }
        void save(){
            if(valid())state.edit().putString("draft8",draft.toString()).apply();
            update();
        }
        String label(ReviewQueue.Change c){
            switch(c.choice(draft)){
                case ReviewQueue.USE:return c.removal?c.useLabel():c.added()?"Add":"Use Sheets";
                case ReviewQueue.KEEP:return c.removal?c.keepLabel():"Keep mine";
                case ReviewQueue.SKIP:return "Skip";
                case ReviewQueue.LATER:return "Later";
                case ReviewQueue.EDIT:return "Edited";
                default:return c.error.isEmpty()?c.conflict?"Both changed":"":"Check row";
            }
        }
        void update(){
            phone=sheet=skipped=later=removeHere=removeThere=0;
            for(ReviewQueue.Change c:queue.changes){
                switch(c.choice(draft)){
                    case ReviewQueue.USE:phone++;if(c.fromSheet())removeHere++;if(queue.splits(c))sheet++;break;
                    case ReviewQueue.KEEP:sheet++;if(c.removal&&!c.fromSheet())removeThere++;break;
                    case ReviewQueue.EDIT:
                        JSONObject edits=draft.optJSONObject(c.version).optJSONObject("edits");
                        boolean toPhone=false,toSheet=false;
                        for(int i=0;i<c.fields.length();i++){
                            int col=c.fields.optInt(i);
                            String value=edits.optString(""+col,c.sheet.optString(col));
                            toPhone|=!value.equals(c.phone.optString(col));toSheet|=!value.equals(c.sheet.optString(col));
                        }
                        if(toPhone)phone++;
                        if(toSheet)sheet++;
                        break;
                    case ReviewQueue.SKIP:skipped++;break;
                    case ReviewQueue.LATER:later++;break;
                }
                if(!boxes.containsKey(c))continue;
                boxes.get(c).setChecked(selected(c));
                TextView badge=badges.get(c);String value=label(c);
                badge.setText(value);badge.setVisibility(value.isEmpty()?View.GONE:View.VISIBLE);
            }
            boolean mixed=queue.changes.stream().anyMatch(c->c.removal);
            all.setText(mixed?(allSelected()?"Clear edits":"Select edits"):(allSelected()?"Clear all":"Select all"));
            summary.setText(phone+" to phone   ·   "+sheet+" to Sheets"+(skipped>0?"   ·   "+skipped+" skipped":"")+(later>0?"   ·   "+later+" later":""));
        }
        String field(int c){return c==0?"Headword":c==2?"Translation":DictionarySync.HEADER[c];}
        void page(){
            rows.removeAllViews();badges.clear();boxes.clear();
            int end=Math.min(start+15,queue.changes.size());
            String group="";
            for(int i=start;i<end;i++){
                ReviewQueue.Change c=queue.changes.get(i);
                String heading=c.group()+" "+c.word();
                if(!group.equals(heading)){
                    group=heading;divider(rows);gap(rows,11);
                    LinearLayout title=horizontal();
                    weight(title,text(c.word().isEmpty()?c.phone.optString(0):c.word(),20,ink,false));
                    String reading=c.sheet.optString(1);if(!reading.isEmpty())weight(title,text(reading,13,muted,false));
                    add(rows,title);
                }
                LinearLayout row=horizontal(),copy=vertical();
                row.setPadding(0,d(6),0,d(10));row.setMinimumHeight(d(60));
                CheckBox check=studyCheck("",selected(c));boxes.put(c,check);
                check.setContentDescription((c.removal?c.useLabel():"Use Sheets")+" · "+c.word()+" · "+(c.fromSheet()?c.phone:c.sheet).optString(2));
                check.setOnClickListener(v->choose(c,check.isChecked()?ReviewQueue.USE:"",null));
                row.addView(check,d(48),d(48));
                String gloss=c.sheet.optString(2);
                if(!c.added()&&!c.phone.optString(2).equals(gloss))gloss=c.phone.optString(2)+"  →  "+(gloss.isEmpty()?"Remove":gloss);
                TextView main=text(gloss,15,ink,true);main.setMaxLines(2);main.setEllipsize(TextUtils.TruncateAt.END);add(copy,main);
                String detail=c.key().endsWith("-1")?"New word":"New meaning";
                if(!c.added()){
                    StringBuilder fields=new StringBuilder();
                    for(int j=0;j<c.fields.length();j++){
                        int col=c.fields.optInt(j);
                        if(j==2){fields.append(" · +").append(c.fields.length()-2);break;}
                        if(j>0)fields.append(" · ");
                        if(c.sheet.optString(col).isEmpty())fields.append("Remove ");
                        else if(c.phone.optString(col).isEmpty())fields.append("Add ");
                        fields.append(field(col));
                    }
                    detail=fields.toString();
                }
                if(c.removal)detail=c.fromSheet()?"Removed in Sheets":"Removed on phone";
                if(c.row>0||c.removal)detail=c.where()+" · "+detail;
                if(queue.splits(c))detail="Separate entry from "+c.phone.optString(0);
                gap(copy,2);add(copy,text(detail,13,muted,false));
                if(!c.error.isEmpty())add(copy,text(c.error,13,ink,false));
                TextView badge=text("",13,accent,true);badges.put(c,badge);add(copy,badge);
                weight(row,copy);space(row,10);row.addView(new Glyph("next",muted),d(18),d(18));
                touch(row,Color.TRANSPARENT,6,()->compare(c));add(rows,row);
            }
            if(start>0||end<queue.changes.size()){
                divider(rows);LinearLayout nav=horizontal();
                if(start>0)nav.addView(link("Previous",()->move(-15)));
                TextView count=text((start+1)+"–"+end+" of "+queue.changes.size(),13,muted,false);count.setGravity(Gravity.CENTER);weight(nav,count);
                if(end<queue.changes.size())nav.addView(link("Next",()->move(15)));
                add(rows,nav);
            }
            update();
        }
        void move(int by){start+=by;page();form.post(()->{if(form.getParent() instanceof ScrollView)((ScrollView)form.getParent()).scrollTo(0,0);});}
        void choose(ReviewQueue.Change c,String value,JSONObject edits){queue.choose(c,draft,value,edits);save();}
        TextView difference(String a,String b){
            TextView value=text(a.isEmpty()?"Empty":a,14,a.isEmpty()?muted:ink,false);
            value.setTextIsSelectable(true);
            if(a.isEmpty()||b.isEmpty()||a.equals(b))return value;
            int from=0,to=a.length(),other=b.length();
            while(from<to&&from<other&&a.codePointAt(from)==b.codePointAt(from))from+=Character.charCount(a.codePointAt(from));
            while(to>from&&other>from&&a.codePointBefore(to)==b.codePointBefore(other)){
                int n=Character.charCount(a.codePointBefore(to));to-=n;other-=n;
            }
            if(from<to){
                SpannableString marked=new SpannableString(a);
                marked.setSpan(new android.text.style.StyleSpan(Typeface.BOLD),from,to,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                marked.setSpan(new android.text.style.ForegroundColorSpan(accent),from,to,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                value.setText(marked);
            }
            return value;
        }
        void pair(LinearLayout box,int col,ReviewQueue.Change c){
            String a=c.phone.optString(col),b=c.sheet.optString(col);
            boolean longText=a.length()+b.length()>250;
            String heading=field(col);
            LinearLayout values=vertical();
            if(longText){
                TextView expand=link(heading+"  ＋",()->{});expand.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
                expand.setPadding(0,0,0,0);values.setVisibility(View.GONE);
                expand.setOnClickListener(v->{boolean show=values.getVisibility()==View.GONE;values.setVisibility(show?View.VISIBLE:View.GONE);expand.setText(heading+(show?"  −":"  ＋"));});
                add(box,expand);
            }else{gap(box,14);add(box,text(heading,14,ink,true));gap(box,7);}
            if(!c.added()){
                add(values,text("On phone",12,muted,true));add(values,difference(a,b));gap(values,10);
            }
            add(values,text("In Sheets",12,muted,true));add(values,difference(b,a));
            if(!a.equals(b)&&a.trim().equals(b.trim()))add(values,text("Spacing differs at the beginning or end.",13,muted,false));
            JSONObject selection=draft.optJSONObject(c.version);
            if(ReviewQueue.EDIT.equals(c.choice(draft))&&selection.optJSONObject("edits")!=null){
                gap(values,10);add(values,text("Your edit",12,accent,true));
                add(values,difference(selection.optJSONObject("edits").optString(""+col,b),b));
            }
            gap(values,14);add(box,values);divider(box);
        }
        void compare(ReviewQueue.Change c){
            LinearLayout box=studioForm();
            if(c.removal){
                JSONArray kept=c.fromSheet()?c.phone:c.sheet;
                add(box,sectionTitle(c.where()+" · "+(c.fromSheet()?"Removed in Sheets":"Removed on phone")));
                gap(box,10);
                add(box,text(c.fromSheet()?"Remove this meaning here or send the phone copy back to Sheets. Removing the last meaning also removes the entry and its private notes.":
                    "Restore the word from Sheets or archive and clear its linked rows. These meanings are decided together.",14,muted,false));
                if(c.conflict)add(box,text("The surviving copy also changed.",14,ink,true));
                if(!c.error.isEmpty())add(box,text(c.error,13,ink,false));
                for(int col=0;col<DictionarySync.FIELDS.length;col++)if(!kept.optString(col).isEmpty()){
                    gap(box,10);add(box,text(field(col),13,muted,true));add(box,text(kept.optString(col),14,ink,false));
                }
                Dialog[] removal=new Dialog[1];
                LinearLayout options=horizontal();
                weight(options,link(c.keepLabel(),()->{choose(c,ReviewQueue.KEEP,null);removal[0].dismiss();}));
                weight(options,link("Later",()->{choose(c,ReviewQueue.LATER,null);removal[0].dismiss();}));
                removal[0]=formSheet(c.word(),box,c.useLabel(),d->{choose(c,ReviewQueue.USE,null);d.dismiss();},null,options);
                return;
            }
            add(box,equivalent(c.sheet.optString(2),c.sheet.optString(17),16,c.sheet.optString(18)));
            if(!c.sheet.optString(1).isEmpty())add(box,text(c.sheet.optString(1),13,muted,false));
            if(!c.error.isEmpty()){gap(box,6);add(box,text(c.error,13,muted,false));}
            if(queue.splits(c)){gap(box,6);add(box,text("Use Sheets moves this meaning to its own entry and gives it a new ID in Sheets. The other meanings stay with "+c.phone.optString(0)+".",13,muted,false));}
            if(queue.linked(c)){gap(box,6);add(box,text("Linked changes for this word are decided together.",13,muted,false));}
            if(c.added()&&queue.changes.stream().anyMatch(other->other!=c&&other.added()&&other.group().equals(c.group()))){
                gap(box,6);add(box,text("Adding a meaning includes earlier meanings for this word. Skipping one also skips the meanings that follow it.",13,muted,false));
            }
            if(c.conflict){gap(box,6);add(box,text("Both copies changed. Compare the fields below before choosing.",13,muted,false));}
            gap(box,10);divider(box);
            Set<Integer> fields=new LinkedHashSet<>();
            for(int i=0;i<c.fields.length();i++)fields.add(c.fields.optInt(i));
            for(int col:fields)if(!c.added()||col>2&&col!=17&&col!=18)pair(box,col,c);
            LinearLayout context=vertical();
            if(!c.added())add(box,link("See full entry",()->{
                if(context.getChildCount()==0)for(int k=0;k<DictionarySync.FIELDS.length;k++){
                    if(!fields.contains(k)&&!c.phone.optString(k).isEmpty()){
                        gap(context,10);add(context,text(field(k),13,muted,true));add(context,difference(c.phone.optString(k),""));
                    }
                }
                context.setVisibility(context.getVisibility()==View.GONE?View.VISIBLE:View.GONE);
            }));
            context.setVisibility(View.GONE);add(box,context);gap(box,10);
            Dialog[] window=new Dialog[1];
            LinearLayout other=horizontal();
            boolean related=queue.linked(c);
            if(!related||queue.onlyExisting(c)){
                weight(other,link(c.added()?"Skip":"Keep mine",()->{choose(c,c.added()?ReviewQueue.SKIP:ReviewQueue.KEEP,null);window[0].dismiss();}));
                if(!c.added()&&!related&&!queue.splits(c))weight(other,link("Edit",()->edit(c,window[0])));
            }
            weight(other,link("Later",()->{choose(c,ReviewQueue.LATER,null);window[0].dismiss();}));
            add(box,text(related&&!queue.onlyExisting(c)?"Use Sheets adds the linked meanings together.":c.added()?"Skip leaves this version in Sheets. Later keeps it here for review.":"Keep mine sends your values to Sheets. Later leaves both copies untouched.",13,muted,false));
            window[0]=formSheet(c.word().isEmpty()?c.phone.optString(0):c.word(),box,c.added()?"Add":"Use Sheets",d->{choose(c,ReviewQueue.USE,null);d.dismiss();},null,other);
        }
        void edit(ReviewQueue.Change c,Dialog comparison){
            LinearLayout box=studioForm();Map<Integer,EditText> inputs=new LinkedHashMap<>();
            JSONObject saved=draft.optJSONObject(c.version),values=saved==null?null:saved.optJSONObject("edits");
            for(int j=0;j<c.fields.length();j++){
                int k=c.fields.optInt(j);
                inputs.put(k,studioField(box,field(k),values==null?c.sheet.optString(k):values.optString(""+k,c.sheet.optString(k)),true));
            }
            formSheet("Edit changes",box,"Save choice",d->{
                JSONObject edits=new JSONObject();
                try{
                    for(Map.Entry<Integer,EditText> e:inputs.entrySet()){
                        String value=e.getValue().getText().toString().trim();
                        if((e.getKey()==0||e.getKey()==2)&&value.isEmpty()){e.getValue().setError("Enter a value");return;}
                        edits.put(""+e.getKey(),value);
                    }
                    choose(c,ReviewQueue.EDIT,edits);d.dismiss();comparison.dismiss();
                }catch(JSONException error){toast("Could not save this choice");}
            });
        }
        void confirm(){
            if(!valid()||pilotBusy){toast("Wait for the current check to finish");return;}
            if(!state.getBoolean("notes",false)){toast("Turn on Receive changes in Dictionary sync first");return;}
            if(draft.length()==0){toast("Choose a change to review first");return;}
            String message="Update "+unit(phone-removeHere,"meaning","meanings")+" on this phone. Send "+unit(sheet-removeThere,"change","changes")+" to Sheets."+
                (removeHere==0?"":"\n\nRemove "+unit(removeHere,"meaning","meanings")+" from this phone. Removing the last meaning deletes the entry, including private notes.")+
                (removeThere==0?"":"\n\nArchive and clear "+unit(removeThere,"row","rows")+" in Sheets.")+
                (skipped==0?"":"\n"+skipped+" skipped until they change.")+
                (later==0?"":"\n"+later+" saved for later.")+
                "\n\nOnly matching versions will be applied. Other changes stay available to review. Routine sync continues separately."+
                (phone>0?" This replaces the previous spreadsheet undo. Remove new words individually.":"");
            for(ReviewQueue.Change c:queue.changes)if(selected(c)&&queue.splits(c))
                message+="\n\nMove “"+c.word()+"” to its own dictionary entry and assign a new Sense ID in Sheets. The other meanings stay with “"+c.phone.optString(0)+"”.";
            confirmSheet("Apply your choices?",message,removeHere+removeThere>0?"Confirm removals":"Confirm",()->{
                if(!valid()||pilotBusy||!state.getBoolean("notes",false)){toast("Reopen the review to check the latest changes");return;}
                validating=draft.toString();dialog.dismiss();preparePilot(false);
            });
        }
    }

    private StudyProfile pendingStudy;
    private boolean pendingStandard;
    private String pendingSheet,pendingRows;
    private static final int SHEETS_AUTH=6103;
    private boolean researchSheetScreen(){
        return screen==2||(pendingStandard&&screen==3&&section==SettingsDirectory.RESEARCH);
    }
    private void sheetConnection(String table){sheetConnection(table,false);}
    private void sheetConnection(String table,boolean updating){
        sheetConnection(table,updating,prefs.getString(study.key("researchWorkbook"),""));
    }
    private void sheetConnection(String table,boolean updating,String link){
        LinearLayout form=studioForm();
        EditText url=studioField(form,"Google Sheets link",link,false);
        add(form,text(updating?"Read the Research prompt tab for a preview. This action does not upload any vocabulary.":table==null?"Check the Research inbox for ready rows. You choose which changes to accept.":"Send only this batch to Research inbox. SerenReader creates the tab if needed and skips keys already present.",Design.BODY,ink,false));
        gap(form,12);
        add(form,text(updating?"Google will request read access to spreadsheets. SerenReader reads the linked research standard.":"Google grants access to spreadsheets on your account. SerenReader uses only the linked workbook. People with access to it can see the submitted words and any included excerpts.",Design.LABEL,muted,false));
        add(form,link("Open spreadsheet",()->{
            String id=ResearchSheets.id(url.getText().toString());
            if(id.isEmpty()){url.setError("Paste a Google Sheets link");return;}
            startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://docs.google.com/spreadsheets/d/"+id+"/edit")));
        }));
        formSheet("Google Sheets",form,updating?"Preview update":table==null?"Check results":"Send batch",d->{
            String id=ResearchSheets.id(url.getText().toString());
            if(id.isEmpty()){url.setError("Paste a Google Sheets link");return;}
            if(pendingSheet!=null){toast("Already connecting");return;}
            pendingSheet="https://docs.google.com/spreadsheets/d/"+id+"/edit";
            pendingStandard=updating;pendingRows=table;
            pendingStudy=study;prefs.edit().putString(study.key("researchWorkbook"),pendingSheet).apply();d.dismiss();
            AuthorizationRequest request=AuthorizationRequest.builder().setRequestedScopes(Collections.singletonList(
                new com.google.android.gms.common.api.Scope("https://www.googleapis.com/auth/spreadsheets"+(updating?".readonly":"")))).build();
            Identity.getAuthorizationClient(this).authorize(request).addOnSuccessListener(result->{
                if(isDestroyed()||isFinishing()||!researchSheetScreen()){clearSheetRequest();return;}
                try{
                    if(result.hasResolution())startIntentSenderForResult(result.getPendingIntent().getIntentSender(),SHEETS_AUTH,null,0,0,0);
                    else finishSheetAccess(result.getAccessToken());
                }catch(Exception e){sheetAuthError();}
            }).addOnFailureListener(e->sheetAuthError());
        });
    }
    private void clearSheetRequest(){pendingStandard=false;pendingRows=null;pendingSheet=null;}
    private void sheetAuthError(){
        clearSheetRequest();
        if(!isDestroyed()&&!isFinishing())toast("Google access unavailable. Use Copy prompt and Paste research results.");
    }
    private void finishSheetAccess(String token){
        String link=pendingSheet,table=pendingRows;
        StudyProfile pair=pendingStudy;
        if(pair!=study||link==null||token==null||!researchSheetScreen()){sheetAuthError();return;}
        boolean updating=pendingStandard;
        toast(updating?"Reading research prompt…":table==null?"Checking results…":"Sending batch…");
        io.execute(()->{
            try{
                ResearchSheets sheets=new ResearchSheets(link,token);
                int sent=table==null?0:sheets.send(table);
                String result=updating?sheets.standard():table==null?sheets.read():"";
                runOnUiThread(()->{
                    boolean active=researchSheetScreen();
                    clearSheetRequest();
                    if(pair!=study||isFinishing()||isDestroyed()||!active)return;
                    if(updating)previewStandard(result,true);
                    else if(table!=null){recordBatch(table,"Google Sheets",0);toast(sent==0?"Already in the inbox":sent+" rows verified in Sheets");}
                    else if(result.isEmpty())toast("The inbox is empty");
                    else reviewBatch(result);
                });
            }catch(Exception e){
                runOnUiThread(()->{clearSheetRequest();if(!isDestroyed())toast(e.getClass()==IOException.class?e.getMessage():"Could not verify the inbox. Check Sheets before retrying.");});
            }
        });
    }

    private void researchTools(){
        ToolMenu menu=new ToolMenu("Export research");
        int total=dictionarySize();
        if(total>0){
            List<Integer> marked=researchScope(2),filtered=matchingWords();
            menu.group("Export research");
            if(ScreenState.subset(marked.size(),total))
                menu.item("words","Marked words · "+marked.size(),true,()->researchFormat(2));
            if(ScreenState.offerFiltered(filtered,marked,total))
                menu.item("list-filter","Filtered words · "+filtered.size(),true,()->researchFormat(1));
            menu.item("book","All saved entries · "+total,true,()->researchFormat(0));
        }
        menu.show();
    }
    private void researchFormat(int scope){
        if(researchScope(scope).isEmpty()){toast("No matching words");return;}
        actionMenu("Research file",new String[]{"table-2","file-text"},new String[]{"Google Sheets · CSV","JSON"},format->exportResearch(scope,format));
    }
    private void researchPrompt(int n){
        LinearLayout form=studioForm();String key=study.key("researchPrompt"+n);
        EditText field=studioField(form,"Instructions for your external assistant",prefs.getString(key,study.filePrompt(n,researchStandard())),true);
        add(form,link("Restore original",()->field.setText(study.filePrompt(n,researchStandard()))));
        formSheet(study.focus(n),form,"Copy prompt",dlg->{
            String value=field.getText().toString().trim();if(value.isEmpty())return;
            getSystemService(android.content.ClipboardManager.class).setPrimaryClip(android.content.ClipData.newPlainText("Research",value));
            SharedPreferences.Editor edit=prefs.edit();
            if(value.equals(study.filePrompt(n,researchStandard()).trim()))edit.remove(key);else edit.putString(key,value);
            edit.apply();dlg.dismiss();acknowledge("Prompt copied",CompletionMark.Kind.COPY);
        });
    }
    private static final class SharedSense {
        final int index;final String meaning;
        SharedSense(int index,String meaning){this.index=index;this.meaning=meaning;}
    }
    private void checkGlosses(){
        StudyProfile pair=study;LinearLayout origin=body;
        String snapshot=prefs.getString("vocab","[]");
        io.execute(()->{
            try{
                Map<String,List<SharedSense>> groups=new TreeMap<>();
                JSONArray entries=new JSONArray(snapshot);
                for(int i=0;i<entries.length();i++){
                    JSONObject e=entries.optJSONObject(i);if(e==null||!pair.includes(e))continue;
                    for(String m:ResearchFile.senses(e)){
                        String gloss=ResearchFile.detail(e,m).optString("sheetGloss",m);
                        if(!gloss.trim().isEmpty())groups.computeIfAbsent(GlossContrast.key("",gloss),k->new ArrayList<>()).add(new SharedSense(i,m));
                    }
                }
                groups.values().removeIf(group->group.stream().map(x->entries.optJSONObject(x.index).optString("word")).distinct().limit(2).count()<2);
                runOnUiThread(()->{
                    if(pair!=study||body!=origin||!researchCurrent(snapshot))return;
                    sharedList(new ArrayList<>(groups.values()),snapshot);
                });
            }catch(Exception ex){runOnUiThread(()->toast("Could not check translations"));}
        });
    }
    private void sharedList(List<List<SharedSense>> groups,String snapshot){
        LinearLayout form=studioForm();
        add(form,text(groups.isEmpty()?"No shared translations in "+study.label()+".":"Different words can share a translation. Compare their usage or tap a word to edit it.",14,muted,false));
        gap(form,16);
        TextView more=link("Show more",()->{});
        LinearLayout results=vertical();add(form,results);add(form,more);
        int[] page={0};
        more.setOnClickListener(v->{
            if(!researchCurrent(snapshot)){toast("Dictionary changed · Reopen Shared translations");return;}
            int end=Math.min(groups.size(),page[0]+8);
            for(;page[0]<end;page[0]++){
                List<SharedSense> group=groups.get(page[0]);
                SharedSense first=group.get(0);
                String title=ResearchFile.detail(vocab.optJSONObject(first.index),first.meaning).optString("sheetGloss",first.meaning);
                LinearLayout header=horizontal();weight(header,sectionTitle(title));header.addView(text(group.size()+" matches",13,muted,false));
                add(results,header);gap(results,6);divider(results);
                LinearLayout examples=vertical();examples.setVisibility(View.GONE);
                for(SharedSense item:group){
                    JSONObject e=vocab.optJSONObject(item.index),detail=ResearchFile.detail(e,item.meaning);
                    String word=e.optString("word"),reading=detail.optString("senseReading",learnerSound(e));
                    LinearLayout row=horizontal(),copy=vertical(),head=horizontal();
                    row.setMinimumHeight(d(64));row.setPadding(0,d(10),0,d(10));
                    weight(head,text(word,18,ink,false));
                    if(!reading.isEmpty())weight(head,text(reading,13,muted,false));
                    add(copy,head);gap(copy,3);
                    String role=EntryText.marker(ResearchFile.role(e,item.meaning)),note=detail.optString("sheetQualifier",qualifier(e,item.meaning));
                    if(note.isEmpty())note=detail.optString("usageDistinction");
                    if(note.isEmpty())note=detail.optString("definition");
                    TextView hint=text((role.isEmpty()?"":role+"  ")+note,13,muted,false);
                    hint.setMaxLines(2);hint.setEllipsize(TextUtils.TruncateAt.END);
                    if(hint.length()>0)add(copy,hint);
                    weight(row,copy);space(row,10);row.addView(new Glyph("next",muted),d(16),d(16));
                    touch(row,Color.TRANSPARENT,6,()->{
                        if(item.index>=vocab.length()||!identity(e).equals(identity(vocab.optJSONObject(item.index)))){toast("Reopen Shared translations");return;}
                        fullEntry(Collections.singletonList(item.index),null);
                    });
                    add(results,row);divider(results);
                    if(!detail.optString("example").isEmpty()){
                        gap(examples,12);add(examples,text(word,14,accent,true));
                        add(examples,text(detail.optString("example"),15,ink,false));
                        String read=LearnerReading.display(detail.optString("example"),detail.optString("exampleReading"));
                        if(!read.isEmpty())add(examples,text(read,13,muted,false));
                        add(examples,text(detail.optString("exampleTranslation"),14,ink,false));
                    }
                }
                if(examples.getChildCount()>0){
                    TextView toggle=link("Compare examples",()->{});
                    toggle.setOnClickListener(t->{
                        boolean open=examples.getVisibility()!=View.VISIBLE;
                        examples.setVisibility(open?View.VISIBLE:View.GONE);toggle.setText(open?"Hide examples":"Compare examples");
                    });
                    add(results,toggle);add(results,examples);
                }
                gap(results,24);
            }
            more.setVisibility(end<groups.size()?View.VISIBLE:View.GONE);
        });
        more.performClick();
        formSheet("Shared translations",form,"Done",Dialog::dismiss);
    }

    private void exportResearch(int scope,int format){
        boolean csv=format==0;
        confirmSheet("Export research","Includes selected words, saved context and language details. Keep the file private and share only what you choose.","Choose file",()->
            dataPicker(190+2*scope+format,true,csv?"text/csv":"application/json","SerenReader-research-"+java.time.LocalDate.now()+(csv?".csv":".json")));
    }
    private boolean researchCurrent(String snapshot){
        return !isFinishing()&&!isDestroyed()&&screen==2&&snapshot.equals(prefs.getString("vocab","[]"));
    }
    private boolean ensureResearchIds(){
        Set<String> ids=new HashSet<>();boolean changed=false;
        try{
            for(int i=0;i<vocab.length();i++){
                JSONObject e=vocab.optJSONObject(i);if(e==null)continue;
                String id=e.optString("researchId");
                if(!id.matches("[a-f0-9-]{36}")||!ids.add(id)){
                    e.put("researchId",UUID.randomUUID().toString());changed=true;
                }
            }
            if(changed)saveReviews();
        }catch(Exception ex){toast("Could not prepare words");return false;}
        return true;
    }
    private void researchResult(int req,android.net.Uri uri){
        ArrayList<Integer> indices=req==196?null:researchScope((req-190)/2);
        if(indices!=null){
            if(indices.isEmpty()){toast("No matching words");return;}
            if(!ensureResearchIds())return;
        }
        String snapshot=prefs.getString("vocab","[]");
        io.execute(()->{
            try{
                JSONArray entries=new JSONArray(snapshot);
                if(indices!=null){
                    List<JSONObject> selected=new ArrayList<>();
                    for(int i:indices)selected.add(entries.getJSONObject(i));
                    String result=ResearchFile.write(selected,req%2==0);
                    try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){out.write(result.getBytes(StandardCharsets.UTF_8));}
                    runOnUiThread(()->toast("Research file saved"));
                }else{
                    String raw;
                    try(InputStream in=getContentResolver().openInputStream(uri)){raw=read(in,ResearchFile.LIMIT);}
                    if(ResearchBatch.isTable(raw)||ResearchJson.looksLike(raw)){
                        runOnUiThread(()->{if(researchCurrent(snapshot))reviewBatch(raw);});
                        return;
                    }
                    if(raw.length()<=ResearchBatch.SHARE_LIMIT&&raw.contains("\n"+ResearchBatch.HEADER)&&raw.contains("```")){
                        runOnUiThread(()->{if(researchCurrent(snapshot))pasteResearch(raw);});
                        return;
                    }
                    ResearchBatch.Result result=ResearchFile.review(raw,entries);
                    runOnUiThread(()->{
                        if(!researchCurrent(snapshot)){toast("Dictionary changed. Open the file again.");return;}
                        reviewResearch(snapshot,result);
                    });
                }
            }catch(Exception ex){
                String message=ex.getClass()==IOException.class?ex.getMessage():"Check the file and try again.";
                runOnUiThread(()->toast("Research file · "+message));
            }
        });
    }
    private void reviewResearch(String snapshot,ResearchBatch.Result result){
        for(ResearchFile.Proposal change:result.changes)if(!study.includes(change.after)){
            toast("Switch to the matching dictionary before importing these results.");return;
        }
        if(result.changes.isEmpty()){
            if(result.issues.isEmpty()&&result.pending.isEmpty())finishDelivery(result.delivery,true);
            researchReport(result,Collections.emptyList(),Collections.emptyList(),0);
        }
        else{
            LinearLayout col=studioForm();
            researchSteps(col,3,false,!result.delivery.isEmpty());
            int ready=result.changes.size();
            int green=Color.parseColor("#49C984");
            LinearLayout counts=horizontal();counts.setGravity(Gravity.TOP);
            int[] totals={ready,result.imported.size()+result.unchanged.size(),ResearchInbox.groups(result.issues).size()};
            String[] labels={"Ready","Already saved","Needs attention"};
            for(int i=0;i<3;i++){
                LinearLayout cell=vertical();cell.setGravity(Gravity.CENTER);
                TextView n=text(""+totals[i],28,i==0?green:ink,true);
                n.setGravity(Gravity.CENTER);add(cell,n);gap(cell,4);
                TextView label=text(labels[i],Design.LABEL,muted,false);
                label.setGravity(Gravity.CENTER);add(cell,label);weight(counts,cell);
            }
            gap(col,12);add(col,counts);gap(col,22);divider(col);
            Dialog[] summary=new Dialog[1];
            Runnable review=()->{if(researchCurrent(snapshot)){ResearchReview screen=new ResearchReview(snapshot,result);screen.received=summary[0];screen.show();}};
            toolRow(col,"book-open","Review words",true,review);
            if(!result.issues.isEmpty()){
                toolRow(col,"search","Needs attention",true,()->researchIssues(result.issues,0));
            }
            resultActions(col,result,()->summary[0].dismiss());
            alreadySaved(col,result);
            if(!result.pending.isEmpty())add(col,text(result.pending.size()+" meanings still awaiting results",13,muted,false));
            gap(col,16);
            for(ResearchFile.Proposal item:result.changes){
                String name=item.after.optString("word"),prior=item.before.optString("word");
                if(!name.equals(prior)||result.related.contains(item.index)){
                    String change=!name.equals(prior)?prior+" → "+name:name+" · "+preferred(item.before)+" → "+preferred(item.after);
                    add(col,text(change,Design.BODY,ink,true));gap(col,6);
                }
            }
            add(col,text("Only ready words will be saved. Review them to choose a smaller selection.",13,muted,false));
            if(!result.related.isEmpty()||!result.clarified.isEmpty())add(col,text(result.related.size()+" related entries · "+result.clarified.size()+" distinctions",13,muted,false));
            String commit=(result.delivery.isEmpty()?"Import ":"Save ")+unit(ready,"word","words");
            summary[0]=formSheet(result.delivery.isEmpty()?"Research received":"Research from Google Sheets",col,commit,dialog->{
                if(!researchCurrent(snapshot))return;
                Set<Integer> all=new HashSet<>();
                for(ResearchFile.Proposal item:result.changes)all.add(item.index);
                dialog.dismiss();applyResearch(snapshot,result,all);
            });
        }
    }
    private void alreadySaved(LinearLayout col,ResearchBatch.Result result){
        List<Integer> ids=new ArrayList<>(result.imported);
        ids.addAll(result.unchanged);
        reportSection(col,"Already saved",ids.size(),false,i->reportRow(ids.get(i)));
    }
    private void fixResearch(LinearLayout col,ResearchBatch.Result result){
        toolRow(col,"copy","Fix with ChatGPT",false,()->{
            String instructions=result.repair();
            if(instructions.length()>ResearchBatch.SHARE_LIMIT){toast("Choose a smaller batch.");return;}
            copyBatch(instructions,"Correction prompt copied");
            toast("Paste into the same ChatGPT conversation");
        });
    }

    private final class ResearchReview {
        Dialog received;
        final Dialog dialog=new Dialog(MainActivity.this);
        final List<ResearchFile.Proposal> changes;
        final Set<Integer> selected=new HashSet<>();
        final LinearLayout form=studioForm();
        final ScrollView scroll=studioScroll(form);
        final TextView position=link("",this::jump);
        final TextView proposed=link("Researched",()->render(true)),saved=link("Saved",()->render(false));
        final CheckBox include=studyCheck("Include word",false);
        final TextView apply;
        final TextView listTab=link("List",()->mode(true)),detailTab=link("One by one",()->mode(false));
        final TextView toggle=link("Select all",this::toggleAll),summary=text("",Design.LABEL,muted,true);
        final ListView rows=new ListView(MainActivity.this);
        final ReviewAdapter adapter=new ReviewAdapter();
        boolean listing,showProposal=true;
        int index;

        final List<ResearchBatch.Issue> issues;
        final Set<Integer> corrections;
        ResearchReview(String snapshot,ResearchBatch.Result result){
            this.issues=result.issues;
            corrections=result.related;
            this.changes=result.changes;
            apply=action("Apply",true,()->{
                if(selected.isEmpty())return;
                dialog.dismiss();
                if(received!=null)received.dismiss();
                applyResearch(snapshot,result,new HashSet<>(selected));
            });
        }
        void show(){
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
            LinearLayout shell=vertical(),header=horizontal(),tabs=tabStrip(),footer=horizontal();
            shell.setBackground(sheetShape());
            header.setPadding(d(20),d(4),d(4),0);
            View ready=new CompletionMark(MainActivity.this,CompletionMark.Kind.CHECK,accent,paper);
            header.addView(ready,d(27),d(27));space(header,8);
            weight(header,text("Review research",Design.SECTION,ink,true));
            header.addView(position);
            header.addView(iconButton("close","Close review",dialog::dismiss));
            add(shell,header);divider(shell);
            if(!issues.isEmpty()){
                LinearLayout notice=horizontal();notice.setPadding(d(20),0,d(20),0);
                notice.setMinimumHeight(d(Design.TOUCH));
                int affected=ResearchInbox.groups(issues).size();
                weight(notice,text(affected==1?"1 word needs attention":affected+" words need attention",Design.BODY,accent,true));
                notice.addView(new Glyph("next",accent),new LinearLayout.LayoutParams(d(18),d(18)));
                touch(notice,Color.TRANSPARENT,0,()->researchIssues(issues,0));
                add(shell,notice);divider(shell);
            }
            LinearLayout modes=tabStrip();modes.setPadding(d(10),0,d(10),0);
            weight(modes,listTab);weight(modes,detailTab);modes.addView(toggle);add(shell,modes);
            divider(shell);
            tabs.setPadding(d(10),0,d(10),0);
            weight(tabs,proposed);weight(tabs,saved);add(shell,tabs);
            shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
            rows.setAdapter(adapter);rows.setDivider(new android.graphics.drawable.ColorDrawable(line));
            rows.setDividerHeight(1);rows.setPadding(d(12),0,d(12),0);
            shell.addView(rows,new LinearLayout.LayoutParams(-1,0,1));
            divider(shell);
            footer.setPadding(d(12),d(8),d(16),d(8));
            summary.setPadding(d(8),0,0,0);weight(footer,summary);weight(footer,include);footer.addView(apply);add(shell,footer);
            include.setOnCheckedChangeListener((v,checked)->{
                int id=changes.get(index).index;
                if(checked)selected.add(id);else selected.remove(id);
                updateAction();
            });
            dialog.setContentView(shell);
            mode(changes.size()>1);
            showSheet(dialog,Math.min(d(740),getResources().getDisplayMetrics().heightPixels*90/100));
            enter(listing?rows:scroll,32,false,290);
            ready.announceForAccessibility(changes.size()+" ready for review");
        }
        void mode(boolean list){
            listing=list;
            styleTab(listTab,list);styleTab(detailTab,!list);
            rows.setVisibility(list?View.VISIBLE:View.GONE);scroll.setVisibility(list?View.GONE:View.VISIBLE);
            summary.setVisibility(list?View.VISIBLE:View.GONE);include.setVisibility(list?View.GONE:View.VISIBLE);
            position.setVisibility(list?View.GONE:View.VISIBLE);
            if(list){
                render(showProposal);
                if(index<rows.getFirstVisiblePosition()||index>rows.getLastVisiblePosition())rows.setSelection(index);
                updateAction();
            }else move(index);
        }
        void toggleAll(){
            ReviewFields.toggleAll(changes,selected);
            include.setChecked(selected.contains(changes.get(index).index));
            adapter.notifyDataSetChanged();updateAction();
        }
        final class ReviewAdapter extends BaseAdapter {
            public int getCount(){return changes.size();}
            public Object getItem(int i){return changes.get(i);}
            public long getItemId(int i){return changes.get(i).index;}
            public View getView(int i,View reuse,ViewGroup parent){
                ReviewRow row=reuse instanceof ReviewRow?(ReviewRow)reuse:new ReviewRow();
                row.bind(i);return row;
            }
        }
        final class ReviewRow extends LinearLayout {
            final CheckBox check=studyCheck("",false);
            final TextView head=text("",Design.SECTION,ink,true),reading=text("",Design.LABEL,accent,false);
            final TextView gloss=text("",Design.BODY,ink,false),note=text("",Design.LABEL,muted,false);
            final LinearLayout details=horizontal();
            ReviewRow(){
                super(MainActivity.this);setOrientation(HORIZONTAL);setGravity(Gravity.CENTER_VERTICAL);
                addView(check,new LayoutParams(d(48),d(48)));
                LinearLayout col=vertical();col.setPadding(0,d(12),d(8),d(12));
                head.setIncludeFontPadding(true);reading.setIncludeFontPadding(true);
                add(col,head);add(col,reading);gap(col,4);add(col,gloss);
                note.setMaxLines(2);note.setEllipsize(TextUtils.TruncateAt.END);add(col,note);
                weight(details,col);details.addView(new Glyph("next",muted),new LayoutParams(d(18),d(18)));
                weight(this,details);
            }
            void bind(int i){
                ResearchFile.Proposal change=changes.get(i);
                JSONObject entry=showProposal?change.after:change.before;
                String word=entry.optString("word"),sound=learnerSound(entry);
                if(sound.isEmpty())sound=entry.optString("thaiReading");
                head.setText(change.index>=vocab.length()?word+" · New "+entry.optString("entryType","entry").toLowerCase(Locale.ROOT):corrections.contains(change.index)?word+" · Correction":word);reading.setText(sound.isEmpty()?"":"["+sound+"]");
                reading.setVisibility(sound.isEmpty()?GONE:VISIBLE);
                List<String> meanings=ResearchFile.senses(entry);
                String first=meanings.isEmpty()?"":meanings.get(0);
                String pos=ResearchFile.role(entry,first);
                String label=(pos.isEmpty()?first:getString(R.string.review_gloss,first,pos))+EntryText.suffix(qualifier(entry,first));
                gloss.setText(meanings.size()>1?getString(R.string.review_more,label,meanings.size()-1):label);
                String definition=ResearchFile.detail(entry,first).optString("definition");
                if(showProposal&&!change.shared.isEmpty()){
                    Map.Entry<String,String> match=change.shared.entrySet().iterator().next();
                    definition="Also translated as “"+match.getKey()+"” · "+match.getValue();
                }
                note.setText(definition);note.setVisibility(definition.isEmpty()?GONE:VISIBLE);
                check.setContentDescription("Include "+word);
                check.setOnCheckedChangeListener(null);check.setChecked(selected.contains(change.index));
                check.setOnCheckedChangeListener((v,on)->{
                    if(on)selected.add(change.index);else selected.remove(change.index);
                    updateAction();
                });
                touch(details,Color.TRANSPARENT,Design.RADIUS,()->{index=i;mode(false);});
            }
        }
        void updateAction(){
            toggle.setText(selected.size()==changes.size()?"Clear all":"Select all");
            summary.setText(getString(R.string.review_count,selected.size(),changes.size()));
            apply.setText(selected.isEmpty()?"Apply":"Apply ("+selected.size()+")");
            apply.setEnabled(!selected.isEmpty());apply.setAlpha(selected.isEmpty()?.42f:1f);
        }
        void jump(){
            String[] words=new String[changes.size()];
            for(int i=0;i<words.length;i++){
                ResearchFile.Proposal p=changes.get(i);
                String reading=learnerSound(p.after);
                words[i]=p.after.optString("word")+(reading.isEmpty()?"":"  ["+reading+"]")+
                    (selected.contains(p.index)?"  ·  Included":"");
            }
            sheetMenu("Go to word",words,index,this::move);
        }
        void move(int i){
            if(i<0||i>=changes.size())return;
            index=i;
            position.setText(getString(R.string.research_selection,i+1,changes.size()));
            position.setContentDescription("Go to word, "+(i+1)+" of "+changes.size());
            include.setChecked(selected.contains(changes.get(i).index));
            updateAction();render(showProposal);
        }
        View arrow(boolean forward){
            int target=index+(forward?1:-1);
            View arrow=iconButton(forward?"next":"back",forward?"Next word":"Previous word",()->move(target));
            if(target<0||target>=changes.size()){arrow.setEnabled(false);arrow.setAlpha(.22f);}
            return arrow;
        }
        void render(boolean preview){
            styleTab(proposed,preview);styleTab(saved,!preview);
            showProposal=preview;
            if(listing){adapter.notifyDataSetChanged();return;}
            form.removeAllViews();scroll.scrollTo(0,0);
            ResearchFile.Proposal change=changes.get(index);
            JSONObject entry=preview?change.after:change.before;
            LinearLayout nav=horizontal(),title=vertical();
            title.setGravity(Gravity.CENTER_HORIZONTAL);
            String word=entry.optString("word"),reading=learnerSound(entry);
            if(change.index>=vocab.length())word=preview?word+" · New "+entry.optString("entryType","entry").toLowerCase(Locale.ROOT):"Not yet saved";
            if(reading.isEmpty())reading=entry.optString("thaiReading");
            TextView head=text(word,Design.TITLE,ink,false);head.setGravity(Gravity.CENTER);head.setIncludeFontPadding(true);
            title.addView(head);
            if(!reading.isEmpty()){
                TextView sound=text("["+reading+"]",Design.BODY,accent,false);
                sound.setGravity(Gravity.CENTER);title.addView(sound);
            }
            nav.addView(arrow(false));weight(nav,title);nav.addView(arrow(true));
            add(form,nav);gap(form,16);divider(form);
            String pos=entry.optString("classification");
            List<String> senses=ResearchFile.senses(entry);
            if(senses.isEmpty())researchNote(form,"Part of speech",pos);
            int n=0;
            for(String meaning:senses){
                gap(form,16);
                labelled(form,equivalent((senses.size()>1?(++n)+".  ":"")+meaning,ResearchFile.role(entry,meaning),Design.SECTION,qualifier(entry,meaning)),entry,meaning);
                if(preview&&change.shared.containsKey(meaning))
                    add(form,text("Also translated this way · "+change.shared.get(meaning),Design.LABEL,accent,false));
                JSONObject sense=ResearchFile.detail(entry,meaning);
                String definition=sense.optString("definition");
                if(!definition.isEmpty()){
                    gap(form,6);TextView body=text(definition,Design.BODY,ink,false);
                    body.setLineSpacing(0,1.2f);add(form,body);
                }
                gap(form,16);divider(form);
                examples(sense,entry,meaning);
                groups(sense,ReviewFields.SENSE_GROUPS,ResearchFile.SENSE,ResearchFile.LABELS,entry,meaning);
            }
            groups(entry,ReviewFields.WORD_GROUPS,ResearchFile.WORD,study.wordLabels(),entry,preferred(entry));
        }
        void groups(JSONObject data,String[][] groups,String[] fields,String[] labels,JSONObject entry,String meaning){
            for(String[] group:groups){
                LinearLayout body=vertical();
                for(int i=1;i<group.length;i++){
                    String value=GrammarUses.display(group[i],EntryText.researchValue(group[i],data.optString(group[i])));
                    if(value.isEmpty())continue;
                    String label=labels[Arrays.asList(fields).indexOf(group[i])];
                    if(group[i].equals("breakdown")){ideaParts(body,entry,meaning,value);continue;}
                    if(WordRelations.field(group[i]))relations(body,group[i],value,entry,meaning,false);
                    else if(group[i].equals("references")||group[i].equals("originSource"))source(body,label,value);
                    else entryNote(body,label,value,entry,meaning);
                }
                if(body.getChildCount()>0)section(group[0],body);
            }
        }
        void source(LinearLayout body,String label,String value){
            String host=ReviewFields.sourceHost(value);
            if(host.isEmpty()){researchNote(body,label,value);return;}
            TextView url=link(label+"  ·  "+host,()->openUrl(value));
            url.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);url.setPadding(0,0,0,0);
            url.setContentDescription(label+" "+value);add(body,url);
        }
        void examples(JSONObject sense,JSONObject entry,String meaning){
            LinearLayout body=vertical();int count=0;
            for(String[] keys:ReviewFields.EXAMPLES){
                LinearLayout example=vertical();
                for(int i=0;i<keys.length;i++){
                    String value=ReviewFields.exampleText(sense,keys,i);
                    if(value.isEmpty())continue;
                    if(i==1&&!prefs.getBoolean(study.key("exampleRoman"),true))continue;
                    if(i==3)source(example,"Source",value);
                    else{
                        gap(example,4);
                        add(example,i==1?exampleReadingLine(value,entry):linguistic(value,i==0?Design.SECTION:Design.BODY,ink,entry,meaning));
                    }
                }
                if(example.getChildCount()==0)continue;
                if(count++>0){gap(body,12);divider(body);gap(body,8);}
                add(body,example);
            }
            if(count>0)section(count==1?"Example":"Examples  ·  "+count,body);
        }
        void section(String name,LinearLayout body){
            LinearLayout row=horizontal();row.setMinimumHeight(d(48));
            weight(row,text(name,Design.BODY,ink,true));
            Glyph arrow=new Glyph("next",muted);
            row.addView(arrow,new LinearLayout.LayoutParams(d(18),d(18)));
            arrow.setRotation(90);body.setVisibility(View.GONE);body.setPadding(0,0,0,d(16));
            row.setContentDescription(name+", collapsed");
            touch(row,Color.TRANSPARENT,Design.RADIUS,()->{
                boolean expand=SharedMotion.closed(body);
                SharedMotion.fold(body,arrow,expand);
                row.setContentDescription(name+(expand?", expanded":", collapsed"));
            });
            add(form,row);add(form,body);divider(form);
        }
    }
    private void applyResearch(String snapshot,ResearchBatch.Result result,Set<Integer> selected){
        LinearLayout origin=body;
        io.execute(()->{
            try{
                JSONArray updated=new JSONArray(snapshot);
                List<Integer> created=new ArrayList<>(),revised=new ArrayList<>();
                int originalSize=updated.length();
                for(ResearchFile.Proposal change:result.changes)if(selected.contains(change.index)){
                    JSONObject e=change.after,old=change.before;
                    String next=e.getString("meaning"),first=e.getString("preferredMeaning");
                    e.put("meaning",old.optString("meaning")).put("preferredMeaning",old.optString("preferredMeaning"));
                    recordRevision(e,next,"External research");retainCredits(e,next,false);
                    for(String sense:PersonalLexicon.meanings(next))if(!ResearchFile.senses(old).contains(sense))creditSense(e,sense,"External research");
                    e.put("meaning",next).put("preferredMeaning",first).put("researchStatus","Research received");
                    e.put("dictionarySource",WordSenses.mergeSources(e.optString("dictionarySource"),"External research"));
                    e.remove("meaningReviewStatus");e.remove("meaningReviewEvidence");e.remove("meaningReviewModel");
                    result.remember(change.index,e);
                    if(change.index>=originalSize){
                        created.add(updated.length());
                        updated.put(e.put("addedAt",System.currentTimeMillis()));
                    }else{
                        revised.add(change.index);updated.put(change.index,e);
                    }
                }
                String encoded=updated.toString(),hash=researchHash(encoded);
                runOnUiThread(()->{
                    if(body!=origin||!researchCurrent(snapshot)){toast("Dictionary changed. Review again.");return;}
                    prefs.edit().putString("vocab",encoded).putString(study.key("researchUndo"),snapshot).putString(study.key("researchAfter"),hash).apply();
                    vocab=updated;
                    if(selected.size()==result.changes.size()&&result.issues.isEmpty()&&result.pending.isEmpty())finishDelivery(result.delivery,true);
                    JSONObject event=new JSONObject();
                    try{
                        Set<String> keys=new HashSet<>();
                        for(int index:selected)for(String key:result.retryKeys.getOrDefault(index,Collections.emptyList()))
                            if(key.length()==21)keys.add("L"+key.substring(1));
                        JSONArray history=batchHistory();
                        ResearchInbox.applied(history,keys);
                        prefs.edit().putString(study.key("batchHistory"),history.toString()).apply();
                        event.put("partial",selected.size()<result.changes.size()||!result.issues.isEmpty()||!result.pending.isEmpty());}catch(JSONException ignored){}
                    recordBatch(null,result.delivery.isEmpty()?"Entries imported":"Imported from Google Sheets",selected.size(),event);
                    researchReport(result,created,revised,result.changes.size()-selected.size());
                });
            }catch(Exception ex){runOnUiThread(()->toast("Nothing imported"));}
        });
    }
    private void undoResearch(){
        String previous=prefs.getString(study.key("researchUndo"),null),snapshot=prefs.getString("vocab","[]");
        if(previous==null){toast("No import to undo");return;}
        confirmSheet("Undo last import","Restore the dictionary as it was before the last research import? This works until you change a word or grade a card.","Undo import",()->io.execute(()->{
            try{
                if(!researchHash(snapshot).equals(prefs.getString(study.key("researchAfter"),"")))throw new IOException();
                JSONArray restored=new JSONArray(previous);
                runOnUiThread(()->{
                    if(!researchCurrent(snapshot)){toast("Dictionary changed");return;}
                    vocab=restored;prefs.edit().putString("vocab",previous).remove(study.key("researchUndo")).remove(study.key("researchAfter")).apply();
                    showWords();toast("Research import undone");
                });
            }catch(Exception ex){runOnUiThread(()->toast("Later edits prevent undo"));}
        }));
    }
    private void personalTools(){
        ToolMenu menu=new ToolMenu("Dictionary tools");
        menu.group("Your vocabulary");
        menu.item("folders","Collections",true,this::manageCollections);
        menu.item("files","Find duplicate words",true,this::duplicateHeadwords);
        menu.item("list-checks","Review saved meanings",true,this::bulkMeaningReview);
        menu.item("notebook-pen","Research",true,this::externalResearch);
        menu.group("Lookup and pronunciation");
        menu.item("book","Look up a word",true,()->{dictionaryTab=0;lookupQuery="";showWords();});
        menu.item("hard-drive","Offline dictionaries",true,this::dictionaryManager);
        if(study.thai())menu.item("audio","Thai pronunciation",true,this::thaiDictionaryMenu);
        if(study.thai())menu.item("list-checks","Check pronunciations",true,()->{
            ArrayList<JSONObject> flagged=new ArrayList<>();
            ArrayList<String> names=new ArrayList<>();
            for(int i=0;i<vocab.length();i++){
                JSONObject entry=vocab.optJSONObject(i);
                if(!study.includes(entry))continue;
                String word=entry.optString("word");
                if(!ReadingQuality.invalid(word,entry.optString("pronunciation")))continue;
                flagged.add(entry);names.add(word+"  ·  "+learnerSound(entry));
            }
            if(names.isEmpty())toast("No malformed readings found");
            else sheetMenu("Check saved readings",names.toArray(new String[0]),n->openSaved(flagged.get(n)));
        });
        menu.item("languages","Translation provider",true,()->wordProvider(this::showWords));
        menu.group("Your data");
        menu.item("download","Export dictionary",true,this::exportMenu);
        menu.item("archive","Import and backup",true,this::backupHelp);
        menu.show();
    }

    private ImageView dictionaryArt(){
        ImageView art=new ImageView(this);
        art.setImageResource(R.drawable.dictionary_art);
        art.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        return art;
    }

    private Set<String> memberships(JSONObject entry){
        Set<String> names=new LinkedHashSet<>();
        JSONArray tags=entry==null?null:entry.optJSONArray("wordCollections");
        if(tags!=null)for(int i=0;i<tags.length();i++){
            String name=tags.optString(i,"").trim();
            if(!name.isEmpty()&&name.length()<=60)names.add(name);
        }
        return names;
    }
    private List<String> wordCollections(){
        Set<String> names=new TreeSet<>(prefs.getStringSet(study.key("wordCollections"),Collections.emptySet()));
        for(int i=0;i<vocab.length();i++)if(study.includes(vocab.optJSONObject(i)))names.addAll(memberships(vocab.optJSONObject(i)));
        return new ArrayList<>(names);
    }
    private void createCollection(java.util.function.Consumer<String> done){
        LinearLayout form=studioForm();EditText field=studioField(form,"Collection name","",false);
        formSheet("New collection",form,dlg->{
            String name=field.getText().toString().trim();
            if(name.isEmpty()||name.length()>60){field.setError("Use 1–60 characters");return;}
            Set<String> names=new HashSet<>(wordCollections());
            for(String existing:names)if(existing.equalsIgnoreCase(name)){field.setError("Already exists");return;}
            names.add(name);prefs.edit().putStringSet(study.key("wordCollections"),names).apply();
            dlg.dismiss();done.accept(name);
        });
    }
    private void filterCollections(){
        List<String> options=wordCollections();options.add(0,"All collections");options.add("Create collection");
        sheetMenu("Collections",options.toArray(new String[0]),collectionFilter.isEmpty()?0:options.indexOf(collectionFilter),n->{
            if(n==options.size()-1){createCollection(name->{acknowledge("Collection created");showWords();});return;}
            collectionFilter=n==0?"":options.get(n);showWords();
        });
    }
    private void manageCollections(){
        List<String> names=wordCollections();names.add(0,"Create collection");
        sheetMenu("Vocabulary collections",names.toArray(new String[0]),n->{
            if(n==0){createCollection(name->manageCollections());return;}
            String name=names.get(n);
            actionMenu(name,new String[]{"book","trash-2"},new String[]{"View words","Delete collection"},choice->{
                if(choice==0){clearWordFilters();collectionFilter=name;dictionaryTab=1;showWords();return;}
                confirmSheet("Delete collection?","All words will stay in your dictionary.","Delete",()->{
                    Set<String> keep=new HashSet<>(wordCollections());keep.remove(name);
                    for(int i=0;i<vocab.length();i++){
                        JSONObject entry=vocab.optJSONObject(i);if(!study.includes(entry))continue;Set<String> tags=memberships(entry);
                        if(tags.remove(name))try{entry.put("wordCollections",new JSONArray(tags));}catch(JSONException e){throw new IllegalStateException(e);}
                    }
                    prefs.edit().putStringSet(study.key("wordCollections"),keep).putString("vocab",vocab.toString()).apply();
                    if(collectionFilter.equals(name))collectionFilter="";showWords();
                });
            });
        });
    }
    private CheckBox studyCheck(String label,boolean checked){
        CheckBox check=new CheckBox(this);check.setText(label);check.setTextColor(ink);check.setTextSize(Design.BODY);
        check.setMinHeight(d(48));check.setButtonTintList(ColorStateList.valueOf(accent));check.setChecked(checked);return check;
    }
    private void chooseCollections(Set<String> target,Runnable update){
        Set<String> draft=new LinkedHashSet<>(target);LinearLayout form=studioForm(),options=vertical();
        add(form,options);
        Runnable render=()->{
            options.removeAllViews();
            for(String name:wordCollections()){
                CheckBox box=studyCheck(name,draft.contains(name));add(options,box);
                box.setOnCheckedChangeListener((v,on)->{if(on)draft.add(name);else draft.remove(name);});
            }
        };
        render.run();
        add(form,link("Create collection",()->createCollection(name->{draft.add(name);render.run();})));
        formSheet("Collections",form,dlg->{target.clear();target.addAll(draft);dlg.dismiss();update.run();});
    }
    private class WordOrganisation {
        final Set<String> tags;
        String status;
        WordOrganisation(JSONObject entry){
            tags=memberships(entry);status=entry==null?"Unmarked":entry.optString("researchStatus","Unmarked");
        }
        void addTo(LinearLayout form){
            LinearLayout controls=vertical();add(form,controls);
            Runnable redraw=new Runnable(){public void run(){
                controls.removeAllViews();
                if(status.equals("Needs research")||status.equals("Unmarked")){
                    CheckBox mark=studyCheck("Mark for research",status.equals("Needs research"));
                    mark.setOnCheckedChangeListener((v,on)->status=on?"Needs research":"Unmarked");add(controls,mark);
                }else groupRow(controls,"Research",ResearchProgress.label(status),()->pickOption("Research",new String[]{"Needs research","Researched","Reviewed","Unmarked"},value->{status=ResearchProgress.stored(value);run();}));
                groupRow(controls,"Collections",tags.isEmpty()?"None":String.join(", ",tags),()->chooseCollections(tags,this));
            }};
            redraw.run();
        }
        void apply(JSONObject entry)throws JSONException{
            entry.put("wordCollections",new JSONArray(tags));
            if(!status.equals(entry.optString("researchStatus","Unmarked")))ResearchProgress.mark(entry,status);
            if(status.equals("Unmarked"))entry.remove("researchStatus");else entry.put("researchStatus",status);
        }
    }
    private void changeResearch(JSONObject entry){
        pickOption("Research status",new String[]{"Needs research","Researched","Reviewed","Unmarked"},value->{
            try{ResearchProgress.mark(entry,ResearchProgress.stored(value));if(value.equals("Unmarked"))entry.remove("researchStatus");else entry.put("researchStatus",ResearchProgress.stored(value));
                saveReviews();showWords();}catch(JSONException e){toast("Could not change status");}
        });
    }

    private String activeFilters(){
        List<String> labels=new ArrayList<>();
        if(!wordQuery.trim().isEmpty())labels.add("“"+wordQuery.trim()+"”");
        if(!savedLanguage.isEmpty())labels.add(savedLanguage);
        if(!savedPart.isEmpty())labels.add(savedPart);
        if(!savedBook.isEmpty())labels.add(savedBookLabel());
        if(!dateFrom.isEmpty())labels.add(dateLabel());
        if(!wordFilter.equals("All"))labels.add(wordFilter);
        if(!collectionFilter.isEmpty())labels.add(collectionFilter);
        if(!usageFilter.isEmpty())labels.add(usageFilter);
        if(!entryFilter.isEmpty())labels.add(entryFilter);
        if(!researchFilter.isEmpty())labels.add(ResearchProgress.label(researchFilter));
        return String.join(" · ",labels);
    }
    private void clearWordFilters(){
        dateFrom=dateTo=savedPart=savedLanguage=savedBook=wordQuery=collectionFilter=usageFilter=entryFilter=researchFilter="";
        wordFilter="All";alphabetical=false;
    }
    private static final String[] CARD_STYLES={"Word first","Meaning first","Picture first","Word with picture","Listen first"};
    private int practiceStyle(){return prefs.getInt(study.key("practiceStyle"),0);}
    private boolean cardsOpen;
    private AlphabetStudy alphabet;
    private static final int LETTERS=9;
    private StudyPlan dailyPlan(List<Integer> matches){
        Calendar day=Calendar.getInstance();
        long now=day.getTimeInMillis();
        day.set(Calendar.HOUR_OF_DAY,0);day.set(Calendar.MINUTE,0);day.set(Calendar.SECOND,0);day.set(Calendar.MILLISECOND,0);
        StudyPlan plan=new StudyPlan(reviewLimit());
        for(int i:matches){
            JSONObject entry=vocab.optJSONObject(i);
            plan.add(reviewState(entry),entry.optLong("reviewLast"),day.getTimeInMillis(),now);
        }
        return plan;
    }
    private void studyHome(){
        LinearLayout col=scroll();rememberScroll(col,"study:"+study.id);
        List<Integer> matches=matchingWords();
        int total=matches.size();
        StudyPlan plan=dailyPlan(matches);
        AlphabetStudy lesson=new AlphabetStudy();
        boolean available=!lesson.data.groups.isEmpty();
        boolean filtered=!activeFilters().isEmpty();
        Runnable letters=()->{alphabet=lesson;lesson.home();};
        Runnable cards=()->{cardsOpen=true;showWords(1);};
        LinearLayout today=horizontal(),copy=vertical();
        today.setMinimumHeight(d(62));
        today.setPadding(0,d(6),0,d(6));
        String suggestion;
        Runnable open;
        int value=plan.reviewed,goal=plan.goal();
        if(plan.due>0){
            suggestion="Review "+plan.next()+(plan.next()==1?" word":" words");
            open=()->{cardsOpen=true;reviewSession(false);};
        }else if(filtered&&total==0){
            suggestion="No matches · Change filters";open=this::savedFilters;
        }else if(available){
            Alphabet.Session saved=lesson.data.resume(prefs.getString(lesson.sessionKey(),""));
            Alphabet.Session next=saved!=null?saved:lesson.data.recommend(lesson::score,System.currentTimeMillis(),lesson.order);
            if(next!=null){
                value=next.pos;goal=next.cards.size();
                suggestion=(saved!=null?"Resume ":"Start ")+next.chapter().toLowerCase(Locale.ROOT)+" · "+(goal-value)+" left";
                open=()->{alphabet=lesson;lesson.begin(next);};
            }else{suggestion="Explore the alphabet";open=letters;}
        }else if(total==0){suggestion="Save your first word";open=()->{dictionaryTab=0;lookupQuery="";showWords();};}
        else{suggestion="Caught up · Free practice";open=cards;}
        if(goal>0)today.addView(new StudyViews.Ring(this,line,accent,value,goal),d(40),d(40));
        else today.addView(new Glyph("book",accent),d(28),d(28));
        space(today,14);
        String label=plan.due==0?"Today’s practice":value>=goal?"Daily goal reached · "+value+" reviewed":
            "Today’s review · "+value+" of "+goal;
        add(copy,text(label,Design.LABEL,muted,false));gap(copy,2);
        add(copy,text(suggestion,Design.SECTION,ink,true));weight(today,copy);
        today.addView(new Glyph("next",accent),d(18),d(18));
        touch(today,Color.TRANSPARENT,6,open);add(col,today);gap(col,12);

        Configuration cfg=getResources().getConfiguration();
        boolean stacked=cfg.screenWidthDp<340||cfg.fontScale>1.24f;
        LinearLayout first=stacked?col:new StudyViews.PairRow(this),second=stacked?col:new StudyViews.PairRow(this);
        if(!stacked)add(col,first);
        studyChoice(first,"Flashcards",total==0?"Review words":plan.due==0?"All caught up":plan.due+" due",0,cards);
        if(stacked)gap(col,12);else space(first,12);
        if(available)studyChoice(first,"Alphabet",lesson.pathLabel(),1,letters);
        else studyChoice(first,"Listening","Hear and choose",1,()->new Game(true,true).open());
        gap(col,12);
        if(!stacked)add(col,second);
        studyChoice(second,"Missing word","Read in context",2,()->new Game(true,false).open());
        if(stacked)gap(col,12);else space(second,12);
        studyChoice(second,"Match","Find the pairs",3,()->new Game(false,false).open());
        gap(col,12);
        if(total==0&&!filtered){
            add(col,text("Save words while reading to build your "+study.source+" practice set.",14,muted,false));
            groupRow(col,"Download dictionaries",study.source,this::dictionaryManager);
        }else{
            groupRow(col,"Practice filters",total+(total==1?" word":" words")+(filtered?" · Filtered":""),this::savedFilters);
            if(filtered){
                add(col,text(activeFilters(),Design.LABEL,muted,false));
                add(col,link("Clear filters",()->{clearWordFilters();showWords();}));
            }
        }
    }
    private int successInk(){return 0xff87d9bb;}
    private void studyFeedback(View view,boolean success){
        if(success){
            view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK);
            if(motion()){
                view.setScaleX(.97f);view.setScaleY(.97f);
                view.animate().scaleX(1).scaleY(1).setDuration(165).setInterpolator(SharedMotion.EASE).start();
            }
        }
    }
    private void resultSummary(LinearLayout col,int count,int total,String label){
        LinearLayout block=vertical();block.setGravity(Gravity.CENTER);
        gap(block,20);
        FrameLayout dial=new FrameLayout(this);
        int side=d(Math.min(160,108*getResources().getConfiguration().fontScale));
        dial.addView(new StudyViews.Ring(this,line,successInk(),count,total),side,side);
        TextView score=text(count+" / "+total,Design.WORD,ink,true);score.setGravity(Gravity.CENTER);
        dial.addView(score,new FrameLayout.LayoutParams(-1,-1));
        block.addView(dial,side,side);
        gap(block,16);
        TextView summary=text(label,Design.SECTION,ink,true);summary.setGravity(Gravity.CENTER);add(block,summary);
        gap(block,18);add(col,block);
        block.post(()->{if(block.isAttachedToWindow())studyFeedback(block,true);});
    }
    private void studyChoice(LinearLayout col,String title,String subtitle,int kind,Runnable open){
        LinearLayout tile=vertical();
        boolean compact=col.getOrientation()==LinearLayout.VERTICAL;
        int[] night={0xff213849,0xff43332c,0xff1f3a33,0xff332c48};
        int[] bright={0xff94caef,0xffffc48d,0xff86d5b8,0xffc3adff};
        int tintColor=night[kind],stroke=bright[kind];
        View art=new View(this){
            final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
            final Path path=new Path();
            void box(Canvas c,float x,float y,float w,float h,int color,int opacity){
                p.setStyle(Paint.Style.FILL);p.setColor(color);p.setAlpha(opacity);
                c.drawRoundRect(x,y,x+w,y+h,4,4,p);
            }
            void line(Canvas c,float x,float y,float x2,float y2,int opacity){
                p.setColor(stroke);p.setAlpha(opacity);p.setStrokeWidth(2);p.setStrokeCap(Paint.Cap.ROUND);
                c.drawLine(x,y,x2,y2,p);
            }
            @Override protected void onDraw(Canvas c){
                float scale=Math.min(getWidth()/124f,getHeight()/92f);
                c.translate(getWidth()/2f,getHeight()/2f);c.scale(scale,scale);
                p.setColor(stroke);p.setAlpha(14);c.drawCircle(0,1,38,p);
                if(kind==0){
                    c.rotate(-16);box(c,-33,-22,52,40,stroke,85);
                    c.rotate(23);box(c,-24,-19,54,42,stroke,255);
                    box(c,-22,-17,50,38,tintColor,255);
                    line(c,-12,-5,17,-5,235);line(c,-12,2,11,2,150);line(c,-12,9,4,9,110);
                }else if(kind==1){
                    if(title.equals("Listening")){
                        for(int i=-4;i<=4;i++){
                            float h=5+18*Math.abs((float)Math.cos(i*1.2))*(5-Math.abs(i))/5;
                            box(c,i*7-2,-h,4,2*h,stroke,220);
                        }
                    }else{
                        line(c,-34,17,34,17,90);line(c,-34,-14,34,-14,55);
                        p.setTextSize(46);p.setTextAlign(Paint.Align.CENTER);p.setAlpha(255);
                        c.drawText(study.thai()?"ก":study.from.equals("si")?"ක":"ā",0,14,p);
                    }
                }else if(kind==2){
                    box(c,-33,-23,66,46,stroke,30);
                    line(c,-24,-12,6,-12,200);line(c,12,-12,24,-12,155);
                    line(c,-24,0,-15,0,180);line(c,13,0,24,0,180);
                    box(c,-10,-4,18,8,stroke,235);
                    line(c,-24,12,-2,12,140);line(c,4,12,18,12,115);
                }else{
                    for(int i=-1;i<=1;i+=2){
                        path.reset();path.moveTo(-18,14*i);path.cubicTo(6,14*i,-6,-14*i,18,-14*i);
                        p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(2);p.setColor(stroke);p.setAlpha(i<0?220:95);c.drawPath(path,p);
                        box(c,-35,14*i-7,18,14,stroke,i<0?235:120);
                        box(c,17,-14*i-7,18,14,stroke,i<0?235:120);
                    }
                }
            }
        };
        boolean landscape=getResources().getConfiguration().screenHeightDp<450;
        tile.setGravity(Gravity.CENTER_VERTICAL);
        if(landscape){
            tile.setOrientation(LinearLayout.HORIZONTAL);
            tile.addView(art,d(64),d(64));
        }else tile.addView(art,-1,d(compact?70:getResources().getConfiguration().screenHeightDp<730?76:90));
        LinearLayout captions=landscape?vertical():tile;
        TextView label=text(title,16,ink,true),detail=text(subtitle,13,muted,false);
        for(TextView t:new TextView[]{label,detail}){t.setGravity(Gravity.CENTER);t.setPadding(d(5),0,d(5),0);add(captions,t);gap(captions,4);}
        if(landscape)weight(tile,captions);else gap(tile,10);
        GradientDrawable wash=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{tintColor,paper});
        wash.setCornerRadius(d(6));wash.setStroke(1,line);
        tile.setBackground(new RippleDrawable(ColorStateList.valueOf(0x24ffffff),wash,shape(Color.WHITE,6)));
        tile.setOnClickListener(v->open.run());tile.setFocusable(true);tile.setContentDescription(title+", "+subtitle);
        if(compact)add(col,tile);
        else weight(col,tile);
    }

    private Practice.Round playing;
    private final class Game {
        final Practice.Round round;
        final boolean gaps,listen;
        LinearLayout form;
        TextView status,step;
        ProgressBar progress;
        ScrollView viewport;
        final Map<Practice.Item,TextView> left=new HashMap<>();
        Game(boolean gaps,boolean listen){this(new Practice.Round(study.id,gaps,listen));}
        Game(Practice.Round round){
            this.round=round;gaps=round.gaps;listen=round.listen;
        }
        void open(){
            List<Integer> indices=matchingWords();Collections.shuffle(indices);
            for(int i:indices){
                JSONObject entry=vocab.optJSONObject(i);
                String word=entry.optString("word").trim();
                for(String gloss:ResearchFile.senses(entry)){
                    if(!usageFilter.isEmpty()&&!usageSense(entry).equals(gloss))continue;
                    JSONObject detail=ResearchFile.detail(entry,gloss);
                    String meaning=glossLabel(entry,gloss);
                    if(word.isEmpty()||meaning.trim().isEmpty())continue;
                    if(listen||!gaps){
                        round.add(new Practice.Item(word,meaning,word,meaning,"",false));continue;
                    }
                    Practice.Item item=null;
                    for(int n=1;n<=3;n++){
                        String line=detail.optString(n==1?"example":"example"+n),translation=detail.optString(n==1?"exampleTranslation":"translation"+n);
                        item=new Practice.Item(word,meaning,line,translation,detail.optString(n==1?"exampleReading":"reading"+n),
                            study.thai()||study.from.equals("zh")||study.from.equals("ja"));
                        if(!item.question.isEmpty()&&!translation.isEmpty())break;
                    }
                    round.add(item);
                }
                if(round.pool.size()>500)break;
            }
            round.start(false);render();
        }
        void render(){
            playing=round;base(6);
            LinearLayout header=horizontal();header.setPadding(d(8),d(6),d(20),d(6));
            header.addView(iconButton("back","Back to Study",MainActivity.this::showWords));
            weight(header,text(listen?"Listening":gaps?"Missing word":"Match",Design.SECTION,ink,true));
            step=text("",Design.LABEL,muted,false);header.addView(step);add(body,header);
            progress=new ProgressBar(MainActivity.this,null,android.R.attr.progressBarStyleHorizontal);
            progress.setProgressTintList(ColorStateList.valueOf(accent));progress.setProgressBackgroundTintList(ColorStateList.valueOf(line));
            progress.setPadding(0,0,0,0);progress.setMax(Math.max(1,round.questions.size()));
            body.addView(progress,-1,d(3));
            viewport=new ScrollView(MainActivity.this);
            form=scroll(viewport);viewport.setFillViewport(true);
            if(round.questions.isEmpty()){
                gap(form,20);
                add(form,sectionTitle("A few more words needed"));gap(form,8);
                add(form,text(gaps&&!listen?"Choose words with translated examples and at least one other answer to choose from.":"Choose at least two words with different meanings.",16,muted,false));
                add(form,link("Practice filters",()->{showWords();savedFilters();}));return;
            }
            showStep();
            if(round.position==round.questions.size())finish();
            else if(!gaps)match();
            else if(round.revealed)answer();
            else question();
        }
        void showStep(){
            int done=round.position+(round.revealed?1:0);
            step.setText(getString(R.string.study_progress,gaps?Math.min(round.position+1,round.questions.size()):done,round.questions.size()));
            progress.setProgress(Math.min(done,round.questions.size()),motion());
        }
        void clear(){
            form.removeAllViews();form.setGravity(Gravity.CENTER_VERTICAL);viewport.scrollTo(0,0);gap(form,12);
            enter(form,6,false,160);
        }
        void finish(){
            clear();showStep();
            int total=round.questions.size(),errors=round.missed.size();
            resultSummary(form,total-errors,total,errors==0?"All correct on the first try":"Correct on the first try");
            if(errors>0){
                for(Practice.Item item:round.questions)if(round.missed.contains(item)){
                    divider(form);gap(form,10);
                    LinearLayout row=horizontal();weight(row,text(item.word,18,ink,false));space(row,10);
                    weight(row,text(item.meaning,14,muted,false));add(form,row);gap(form,10);
                }
                gap(form,12);
            }
            boolean retry=errors>0;
            if(retry)add(form,action("Practise missed words",true,()->{round.start(true);render();}));
            add(form,action("Play again",!retry,()->{round.start(false);render();}));
            add(form,link("Back to Study",MainActivity.this::showWords));
        }
        TextView button(String label){
            TextView b=text(label,16,ink,false);b.setGravity(Gravity.CENTER);b.setMinHeight(d(68));
            b.setPadding(d(10),d(10),d(10),d(10));return b;
        }
        void feedback(TextView tile,boolean success){
            int color=success?successInk():0xffffb49a;
            tile.setTextColor(color);
            GradientDrawable face=shape(androidx.core.graphics.ColorUtils.setAlphaComponent(color,32),6);
            face.setStroke(d(1),color);tile.setBackground(face);
            studyFeedback(tile,success);
        }
        void question(){
            clear();showStep();
            Practice.Item item=round.questions.get(round.position);
            add(form,sectionTitle(listen?"Listen and choose the meaning":"Which word fits?"));gap(form,18);
            if(listen){
                TextView play=action("Listen",false,()->speak(item.word,study.source));add(form,play);
            }else{
                TextView sentence=text(item.question,22,ink,false);sentence.setLineSpacing(d(4),1);
                add(form,sentence);gap(form,10);add(form,text(item.translation,15,muted,false));
            }
            status=text("",14,muted,false);status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            status.setMinHeight(d(36));status.setGravity(Gravity.CENTER_VERTICAL);add(form,status);
            for(Practice.Item option:round.options){
                TextView b=button(listen?option.meaning:option.word);add(form,b);gap(form,10);
                touch(b,paper,6,()->{
                    if(!b.isAttachedToWindow())return;
                    if(round.answer(option)){studyFeedback(b,true);answer();}
                    else{reject(b,option);status.setText(R.string.study_try_again);}
                });
                if(round.rejected.contains(option))reject(b,option);
            }
        }
        void reject(TextView tile,Practice.Item option){
            tile.setText(getString(R.string.study_wrong_word,option.word,option.meaning));tile.setEnabled(false);feedback(tile,false);
        }
        void answer(){
            clear();showStep();Practice.Item item=round.questions.get(round.position);
            String result=round.rejected.isEmpty()?"Correct":"You found it";
            add(form,text("✓  "+result,16,successInk(),true));form.announceForAccessibility(result);gap(form,16);
            LinearLayout row=horizontal();
            TextView example=text("",21,ink,false);example.setText(emphasis(item.line,item.word,"",""));weight(row,example);
            row.addView(iconButton("audio","Listen",()->speak(item.line,study.source)));add(form,row);
            if(!item.reading.isEmpty()&&prefs.getBoolean(study.key("exampleRoman"),true))
                add(form,text(LearnerReading.display(item.line,item.reading),14,muted,false));
            gap(form,8);if(!listen)add(form,text(item.translation,16,ink,false));
            gap(form,18);add(form,text(item.word+"  ·  "+item.meaning,16,accent,true));gap(form,24);
            add(form,action(round.position+1==round.questions.size()?"Finish":"Next",true,()->{
                round.revealed=false;
                if(++round.position==round.questions.size())finish();
                else{round.pickOptions();question();}
            }));
        }
        void match(){
            left.clear();gap(form,14);
            status=text(round.chosen==null?"Choose a word, then its meaning.":getString(R.string.study_choose_meaning,round.chosen.word),15,ink,false);
            status.setMinHeight(d(48));status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
            add(form,status);
            LinearLayout labels=horizontal();
            weight(labels,eyebrow(study.source));space(labels,10);weight(labels,eyebrow(study.target));
            add(form,labels);gap(form,10);
            for(int i=0;i<round.questions.size();i++){
                Practice.Item a=round.questions.get(i),b=round.options.get(i);
                LinearLayout row=new StudyViews.PairRow(MainActivity.this);
                TextView word=button(a.word),meaning=button(b.meaning);
                word.setTextSize(19);left.put(a,word);
                for(TextView tile:new TextView[]{word,meaning}){
                    if(tile==meaning)space(row,10);
                    weight(row,tile);
                }
                add(form,row);gap(form,10);
                touch(word,paper,6,()->{
                    if(round.chosen!=null){
                        TextView old=left.get(round.chosen);
                        old.setTextColor(ink);old.setSelected(false);old.setBackground(buttonFace(paper));
                    }
                    round.chosen=a;pick(word);status.setText(getString(R.string.study_choose_meaning,a.word));
                });
                touch(meaning,paper,6,()->{
                    if(round.chosen==null){status.setText(R.string.study_choose_word);return;}
                    if(!round.pair(b)){
                        status.setText(getString(R.string.study_other_meaning,round.chosen.word));
                        feedback(meaning,false);
                        meaning.postDelayed(()->{if(meaning.isAttachedToWindow()&&meaning.isEnabled()){
                            meaning.setBackground(buttonFace(paper));meaning.setTextColor(ink);
                        }},480);
                        return;
                    }
                    matched(left.get(b));matched(meaning);showStep();
                    status.setText(getString(R.string.study_pair,b.word,b.meaning));
                    if(round.position==round.questions.size())finish();
                });
                if(round.matched.contains(a))matched(word);
                if(round.matched.contains(b))matched(meaning);
                if(round.chosen==a)pick(word);
            }
        }
        RippleDrawable buttonFace(int color){
            return new RippleDrawable(ColorStateList.valueOf(0x24ffffff),shape(color,6),shape(Color.WHITE,6));
        }
        void pick(TextView tile){
            tile.setBackground(buttonFace(tint));tile.setTextColor(accent);tile.setSelected(true);
        }
        void matched(TextView tile){
            tile.setSelected(false);tile.setEnabled(false);tile.setText(getString(R.string.study_matched,tile.getText()));feedback(tile,true);
        }
    }

    private final class AlphabetStudy {
        int script=study.from.equals("pi")?prefs.getInt("alphabet:pi:script",0):0;
        final String key="alphabet:"+study.from+":"+script+":";
        final Alphabet data=new Alphabet(study.from,script);
        final String[] modes={"Learn","Listen","Recognise","Review","Learn all"};
        final String[] orders={"Recommended","Alphabet order","Shuffle"};
        int mode,order=prefs.getInt(key+"order",0),pos;
        String chapter="",pageName="home",selected="",speech="";
        List<Alphabet.Card> deck=new ArrayList<>(),choices;
        boolean revealed,missed,practice;
        final Set<String> mistakes=new HashSet<>();
        void replay(boolean errors,boolean shuffle){
            List<Alphabet.Card> repeat=new ArrayList<>(deck);
            if(errors)repeat.removeIf(c->!mistakes.contains(c.id()));
            if(shuffle)Collections.shuffle(repeat);
            begin(new Alphabet.Session(repeat,errors&&mode==4?3:mode,0,0),true);
        }
        int correct;
        ToneRibbon graph;
        android.animation.ValueAnimator sweep;
        final Map<String,ReviewSchedule.State> scores=new HashMap<>();
        ReviewSchedule.State score(Alphabet.Card c){
            return scores.computeIfAbsent(c.id(),id->{
                String[] p=prefs.getString(key+id,"0,0,0,0").split(",");
                try{return new ReviewSchedule.State(Integer.parseInt(p[0]),Integer.parseInt(p[1]),Integer.parseInt(p[2]),Long.parseLong(p[3]));}
                catch(RuntimeException bad){return new ReviewSchedule.State(0,0,0,0);}
            });
        }
        String progress(List<Alphabet.Card> cards){
            int count=0;
            for(Alphabet.Card c:cards)if(score(c).interval>0)count++;
            return count+" of "+cards.size()+" learned";
        }
        void stop(){
            if(sweep!=null)sweep.cancel();
            if(!speech.isEmpty()&&tts!=null)tts.stop();
            speech="";
        }
        void back(){
            if(pageName.equals("home")){alphabet=null;showWords();}
            else if(pageName.equals("reference"))chart();
            else home();
        }
        LinearLayout page(String name,String title){
            stop();graph=null;pageName=name;base(LETTERS);
            lessonScroll=new ScrollView(MainActivity.this);
            LinearLayout col=scroll(lessonScroll);topTitle(col,title,name.equals("home")?"Study":name.equals("reference")?"Alphabet chart":"Alphabet",this::back);
            return col;
        }
        String pathLabel(){
            Alphabet.Session last=data.resume(prefs.getString(sessionKey(),""));
            if(last!=null)return "Resume "+last.chapter().toLowerCase(Locale.ROOT);
            Alphabet.Session next=data.recommend(this::score,System.currentTimeMillis(),order);
            return next==null?"All caught up":next.chapter();
        }
        String sessionKey(){return key+"lesson";}
        String activeSet(){return mode==4?key+"all":sessionKey();}
        int homeOffset,chartOffset;
        ScrollView lessonScroll;
        void keepPosition(){
            if(lessonScroll==null)return;
            if(pageName.equals("home"))homeOffset=lessonScroll.getScrollY();
            if(pageName.equals("chart"))chartOffset=lessonScroll.getScrollY();
        }
        void resumeAt(int y){
            ScrollView target=lessonScroll;
            if(y>0)target.post(()->target.scrollTo(0,y));
        }
        void home(){
            LinearLayout col=page("home",study.source+" alphabet");
            if(study.from.equals("pi")){
                groupRow(col,"Script",Alphabet.SCRIPTS[script],()->sheetMenu("Pāli script",Alphabet.SCRIPTS,script,i->{
                    prefs.edit().putInt("alphabet:pi:script",i).apply();alphabet=new AlphabetStudy();alphabet.home();
                }));
            }
            Alphabet.Session saved=data.resume(prefs.getString(sessionKey(),""));
            Alphabet.Session lesson=saved!=null?saved:data.recommend(this::score,System.currentTimeMillis(),order);
            if(lesson!=null)recommendation(col,lesson,saved!=null);
            else{
                groupTitle(col,"All caught up");
                add(col,text("Choose a lesson below for more practice.",14,muted,false));
            }
            Alphabet.Session entire=data.resume(prefs.getString(key+"all",""));
            gap(col,8);
            LinearLayout full=horizontal(),copy=vertical();full.setMinimumHeight(d(64));
            full.addView(new Glyph("book",accent),d(21),d(21));space(full,14);
            add(copy,text("Learn all",16,ink,true));gap(copy,2);
            String detail=entire==null?"All lessons in one session":
                "Resume at "+(entire.pos+1)+" of "+entire.cards.size();
            add(copy,text(detail,13,muted,false));weight(full,copy);
            full.addView(new Glyph("next",muted),d(17),d(17));
            touch(full,Color.TRANSPARENT,6,()->begin(entire==null?data.entire(order):entire));
            add(col,full);divider(col);
            LinearLayout tools=horizontal();
            weight(tools,link("Alphabet chart",this::chart));space(tools,5);
            weight(tools,link("More practice",this::practiceMenu));add(col,tools);
            divider(col);
            toolRow(col,"pencil","Handwriting",true,this::handwriting);
            toolRow(col,"audio","Listen and choose",true,()->choosePractice(1));
            toolRow(col,"list-checks","Letter progress",true,this::mastery);
            if(data.code.equals("si"))groupRow(col,"Reading Sinhala","Sounds and signs",this::sinhalaGuide);
            gap(col,18);
            LinearLayout head=horizontal();weight(head,text("Lessons",16,ink,true));
            head.addView(link("Order · "+orders[order],()->sheetMenu("Letter order",orders,order,i->{
                order=i;prefs.edit().putInt(key+"order",i).apply();home();
            })));
            add(col,head);
            int n=0;
            for(String g:data.groups.keySet()){
                List<Alphabet.Card> list=data.groups.get(g);
                int count=0;
                for(Alphabet.Card c:list)if(score(c).interval>0)count++;
                divider(col);
                LinearLayout row=horizontal(),name=vertical();
                row.setMinimumHeight(d(68));row.setPadding(0,d(10),0,d(10));
                TextView number=text(String.format(Locale.ROOT,"%02d",++n),13,muted,false);
                if(count==list.size())row.addView(new Glyph("check",accent),d(22),d(20));
                else row.addView(number,d(22),-2);
                space(row,12);add(name,text(g,16,ink,false));gap(name,3);
                String label=count==0?list.size()+" forms":progress(list);
                if(g.equals("Consonants")||g.equals("Vowels"))label=count==0?list.size()+" letters":label;
                add(name,text(label,13,muted,false));weight(row,name);
                String sample=display(list.get(0));
                if(sample.length()<=3&&getResources().getConfiguration().fontScale<=1.4f){
                    space(row,8);row.addView(text(sample,22,muted,false));
                }
                space(row,10);row.addView(new Glyph("next",muted),d(16),d(16));
                touch(row,Color.TRANSPARENT,6,()->{
                    if(saved!=null&&saved.mode==0&&saved.chapter().equals(g))begin(saved);
                    else start(g,0);
                });
                add(col,row);
            }
            divider(col);gap(col,12);
            groupRow(col,"From your reading","Familiar letters",this::reading);
            resumeAt(homeOffset);
        }
        void sinhalaGuide(){
            LinearLayout form=studioForm();
            String[][] lines={
                {"Short and long vowels","අ  a     ආ  ā       ·       ඇ  æ     ඈ  ǣ","A line over a Latin vowel means you hold it longer."},
                {"The built-in vowel","ක  ka      ·      කා  kā      ·      ක්  k","A consonant includes a vowel. A sign can change it or remove it. The spoken vowel can vary."},
                {"Reading the whole syllable","කෙ  ke      ·      කේ  kē      ·      කො  ko","Read the consonant first, even when part of the vowel is written to its left."},
                {"Tongue position","ත  ta      ·      ට  ṭa","For ත the tongue touches the teeth. For ට it curls farther back."},
                {"Joined letters","ක  +  ්  +  ර     →     ක්‍ර  kra","Look for the smaller shape of the second consonant."}
            };
            for(String[] line:lines){
                groupTitle(form,line[0]);add(form,text(line[1],18,accent,false));gap(form,6);
                add(form,text(line[2],14,muted,false));gap(form,18);
            }
            formSheet("Reading Sinhala",form,"Done",Dialog::dismiss);
        }
        void handwriting(){
            LinearLayout form=studioForm();
            Map<String,Alphabet.Card> cards=new LinkedHashMap<>();
            for(Alphabet.Card c:data.all())if(LetterGuides.strokes(c.glyph).length>0)cards.putIfAbsent(c.glyph,c);
            if(!cards.isEmpty()){
                add(form,text("Choose a letter to watch the pen move, then trace it yourself.",14,muted,false));gap(form,12);
                letterGrid(form,new ArrayList<>(cards.values()));
                gap(form,12);divider(form);gap(form,12);
            }
            add(form,sectionTitle("Trace any form"));gap(form,6);
            add(form,text("Open a form in the alphabet chart and tap Trace. Your handwriting stays on the pad until you close it.",14,muted,false));
            formSheet("Handwriting",form,"Alphabet chart",d->{d.dismiss();chart();});
        }
        void letterGrid(LinearLayout form,List<Alphabet.Card> cards){
            Configuration cfg=getResources().getConfiguration();
            int columns=Math.max(1,Math.min(6,(int)((cfg.screenWidthDp-40)/(52*Math.max(1,cfg.fontScale)))));
            int index=0;
            while(index<cards.size()){
                LinearLayout row=horizontal();
                for(int i=0;i<columns;i++){
                    if(index==cards.size()){weight(row,new View(MainActivity.this));continue;}
                    Alphabet.Card c=cards.get(index++);
                    TextView item=text(c.glyph,26,ink,false);item.setGravity(Gravity.CENTER);item.setMinHeight(d(60));
                    touch(item,Color.TRANSPARENT,6,()->trace(c));weight(row,item);
                }
                add(form,row);divider(form);
            }
        }
        void trace(Alphabet.Card c){
            stop();
            LinearLayout form=studioForm();
            String glyph=display(c);
            LinearLayout caption=horizontal();
            caption.addView(text(glyph,28,ink,false));space(caption,14);
            weight(caption,text(c.answer,18,accent,false));
            if(c.audible())caption.addView(iconButton("audio","Listen to "+glyph,()->play(c)));
            add(form,caption);gap(form,12);
            WritingPad pad=new WritingPad(MainActivity.this,glyph,type().ui(glyph,false),accent,line,muted);
            int area=getResources().getConfiguration().screenHeightDp;
            pad.setBackground(shape(bg,6));
            form.addView(pad,-1,d(Math.max(148,Math.min(300,area*0.36f))));
            LinearLayout controls=horizontal();
            boolean demo=pad.guided()&&motion();
            if(demo)weight(controls,link("Replay",pad::replay));
            weight(controls,link("Undo",pad::undo));weight(controls,link("Clear",pad::clear));add(form,controls);
            add(form,text(demo?"Follow the moving dot. Touch the guide to trace it.":"Trace the faint shape with your finger.",14,muted,false));
            Dialog sheet=formSheet("Trace",form,"Done",Dialog::dismiss);
            sheet.setOnDismissListener(d->stop());
            if(demo)pad.postDelayed(()->{if(pad.isAttachedToWindow()&&sheet.isShowing())pad.demoIfEmpty();},300);
        }
        void compare(Alphabet.Card card,List<Alphabet.Card> related){
            LinearLayout form=studioForm();
            List<Alphabet.Card> set=new ArrayList<>();set.add(card);set.addAll(related);
            if(data.code.equals("pi"))add(form,text("Audio uses a Sinhala approximation.",13,muted,false));
            for(Alphabet.Card c:set){
                LinearLayout row=horizontal(),caption=vertical();
                TextView symbol=text(display(c),32,ink,false);symbol.setGravity(Gravity.CENTER);
                row.addView(symbol,d(80),-2);space(row,8);
                add(caption,text(c.answer,17,accent,true));
                if(!c.syllable.isEmpty())add(caption,text(c.syllable,14,muted,false));
                if(!c.example.isEmpty()&&!c.example.equals(c.answer))add(caption,text(c.example,13,muted,false));
                weight(row,caption);
                if(c.audible())row.addView(iconButton("audio","Hear "+display(c),()->play(c)));
                row.setMinimumHeight(d(76));add(form,row);divider(form);
            }
            gap(form,12);add(form,text("Compare the shapes and listen for differences. Some letters share a sound.",14,muted,false));
            formSheet("Similar forms",form,"Done",Dialog::dismiss).setOnDismissListener(d->stop());
        }
        void mastery(){
            keepPosition();
            LinearLayout col=page("mastery","Letter progress");
            List<Alphabet.Card> all=data.all();
            int known=0;
            for(Alphabet.Card c:all)if(score(c).interval>0)known++;
            LinearLayout head=horizontal();
            head.addView(new StudyViews.Ring(MainActivity.this,line,successInk(),known,all.size()),d(54),d(54));
            space(head,16);weight(head,text(progress(all),19,ink,false));add(col,head);gap(col,16);
            add(col,text("Each bar shows the forms you’ve learned, those you’re practising and those you haven’t tried yet.",14,muted,false));gap(col,16);
            for(Map.Entry<String,List<Alphabet.Card>> group:data.groups.entrySet()){
                List<Alphabet.Card> cards=group.getValue();
                int learned=0,learning=0;
                for(Alphabet.Card c:cards){
                    if(score(c).interval>0)learned++;
                    else if(score(c).reviews>0)learning++;
                }
                int fresh=cards.size()-learned-learning;
                LinearLayout row=vertical();row.setPadding(0,d(12),0,d(12));
                LinearLayout title=horizontal();weight(title,sectionTitle(group.getKey()));
                title.addView(new Glyph("next",muted),d(17),d(17));add(row,title);gap(row,10);
                LinearLayout bar=horizontal();
                int[] sizes={learned,learning,fresh},colors={successInk(),accent,line};
                for(int j=0;j<sizes.length;j++)if(sizes[j]>0){
                    View band=new View(MainActivity.this);band.setBackgroundColor(colors[j]);
                    bar.addView(band,new LinearLayout.LayoutParams(0,d(5),sizes[j]));
                }
                add(row,bar);gap(row,8);
                add(row,text(learned+" learned · "+learning+" practising · "+fresh+" new",13,muted,false));
                touch(row,Color.TRANSPARENT,6,()->{
                    Alphabet.Session saved=data.resume(prefs.getString(sessionKey(),""));
                    if(saved!=null&&saved.mode==0&&saved.chapter().equals(group.getKey()))begin(saved);
                    else start(group.getKey(),0);
                });add(col,row);
            }
        }
        void practiceMenu(){
            ToolMenu menu=new ToolMenu("More practice");
            int due=0;long now=System.currentTimeMillis();
            for(Alphabet.Card c:data.all())if(score(c).reviews>0&&score(c).due<=now)due++;
            menu.item("history",due==0?"Review · up to date":"Review · "+due+" due",false,()->start("",3));
            menu.item("book","Free practice · no scores",true,()->{
                List<String> sections=new ArrayList<>(data.groups.keySet());
                sheetMenu("Practise a lesson",sections.toArray(new String[0]),i->{
                    List<Alphabet.Card> cards=new ArrayList<>(data.groups.get(sections.get(i)));
                    begin(new Alphabet.Session(cards,0,0,0),true);
                });
            });
            menu.item("list-checks","Match a letter to its sound",true,()->choosePractice(2));
            menu.item("book","From your reading",true,this::reading);menu.show();
        }
        void choosePractice(int kind){
            ArrayList<String> names=new ArrayList<>();
            for(String g:data.groups.keySet()){
                if(kind==1){
                    Set<String> audio=new HashSet<>();
                    for(Alphabet.Card c:data.groups.get(g))if(c.audible())audio.add(c.voice);
                    if(audio.size()<2)continue;
                }
                names.add(g);
            }
            sheetMenu(kind==1?"Listening practice":"Recognition practice",names.toArray(new String[0]),i->start(names.get(i),kind));
        }
        void recommendation(LinearLayout col,Alphabet.Session lesson,boolean resume){
            int n=lesson.cards.size()-lesson.pos;
            boolean review=lesson.mode==3;
            String title=lesson.chapter();
            boolean first=!resume;
            if(first)for(Alphabet.Card c:data.all())if(score(c).reviews!=0){first=false;break;}
            add(col,text(resume?"Pick up where you left off":first?"Start here":"Up next",13,accent,true));
            gap(col,5);
            add(col,text(title,22,ink,false));gap(col,12);
            LinearLayout preview=horizontal();
            GradientDrawable wash=new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xff262126,0xff43342e});
            wash.setCornerRadius(d(6));preview.setBackground(wash);
            preview.setGravity(Gravity.CENTER);preview.setMinimumHeight(d(96));
            int shown=Math.min(n,getResources().getConfiguration().fontScale>1.35?3:5);
            for(int i=0;i<shown;i++)if(display(lesson.cards.get(lesson.pos+i)).length()>3){shown=1;break;}
            if(lesson.mode==1){
                preview.addView(new Glyph("audio",accent),d(38),d(38));
            }else for(int i=0;i<shown;i++){
                String glyph=display(lesson.cards.get(lesson.pos+i));
                TextView symbol=text(glyph,Math.min(shown==1?42:29,Math.max(16,190/(glyph.length()*shown))),
                    0xfff6ceab,false);
                symbol.setGravity(Gravity.CENTER);weight(preview,symbol);
            }
            preview.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            preview.setOnClickListener(v->begin(lesson));add(col,preview);gap(col,14);
            String description=resume?modes[lesson.mode]+"  ·  "+n+" left in this set":
                review?"These are ready to review.":"Try to recall each "+(title.equals("Consonant classes")?"class":title.equals("Consonants")?"sound":"reading")+", then reveal the answer.";
            add(col,text(description,14,muted,false));gap(col,14);
            String label=resume?"Resume lesson":review?"Review "+n:first?"Start with "+n+" letters":"Start next set";
            add(col,action(label,true,()->begin(lesson)));
        }
        void begin(Alphabet.Session lesson){
            begin(lesson,false);
        }
        void begin(Alphabet.Session lesson,boolean repeat){
            keepPosition();
            homeOffset=0;deck=lesson.cards;mode=lesson.mode;chapter=lesson.chapter();pos=lesson.pos;correct=lesson.correct;
            boolean resume=!repeat&&lesson.encode().equals(prefs.getString(activeSet(),""));
            practice=repeat||resume&&prefs.getBoolean(activeSet()+":practice",false);
            mistakes.clear();
            if(resume)mistakes.addAll(prefs.getStringSet(activeSet()+":miss",Collections.emptySet()));
            next();
        }
        void finished(){
            LinearLayout col=page("end",mode==4?"Alphabet complete":"Set complete");
            homeOffset=0;
            resultSummary(col,correct,deck.size(),"Recalled on the first try");
            gap(col,8);center(col,modes[mode]+"  ·  "+chapter,14,muted);
            gap(col,24);add(col,action("Repeat lesson",true,()->replay(false,false)));
            if(!mistakes.isEmpty())add(col,link("Practise missed letters · "+mistakes.size(),()->replay(true,false)));
            if(deck.size()>1)add(col,link("Shuffle and repeat",()->replay(false,true)));
            gap(col,8);divider(col);
            Alphabet.Session next=data.recommend(this::score,System.currentTimeMillis(),order);
            if(!practice&&next!=null)add(col,link("Continue · "+next.chapter(),()->begin(next)));
            add(col,link("All lessons",this::home));
        }
        void save(Bundle out){
            keepPosition();out.putInt("lessonOffset",homeOffset);out.putInt("chartOffset",chartOffset);
            out.putString("lettersKey",key);out.putString("lettersPage",pageName);out.putString("lettersChapter",chapter);
            out.putInt("lettersMode",mode);out.putInt("lettersPos",pos);out.putInt("lettersCorrect",correct);
            out.putStringArrayList("letterErrors",new ArrayList<>(mistakes));out.putBoolean("letterPractice",practice);
            out.putBoolean("lettersShown",revealed);out.putBoolean("lettersMiss",missed);out.putString("lettersSelected",selected);
            ArrayList<String> ids=new ArrayList<>();for(Alphabet.Card c:deck)ids.add(c.id());
            out.putStringArrayList("lettersDeck",ids);
            ArrayList<String> options=new ArrayList<>();if(choices!=null)for(Alphabet.Card c:choices)options.add(c.id());
            out.putStringArrayList("lettersChoices",options);
        }
        void restore(Bundle b){
            if(!key.equals(b.getString("lettersKey"))){home();return;}
            homeOffset=b.getInt("lessonOffset");chartOffset=b.getInt("chartOffset");
            mode=b.getInt("lettersMode");pos=b.getInt("lettersPos");correct=b.getInt("lettersCorrect");
            chapter=b.getString("lettersChapter","");selected=b.getString("lettersSelected","");
            practice=b.getBoolean("letterPractice");
            if(b.containsKey("letterErrors"))mistakes.addAll(b.getStringArrayList("letterErrors"));
            revealed=b.getBoolean("lettersShown");missed=b.getBoolean("lettersMiss");
            Map<String,Alphabet.Card> byId=new HashMap<>();
            for(Alphabet.Card c:data.all())byId.put(c.id(),c);
            choices=new ArrayList<>();
            for(String id:b.getStringArrayList("lettersDeck"))if(byId.containsKey(id))deck.add(byId.get(id));
            for(String id:b.getStringArrayList("lettersChoices"))if(byId.containsKey(id))choices.add(byId.get(id));
            String page=b.getString("lettersPage","");
            if(page.equals("chart"))chart();
            else if(page.equals("reference")&&pos<deck.size())reference();
            else if(page.equals("card")&&pos<deck.size())card();
            else if(page.equals("mastery"))mastery();
            else if(page.equals("reading"))reading();
            else if(page.equals("end"))finished();
            else home();
        }
        void reading(){
            keepPosition();LinearLayout col=page("reading","From your reading");
            StringBuilder learnt=new StringBuilder();
            for(Alphabet.Card c:data.all())if(score(c).interval>0)learnt.append(c.glyph);
            TextView hint=text("Looking for familiar letters…",Design.BODY,muted,false);add(col,hint);
            StudyProfile profile=study;
            List<Book> sources=new ArrayList<>(books);String known=learnt.toString();
            Set<String> personal=new LinkedHashSet<>();
            for(int i=0;i<vocab.length();i++){
                JSONObject item=vocab.optJSONObject(i);
                if(profile.includes(item))personal.add(item.optString("word"));
            }
            int token=generation;
            io.execute(()->{
                Map<String,String> words=new LinkedHashMap<>();
                for(String w:personal)if(Alphabet.readable(w,known)&&words.size()<10)words.put(w,"Personal dictionary");
                int left=120000;
                outer:for(Book b:sources)if(profile.matches(b.source,b.target)){
                    BreakIterator it=BreakIterator.getWordInstance(locale(b.source));
                    for(String p:b.paragraphs){
                        if(token!=generation)return;
                        if((left-=p.length()+1)<0||words.size()>=20)break outer;
                        if(p.length()>3000)continue;
                        it.setText(p);
                        for(int start=it.first(),end=it.next();end!=BreakIterator.DONE&&words.size()<20;start=end,end=it.next()){
                            String w=p.substring(start,end);
                            if(Alphabet.readable(w,known))words.putIfAbsent(w,b.title);
                        }
                    }
                }
                runOnUiThread(()->{
                    if(token!=generation||isDestroyed())return;
                    hint.setText(words.isEmpty()?"No matches yet. Learn more letters and vowel signs, then try again.":"These words use only forms you’ve learned.");
                    for(Map.Entry<String,String> e:words.entrySet()){
                        divider(col);LinearLayout row=horizontal(),labels=vertical();
                        labels.setPadding(0,d(8),0,d(8));add(labels,text(e.getKey(),20,ink,false));add(labels,text(e.getValue(),13,muted,false));weight(row,labels);
                        row.addView(iconButton("audio","Listen to "+e.getKey(),()->speak(e.getKey(),profile.source)));add(col,row);
                    }
                });
            });
        }
        void chart(){
            keepPosition();LinearLayout col=page("chart","Alphabet chart");
            add(col,text("Tap a form to see its reading and explore its use. A dot marks a learned form.",Design.LABEL,muted,false));
            int width=getResources().getConfiguration().screenWidthDp-40;
            for(Map.Entry<String,List<Alphabet.Card>> pair:data.groups.entrySet()){
                gap(col,20);groupTitle(col,pair.getKey());divider(col);
                int max=1;
                for(Alphabet.Card c:pair.getValue())max=Math.max(max,c.glyph.length());
                int cols=Math.max(1,Math.min(7,width/(int)(Math.max(50,24+max*13)*getResources().getConfiguration().fontScale)));
                LinearLayout row=null;int at=0;
                for(Alphabet.Card c:pair.getValue()){
                    if(at++%cols==0){row=horizontal();add(col,row);}
                    boolean learned=score(c).interval>0;
                    TextView v=text(display(c)+(learned?" ·":""),20,learned?accent:ink,false);
                    v.setGravity(Gravity.CENTER);v.setMinHeight(d(52));
                    touch(v,Color.TRANSPARENT,6,()->{keepPosition();chapter=c.group;deck=data.groups.get(chapter);pos=deck.indexOf(c);reference();});
                    weight(row,v);
                }
                while(at++%cols!=0)weight(row,new View(MainActivity.this));
            }
            resumeAt(chartOffset);
        }
        String display(Alphabet.Card c){
            int t=Character.getType(c.glyph.codePointAt(0));
            return t==Character.NON_SPACING_MARK?"◌"+c.glyph:c.glyph;
        }
        void start(String name,int kind){
            String language=data.code.equals("pi")?"Sinhala":study.source;
            if(kind==1&&(!ttsReady||primarySpeech.isLanguageAvailable(locale(language))<0&&!alternateAvailable(locale(language)))){
                toast("Listening needs a voice for "+(data.code.equals("pi")?"Sinhala":study.source)+". Try Learn or Recognise.");return;
            }
            List<Alphabet.Card> available=new ArrayList<>(kind==3?data.all():data.groups.get(name));
            if(kind==1)available.removeIf(c->!c.audible());
            if(available.isEmpty()){toast("No spoken examples here. Try Learn.");return;}
            deck=Alphabet.plan(available,this::score,System.currentTimeMillis(),order,kind==3);
            if(deck.isEmpty()){toast("Nothing due yet. Choose a lesson to practise.");return;}
            begin(new Alphabet.Session(deck,kind,0,0));
        }
        void next(){
            revealed=missed=false;selected="";
            if(pos>=deck.size()){
                if(!practice)prefs.edit().remove(activeSet()).remove(activeSet()+":miss").remove(activeSet()+":practice").apply();
                finished();return;
            }
            if(!practice)prefs.edit().putStringSet(activeSet()+":miss",new HashSet<>(mistakes)).putBoolean(activeSet()+":practice",practice).putString(activeSet(),new Alphabet.Session(deck,mode,pos,correct).encode()).apply();
            Alphabet.Card c=deck.get(pos);
            choices=new ArrayList<>();choices.add(c);
            List<Alphabet.Card> pool=new ArrayList<>(data.groups.get(c.group));Collections.shuffle(pool);
            Set<String> used=new HashSet<>();used.add(c.answer);Set<String> voices=new HashSet<>();voices.add(c.voice);
            for(Alphabet.Card other:pool){
                if(choices.size()==(c.group.equals("Tone marks")?5:4))break;
                if(mode==1&&(!other.audible()||!voices.add(other.voice)))continue;
                if(used.add(other.answer))choices.add(other);
            }
            Collections.shuffle(choices);card();
        }
        void center(LinearLayout col,String s,int size,int color){
            TextView v=text(s,size,color,false);v.setGravity(Gravity.CENTER);add(col,v);
        }
        void reference(){revealed=true;render(true);}
        void card(){render(false);}
        void letterName(Alphabet.Card c){
            ToolMenu menu=new ToolMenu("Letter name");
            gap(menu.rows,16);center(menu.rows,c.glyph,36,ink);
            center(menu.rows,c.letterName,21,ink);gap(menu.rows,8);
            center(menu.rows,"This is what the letter is called.",14,muted);
            add(menu.rows,action("Hear the name",false,()->playVoice(c.nameVoice)));
            divider(menu.rows);gap(menu.rows,14);
            center(menu.rows,"The word in the name",13,muted);
            gap(menu.rows,6);center(menu.rows,c.example,17,ink);gap(menu.rows,14);
            menu.show();
        }
        String question(Alphabet.Card c){
            if(!c.letterName.isEmpty())return "What sound does this make at the start of a word?";
            if(c.group.equals("Consonant classes"))return "Which consonant class is this?";
            if(c.tone>=0)return "How does this syllable sound?";
            if(c.group.endsWith("marks")||c.group.equals("Signs"))return "What does this mark do?";
            return "How do you read this?";
        }
        void soundLine(LinearLayout col,Alphabet.Card c){
            LinearLayout play=horizontal();play.setGravity(Gravity.CENTER);
            play.setMinimumHeight(d(52));play.addView(new Glyph("audio",accent),d(21),d(21));space(play,9);
            String label=c.syllable.isEmpty()?"Hear the sound":"Hear "+c.syllable;
            play.addView(text(label,16,accent,true));
            touch(play,Color.TRANSPARENT,6,()->play(c));add(col,play);
        }
        void render(boolean ref){
            Alphabet.Card c=deck.get(pos);
            boolean sound=!c.letterName.isEmpty();
            boolean blind=!ref&&mode==1&&!revealed,quiz=!ref&&(mode==1||mode==2);
            LinearLayout col=page(ref?"reference":"card",ref?chapter:mode>=3?c.group:chapter);
            LinearLayout track=horizontal();
            weight(track,text((ref?"Alphabet chart":modes[mode])+"  ·  "+(pos+1)+" of "+deck.size(),13,muted,false));
            add(col,track);gap(col,10);
            LinearLayout progress=horizontal();
            if(deck.size()>10){
                View done=new View(MainActivity.this);done.setBackgroundColor(accent);
                progress.addView(done,new LinearLayout.LayoutParams(0,d(3),pos+1));
                if(deck.size()>pos+1){
                    View rest=new View(MainActivity.this);rest.setBackgroundColor(line);
                    progress.addView(rest,new LinearLayout.LayoutParams(0,d(3),deck.size()-pos-1));
                }
            }else for(int i=0;i<deck.size();i++){
                if(i>0)space(progress,4);
                View step=new View(MainActivity.this);step.setBackgroundColor(i<=pos?accent:line);
                progress.addView(step,new LinearLayout.LayoutParams(0,d(3),1));
            }
            add(col,progress);gap(col,22);
            if(!blind){
                String glyph=display(c);
                int size=Math.min(88,Math.max(24,215/glyph.length()));
                TextView big=text(glyph,size,ink,false);big.setGravity(Gravity.CENTER);big.setMinHeight(d(132));
                if(c.group.equals("Vowel changes")||c.group.equals("Vowels")&&data.code.equals("th")||c.tone>=0){
                    int base=Math.max(glyph.indexOf("ก"),glyph.indexOf("ක"));
                    if(base>=0&&glyph.length()>1){
                        android.text.SpannableString tinted=new android.text.SpannableString(glyph);
                        if(base>0)tinted.setSpan(new android.text.style.ForegroundColorSpan(accent),0,base,33);
                        if(base+1<glyph.length())tinted.setSpan(new android.text.style.ForegroundColorSpan(accent),base+1,glyph.length(),33);
                        big.setText(tinted);
                    }
                }
                if(!revealed&&!quiz)touch(big,Color.TRANSPARENT,6,()->{revealed=true;card();});
                add(col,big);
                if(!revealed||ref)enter(big,7,true,165);
            }else{
                center(col,c.group.equals("Consonant classes")?"Which letter name did you hear?":"Which form did you hear?",17,ink);
                gap(col,8);
            }
            if(revealed){
                if(quiz){
                    String message=missed?(mode==1?"Listen and try this form again":"Try this form again"):"✓  Correct";
                    TextView feedback=text(message,14,missed?muted:successInk(),true);
                    feedback.setGravity(Gravity.CENTER);add(col,feedback);gap(col,8);
                }
                LinearLayout answer=vertical();add(col,answer);
                if(sound)center(answer,"Initial sound",13,muted);
                else if(data.code.equals("si")&&c.group.equals("Consonants"))center(answer,"With the built-in vowel",13,muted);
                else if(data.code.equals("si")&&c.group.equals("Vowel changes"))center(answer,"Syllable with ක",13,muted);
                center(answer,c.answer,sound?30:22,ink);
                if(ref&&c.group.equals("Tone marks")){
                    LinearLayout tones=horizontal();
                    for(int i=0;i<deck.size();i++){
                        int index=i;
                        TextView pick=link(deck.get(i).glyph,()->{pos=index;reference();play(deck.get(index));});
                        pick.setTextSize(17);pick.setPadding(0,0,0,0);styleTab(pick,index==pos);weight(tones,pick);
                    }
                    add(answer,tones);
                }
                if(c.tone>=0){
                    ThaiReading.Reading r=new ThaiReading.Reading(c.answer,ThaiReading.TONES[c.tone],"","");
                    graph=new ToneRibbon(MainActivity.this,accent,muted,ink,i->play(c));
                    graph.bind(new ToneFlow(c.glyph,Collections.singletonList(new int[]{0,c.glyph.length()}),w->r));
                    add(answer,graph);center(answer,ToneFlow.NAMES[c.tone]+" tone",Design.LABEL,accent);
                }
                gap(answer,8);center(answer,c.note,Design.BODY,muted);
                if(sound){
                    soundLine(answer,c);
                    add(answer,link("Letter name",()->letterName(c)));
                }else if(!c.example.isEmpty()&&!c.example.equals(c.answer)){gap(answer,10);center(answer,c.example,16,ink);}
                enter(answer,5,false,155);
            }else if(!blind){
                center(col,question(c),16,ink);gap(col,8);
            }
            if(c.audible()&&!(revealed&&sound)){
                String label=data.code.equals("pi")?"Listen · Sinhala approximation":blind?"Play again":
                    sound?"Hear a syllable":c.group.equals("Consonant classes")?"Hear the name":"Listen";
                TextView listen=action(label,false,()->play(c));add(col,listen);
                if(blind)listen.post(()->{if(listen.isAttachedToWindow())play(c);});
            }
            if(revealed&&(ref||!quiz)){
                LinearLayout writing=horizontal();
                weight(writing,link("Trace",()->trace(c)));
                List<Alphabet.Card> related=LetterGuides.similar(c,data.groups.get(c.group));
                if(!related.isEmpty())weight(writing,link("Similar forms",()->compare(c,related)));
                add(col,writing);
                gap(col,8);divider(col);gap(col,12);examples(col,c);
            }
            LinearLayout footer=vertical();
            boolean pin=getResources().getConfiguration().screenHeightDp>500&&getResources().getConfiguration().fontScale<=1.5f;
            if(pin){
                divider(body);footer.setPadding(d(20),d(10),d(20),d(16));add(body,footer);
            }else{gap(col,18);add(col,footer);}
            if(ref){
                LinearLayout nav=horizontal();
                weight(nav,link("Previous",()->{pos=(pos+deck.size()-1)%deck.size();reference();}));
                weight(nav,link("Next",()->{pos=(pos+1)%deck.size();reference();}));add(footer,nav);
                swipe(col,()->{pos=(pos+1)%deck.size();reference();},()->{pos=(pos+deck.size()-1)%deck.size();reference();});return;
            }
            if(!revealed&&quiz){
                for(Alphabet.Card opt:choices){
                    divider(col);
                    TextView pick=action(mode==1?display(opt):opt.answer,false,()->{
                        selected=mode==1?display(opt):opt.answer;missed=opt!=c;revealed=true;card();
                    });
                    pick.setTextSize(mode==1?22:16);add(col,pick);
                }
            }
            if(!revealed){
                add(footer,action(quiz?"Show answer":sound?"Reveal sound":"Reveal answer",!quiz,()->{revealed=true;missed=quiz;card();}));
            }else if(quiz){
                center(footer,selected.isEmpty()?"Review again":"You chose "+selected,Design.BODY,missed?muted:accent);
                gap(footer,9);add(footer,action(pos+1==deck.size()?"Finish set":"Next",true,()->rate(missed?0:2)));
            }else{
                center(footer,"How did you do?",Design.LABEL,muted);gap(footer,8);
                LinearLayout grade=horizontal();
                weight(grade,action("Again",false,()->rate(0)));weight(grade,action("Hard",false,()->rate(1)));
                weight(grade,action("Got it",true,()->rate(2)));add(footer,grade);
            }
        }
        void rate(int grade){
            Alphabet.Card c=deck.get(pos);
            if(grade!=2)mistakes.add(c.id());else studyFeedback(lessonScroll,true);
            if(!practice){
                ReviewSchedule.State s=ReviewSchedule.rate(score(c),grade,System.currentTimeMillis());
                scores.put(c.id(),s);prefs.edit().putString(key+c.id(),s.interval+","+s.reviews+","+s.lapses+","+s.due).apply();
            }
            if(grade==2)correct++;
            pos++;next();
        }
        // Swiping supplements the labelled Previous and Next buttons.
        @android.annotation.SuppressLint("ClickableViewAccessibility")
        void swipe(LinearLayout col,Runnable left,Runnable right){
            col.setOnTouchListener(new View.OnTouchListener(){
                float x,y;
                public boolean onTouch(View v,MotionEvent e){
                    if(e.getActionMasked()==MotionEvent.ACTION_DOWN){x=e.getX();y=e.getY();}
                    if(e.getActionMasked()==MotionEvent.ACTION_UP){
                        float dx=e.getX()-x;
                        if(Math.abs(dx)>d(56)&&Math.abs(dx)>2*Math.abs(e.getY()-y))(dx<0?left:right).run();
                        else v.performClick();
                    }
                    return true;
                }
            });
        }
        void examples(LinearLayout col,Alphabet.Card c){
            String match=c.glyph;
            if(c.group.equals("Tone marks")&&match.length()>2)match=match.substring(1,2);
            if(c.group.equals("Vowel changes")&&match.length()>1)match=match.substring(1);
            if(c.group.equals("Vowels")&&study.thai()&&match.length()==2)match=match.replace("ก","");
            String term=match;
            ArrayList<String> saved=new ArrayList<>();
            for(int i=0;i<vocab.length()&&saved.size()<3;i++){
                JSONObject e=vocab.optJSONObject(i);
                if(study.includes(e)&&e.optString("word").contains(term))saved.add(e.optString("word"));
            }
            TextView found=text("",Design.LABEL,muted,false);found.setGravity(Gravity.CENTER);
            found.setVisibility(View.GONE);add(col,found);
            if(!saved.isEmpty()){
                found.setText(getString(R.string.alphabet_personal_words,String.join("   ",saved)));found.setVisibility(View.VISIBLE);
            }
            ArrayList<Book> sources=new ArrayList<>();
            for(Book b:books)if(study.matches(b.source,b.target))sources.add(b);
            int ticket=generation;
            io.execute(()->{
                int remaining=40000;
                for(Book book:sources)for(String line:book.paragraphs){
                    if(ticket!=generation||remaining<=0)return;
                    remaining-=line.length();
                    if(line.length()>2000||!line.contains(term))continue;
                    BreakIterator it=BreakIterator.getWordInstance(locale(book.source));it.setText(line);
                    for(int a=it.first(),b=it.next();b!=BreakIterator.DONE;a=b,b=it.next()){
                        String w=line.substring(a,b);
                        if(!w.contains(term)||w.length()>26||!w.codePoints().anyMatch(Character::isLetter))continue;
                        runOnUiThread(()->{
                            if(ticket==generation&&found.isAttachedToWindow()){
                                found.append((saved.isEmpty()?"":"\n")+book.title+"  ·  "+w);
                                found.setVisibility(View.VISIBLE);
                            }
                        });
                        return;
                    }
                }
            });
        }
        void play(Alphabet.Card c){playVoice(c.voice);}
        void playVoice(String utterance){
            if(!ttsReady){toast("Voice is starting. Tap Listen again.");return;}
            String language=data.code.equals("pi")?"Sinhala":study.source;
            if(selectVoice(language)<0){voiceChoices(locale(language).getLanguage(),new ArrayList<>());return;}
            preparedLanguage=null;previewPlaying=true;
            speech="alphabet-"+System.nanoTime();
            tts.setSpeechRate(.85f);
            if(tts.speak(VoiceStyle.speech(speechStyle,utterance),TextToSpeech.QUEUE_FLUSH,speechParameters(language),speech)==TextToSpeech.ERROR)
                toast("This voice cannot read the form.");
        }
        void event(String id,int step){
            if(!id.equals(speech)||screen!=LETTERS)return;
            if(sweep!=null)sweep.cancel();
            if(step==2){toast("Couldn’t play this sound. Check the installed voice.");return;}
            if(graph==null||!motion())return;
            if(step==1){graph.move(.999f,true);return;}
            sweep=android.animation.ValueAnimator.ofFloat(0,.998f);sweep.setDuration(680);
            sweep.setInterpolator(new android.view.animation.LinearInterpolator());
            sweep.addUpdateListener(a->{if(graph!=null)graph.move((float)a.getAnimatedValue(),true);});
            sweep.start();
        }
    }

    private boolean lessonSpeech(String id,int step){
        if(id==null||!id.startsWith("alphabet-"))return false;
        runOnUiThread(()->{if(alphabet!=null)alphabet.event(id,step);});return true;
    }

    private void showReviewHome(){
        LinearLayout col=scroll(),hero=horizontal(),summary=vertical();
        topTitle(col,"Flashcards","Study",()->{cardsOpen=false;showWords(-1);});
        ArrayList<Integer> matches=matchingWords();
        int due=dailyPlan(matches).due;
        gap(col,4);
        add(summary,text(matches.size()+(matches.size()==1?" word":" words"),Design.TITLE,ink,false));
        gap(summary,5);
        add(summary,text(matches.isEmpty()?"No cards to practise":due==0?"All caught up":due+" due for review",Design.BODY,muted,false));
        weight(hero,summary);
        hero.addView(dictionaryArt(),new LinearLayout.LayoutParams(d(72),d(60)));
        add(col,hero);gap(col,10);
        String filters=activeFilters();
        divider(col);groupRow(col,"Practice filters",filters.isEmpty()?"All words":"Change",this::savedFilters);
        if(!filters.isEmpty()){
            add(col,text(filters,Design.LABEL,muted,false));
            add(col,link("Clear filters",()->{clearWordFilters();showWords();}));
        }
        divider(col);
        int style=practiceStyle(),count=matches.size();
        groupRow(col,"Card style",CARD_STYLES[style],()->sheetMenu("Practice style",CARD_STYLES,style,i->{
            prefs.edit().putInt(study.key("practiceStyle"),i).apply();showWords();
        }));
        divider(col);gap(col,12);
        if(pictureStyle(style)){
            count=0;
            for(int i:matches){
                JSONObject j=vocab.optJSONObject(i);
                for(String meaning:ResearchFile.senses(j))if((usageFilter.isEmpty()||meaning.equals(usageSense(j)))&&pictures().contains(pictureKey(j,meaning)))count++;
            }
        }
        if(!matches.isEmpty()){
            if(count>0)add(col,action("Free practice · "+count,true,()->reviewSession(true)));
            gap(col,6);
            add(col,text(count==0?"No matching pictures. Open a saved word and choose Visual reference from its menu.":
                pictureStyle(style)?"Practise pictured meanings without changing review dates.":"Practise every matching word without changing your review dates.",Design.LABEL,muted,false));
            gap(col,18);
            if(due>0){
                add(col,action("Scheduled review · "+Math.min(reviewLimit(),due),false,()->reviewSession(false)));
                add(col,text("Your ratings set the next review date.",Design.LABEL,muted,false));
            }
        }else if(dictionarySize()==0)add(col,action("Look up a word",true,()->{dictionaryTab=0;lookupQuery="";showWords();}));
        else add(col,text("No words match. Change the filters to practise a different group.",Design.BODY,muted,false));
        gap(col,22);divider(col);
        groupRow(col,"Learning progress","",this::studyStats);
        divider(col);
        groupRow(col,"Review saved meanings","AI",this::bulkMeaningReview);
    }

    private String collectionFilter="",researchFilter="";
    private String usageFilter="";
    private String entryFilter="";
    private String usageSense(JSONObject entry){
        if(usageFilter.isEmpty())return preferred(entry);
        for(String sense:ResearchFile.senses(entry))
            for(UsageLabels kind:UsageLabels.read(ResearchFile.detail(entry,sense).optString("usage")))
                if(usageFilter.equals(kind.label))return sense;
        return "";
    }
    private void labelled(LinearLayout parent,TextView title,JSONObject entry,String sense){
        labelled(parent,title,entry,sense,false);
    }
    private void labelled(LinearLayout parent,TextView title,JSONObject entry,String sense,boolean inline){
        String raw=entry==null?"":ResearchFile.detail(entry,sense).optString("usage");
        Set<UsageLabels> labels=UsageLabels.read(raw);
        if(labels.isEmpty()){add(parent,title);return;}
        LinearLayout line=horizontal();
        if(inline)line.addView(title,new LinearLayout.LayoutParams(-2,-2,1));
        else weight(line,title);
        LinearLayout button=horizontal();button.setGravity(Gravity.CENTER);
        StringJoiner names=new StringJoiner(", ");
        for(UsageLabels kind:labels){
            names.add(kind.label);
            int side=d(inline?17:20);
            if(button.getChildCount()<2)button.addView(new UsageIcon(this,kind,accent),side,side);
        }
        button.setContentDescription("Usage · "+names);
        touch(button,Color.TRANSPARENT,Design.RADIUS,()->{
            LinearLayout info=studioForm();
            for(UsageLabels kind:labels){
                LinearLayout heading=horizontal();heading.addView(new UsageIcon(this,kind,accent),d(22),d(22));
                TextView name=text(kind.label,Design.SECTION,ink,true);name.setPadding(d(10),0,0,0);weight(heading,name);
                add(info,heading);gap(info,6);add(info,text(kind.help,Design.BODY,ink,false));gap(info,16);
            }
            String note=UsageLabels.strip(raw,null);
            if(!note.isEmpty()){divider(info);gap(info,12);add(info,linguistic(note,Design.BODY,muted,entry,sense));}
            formSheet("Usage · "+sense,info,"Done",Dialog::dismiss);
        });
        line.addView(button,d(48),d(48));
        if(inline){
            // Keep the full touch target while aligning the visible glyph with the gloss.
            int inset=d(9);
            title.setPadding(0,inset,0,inset);
            LinearLayout.LayoutParams compact=new LinearLayout.LayoutParams(-2,-2);
            compact.topMargin=compact.bottomMargin=-inset;
            parent.addView(line,compact);
        }else add(parent,line);
    }
    private void usageEditor(LinearLayout parent,EditText field){
        String raw=field.getText().toString();field.setText(UsageLabels.strip(raw,null));field.setTag(UsageLabels.read(raw));
        TextView choose=link("",()->{});
        Runnable refresh=()->{
            StringJoiner names=new StringJoiner(", ");
            for(UsageLabels kind:usageSelection(field))names.add(kind.label);
            choose.setText(names.length()==0?"Add usage icons":"Usage icons · "+names);
        };
        refresh.run();add(parent,choose);
        choose.setOnClickListener(view->{
            LinearLayout form=studioForm();
            Set<UsageLabels> draft=new LinkedHashSet<>(usageSelection(field));
            for(UsageLabels kind:UsageLabels.values()){
                LinearLayout row=horizontal();row.addView(new UsageIcon(this,kind,accent),d(22),d(22));
                CheckBox box=studyCheck(kind.label,draft.contains(kind));weight(row,box);add(form,row);
                box.setOnCheckedChangeListener((v,on)->{if(on)draft.add(kind);else draft.remove(kind);});
            }
            formSheet("Usage icons",form,"Done",dialog->{field.setTag(draft);refresh.run();dialog.dismiss();});
        });
    }
    @SuppressWarnings("unchecked")
    private Set<UsageLabels> usageSelection(EditText field){return (Set<UsageLabels>)field.getTag();}
    private String savedPart="",dateFrom="",dateTo="";
    private static final int CSV_ALL=175,CSV_FILTERED=176,PDF_ALL=177,PDF_FILTERED=178;
    private String wordClass(JSONObject entry){
        String kind=VocabularyDetails.part(inspectorPos(entry.optString("classification")));
        return kind.isEmpty()?"Unclassified":kind;
    }
    private String dateLabel(){
        if(dateFrom.equals("?"))return "Date unknown";
        if(dateFrom.isEmpty())return "Any date";
        return dateFrom.equals(dateTo)?dateFrom:dateFrom+" – "+dateTo;
    }
    private void pickAddedDate(String title,java.time.LocalDate start,java.util.function.Consumer<java.time.LocalDate> result){
        DatePickerDialog picker=new DatePickerDialog(this,(view,y,m,d)->result.accept(java.time.LocalDate.of(y,m+1,d)),
            start.getYear(),start.getMonthValue()-1,start.getDayOfMonth());
        picker.setTitle(title);
        picker.show();
    }
    private void dateFilter(){
        java.time.LocalDate today=java.time.LocalDate.now();
        int selected=dateFrom.isEmpty()?0:dateFrom.equals("?")?5:4;
        if(dateTo.equals(today.toString())){
            if(dateFrom.equals(dateTo))selected=1;
            else if(dateFrom.equals(today.minusDays(6).toString()))selected=2;
            else if(dateFrom.equals(today.minusDays(29).toString()))selected=3;
        }
        sheetMenu("Date added",new String[]{"Any date","Today","Last 7 days","Last 30 days","Choose dates","Date unknown"},selected,n->{
            if(n==4){
                pickAddedDate("From",today,from->pickAddedDate("Through",from,to->{
                    if(to.isBefore(from)){toast("End date must follow the start date");return;}
                    dateFrom=from.toString();dateTo=to.toString();showWords();
                }));
                return;
            }
            dateFrom=n==0?"":n==5?"?":today.minusDays(n==3?29:n==2?6:0).toString();
            dateTo=n==0||n==5?"":today.toString();showWords();
        });
    }
    private void exportMenu(){
        if(dictionarySize()==0){toast("Save a word before exporting");return;}
        int count=matchingWords().size();
        ToolMenu menu=new ToolMenu("Export dictionary");
        menu.item("book","All saved entries · "+dictionarySize(),true,()->exportFormat(0,dictionarySize()));
        if(ScreenState.subset(count,dictionarySize()))
            menu.item("list-filter","Current results · "+count,true,()->exportFormat(1,count));
        menu.item("sliders-horizontal","Choose filters",true,()->{dictionaryTab=1;showWords();savedFilters();});
        menu.show();
    }
    private void exportFormat(int scope,int size){
        if(size==0){toast("No words match your filters");return;}
        ToolMenu menu=new ToolMenu(size==1?"Export 1 entry":"Export "+size+" entries");
        menu.group("Read or print");
        menu.item("table-2","Google Sheets · CSV",true,()->dataPicker(CSV_ALL+scope,true,"text/csv","SerenReader-"+java.time.LocalDate.now()+".csv"));
        menu.item("file-text","Printable PDF",true,()->dataPicker(PDF_ALL+scope,true,"application/pdf","SerenReader-"+java.time.LocalDate.now()+".pdf"));
        menu.group("Research and reimport");
        menu.item("table-2","Research spreadsheet · CSV",true,()->exportResearch(scope,0));
        menu.item("file-text","Research data · JSON",true,()->exportResearch(scope,1));
        menu.show();
    }
    private void exportWords(int req,android.net.Uri uri){
        boolean filtered=req==CSV_FILTERED||req==PDF_FILTERED;
        ArrayList<Integer> indices=new ArrayList<>();
        if(filtered)indices=matchingWords();
        else for(int i=vocab.length()-1;i>=0;i--)if(study.includes(vocab.optJSONObject(i)))indices.add(i);
        Map<String,String> titles=new HashMap<>();
        for(Book book:books)titles.put(book.id,book.title);
        ArrayList<String[]> rows=new ArrayList<>(indices.size());
        for(int index:indices){
            JSONObject e=vocab.optJSONObject(index);
            if(e==null)continue;
            String sound=e.optString("pronunciation");
            if(sound.isEmpty())sound=readingFor(e.optString("word"),e.optString("source"),e);
            String context=DictionaryFormats.first(e.optString("context"),e.optString("bookContext"));
            List<String> scopes=new ArrayList<>();
            for(String m:PersonalLexicon.meanings(e.optString("meaning")))scopes.add(EntryText.qualifier(qualifier(e,m)));
            rows.add(new String[]{e.optString("word"),sound,VocabularyDetails.part(inspectorPos(e.optString("classification"))),
                preferred(e),e.optString("meaning"),e.optString("source"),e.optString("target"),context,
                titles.getOrDefault(e.optString("bookId"),""),e.optString("notes"),WordExport.day(e.optLong("addedAt")),
                isLearned(e)?"Yes":"No",ReviewSchedule.stage(reviewState(e)),e.optString("lemma"),e.optString("dictionarySource"),e.optString("thaiReading"),String.join("\n",scopes)});
        }
        if(rows.isEmpty()){toast("No words to export");return;}
        toast("Preparing dictionary…");
        io.execute(()->{
            try{
                try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
                    if(out==null)throw new IOException("No destination");
                    if(req==PDF_ALL||req==PDF_FILTERED)new WordPdf().write(out,rows);
                    else WordExport.csv(new BufferedWriter(new OutputStreamWriter(out,StandardCharsets.UTF_8)),rows);
                }
                runOnUiThread(()->toast(rows.size()==1?"1 word exported":rows.size()+" words exported"));
            }catch(Exception error){runOnUiThread(()->toast("Could not save dictionary. Try another location."));}
        });
    }

    private void savedFilters(){
        ToolMenu menu=new ToolMenu(dictionaryTab==2?"Practice filters":dictionaryTab==3?"Research filters":"Personal dictionary");
        menu.item("search","Search words",true,()->filterAction(8));
        if(dictionaryTab!=3)menu.item("arrow-up-down",alphabetical?"Sort by newest":"Sort alphabetically",false,()->filterAction(0));
        menu.group("Filter by");
        String[] labels={"Book","Part of speech","Date added","Learning","Collection","Research"};
        String[] values={savedBookLabel(),savedPart,dateLabel(),wordFilter,collectionFilter,ResearchProgress.label(researchFilter)};
        for(int i=0;i<labels.length;i++){
            int index=i+2;
            groupRow(menu.rows,labels[i],values[i].isEmpty()?"All":values[i],()->{menu.dialog.dismiss();filterAction(index);});
        }
        groupRow(menu.rows,"Usage",usageFilter.isEmpty()?"All":usageFilter,()->{
            menu.dialog.dismiss();
            List<String> options=new ArrayList<>();options.add("All");
            for(UsageLabels kind:UsageLabels.values())options.add(kind.label);
            sheetMenu("Usage",options.toArray(new String[0]),Math.max(0,options.indexOf(usageFilter)),
                n->{usageFilter=n==0?"":options.get(n);showWords();});
        });
        groupRow(menu.rows,"Entry type",entryFilter.isEmpty()?"All":entryFilter,()->{
            menu.dialog.dismiss();
            String[] options=new String[ReadingQuality.TYPES.length+1];options[0]="All";
            System.arraycopy(ReadingQuality.TYPES,0,options,1,ReadingQuality.TYPES.length);
            sheetMenu("Entry type",options,entryFilter.isEmpty()?0:Arrays.asList(options).indexOf(entryFilter),
                n->{entryFilter=n==0?"":options[n];showWords();});
        });
        divider(menu.rows);
        if(dictionaryTab!=3)menu.item(dictionaryTab==2?"book":"download",dictionaryTab==2?"View matching words":"Export dictionary",true,()->filterAction(9));
        menu.item("rotate-ccw","Reset filters",false,()->filterAction(10));
        menu.show();
    }
    private void filterAction(int n){
            if(n==0){alphabetical=!alphabetical;showWords();}
            if(n==2){
                ArrayList<String> options=new ArrayList<>();
                options.add("All books");options.add("No linked book");
                int bookIndex=savedBook.isEmpty()?0:1;
                ArrayList<Book> filtered=new ArrayList<>();for(Book b:books){if(!study.matches(b.source,b.target))continue;filtered.add(b);if(b.id.equals(savedBook))bookIndex=options.size();options.add(b.title);}
                sheetMenu("Book",options.toArray(new String[0]),bookIndex,k->{savedBook=k==0?"":k==1?"-":filtered.get(k-2).id;showWords();});
            }
            if(n==3){
                TreeSet<String> parts=new TreeSet<>(String.CASE_INSENSITIVE_ORDER);
                for(int i=0;i<vocab.length();i++)if(study.includes(vocab.optJSONObject(i)))parts.add(wordClass(vocab.optJSONObject(i)));
                ArrayList<String> labels=new ArrayList<>(parts);labels.add(0,"All words");
                sheetMenu("Part of speech",labels.toArray(new String[0]),savedPart.isEmpty()?0:labels.indexOf(savedPart),k->{savedPart=k==0?"":labels.get(k);showWords();});
            }
            if(n==4)dateFilter();
            if(n==5){
                String[] labels={"All","Due","Learning","Learned"};
                sheetMenu("Learning status",labels,Arrays.asList(labels).indexOf(wordFilter),k->{wordFilter=labels[k];showWords();});
            }
            if(n==6)filterCollections();
            if(n==7){
                String[] labels={"All","Needs research","Researched","Reviewed","Unmarked"};
                int active=researchFilter.isEmpty()?0:Arrays.asList(labels).indexOf(ResearchProgress.label(researchFilter));
                sheetMenu("Research status",labels,active,k->{researchFilter=k==0?"":ResearchProgress.stored(labels[k]);showWords();});
            }
            if(n==8){
                LinearLayout form=studioForm();EditText query=studioField(form,"Word or meaning",wordQuery,false);
                formSheet("Search words",form,dlg->{wordQuery=query.getText().toString();dlg.dismiss();showWords();});
            }
            if(n==9){if(dictionaryTab==2){dictionaryTab=1;showWords();}else exportMenu();}
            if(n==10){clearWordFilters();showWords();}
    }

    private String savedBookLabel(){
        if(savedBook.isEmpty())return "All";
        for(Book b:books)if(b.id.equals(savedBook))return b.title;
        return "No linked book";
    }

    static final String TRANSLATE_WORD="Translate only the selected expression into the target language. Use context if present. Return one concise translation on a single line without labels, quotes or commentary. Do not invent a meaning.";
    private Ai.Config definitionProfile(){
        return cloudConfig(prefs.contains("translator:provider")?"translator":"word");
    }
    private void wordProvider(Runnable done){
        selectProvider("translator","Translation provider",done);
    }

    // Dictionary lookup is local until the user requests a translation. No history or book data is sent.
    private void translationLine(LinearLayout parent,String word,String source,String target,
                                 java.util.function.Consumer<WordSenses.Sense> save){
        LinearLayout section=vertical();add(parent,section);
        boolean define="Definition".equals(prefs.getString("settings:translator","Translation"));Ai.Config profile=define?definitionProfile():config("translator");String instruction=define?"Define the selected word in the target language in one short line under 180 characters.":TRANSLATE_WORD;
        if(profile.device()&&!DeviceTranslation.available(source,target)){
            groupRow(section,"Choose a translator",source+" → "+target,()->
                selectProvider("translator","Translation provider",()->{if(screen==2&&dictionaryTab==0)showWords();}));
            return;
        }
        Book standalone=new Book("lookup","",source,target,Collections.singletonList(""));
        String key=studioKey(profile,standalone,0,word,instruction);
        String credit="AI · "+profile.provider+" · "+profile.model;
        boolean free=profile.free();
        boolean blocked=Ai.freeOnly.getAsBoolean()&&!free;
        String providerLabel=profile.device()?"Google ML Kit · On device":free?getString(R.string.ai_free_label,profile.provider):profile.provider;
        Runnable settings=()->selectProvider("translator","Translation provider",()->{if(screen==2&&dictionaryTab==0)showWords();});
        LinearLayout bar=horizontal();
        TextView provider=link(profile.provider+(free?" · Free":""),settings);
        provider.setPadding(0,0,0,0);provider.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);
        weight(bar,provider);
        TextView run=link(!profile.ready()||blocked?"Set up AI":define?"Define":"Translate",()->{});
        TextView sound=link("AI reading",()->{});
        if(!profile.device()&&profile.ready()&&!blocked)weight(bar,sound);
        weight(bar,run);add(section,bar);
        TextView status=text("",Design.CAPTION,muted,false);
        add(section,status);
        LinearLayout output=vertical();add(section,output);
        java.util.function.Consumer<String> display=answer->{
            output.removeAllViews();
            status.setText(getString(R.string.ai_cached_translation,providerLabel));
            LinearLayout row=horizontal();
            TextView result=thaiLabel(answer,Design.BODY,ink);
            result.setTextIsSelectable(true);weight(row,result);
            row.addView(iconButton("words","Save AI translation",()->save.accept(new WordSenses.Sense(credit,answer,"",""))));
            add(output,row);if(profile.device())add(output,googleCredit());
            run.setVisibility(View.GONE);
        };
        String phonetics="Give only a beginner-friendly Latin phonetic reading of the source expression. Include tone marks for tonal languages. Do not translate or explain. If uncertain, return just ?. One line.";
        String soundKey=studioKey(profile,standalone,0,word,phonetics);
        TextView phonetic=text("",Design.LABEL,accent,false);
        phonetic.setVisibility(View.GONE);add(section,phonetic);
        java.util.function.Consumer<String> showSound=reading->{
            phonetic.setText(getString(R.string.ai_estimate,reading));
            phonetic.setVisibility(View.VISIBLE);sound.setVisibility(View.GONE);
        };
        String prior=cache.getString(soundKey,"");
        if(!prior.isEmpty())showSound.accept(prior);
        String cached=cache.getString(key,"");
        if(!cached.isEmpty())display.accept(cached);
        else if(blocked)status.setText(R.string.ai_strict_route);
        else if(!profile.ready())status.setText(R.string.ai_setup_hint);
        else status.setText(profile.device()?DEVICE_HINT:getString(R.string.ai_dictionary_disclosure,providerLabel));
        int token=generation;
        View.OnClickListener request=v->{
            boolean pronounce=v==sound;
            if(!profile.ready()||blocked){settings.run();return;}
            if(!run.isEnabled())return;
            run.setEnabled(false);sound.setEnabled(false);status.setText(profile.device()?DEVICE_WAIT:getString(R.string.ai_waiting,profile.provider));
            (profile.device()?deviceIo:io).execute(()->{
                try{
                    String reply=Ai.ask(profile,source,target,word,"",pronounce?phonetics:instruction).trim();
                    if(!PersonalLexicon.validMeaning(reply)||reply.equals("?"))throw new IOException("Expected a short answer.");
                    cache.edit().putString(pronounce?soundKey:key,reply).apply();
                    runOnUiThread(()->{
                        if(token!=generation||!section.isAttachedToWindow()||isDestroyed())return;
                        run.setEnabled(true);sound.setEnabled(true);
                        if(pronounce){showSound.accept(reply);status.setText(providerLabel);}
                        else display.accept(reply);
                    });
                }catch(Exception error){
                    runOnUiThread(()->{
                        if(token!=generation||!section.isAttachedToWindow()||isDestroyed())return;
                        status.setText(error instanceof IOException?error.getMessage():getString(R.string.ai_no_answer));sound.setEnabled(true);
                        run.setEnabled(true);
                    });
                }
            });
        };
        run.setOnClickListener(request);
        sound.setOnClickListener(request);
        if(profile.device()&&!define&&cached.isEmpty())section.post(()->{
            if(token==generation&&section.isAttachedToWindow()&&!isDestroyed())request.onClick(run);
        });
        gap(section,10);divider(section);
    }

    private final class LookupScreen {
        final int token=generation;
        final String source=study.source,target=study.target;
        final String src=locale(source).getLanguage(),dst=locale(target).getLanguage();
        final String historyKey="lookup:recent:"+src+":"+dst;
        final Map<String,String> starter=DictionarySearch.starter(DICT,src,dst);
        final LinearLayout results=vertical();
        final EditText search=shelfSearch("Search a word or phrase",lookupQuery);
        Runnable pending;
        volatile int revision;

        void show(){
            LinearLayout col=scroll();
            gap(col,6);
            LinearLayout bar=horizontal();
            search.setContentDescription("Search "+source+" words and phrases");
            search.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
            search.setFilters(new InputFilter[]{new InputFilter.LengthFilter(300)});
            search.setSelection(search.length());
            weight(bar,search);
            View clear=iconButton("close","Clear search",()->search.setText(""));
            bar.addView(clear);
            add(col,bar);
            add(col,results);
            Runnable refresh=()->{
                clear.setVisibility(lookupQuery.isEmpty()?View.GONE:View.VISIBLE);
                if(pending!=null)mainHandler.removeCallbacks(pending);
                int request=++revision;
                results.removeAllViews();
                String word=PersonalLexicon.spelling(lookupQuery);
                if(word.isEmpty()){home();return;}
                pending=()->{if(active(request))lookup(word,request);};
                mainHandler.postDelayed(pending,160);
            };
            watchField(search,q->{lookupQuery=q;refresh.run();});
            search.setOnEditorActionListener((v,id,event)->{
                if(id!=android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH&&
                    (event==null||event.getKeyCode()!=KeyEvent.KEYCODE_ENTER))return false;
                choose(lookupQuery);return true;
            });
            refresh.run();
        }

        boolean active(int request){
            return token==generation&&request==revision&&!isFinishing()&&!isDestroyed();
        }

        List<String> recent(){
            List<String> words=new ArrayList<>();
            try{
                JSONArray history=new JSONArray(prefs.getString(historyKey,"[]"));
                for(int i=0;i<history.length();i++)words.add(history.getString(i));
            }catch(JSONException ignored){}
            return words;
        }

        void remember(String word){
            prefs.edit().putString(historyKey,new JSONArray(DictionarySearch.remember(recent(),word)).toString()).apply();
        }

        void choose(String word){
            word=PersonalLexicon.spelling(word);
            if(word.isEmpty())return;
            remember(word);
            search.setText(word);search.setSelection(search.length());search.clearFocus();
            android.view.inputmethod.InputMethodManager im=(android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE);
            if(im!=null)im.hideSoftInputFromWindow(search.getWindowToken(),0);
        }

        void home(){
            JSONArray historyTaps=taps();int shown=0;
            Set<String> savedIds=new HashSet<>();
            for(int i=0;i<vocab.length();i++){
                JSONObject entry=vocab.optJSONObject(i);
                if(entry!=null)savedIds.add(identity(entry));
            }
            for(int i=historyTaps.length()-1;i>=0&&shown<5;i--){
                JSONObject item=historyTaps.optJSONObject(i);
                if(item==null||item.optInt("count")<prefs.getInt("settings:taps",5))continue;
                String candidate=item.optString("word");
                if(!personalIdentity(source,target,candidate).equals(item.optString("id"))||savedIds.contains(item.optString("id")))continue;
                if(shown++==0){gap(results,16);groupTitle(results,"Recommended from your reading");}
                lookupRow(results,candidate,item.optInt("count")+" taps",()->choose(candidate));divider(results);
            }
            int daily=(Calendar.getInstance().get(Calendar.DAY_OF_YEAR)-1)%DictionarySearch.EXAMPLES.length;
            gap(results,22);
            if(src.equals("pi")&&dst.equals("en")&&!localDictionaries.installed(PaliDictionary.PACK)){
                add(results,text("Digital Pāḷi Dictionary",16,ink,true));
                add(results,text("Optional · 22 MB download · 98 MB installed",13,muted,false));
                groupRow(results,"Download for offline use","",()->dictionaryPackMenu(PaliDictionary.PACK));
            }
            if(src.equals("pi")&&dst.equals("en")&&localDictionaries.installed(PaliDictionary.PACK)){
                add(results,text("Digital Pāḷi Dictionary",16,ink,true));
                add(results,text("Bodhirasa Bhikkhu  ·  Offline",13,muted,false));
                gap(results,10);
                add(results,text("Search a headword or the form you see in a text. Try one of these examples.",14,muted,false));
                for(String sample:new String[]{"dhammo","bhikkhu","saṅgho"})
                    groupRow(results,sample,"",()->{search.setText(sample);search.setSelection(sample.length());});
                if(recent().isEmpty()){groupRow(results,"Source and licence","",()->dictionaryPackMenu(PaliDictionary.PACK));return;}
            }
            if(starter.isEmpty()&&recent().isEmpty()){
                add(results,text("Look up a word in "+source+" or tap one in a book to save it here.",Design.BODY,muted,false));
                gap(results,12);groupRow(results,"Offline dictionaries","Manage",MainActivity.this::dictionaryManager);return;
            }
            if(!starter.isEmpty()){
                boolean reverse=src.equals("en");
                String[] e=DictionarySearch.EXAMPLES[daily];
                String word=e[reverse?1:0];
                LinearLayout feature=horizontal(),label=vertical();
                add(label,text("Word of the day",Design.LABEL,accent,true));
                gap(label,8);
                add(label,thaiLabel(word,Design.WORD,ink));
                add(label,thaiLabel(e[reverse?0:1],Design.BODY,muted));
                weight(feature,label);
                feature.addView(dictionaryArt(),new LinearLayout.LayoutParams(d(108),d(96)));
                touch(feature,Color.TRANSPARENT,0,()->choose(word));
                add(results,feature);
                gap(results,10);
                example(results,e,reverse);
                LinearLayout commands=horizontal();
                commands.addView(iconButton("audio","Listen to "+word,()->speak(word,source)));
                flexible(commands);
                commands.addView(link("View entry",()->choose(word)));
                add(results,commands);
                divider(results);
            }
            List<String> history=recent();
            LinearLayout title=horizontal();
            weight(title,sectionTitle(history.isEmpty()?"Explore":"Recent searches"));
            if(!history.isEmpty())title.addView(link("Clear",()->{
                prefs.edit().remove(historyKey).apply();results.removeAllViews();home();
            }));
            title.setMinimumHeight(d(56));add(results,title);
            if(history.isEmpty()&&!starter.isEmpty()){
                for(int offset:new int[]{1,3,5,7}){
                    String[] e=DictionarySearch.EXAMPLES[(daily+offset)%DictionarySearch.EXAMPLES.length];
                    String word=e[src.equals("en")?1:0];
                    lookupRow(results,word,e[src.equals("en")?0:1],()->choose(word));
                    divider(results);
                }
            }else{
                for(String word:history){lookupRow(results,word,"",()->choose(word));divider(results);}
            }
            groupRow(results,"Offline dictionaries","Manage",MainActivity.this::dictionaryManager);
        }

        void example(LinearLayout parent,String[] pair,boolean reverse){
            LinearLayout row=horizontal(),lines=vertical();
            View rule=new View(MainActivity.this);rule.setBackgroundColor(accent);
            row.addView(rule,new LinearLayout.LayoutParams(d(2),-1));
            space(row,12);
            TextView original=thaiLabel(pair[reverse?3:2],Design.BODY,ink);
            original.setText(emphasis(original.getText().toString(),pair[0],pair[1],""));add(lines,original);
            gap(lines,3);
            TextView translated=thaiLabel(pair[reverse?2:3],Design.LABEL,muted);
            translated.setText(emphasis(translated.getText().toString(),pair[0],pair[1],""));add(lines,translated);
            weight(row,lines);add(parent,row);
        }

        void lookup(String word,int request){
            String key=DictionaryFormats.key(word);
            LinkedHashSet<String> choices=new LinkedHashSet<>();
            for(int i=vocab.length()-1;i>=0&&choices.size()<6;i--){
                JSONObject j=vocab.optJSONObject(i);
                if(j==null)continue;
                String candidate=j.optString("word");
                if(candidate.length()<=300&&DictionaryFormats.key(candidate).startsWith(key)&&identity(j).equals(personalIdentity(source,target,candidate)))choices.add(candidate);
            }
            for(String candidate:starter.keySet())if(DictionaryFormats.key(candidate).startsWith(key))choices.add(candidate);
            gap(results,16);add(results,text("Searching offline…",Design.LABEL,muted,false));
            dictionaryIo.execute(()->{
                List<WordSenses.Sense> found=new ArrayList<>();
                boolean failed=false;
                for(LocalDictionaries.Pack pack:localDictionaries.packs()){
                    if(revision!=request||token!=generation)return;
                    if(!pack.source.equals(src)||!pack.target.equals(dst)||!localDictionaries.installed(pack))continue;
                    try{
                        for(LocalDictionaries.Hit hit:localDictionaries.lookup(pack,word))
                            found.add(new WordSenses.Sense(LocalDictionaries.source(pack,hit,word),hit.meaning,hit.pos,hit.detail));
                        choices.addAll(localDictionaries.suggest(pack,word));
                    }catch(Exception error){failed=true;}
                }
                for(Map.Entry<String,String> e:starter.entrySet())if(DictionaryFormats.key(e.getKey()).equals(key))
                    found.addAll(WordSenses.lines("SerenReader starter",e.getValue()));
                boolean incomplete=failed;
                runOnUiThread(()->{if(active(request))render(word,choices,WordSenses.unique(found),incomplete);});
            });
        }

        void render(String word,Set<String> choices,List<WordSenses.Sense> found,boolean incomplete){
            results.removeAllViews();
            JSONObject saved=findPersonal(source,target,word);
            if(saved!=null)found.add(0,personalSense(saved));
            choices.remove(word);
            gap(results,12);
            if(!choices.isEmpty()&&found.isEmpty())suggestions(choices);
            LinearLayout head=horizontal();
            TextView term=text(word,Design.WORD,ink,false);
            term.setTextLocale(locale(source));bindReading(term,word,source,saved);term.setTextIsSelectable(true);
            weight(head,term);
            head.addView(iconButton("audio","Listen to "+word,()->speak(word,source)));
            add(results,head);
            readingCaption(results,word,source,saved);
            if(incomplete)add(results,text("Some offline sources could not be read.",Design.LABEL,muted,false));
            gap(results,12);divider(results);
            if(found.isEmpty()){
                gap(results,16);
                add(results,text("No exact match in your offline dictionaries.",Design.BODY,muted,false));
                groupRow(results,"Manage dictionaries","",MainActivity.this::dictionaryManager);
            }
            String[] pair=starter.isEmpty()?null:DictionarySearch.example(word,src.equals("en"));
            String context=saved!=null?saved.optString("context"):pair==null?"":pair[src.equals("en")?3:2];
            boolean offlineFirst=!found.isEmpty()&&((src.equals("pi")&&dst.equals("en"))||
                !DeviceTranslation.available(source,target));
            Runnable translate=()->translationLine(results,word,source,target,sense->save(word,sense,context));
            if(!offlineFirst)translate.run();
            String previous="",lastLemma="";
            String paliLabel=src.equals("pi")?PaliDictionary.PACK.label():null;
            int index=0;
            for(WordSenses.Sense sense:found){
                boolean dpd=sense.source.equals(paliLabel);
                if(!previous.equals(sense.source)){
                    gap(results,16);
                    add(results,text(dpd?PaliDictionary.PACK.name:sense.source,Design.LABEL,accent,true));
                    gap(results,6);previous=sense.source;lastLemma="";
                }
                if(dpd){
                    String lemma=ReaderLookup.headword(sense.detail);
                    if(!lemma.isEmpty()&&!lemma.equals(lastLemma)&&(!lastLemma.isEmpty()||!lemma.equalsIgnoreCase(word))){
                        gap(results,4);add(results,text("Headword · "+lemma,14,ink,true));gap(results,6);
                    }
                    lastLemma=lemma;
                }
                LinearLayout row=horizontal(),definition=vertical();
                row.setMinimumHeight(d(52));
                TextView number=text(String.valueOf(++index),Design.LABEL,muted,false);
                row.addView(number,new LinearLayout.LayoutParams(d(28),-2));
                TextView meaning=ThaiReading.thai(sense.meaning)?thaiLabel(sense.meaning,Design.BODY,ink):equivalent(sense.meaning,sense.pos,Design.BODY,qualifier(saved,sense.meaning));
                meaning.setTextIsSelectable(true);labelled(definition,meaning,saved,sense.meaning);
                if(saved!=null&&index==1){senseBody(definition,saved,preferred(saved));add(definition,link("View dictionary entry",()->openSaved(saved)));}
                weight(row,definition);
                boolean kept=saved!=null&&PersonalLexicon.meanings(saved.optString("meaning")).containsAll(PersonalLexicon.meanings(sense.meaning));
                if(kept){
                    LinearLayout check=iconButton("check","Edit saved word",()->editEntry(null,-1,"","","","",saved,MainActivity.this::showWords));
                    check.setSelected(true);
                    row.addView(check);
                }
                else row.addView(iconButton("words","Save meaning "+index,()->save(word,sense,context)));
                add(results,row);
                if(!sense.detail.isEmpty()){
                    TextView detail=text(sense.detail,Design.LABEL,muted,false);
                    detail.setVisibility(View.GONE);detail.setTextIsSelectable(true);
                    TextView toggle=link("Show details",()->{});
                    toggle.setOnClickListener(v->{boolean open=detail.getVisibility()==View.VISIBLE;detail.setVisibility(open?View.GONE:View.VISIBLE);toggle.setText(open?"Show details":"Hide details");});
                    definition.addView(toggle);add(definition,detail);
                }
                divider(results);
            }
            if(offlineFirst)translate.run();
            if(saved==null&&!context.isEmpty()){
                gap(results,18);
                if(pair!=null&&context.equals(pair[src.equals("en")?3:2]))example(results,pair,src.equals("en"));
                else add(results,text(context,Design.BODY,muted,false));
                gap(results,12);
            }
            groupRow(results,saved==null?"Add your own meaning":"Edit saved word","",()->{
                remember(word);
                editEntry(new Book("lookup","",source,target,Collections.singletonList(context)),0,word,"","","",found.isEmpty()?"":inspectorPos(found.get(0).pos),saved,MainActivity.this::showWords);
            });
            groupRow(results,"Review meaning with AI","",()->{
                remember(word);meaningReview(source,target,word,context,"",MainActivity.this::showWords,null);
            });
            if(!choices.isEmpty()&&!found.isEmpty())suggestions(choices);
        }

        void suggestions(Set<String> choices){
            gap(results,6);
            add(results,text("Suggestions",Design.LABEL,muted,true));
            int count=0;
            for(String candidate:choices){
                if(candidate.length()>300)continue;
                if(count++==6)break;
                lookupRow(results,candidate,"",()->choose(candidate));
                divider(results);
            }
        }

        void save(String word,WordSenses.Sense sense,String context){
            JSONObject old=findPersonal(source,target,word);
            if(old!=null){
                for(int i=0;i<vocab.length();i++){
                    JSONObject entry=vocab.optJSONObject(i);
                    if(entry!=null&&entry!=old&&identity(old).equals(identity(entry))){
                        toast("Resolve duplicate headwords in Dictionary tools before saving.");return;
                    }
                }
            }
            try{
                JSONObject j=old==null?new JSONObject():old;
                String merged=WordSenses.merge(j.optString("meaning"),sense.meaning);
                recordRevision(j,merged,"Saved dictionary sense");
                creditSense(j,sense.meaning,sense.source);
                if(old==null)j.put("word",word).put("source",source).put("target",target);
                j.put("meaning",merged)
                    .put("dictionarySource",WordSenses.mergeSources(j.optString("dictionarySource"),sense.source));
                if(old==null){
                    j.put("context",context).put("classification",inspectorPos(sense.pos)).put("pronunciation",readingFor(word,source,null));
                    vocab.put(j.put("addedAt",System.currentTimeMillis()));
                }
                prefs.edit().putString("vocab",vocab.toString()).apply();
                remember(word);showWords();acknowledge("Saved to dictionary",CompletionMark.Kind.SAVE);
            }catch(JSONException e){toast("Could not save meaning");}
        }
    }

    private List<Integer> justImported;
    private String savedAnchor;
    private int savedOffset,savedScope;
    private void rememberWords(RecyclerView rv,VocabularyAdapter list){
        LinearLayoutManager manager=(LinearLayoutManager)rv.getLayoutManager();
        if(savedScope==list.scope&&savedAnchor!=null){
            if(savedAnchor.isEmpty())manager.scrollToPositionWithOffset(0,savedOffset);
            else for(int i=0;i<list.indices.size();i++){
                if(savedAnchor.equals(identity(vocab.optJSONObject(list.indices.get(i))))){
                    manager.scrollToPositionWithOffset(i+1,savedOffset);
                    break;
                }
            }
        }
        rv.addOnScrollListener(new RecyclerView.OnScrollListener(){
            @Override public void onScrolled(RecyclerView view,int dx,int dy){
                if(visibleWordRows!=list)return;
                int pos=manager.findFirstVisibleItemPosition();
                if(pos<0||pos>list.indices.size())return;
                View first=manager.findViewByPosition(pos);
                if(first==null)return;
                JSONObject entry=pos==0?null:vocab.optJSONObject(list.indices.get(pos-1));
                savedAnchor=entry==null?"":identity(entry);
                savedOffset=first.getTop()-rv.getPaddingTop();
                savedScope=list.scope;
            }
        });
    }
    private void showSaved(){
        RecyclerView rv=new RecyclerView(this);
        rv.setLayoutManager(new LinearLayoutManager(this));rv.setItemAnimator(null);
        rv.setClipToPadding(false);
        rv.setPadding(d(Design.INSET),d(Design.X2),d(Design.INSET),d(Design.X5));
        LinearLayout col=vertical();col.setFocusableInTouchMode(true);
        gap(col,3);
        LinearLayout controls=horizontal();
        if(justImported!=null){
            body.addView(rv,new LinearLayout.LayoutParams(-1,0,1));
            List<Integer> entries=justImported;justImported=null;
            weight(controls,text("Recently imported",Design.SECTION,ink,true));
            controls.addView(link("All saved",this::showWords));add(col,controls);divider(col);
            VocabularyAdapter list=new VocabularyAdapter(col);rv.setAdapter(list);list.replaceRows(entries);return;
        }
        EditText search=shelfSearch("Search personal dictionary",wordQuery);
        search.setContentDescription("Search vocabulary");
        weight(controls,clearableSearch(search));
        controls.addView(iconButton("sliders-horizontal","Sort and filter saved words",this::savedFilters));
        LinearLayout searchBar=vertical();
        searchBar.setPadding(d(Design.INSET),d(12),d(Design.INSET),d(10));
        add(searchBar,controls);
        // Measure the search inset once per layout. Scroll frames move only the overlay,
        // keeping the recycler and the touch coordinate system stationary.
        searchBar.setBackgroundColor(bg);
        searchBar.setClickable(true);
        searchBar.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout viewport=new FrameLayout(this){
            @Override protected void onMeasure(int width,int height){
                measureChild(searchBar,width,height);
                int inset=searchBar.getMeasuredHeight()+d(Design.X2);
                if(rv.getPaddingTop()!=inset)
                    rv.setPadding(rv.getPaddingLeft(),inset,rv.getPaddingRight(),rv.getPaddingBottom());
                super.onMeasure(width,height);
            }
        };
        viewport.addView(rv,-1,-1);
        viewport.addView(searchBar,-1,-2);
        body.addView(viewport,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout filters=new SharedMotion.Tabs(this,accent,-1);VocabularyAdapter list=new VocabularyAdapter(col);rv.setAdapter(list);TextView count=text("",Design.CAPTION,muted,false);visibleWordRows=list;visibleWordCount=count;for(String f:new String[]{"All","Due","Learning","Learned"}){TextView v=link(f,()->{});v.setTextSize(Design.LABEL);v.setPadding(0,0,0,0);stripTab(v,f.equals(wordFilter));v.setOnClickListener(w->{wordFilter=f;wordLimit=60;for(int n=0;n<filters.getChildCount();n++){TextView child=(TextView)filters.getChildAt(n);boolean active=child.getText().toString().equals(f);stripTab(child,active);}wordRows(list,count);rv.scrollToPosition(0);});weight(filters,v);}add(col,filters);gap(col,4);
        LinearLayout actions=horizontal();weight(actions,count);
        TextView sort=link(alphabetical?"A–Z":"Newest",()->sheetMenu("Sort saved words",
            new String[]{"Newest first","Alphabetical"},alphabetical?1:0,k->{alphabetical=k==1;showWords();}));
        sort.setContentDescription("Sort saved words, "+sort.getText());actions.addView(sort);
        add(col,actions);divider(col);
        gap(col,4);col.requestFocus();search.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int start,int count,int after){}public void onTextChanged(CharSequence s,int start,int before,int countChars){wordQuery=s.toString();wordLimit=60;if(wordSearchPending!=null)mainHandler.removeCallbacks(wordSearchPending);wordSearchPending=()->{if(screen==2&&visibleWordRows==list){wordRows(list,count);rv.scrollToPosition(0);}};mainHandler.postDelayed(wordSearchPending,120);}public void afterTextChanged(Editable e){}});wordRows(list,count);rememberWords(rv,list);
        if(searchShortcut!=null)followWordSearch(rv,list,searchBar,search,searchShortcut);
    }
    private void followWordSearch(RecyclerView rv,VocabularyAdapter list,View bar,EditText field,View shortcut){
        SearchBarMotion state=new SearchBarMotion(d(58),d(20));
        shortcut.setVisibility(View.INVISIBLE);
        class SearchScroll extends RecyclerView.OnScrollListener {
            void render(){
                boolean shown=state.shown();
                shortcut.setVisibility(shown?View.INVISIBLE:View.VISIBLE);
                bar.animate().cancel();
                bar.setVisibility(View.VISIBLE);
                float target=shown?0:-bar.getHeight();
                if(motion()&&bar.isLaidOut()){
                    bar.animate().translationY(target).setDuration(shown?150:130)
                        .setInterpolator(SharedMotion.EASE).withEndAction(()->{
                            if(!state.shown())bar.setVisibility(View.INVISIBLE);
                        }).start();
                }else{
                    bar.setTranslationY(target);
                    if(!shown)bar.setVisibility(View.INVISIBLE);
                }
            }
            @Override public void onScrollStateChanged(RecyclerView view,int mode){
                if(mode==RecyclerView.SCROLL_STATE_IDLE)state.resetDistance();
                if(mode==RecyclerView.SCROLL_STATE_DRAGGING&&field.hasFocus()){
                    field.clearFocus();
                    getSystemService(android.view.inputmethod.InputMethodManager.class).hideSoftInputFromWindow(field.getWindowToken(),0);
                }
            }
            @Override public void onScrolled(RecyclerView view,int dx,int dy){
                if(visibleWordRows!=list)return;
                View first=view.getLayoutManager().findViewByPosition(0);
                boolean nearTop=first!=null&&first.getTop()>d(Design.X2);
                if(state.move(dy,nearTop,field.hasFocus()))render();
            }
        }
        SearchScroll scroll=new SearchScroll();
        rv.addOnScrollListener(scroll);
        shortcut.setOnClickListener(v->{
            rv.stopScroll();
            if(state.reveal())scroll.render();
            field.postOnAnimation(()->{
                if(visibleWordRows!=list||!field.isAttachedToWindow()||!field.hasWindowFocus()
                    ||!state.shown()||rv.getScrollState()==RecyclerView.SCROLL_STATE_DRAGGING)return;
                field.setFocusableInTouchMode(true);
                if(!field.requestFocus())return;
                field.setSelection(field.length());
                androidx.core.view.WindowCompat.getInsetsController(getWindow(),field)
                    .show(androidx.core.view.WindowInsetsCompat.Type.ime());
            });
        });
    }

    private int section;
    private static final String[] PAGES=SettingsDirectory.TITLES;
    private String ui(String label){return "ไทย".equals(prefs.getString("settings:language","English"))?SettingsText.thai(label):label;}
    private void showSettings(){
        if(screen!=3){settingsQuery="";fromSettingsSearch=false;}
        settingsPage(screen==3?section:0);
    }
    private void settingsPage(int pageId){
        boolean returning=screen==3&&section!=0&&(pageId==0||pageId==SettingsDirectory.parent(section));
        if(pageId==0)fromSettingsSearch=false;
        boolean refresh=screen==3&&section==pageId;
        section=pageId;base(3);
        LinearLayout header=horizontal();header.setPadding(d(20),d(8),d(20),0);
        if(section!=0){
            String label=fromSettingsSearch?"Search settings":PAGES[SettingsDirectory.parent(section)];
            header.addView(iconButton("back",ui(label),this::settingsBack));space(header,8);
        }
        TextView title=heading(ui(PAGES[section]));title.setLetterSpacing(0);title.setMinHeight(d(48));title.setGravity(Gravity.CENTER_VERTICAL);weight(header,title);
        if(section==0){
            if(hasUpdate())header.addView(iconButton("download",ui("Update available"),this::checkUpdates));
        }
        add(body,header);
        if(section==0){settingsHome(returning);return;}
        LinearLayout col=scroll();
        if(section==SettingsDirectory.ATMOSPHERE)col.setPadding(d(20),0,d(20),d(20));
        else if(!fromSettingsSearch)rememberScroll(col,"settings:"+pageId);
        else rememberScroll(col,"settings:match:"+pageId);
        switch(section){
            case SettingsDirectory.LANGUAGES:languageOptions(col);break;
            case SettingsDirectory.ATMOSPHERE:new AtmosphereOptions().open(col);break;
            case SettingsDirectory.READING:readingOptions(col);break;
            case SettingsDirectory.AUDIO:speechOptions(col);break;
            case SettingsDirectory.TRANSLATION:translatorOptions(col);break;
            case SettingsDirectory.PANEL:
                category(col,"Translation panel");
                choice(col,"Panel height","settings:height","Standard","Compact","Standard","Expanded");
                flag(col,"Show saved meanings first","Open your entry before the selected word action.","settings:personal",!geminiOnTap());
                flag(col,"Show AI shortcut","Offer translation alongside local definitions.","settings:shortcut",true);break;
            case SettingsDirectory.ACTIONS:actionOptions(col);break;
            case SettingsDirectory.LEARNING:learningOptions(col);break;
            case SettingsDirectory.RESEARCH:researchOptions(col);break;
            case SettingsDirectory.STORAGE:storageOptions(col);break;
            case SettingsDirectory.ABOUT:aboutOptions(col);break;
        }
        gap(col,16);
        if(!refresh)enter(col,returning?-10:12,true,SharedMotion.CHANGE);
    }
    private String settingsQuery="";
    private boolean fromSettingsSearch;
    private void settingsBack(){
        if(section==0){settingsQuery="";settingsPage(0);return;}
        int parent=fromSettingsSearch?0:SettingsDirectory.parent(section);
        fromSettingsSearch=false;
        settingsPage(parent);
    }
    private String syncLabel(){
        SharedPreferences state=pilotPrefs();
        if(state.getString("id","").isEmpty())return ui("Not linked");
        return ui(state.getBoolean("auto",false)?"Automatic":"Manual");
    }
    private String settingsSummary(int id){
        switch(id){
            case SettingsDirectory.LANGUAGES:return study.label()+" · "+ui("Download dictionaries");
            case SettingsDirectory.ATMOSPHERE:{
                AmbientMode mode=atmosphereMode();
                return ui(mode.label)+(mode==AmbientMode.STILLNESS?"":" · "+java.text.NumberFormat.getPercentInstance().format(atmosphereLevel(mode)/100.0));
            }
            case SettingsDirectory.READING:return ui(continuousReading()?"Scrolling":"Page by page")+" · "+ui("Reading tools");
            case SettingsDirectory.AUDIO:return ui("Voices and playback")+" · "+speedLabel(readingSpeed);
            case SettingsDirectory.TRANSLATION:return ui(geminiOnTap()?"Gemini on tap":"Word lookup")+" · "+ui("AI actions");
            case SettingsDirectory.LEARNING:return ui(SettingsDirectory.hasAlphabet(study.from)?"Flashcards, alphabet and review":"Flashcards and review");
            case SettingsDirectory.RESEARCH:return "Google Sheets · "+syncLabel();
            case SettingsDirectory.STORAGE:return ui("Import, export and recovery");
            default:return hasUpdate()?ui("Update available"):"SerenReader "+installedVersion()+" · "+ui("Help and privacy");
        }
    }
    private SettingsDirectory settingsIndex(){
        boolean gemini=geminiOnTap();
        return new SettingsDirectory(this::ui,study.from,gemini,gemini&&!providerProfile("Gemini").ready(),
            !prefs.getString("update:token","").isEmpty());
    }
    private void settingsHome(boolean returning){
        LinearLayout top=vertical();top.setPadding(d(20),d(6),d(20),d(6));
        EditText query=shelfSearch(ui("Search settings"),settingsQuery);
        query.setSaveEnabled(false);query.setFilters(new InputFilter[]{new InputFilter.LengthFilter(100)});
        query.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH);
        add(top,clearableSearch(query));add(body,top);
        ScrollView sc=new ScrollView(this);
        LinearLayout col=scroll(sc);
        SettingsDirectory directory=settingsIndex();
        Runnable refresh=()->{
            col.removeAllViews();
            if(settingsQuery.trim().isEmpty()){
                for(int id:SettingsDirectory.HOME){
                    if(id==SettingsDirectory.TRANSLATION||id==SettingsDirectory.STORAGE){gap(col,8);divider(col);gap(col,8);}
                    boolean update=id==SettingsDirectory.ABOUT&&hasUpdate();
                    settingsRow(col,id,ui(PAGES[id]),settingsSummary(id),update,()->settingsPage(id));
                }
            }else{
                List<SettingsDirectory.Item> hits=directory.find(settingsQuery);
                if(hits.isEmpty()){
                    gap(col,20);add(col,sectionTitle(ui("No matching settings")));gap(col,6);
                    note(col,"Try voice, Gemini, spacing or backup.");
                }
                for(SettingsDirectory.Item item:hits){
                    String detail=item.label.equals(PAGES[item.page])?settingsSummary(item.page):ui(PAGES[item.page]);
                    settingsRow(col,item.page,ui(item.label),detail,false,()->openSetting(item));
                }
            }
        };
        refresh.run();
        androidx.core.view.OneShotPreDrawListener.add(sc,()->{
            sc.scrollTo(0,pagePositions.offset(settingsQuery.isEmpty()?"settings:0":"settings:results"));
            sc.setOnScrollChangeListener((v,x,y,oldX,oldY)->
                pagePositions.remember(settingsQuery.isEmpty()?"settings:0":"settings:results",y));
        });
        watchField(query,value->{
            settingsQuery=value;refresh.run();
            pagePositions.remember("settings:results",0);
            sc.scrollTo(0,value.isEmpty()?pagePositions.offset("settings:0"):0);
        });
        query.setOnEditorActionListener((v,action,event)->{
            if(action!=android.view.inputmethod.EditorInfo.IME_ACTION_SEARCH)return false;
            if(col.getChildCount()>0&&col.getChildAt(0).isClickable())col.getChildAt(0).performClick();
            return true;
        });
        if(returning)enter(col,-10,true,SharedMotion.CHANGE);
    }
    private void settingsRow(LinearLayout col,int id,String title,String detail,boolean update,Runnable open){
        LinearLayout row=horizontal();row.setMinimumHeight(d(60));
        row.addView(new Glyph(SettingsDirectory.ICONS[id],accent),d(21),d(21));space(row,15);
        LinearLayout labels=vertical();labels.setPadding(0,d(9),0,d(9));
        add(labels,text(title,Design.SECTION,ink,false));gap(labels,2);
        add(labels,text((update?"●  ":"")+detail,Design.LABEL,update?accent:muted,false));
        weight(row,labels);space(row,8);row.addView(new Glyph("next",muted),d(16),d(16));
        touch(row,Color.TRANSPARENT,Design.RADIUS,open);add(col,row);
    }
    private void openSetting(SettingsDirectory.Item item){
        fromSettingsSearch=true;
        pagePositions.remember("settings:match:"+item.page,0);
        settingsPage(item.page);
        View target=body.findViewWithTag(item.label);
        if(target==null)return;
        ScrollView sc=(ScrollView)target.getParent().getParent();
        androidx.core.view.OneShotPreDrawListener.add(sc,()->{
            if(!target.isAttachedToWindow())return;
            sc.scrollTo(0,Math.max(0,target.getTop()-d(52)));
            target.sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_VIEW_FOCUSED);
            GradientDrawable mark=shape(accent,Design.RADIUS);
            target.setForeground(mark);mark.setAlpha(36);
            target.postDelayed(()->{
                if(!motion()||!target.isAttachedToWindow()){target.setForeground(null);return;}
                android.animation.ValueAnimator fade=android.animation.ValueAnimator.ofInt(36,0);
                fade.setDuration(480);
                fade.addUpdateListener(a->mark.setAlpha((int)a.getAnimatedValue()));fade.start();
            },950);
        });
    }
    private void languageOptions(LinearLayout col){
        category(col,"Dictionaries");
        option(col,"Personal dictionary",study.label(),this::chooseDictionary);
        option(col,"Download dictionaries","Offline",this::dictionaryManager);
        option(col,"Translation language",study.target,()->pickLanguage("Dictionary and new books",s->{
            useDictionary(study.source,s);prefs.edit().putString("settings:target",s).apply();showSettings();
        }));
        optionNote(col,"Existing books keep their language pair.");
        category(col,"Interface");
        choice(col,"Interface language","settings:language","English","English","ไทย");
        optionNote(col,"Applies to navigation and settings labels.");
        if(study.thai()){
            category(col,"LEXiTRON");
            choice(col,"Region","settings:region","Other","Other","Asia","Europe","Americas");
            choice(col,"Server","settings:server","Auto","Auto","GitHub","jsDelivr");
            optionNote(col,"LEXiTRON downloads only. Auto uses the jsDelivr mirror in Asia and GitHub elsewhere.");
        }
    }
    private final class AtmosphereOptions {
        final LinearLayout bookshelf=horizontal(),details=vertical();
        final FrameLayout preview=new FrameLayout(MainActivity.this);
        final LinearLayout[] rows=new LinearLayout[ATMOSPHERES.length];
        final TextView[] labels=new TextView[ATMOSPHERES.length];
        final Glyph[] checks=new Glyph[ATMOSPHERES.length];
        AmbientMode mode=atmosphereMode();
        AtmosphereLayer.Scene sample;
        void open(LinearLayout form){
            // The live sample replaces the window scene. Don't resume an
            // unfinished crossing after the reader changes their preferences.
            if(shelfLights!=null)shelfLights.finishArrivals();
            Configuration config=getResources().getConfiguration();
            boolean compact=config.screenHeightDp<500;
            boolean landscape=compact&&config.screenWidthDp>=600;
            ScrollView scroll=(ScrollView)form.getParent();
            bookshelf.setGravity(Gravity.CENTER);
            int width=Math.min(50,Math.max(30,(config.screenWidthDp-112)/3));
            for(String id:new String[]{"dawn","forest","tide"}){
                BookJacket jacket=new BookJacket(MainActivity.this,id);
                jacket.addView(new ShelfCover(MainActivity.this,id),-1,-1);
                if(bookshelf.getChildCount()>0)space(bookshelf,18);
                bookshelf.addView(jacket,d(width),d(width*1.44f));
            }
            preview.addView(bookshelf,-1,-1);
            preview.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            preview.setBackgroundColor(bg);
            // Keep a single animation visible above the controls on a phone.
            // In a short window it scrolls away to leave room for the choices.
            if(landscape){
                body.removeView(scroll);
                LinearLayout split=horizontal();
                split.addView(preview,new LinearLayout.LayoutParams(0,-1,.41f));
                split.addView(scroll,new LinearLayout.LayoutParams(0,-1,.59f));
                body.addView(split,new LinearLayout.LayoutParams(-1,0,1));
            }else if(compact)form.addView(preview,-1,d(104));
            else body.addView(preview,body.indexOfChild(scroll),new LinearLayout.LayoutParams(-1,d(112)));
            divider(form);
            for(AmbientMode choice:ATMOSPHERES){
                int i=choice.ordinal();
                LinearLayout row=rows[i]=horizontal();
                row.setMinimumHeight(d(49));row.setPadding(0,d(6),d(3),d(6));
                row.setGravity(Gravity.CENTER_VERTICAL);
                ImageView vignette=new ImageView(MainActivity.this);
                vignette.setImageBitmap(AtmosphereArt.draw(choice.name()));
                vignette.setScaleType(ImageView.ScaleType.FIT_XY);
                vignette.setBackground(shape(paper,Design.RADIUS));vignette.setClipToOutline(true);
                vignette.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
                row.addView(vignette,d(62),d(36));space(row,15);
                labels[i]=text(ui(choice.label),Design.SECTION,ink,false);
                weight(row,labels[i]);space(row,10);
                checks[i]=new Glyph("check",accent);
                row.addView(checks[i],d(19),d(19));
                touch(row,Color.TRANSPARENT,Design.RADIUS,()->select(choice));
                row.setContentDescription(ui(choice.label));
                row.setAccessibilityDelegate(new View.AccessibilityDelegate(){
                    @Override public void onInitializeAccessibilityNodeInfo(View host,android.view.accessibility.AccessibilityNodeInfo node){
                        super.onInitializeAccessibilityNodeInfo(host,node);
                        node.setClassName(RadioButton.class.getName());
                        node.setCheckable(true);node.setChecked(choice==mode);
                    }
                });
                add(form,row);
            }
            divider(form);gap(form,12);add(form,details);
            option(form,"Motion preview",motion()?"On":"Off in Android",MainActivity.this::motionPreview);
            render();
        }
        void select(AmbientMode choice){
            if(choice==mode)return;
            mode=choice;
            android.content.SharedPreferences.Editor edit=prefs.edit();
            for(AmbientMode option:ATMOSPHERES)if(option!=AmbientMode.STILLNESS)
                edit.putBoolean(option.enabled,option==mode);
            edit.apply();
            render();
        }
        void render(){
            for(int i=0;i<rows.length;i++){
                boolean selected=i==mode.ordinal();
                rows[i].setSelected(selected);labels[i].setSelected(selected);
                labels[i].setTextColor(selected?accent:ink);
                labels[i].setTypeface(type().ui(labels[i].getText(),selected));
                checks[i].setVisibility(selected?View.VISIBLE:View.INVISIBLE);
            }
            if(preview.getChildCount()>1)preview.removeViewAt(1);
            bookshelf.setBackground(null);
            for(int i=0;i<bookshelf.getChildCount();i++)
                bookshelf.getChildAt(i).setVisibility(mode==AmbientMode.MOONLIGHT?View.INVISIBLE:View.VISIBLE);
            details.removeAllViews();
            sample=null;
            if(mode!=AmbientMode.MOONLIGHT)note(details,mode.description);
            if(mode==AmbientMode.STILLNESS)return;
            int start=atmosphereLevel(mode);
            sample=new AtmosphereLayer.Scene(atmosphereModel(mode,true),start,glowChoice(),1);
            sample.wings=prefs.getBoolean(SHOW_WINGS,true);
            if(sample.model instanceof Moonlight moon){
                TextView phase=text("",Design.LABEL,muted,false);
                add(details,phase);gap(details,8);
                sample.phaseCaption=()->{
                    String value=ui(moon.phase.name())+"  ·  "+java.text.NumberFormat.getPercentInstance().format(moon.phase.lit)
                        +" "+ui("illuminated");
                    if(!value.contentEquals(phase.getText()))phase.setText(value);
                };
                sample.phaseCaption.run();
            }
            preview.addView(new AtmosphereLayer(bookshelf,sample),-1,-1);
            LinearLayout label=horizontal(),controls=vertical();
            weight(label,text(ui("Intensity"),Design.BODY,ink,false));
            java.text.NumberFormat percent=java.text.NumberFormat.getPercentInstance();
            TextView amount=text(percent.format(start/100.0),Design.LABEL,muted,false);
            label.addView(amount);add(controls,label);
            SeekBar slider=playbackSlider(controls,ui("Intensity"),100,start,n->{
                if(sample==null)return;
                amount.setText(percent.format(n/100.0));
                sample.level=n;sample.refresh();
                prefs.edit().putInt(mode.intensity,n).apply();
            });
            slider.setMin(1);add(details,controls);
            if(mode==AmbientMode.FIREFLIES)colours();
            LinearLayout advanced=vertical();
            advanced.setVisibility(View.GONE);
            if(mode.defaultDetail>0){
                LinearLayout row=horizontal();
                String caption=ui(mode==AmbientMode.OLD_LIBRARY?"Dust intensity":
                    mode==AmbientMode.MOONLIGHT?"Breeze":"Twinkle intensity");
                weight(row,text(caption,Design.BODY,ink,false));
                TextView value=text(percent.format(detailLevel(mode)/100.0),Design.LABEL,muted,false);
                row.addView(value);add(advanced,row);
                playbackSlider(advanced,caption,100,detailLevel(mode),n->{
                    if(sample==null)return;
                    value.setText(percent.format(n/100.0));
                    applyDetail(sample.model,n);sample.redraw();
                    prefs.edit().putInt(mode.detail,n).apply();
                });
            }
            if(mode==AmbientMode.FIREFLIES){
                flag(advanced,"Show wings","",SHOW_WINGS,true,on->{sample.wings=on;sample.redraw();});
                flag(advanced,"Follow between tabs","Fireflies catch up from the side you just left.",FOLLOW_TABS,false);
                divider(advanced);
            }
            if(sample.model instanceof OldLibrary room)lamps(advanced,room,percent);
            if(sample.model instanceof Moonlight moon){
                flag(advanced,"Follow lunar phases","Use the current phase. Turn off for a full moon.",Moonlight.FOLLOW,true,on->{
                    moon.follow(on);sample.phaseCaption.run();sample.refresh();
                });
                divider(advanced);
            }
            LinearLayout matching=vertical();
            flag(advanced,"Show in open books","Includes the word panel. The Read shelf stays on.",mode.reading,true,
                on->matching.setVisibility(on?View.VISIBLE:View.GONE));
            flag(matching,"Match text to atmosphere","Use coordinated reading colours. Book styles take priority.",mode.matchText,false);
            matching.setVisibility(prefs.getBoolean(mode.reading,true)?View.VISIBLE:View.GONE);
            add(advanced,matching);
            flag(advanced,"Use Library intensity in Read","Skip dimming on the Read shelf and, when enabled, inside books.",
                mode.full,false);
            TextView expand=link(ui("Advanced")+"  ＋",()->{});
            expand.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);expand.setPadding(0,0,0,0);
            expand.setOnClickListener(v->{
                boolean open=advanced.getVisibility()!=View.VISIBLE;
                if(sample.model instanceof OldLibrary room){
                    room.nightPreview=open;
                    // The dimmer has its own night view, even in bright daylight.
                    if(open)room.sunlight(new LibrarySun());
                    for(int i=0;i<bookshelf.getChildCount();i++)
                        bookshelf.getChildAt(i).setVisibility(open?View.INVISIBLE:View.VISIBLE);
                    sample.refresh();
                }
                preview.requestLayout();
                advanced.setVisibility(open?View.VISIBLE:View.GONE);
                expand.setText(ui("Advanced").concat(open?"  −":"  ＋"));
                androidx.core.view.OneShotPreDrawListener.add(details,()->{
                    if(expand.getParent()!=details)return;
                    ScrollView sc=(ScrollView)details.getParent().getParent();
                    int y=open?details.getTop()+(sc.getHeight()<d(350)?expand.getTop():0)-d(8):0;
                    if(motion())sc.smoothScrollTo(0,y);else sc.scrollTo(0,y);
                });
            });
            add(details,expand);add(details,advanced);divider(details);
            PowerManager power=getSystemService(PowerManager.class);
            if(!motion()||power!=null&&power.isPowerSaveMode())note(details,"Motion is paused by Android.");
        }
        void lamps(LinearLayout advanced,OldLibrary room,java.text.NumberFormat percent){
            LinearLayout dimmer=vertical(),row=horizontal();
            String caption=ui("Lamp brightness");
            weight(row,text(caption,Design.BODY,ink,false));
            TextView value=text(percent.format(room.brightness),Design.LABEL,muted,false);
            row.addView(value);add(dimmer,row);
            SeekBar slider=playbackSlider(dimmer,caption,100,Math.round(room.brightness*100),n->{
                room.lighting(n,room.lamps);
                value.setText(percent.format(n/100.0));
                prefs.edit().putInt(OldLibrary.BRIGHTNESS,n).apply();
                sample.redraw();
            });
            slider.setMin(1);
            flag(advanced,"Oil lamps","Night preview",OldLibrary.LAMPS,true,on->{
                room.lamps=on;slider.setEnabled(on);dimmer.setAlpha(on?1:.45f);sample.redraw();
            });
            slider.setEnabled(room.lamps);dimmer.setAlpha(room.lamps?1:.45f);
            add(advanced,dimmer);
        }
        void colours(){
            LinearLayout colours=tabStrip();
            String[] names={"Natural mix","Warm amber","Classic green"};
            TextView[] tabs=new TextView[names.length];
            for(int i=0;i<names.length;i++){
                int colour=i;
                TextView tab=link(ui(names[i]),()->{
                    sample.palette=colour;sample.redraw();
                    prefs.edit().putInt(FIREFLY_COLOUR,colour).apply();
                    for(int k=0;k<tabs.length;k++)stripTab(tabs[k],colour==k);
                });
                tab.setPadding(d(4),d(6),d(4),d(8));
                tabs[i]=tab;stripTab(tab,i==sample.palette);weight(colours,tab);
            }
            add(details,colours);divider(details);
        }
    }
    private void readingAppearanceOptions(LinearLayout col){
        category(col,"Appearance");
        if(current==null){
            option(col,"Reader appearance","Add a book to preview",this::chooseAdd);
            return;
        }
        LinearLayout preview=vertical();preview.setPadding(0,d(12),0,d(22));
        TextView title=text(current.title,20,ink,false);
        title.setTypeface(readingFont(current.source));title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);
        add(preview,title);gap(preview,6);
        add(preview,text(current.source+" · "+fontPref(current.source,"font","Editorial"),13,muted,false));add(col,preview);
        option(col,"Reader appearance","",()->{
            returnAppearance=true;immersive=false;
            pendingParagraph=bookAnchor(current);
            openReader();appearance();
        });
        optionNote(col,"Preview fonts, colours and spacing in your current book.");
    }
    private void readingOptions(LinearLayout col){
        readingAppearanceOptions(col);
        category(col,"Reading mode");LinearLayout modes=horizontal();modes.setTag("Reading mode");
        weight(modes,modeChoice(true));space(modes,12);weight(modes,modeChoice(false));add(col,modes);
        category(col,"Reading tools");
        flag(col,"Open last book on launch","","settings:resume",false);
        flag(col,"Auto bookmark","Save your place as you go. You can also use Bookmark here in Reading tools.","reader:bookmark",true);
        flag(col,"Scroll with volume keys","","reader:keys",false);
        flag(col,"Hide margin menus","Paragraph tools stay available in Reading tools.","reader:hideMarginMenus",true);
        flag(col,"Paragraph dividers","","reader:dividers",false);
        flag(col,"Keep original paragraphs","Keep line breaks in new imports and drafts. Turn off to split by sentence.","reader:original",true);
        category(col,"Reading assistance");
        flag(col,"Saved meanings in text","Show your dictionary meanings beside words.","reader:gloss",false);
        flag(col,"Bionic reading","Emphasize the beginning of each word.","reader:bionic",false);
        if(study.thai()){
            category(col,"Thai reading assistance");
            choice(col,"Word spacing","thai:wordSpacing","Subtle",WordSpacing.MODES);
            flag(col,"Use dictionary suggestions","Keep recognised compounds together.","thai:compounds",true);
            flag(col,"Romanisation","Show readings in the reader dictionary.","thai:roman",true);
            flag(col,"Reading line","Unknown words appear in brackets.","thai:readingLine",false);
            option(col,"Pronunciation dictionary",thaiDictionaryLabel(),this::thaiDictionaryMenu);
        }
    }
    private int reviewLimit(){return StudyPlan.limit(prefs.getInt(study.key("settings:reviewLimit"),StudyPlan.REVIEW_LIMIT));}
    private void learningOptions(LinearLayout col){
        category(col,"Flashcards");
        option(col,"Card style",CARD_STYLES[practiceStyle()],()->sheetMenu(ui("Card style"),CARD_STYLES,practiceStyle(),i->{
            prefs.edit().putInt(study.key("practiceStyle"),i).apply();showSettings();
        }));
        numberOption(col,"Review batch size",study.key("settings:reviewLimit"),StudyPlan.REVIEW_LIMIT,1,100,"words");
        optionNote(col,"Limit each scheduled review. Free practice stays unrestricted.");
        flag(col,"Example readings","Show pronunciation beneath example sentences.",study.key("exampleRoman"),true);
        numberOption(col,"Suggest words to save","settings:taps",5,1,100,"taps");
        optionNote(col,"Suggest unsaved words in Dictionary after this many taps.");
        AlphabetStudy lesson=new AlphabetStudy();
        if(!lesson.data.groups.isEmpty()){
            category(col,"Alphabet");
            if(study.from.equals("pi"))option(col,"Script",Alphabet.SCRIPTS[lesson.script],()->sheetMenu(ui("Script"),Alphabet.SCRIPTS,lesson.script,i->{
                prefs.edit().putInt("alphabet:pi:script",i).apply();showSettings();
            }));
            option(col,"Letter order",lesson.orders[lesson.order],()->sheetMenu(ui("Letter order"),lesson.orders,lesson.order,i->{
                prefs.edit().putInt(lesson.key+"order",i).apply();showSettings();
            }));
        }
        category(col,"Progress");
        option(col,"Learning progress",study.label(),this::studyStats);
    }
    private void researchOptions(LinearLayout col){
        category(col,study.label());
        option(col,"Dictionary sync",syncLabel(),this::dictionarySync);
        option(col,"Research prompts",researchStandard().equals(ResearchStandard.withQualifiers(study.standard()))?"Built-in":"Custom",this::researchStandardSettings);
        category(col,"New batches");
        flag(col,"Compare with dictionary","Check for related entries after translating. Requires a linked spreadsheet.",study.key("compareDictionary"),true);
        option(col,"Results delivery","",()->{
            LinearLayout help=studioForm();
            add(help,text("Choose delivery when you prepare a batch. Paste a reply manually, or allow ChatGPT to write to Research results for that batch. With Automatic sync and Receive changes on, replies arrive in Research for review.",14,ink,false));
            formSheet(ui("Results delivery"),help,"Open Research",d->{d.dismiss();externalResearch();});
        });
    }

    private void category(LinearLayout col,String name){
        gap(col,col.getChildCount()==0?8:22);
        TextView label=text(ui(name),14,accent,true);
        if(Build.VERSION.SDK_INT>=28)label.setAccessibilityHeading(true);
        add(col,label);gap(col,6);
    }
    private void note(LinearLayout col,String message){add(col,text(ui(message),13,muted,false));gap(col,8);}
    private void optionNote(LinearLayout col,String message){
        // Keep the explanation with the control above its divider.
        TextView detail=text(ui(message),Design.LABEL,muted,false);
        detail.setPadding(0,0,0,d(12));
        col.addView(detail,col.getChildCount()-1,new LinearLayout.LayoutParams(-1,-2));
    }
    private void option(LinearLayout col,String label,String value,Runnable open){
        groupRow(col,ui(label),ui(value),open);
        col.getChildAt(col.getChildCount()-1).setTag(label);divider(col);
    }
    private void choice(LinearLayout col,String label,String key,String def,String... options){
        option(col,label,prefs.getString(key,def),()->{
            String[] names=options.clone();for(int i=0;i<names.length;i++)names[i]=ui(names[i]);
            sheetMenu(ui(label),names,java.util.Arrays.asList(options).indexOf(prefs.getString(key,def)),i->{prefs.edit().putString(key,options[i]).apply();showSettings();});
        });
    }
    private void flag(LinearLayout col,String name,String hint,String key,boolean def){
        flag(col,name,hint,key,def,null);
    }
    private void flag(LinearLayout col,String name,String hint,String key,boolean def,java.util.function.Consumer<Boolean> changed){
        LinearLayout row=horizontal(),labels=vertical();row.setMinimumHeight(d(54));row.setPadding(0,d(10),0,d(10));
        row.setTag(name);add(labels,text(ui(name),Design.BODY,ink,false));if(!hint.isEmpty()){gap(labels,4);add(labels,text(ui(hint),13,muted,false));}
        weight(row,labels);space(row,12);
        boolean enabled=!key.equals("settings:autoDownload")||prefs.getBoolean("settings:autoUpdates",true);
        if(key.equals(study.key("compareDictionary")))enabled=fullSync()&&!pilotPrefs().getString("id","").isEmpty();
        if(key.equals(GEMINI_TAPS))enabled=!Ai.freeOnly.getAsBoolean();
        Switch toggle=new Switch(this);toggle.setEnabled(enabled);toggle.setChecked(enabled&&prefs.getBoolean(key,def));
        int[][] states={{android.R.attr.state_checked},{}};
        toggle.setThumbTintList(new ColorStateList(states,new int[]{accent,muted}));
        toggle.setTrackTintList(new ColorStateList(states,new int[]{tint,line}));
        toggle.setClickable(false);toggle.setFocusable(false);toggle.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        row.addView(toggle);row.setAccessibilityDelegate(new View.AccessibilityDelegate(){
            public void onInitializeAccessibilityNodeInfo(View v,android.view.accessibility.AccessibilityNodeInfo info){
                super.onInitializeAccessibilityNodeInfo(v,info);info.setClassName(Switch.class.getName());info.setCheckable(true);info.setChecked(toggle.isChecked());
            }
        });
        touch(row,Color.TRANSPARENT,Design.RADIUS,()->{
            toggle.toggle();boolean on=toggle.isChecked();prefs.edit().putBoolean(key,on).apply();
            if(changed!=null)changed.accept(on);
            if(key.equals("settings:autoDownload")||key.equals("settings:autoUpdates"))UpdateJob.queue(this,prefs,prefs.getLong("release:latest",0));
            if(key.equals("settings:autoUpdates")){
                mainHandler.removeCallbacks(releaseTimer);
                UpdateJob.schedule(this,on);
                if(on)automaticUpdate();
            }
            if(key.equals("parallel"))parallel=on;
            if(screen==1&&key.startsWith("thai:"))refreshLiveReader();
            if(key.equals("ai:freeOnly"))stopAuto();
            if(key.equals(GEMINI_TAPS)&&on)prefs.edit().putBoolean("settings:enabled:Translation",true).apply();
            if(key.equals(GEMINI_TAPS)||key.equals("ai:freeOnly")||key.equals("settings:autoUpdates"))showSettings();
        });
        if(!enabled){row.setEnabled(false);row.setClickable(false);toggle.setAlpha(.52f);}
        add(col,row);divider(col);
    }
    private View modeChoice(boolean verticalMode){return modeChoice(verticalMode,this::showSettings);}
    private View modeChoice(boolean verticalMode,Runnable changed){
        boolean selected=verticalMode==continuousReading();LinearLayout tile=vertical();tile.setGravity(Gravity.CENTER);
        int color=selected?accent:muted;
        View illustration=new View(this){
            final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
            final int[] lines={-17,-12,12,17},directions={-1,1},arrow={-4,4};
            protected void onDraw(Canvas canvas){
                p.setColor(color);p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(d(1.5f));p.setStrokeCap(Paint.Cap.ROUND);
                canvas.translate(getWidth()/2f,getHeight()/2f);
                canvas.drawRoundRect(-d(19),-d(25),d(19),d(25),d(4),d(4),p);
                for(int y:lines)canvas.drawLine(-d(12),d(y),d(12),d(y),p);
                if(verticalMode)canvas.rotate(90);
                for(int s:directions){
                    canvas.drawLine(0,0,s*d(10),0,p);
                    for(int dy:arrow)canvas.drawLine(s*d(10),0,s*d(6),d(dy),p);
                }
            }
        };
        tile.addView(illustration,new LinearLayout.LayoutParams(-1,d(68)));
        TextView label=text(ui(verticalMode?"Scrolling":"Page by page"),14,color,selected);label.setGravity(Gravity.CENTER);add(tile,label);gap(tile,10);
        View rule=new View(this);rule.setBackgroundColor(selected?accent:line);tile.addView(rule,new LinearLayout.LayoutParams(-1,d(2)));
        tile.setSelected(selected);touch(tile,Color.TRANSPARENT,6,()->{if(!selected){prefs.edit().putBoolean("reader:continuous",verticalMode).apply();changed.run();}});return tile;
    }
    private int engineRevision;
    // Ask Android to load the voice before Play. No book text or silent audio is queued.
    private String preparedLanguage;
    private void prepareReaderVoice(){
        Book book=current;
        if(book==null||!ttsReady)return;
        mainHandler.post(()->{
            if(current!=book||isDestroyed()||!ttsReady||audioPlaying||previewPlaying)return;
            String lang="Translation".equals(audioMode)?book.target:book.source;
            if(lang.equals(preparedLanguage))return;
            preparedLanguage=null;
            if(selectVoice(lang)>=0){
                speechParameters(lang);
                preparedLanguage=lang;
            }
        });
    }
    private void initSpeech(){
        preparedLanguage=null;
        int revision=++engineRevision;ttsReady=false;
        releaseVoices();
        tts=primarySpeech=new TextToSpeech(this,status->{
            if(revision!=engineRevision||isDestroyed())return;
            ttsReady=status==TextToSpeech.SUCCESS;
            if(ttsReady)prepareReaderVoice();
            if(!ttsReady&&screen==3&&section==3)toast("Check your Android speech engine");
        },prefs.getString("settings:engine",null));
        setupAudio();optionalEngine();
    }
    private void speechOptions(LinearLayout col){
        category(col,study.label());
        List<TextToSpeech.EngineInfo> engines=tts.getEngines();
        String[] labels=new String[engines.size()+1];labels[0]="System default";String name=labels[0];
        for(int i=0;i<engines.size();i++){
            TextToSpeech.EngineInfo engine=engines.get(i);labels[i+1]=engine.label;
            if(engine.name.equals(prefs.getString("settings:engine","")))name=engine.label;
        }
        int engineIndex=java.util.Arrays.asList(labels).indexOf(name);
        option(col,"Speech engine",name,()->sheetMenu("Speech engine",labels,engineIndex,n->{
            prefs.edit().putString("settings:engine",n==0?null:engines.get(n-1).name).apply();initSpeech();showSettings();
        }));
        option(col,"System settings","",()->{
            try{startActivity(new Intent("com.android.settings.TTS_SETTINGS"));}
            catch(ActivityNotFoundException e){startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS));}
        });
        String voiceKey="settings:voice:"+study.from;
        String selected=prefs.getString(voiceKey,"");
        String voice=selected.isEmpty()?"System default":prefs.getString(voiceKey+":label:"+prefs.getString("settings:engine","")+":"+selected,VoiceStyle.label(selected));
        option(col,"Choose voice",voice,this::chooseSpeechVoice);
        category(col,"Playback");
        option(col,"Reading speed",speedLabel(readingSpeed),()->speedSheet("Reading speed","audio:speed",readingSpeed));
        if(isThai(study.source))option(col,"Tone Flow speed",speedLabel(flowSpeed),()->speedSheet("Tone Flow speed","audio:flowSpeed",flowSpeed));
        option(col,"Pronunciation speed",speedLabel(prefs.getFloat(study.key("audio:pronunciation"),1f)),
                ()->speedSheet("Pronunciation speed","audio:pronunciation",prefs.getFloat(study.key("audio:pronunciation"),1f)));
        if(study.thai())option(col,"Tone Flow mode",natural?"Natural speech":"Learning",()->sheetMenu("Tone Flow",
            new String[]{"Learning","Natural speech"},natural?1:0,i->{chooseFlow(i==1);showSettings();}));
        gap(col,14);volumeSlider(col);divider(col);
        option(col,"Sequence, pauses & repeat",audioMode,this::audioSettings);
        numberOption(col,"Sleep timer","settings:sleep",0,0,720,"minutes");
        optionNote(col,"Pause continuous playback after this interval. Use 0 to turn off.");
        category(col,"In the reader");
        flag(col,"Paragraph pronunciation","Show a speaker beside each paragraph.",study.key("settings:speakText"),true);
        flag(col,"Translation pronunciation","Show a play button for translated paragraphs.",study.key("settings:speakTarget"),false);
        flag(col,"Auto-pronunciation","Speak each word you tap.",study.key("settings:speakTap"),false);
    }
    private void chooseSpeechVoice(){
        if(!ttsReady){toast("Speech engine is not ready");return;}
        TextToSpeech engine=primarySpeech;
        io.execute(()->{
            TreeMap<String,List<String>> voices=new TreeMap<>();
            Set<android.speech.tts.Voice> all=engine.getVoices();
            if(all!=null)for(android.speech.tts.Voice voice:all){
                if(voice.isNetworkConnectionRequired()||(voice.getFeatures()!=null&&voice.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)))continue;
                voices.computeIfAbsent(voice.getLocale().getLanguage(),k->new ArrayList<>()).add(voice.getName());
            }
            runOnUiThread(()->{
                if(isDestroyed()||primarySpeech!=engine||screen!=3||section!=3)return;
                for(String code:new String[]{study.from,study.to,"si","th"})voices.computeIfAbsent(code,k->new ArrayList<>());
                List<String> langs=new ArrayList<>(voices.keySet());
                langs.remove(study.from);langs.add(0,study.from);
                String[] labels=new String[langs.size()];
                for(int i=0;i<labels.length;i++)labels[i]=StudyProfile.name(langs.get(i));
                sheetMenu("Voice language",labels,i->voiceChoices(langs.get(i),voices.get(langs.get(i))));
            });
        });
    }
    private void installVoices(){
        Intent intent=new Intent(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA);
        String engine=prefs.getString("settings:engine",null);
        if(engine!=null)intent.setPackage(engine);
        try{startActivity(intent);}
        catch(ActivityNotFoundException missing){
            try{startActivity(new Intent("com.android.settings.TTS_SETTINGS"));}
            catch(ActivityNotFoundException e){toast("Choose a speech engine in Android settings.");}
        }
    }
    private void voiceChoices(String code,List<String> names){
        String key="settings:voice:"+code,language=StudyProfile.name(code);
        LinearLayout form=studioForm();
        boolean variants=alternateAvailable(locale(code));
        boolean nativeVoices=!names.isEmpty();
        if(variants){names.add(VoiceStyle.MALE);names.add(VoiceStyle.FEMALE);}
        if(names.isEmpty()){
            add(form,text("No offline voice found for "+language+". Install voice data or choose another speech engine.",14,ink,false));
            add(form,link("Install voice data",this::installVoices));
            add(form,text("For extra offline voices, install eSpeak NG and open it once. Then return to SerenReader.",14,muted,false));
            add(form,link("Get eSpeak NG",()->openUrl("https://github.com/espeak-ng/espeak-ng/releases/latest")));
            formSheet(language+" voices",form,"Done",Dialog::dismiss);return;
        }
        add(form,text("Preview a voice, then tap its name to use it. Use the pencil to label voices your phone doesn’t identify.",14,muted,false));
        String sample=code.equals("si")?"ආයුබෝවන්. ඔබට කොහොමද?":code.equals("th")?"สวัสดี วันนี้สบายดีไหม":code.equals("en")?"Welcome. Let's read together.":new Locale(code).getDisplayLanguage(new Locale(code));
        Collections.sort(names);if(nativeVoices)names.add(0,"");
        Dialog[] dialog=new Dialog[1];
        for(int i=0;i<names.size();i++){
            String name=names.get(i),id=name.toLowerCase(Locale.ROOT);
            String labelKey=key+":label:"+prefs.getString("settings:engine","")+":"+name;
            String kind=prefs.getString(labelKey,VoiceStyle.label(id));
            boolean variant=VoiceStyle.variant(name);
            String label=variant?kind:name.isEmpty()?"System default":kind+" "+i;
            LinearLayout row=horizontal(),info=vertical();
            boolean active=prefs.getString(key,nativeVoices?"":VoiceStyle.FEMALE).equals(name);
            TextView title=text((active?"✓  ":"")+label,16,active?accent:ink,active);
            add(info,title);
            if(!name.isEmpty())add(info,text(variant?"eSpeak NG · Offline":"On device",12,muted,false));
            info.setPadding(0,d(10),0,d(10));info.setMinimumHeight(d(52));
            touch(info,Color.TRANSPARENT,6,()->{
                if(audioPlaying||held)pauseAudio();
                preparedLanguage=null;prefs.edit().putString(key,name).apply();
                dialog[0].dismiss();if(screen==3&&section==SettingsDirectory.AUDIO)showSettings();toast(language+" · "+title.getText());
            });
            weight(row,info);
            if(!name.isEmpty()&&!variant){
                int number=i;
                row.addView(iconButton("pencil","Label voice "+number,()->sheetMenu("Voice "+number,
                    new String[]{"Female","Male","Use automatic label"},choice->{
                        String value=choice==0?"Female":choice==1?"Male":null;
                        prefs.edit().putString(labelKey,value).apply();
                        title.setText((active?"✓  ":"")+(value==null?VoiceStyle.label(id):value)+" "+number);
                    })));
            }
            row.addView(iconButton("audio","Preview "+label,()->{
                pauseAudio();preparedLanguage=null;
                tts=variant?alternateSpeech:primarySpeech;
                if(!ttsReady||tts==null||tts.setLanguage(locale(code))<0){toast("Voice unavailable");return;}
                if(!variant&&!name.isEmpty()){
                    Set<android.speech.tts.Voice> all=tts.getVoices();
                    android.speech.tts.Voice voice=all==null?null:all.stream().filter(v->name.equals(v.getName())&&!v.isNetworkConnectionRequired()).findFirst().orElse(null);
                    if(voice==null||tts.setVoice(voice)<0){toast("Voice unavailable");return;}
                }
                tts.setSpeechRate(1f);
                if(tts.speak(VoiceStyle.speech(name,sample),TextToSpeech.QUEUE_FLUSH,null,"lingua-preview")==TextToSpeech.ERROR)toast("Preview unavailable");
            }));
            add(form,row);divider(form);
        }
        if(!variants)add(form,link("More voices · eSpeak NG",()->openUrl("https://github.com/espeak-ng/espeak-ng/releases/latest")));
        add(form,link("Install voice data",this::installVoices));
        dialog[0]=formSheet(language+" voices",form,"Done",Dialog::dismiss);
    }
    private void volumeSlider(LinearLayout col){
        int volume=prefs.getInt("settings:volume",100);
        LinearLayout row=horizontal();
        row.setTag("Volume");weight(row,text(ui("Volume"),Design.BODY,ink,false));TextView value=text(volume+"%",Design.LABEL,accent,true);row.addView(value);add(col,row);
        playbackSlider(col,"Volume",100,volume,p->{value.setText(p+"%");prefs.edit().putInt("settings:volume",p).apply();});
    }
    private Bundle speechParameters(String language){
        String voice=prefs.getString("settings:voice:"+locale(language).getLanguage(),"");
        if(!voice.isEmpty()&&!VoiceStyle.variant(voice)){
            Set<android.speech.tts.Voice> voices=tts.getVoices();
            if(voices!=null)for(android.speech.tts.Voice v:voices)if(v.getName().equals(voice)&&!v.isNetworkConnectionRequired()){tts.setVoice(v);break;}
        }
        Bundle params=new Bundle();params.putFloat(TextToSpeech.Engine.KEY_PARAM_VOLUME,prefs.getInt("settings:volume",100)/100f);return params;
    }
    private final Runnable sleepStop=()->{pauseAudio();toast("Sleep timer finished");};
    private void scheduleSleep(){
        mainHandler.removeCallbacks(sleepStop);int mins=prefs.getInt("settings:sleep",0);
        if(mins>0)mainHandler.postDelayed(sleepStop,mins*60000L);
    }
    private boolean cachedOnly(){return "Cached only".equals(prefs.getString("settings:auto","Translation"));}
    private static final String GEMINI_TAPS="settings:geminiTaps";
    private boolean geminiOnTap(){
        return prefs.getBoolean(GEMINI_TAPS,false)&&!Ai.freeOnly.getAsBoolean()
            &&prefs.getBoolean("settings:enabled:Translation",true);
    }
    private String wordAction(){
        if(geminiOnTap())return "Translation";
        String name=prefs.getString("settings:word",prefs.getBoolean("dict:default",true)?"Dictionary":"Meaning");
        return prefs.getBoolean("settings:enabled:"+name,true)?name:"Dictionary";
    }
    private void translatorOptions(LinearLayout col){
        category(col,"Translation services");
        int keys=0;for(String provider:Ai.PROVIDERS)if(!providerProfile(provider).key.isEmpty())keys++;
        option(col,"Translation accounts & keys",keys==0?"Set up":unit(keys,"key","keys"),this::profilesMenu);
        option(col,"Translation speed","Test a sample",this::speedMenu);
        flag(col,"Free models only","Allow Google ML Kit and approved free OpenRouter models only.","ai:freeOnly",false);
        option(col,"AI actions","",()->settingsPage(SettingsDirectory.ACTIONS));
        option(col,"Word lookup",prefs.getString("settings:height","Standard"),()->settingsPage(SettingsDirectory.PANEL));
        category(col,"Word taps");
        flag(col,"Gemini on tap","Send the word and its sentence to Gemini for translations, explanations and definitions.",GEMINI_TAPS,false);
        if(geminiOnTap()){
            if(!providerProfile("Gemini").ready())option(col,"Set up Gemini","",()->profileEditor("Gemini",this::showSettings));
            flag(col,"Open Dictionary first","Show local meanings while Gemini prepares the study tabs.","settings:dictionaryFirst",true);
            optionNote(col,"Saved answers open without another request.");
        }else{
            if(Ai.freeOnly.getAsBoolean())optionNote(col,"Gemini is paused while Free models only is on.");
            option(col,"Word action",wordAction(),()->pickOption("Word action",new String[]{"Dictionary","Translation","Meaning","Listen"},name->{
                prefs.edit().putString("settings:word",name).putBoolean("settings:enabled:"+name,true).apply();showSettings();
            }));
            service(col,"word");
        }
        category(col,"Paragraphs");
        flag(col,"Show available translations","Use Auto AI in Reading tools to translate missing paragraphs.","parallel",true);
        flag(col,"Translation instead of original","Keep the original when a translation is missing.","reader:translationOnly",false);
        choice(col,"Paragraph action","settings:text","Translation","Translation","Compare","Listen");service(col,"paragraph");
        category(col,"Automatic translation");note(col,"For Auto AI and offline preparation");
        choice(col,"Automatic action","settings:auto","Translation","Translation","Cached only");service(col,"automatic");
        option(col,"Request limits","",this::prefetchSettings);
        category(col,"Translator screen");note(col,"In Dictionary lookup");
        choice(col,"Translator action","settings:translator","Translation","Translation","Definition");service(col,"translator");
        if(current==null){
            option(col,"Compare providers","Add a book to compare",this::chooseAdd);
            return;
        }
        option(col,"Compare providers","",()->compareModels(current,Math.max(0,Math.min(current.paragraphs.size()-1,prefs.getInt("paragraph:"+current.id,0)))));
        optionNote(col,"Compare providers using the bookmarked paragraph in "+current.title+". Review the request before sending.");
    }
    private void service(LinearLayout col,String task){
        Ai.Config c=task.equals("translator")&&"Definition".equals(prefs.getString("settings:translator","Translation"))?definitionProfile():config(task);boolean inherits=task.equals("automatic")||task.equals("translator");
        String name=task.equals("automatic")?"Automatic service":task.equals("translator")?"Translator service":task.equals("word")?"Word service":"Paragraph service";
        option(col,name,c.ready()?c.provider:"Set up",()->{
            if(!inherits){editProvider(task,"Choose service");return;}
            String other=task.equals("automatic")?"paragraph":"word";
            sheetMenu("Service",new String[]{"Use "+other+" service","Choose separately"},n->{
                if(n==0){prefs.edit().remove("settings:device:"+task).remove(task+":provider").remove(task+":shared").remove(task+":modelOverride").apply();showSettings();}
                else editProvider(task,"Choose service");
            });
        });
        if(c.ready())optionNote(col,(c.device()?"On device · Free":c.model)+(inherits&&!prefs.contains("settings:device:"+task)&&!prefs.contains(task+":provider")?" · linked":""));
    }
    private boolean alternativeText(Book b,int i){
        String action=prefs.getString("settings:text","Translation");
        if(action.equals("Compare"))compareModels(b,i);
        else if(action.equals("Listen"))speak(b.paragraphs.get(i),b.source);
        else return false;
        return true;
    }
    private static final class StudioAction {
        final String id,title,prompt;final JSONObject custom;
        StudioAction(String key,String label,String instructions,JSONObject data){id=key;title=label;prompt=instructions;custom=data;}
    }
    private List<StudioAction> orderedActions(boolean enabledOnly){
        Map<String,StudioAction> actions=new LinkedHashMap<>();
        for(int i=0;i<STUDIO_ACTIONS.length;i++){
            String name=STUDIO_ACTIONS[i];
            if(!study.thai()&&"Thai tones & particles".equals(name))continue;
            actions.put(name,new StudioAction(name,name,STUDIO_PROMPTS[i],null));
        }
        JSONArray custom=customActions();
        for(int i=0;i<custom.length();i++){
            JSONObject j=custom.optJSONObject(i);if(j==null)continue;
            String id="custom:"+j.optString("id","legacy:"+j.optString("title")+":"+j.optString("prompt").hashCode());
            actions.put(id,new StudioAction(id,j.optString("title"),j.optString("prompt"),j));
        }
        List<StudioAction> ordered=new ArrayList<>();
        try{
            JSONArray order=new JSONArray(prefs.getString(study.key("settings:order"),"[]"));
            for(int i=0;i<order.length();i++){StudioAction a=actions.remove(order.optString(i));if(a!=null)ordered.add(a);}
        }catch(JSONException ignored){}
        ordered.addAll(actions.values());
        if(enabledOnly)ordered.removeIf(a->!prefs.getBoolean("settings:enabled:"+a.id,true));
        return ordered;
    }
    private void moveAction(List<StudioAction> actions,StudioAction action,int dest){
        if(dest<0||dest>=actions.size()||dest==actions.indexOf(action))return;
        actions.remove(action);actions.add(dest,action);JSONArray ids=new JSONArray();
        for(StudioAction item:actions)ids.put(item.id);
        prefs.edit().putString(study.key("settings:order"),ids.toString()).apply();showSettings();
    }
    private void actionOptions(LinearLayout col){
        note(col,"Choose actions for the reader’s AI menu. Drag a handle or tap it to move an action.");
        List<StudioAction> actions=orderedActions(false);
        LinearLayout list=vertical();add(col,list);
        for(StudioAction a:actions){
            LinearLayout row=horizontal();TextView handle=link("⠿",()->{
                int index=actions.indexOf(a);
                sheetMenu(a.title,new String[]{"Move up","Move down","Move to top","Move to bottom"},n->moveAction(actions,a,n==0?index-1:n==1?index+1:n==2?0:actions.size()-1));
            });
            handle.setContentDescription("Move "+a.title);handle.setTextSize(21);handle.setTextColor(muted);
            handle.setOnTouchListener(new View.OnTouchListener(){
                float start;boolean dragging;
                public boolean onTouch(View view,MotionEvent e){
                    float delta=e.getRawY()-start;
                    switch(e.getActionMasked()){
                        case MotionEvent.ACTION_DOWN:start=e.getRawY();dragging=false;view.getParent().requestDisallowInterceptTouchEvent(true);return true;
                        case MotionEvent.ACTION_MOVE:
                            if(Math.abs(delta)>d(6))dragging=true;
                            if(dragging){row.setTranslationY(delta);row.setTranslationZ(1);row.setBackgroundColor(bg);}return true;
                        case MotionEvent.ACTION_CANCEL:case MotionEvent.ACTION_UP:
                            row.setTranslationY(0);row.setTranslationZ(0);row.setBackgroundColor(Color.TRANSPARENT);
                            if(e.getActionMasked()==MotionEvent.ACTION_CANCEL)return true;
                            if(!dragging){view.performClick();return true;}
                            int dest=0;float center=row.getTop()+row.getHeight()/2f+delta;
                            while(dest<list.getChildCount()-1&&center>list.getChildAt(dest).getBottom())dest++;
                            moveAction(actions,a,dest);return true;
                    }return true;
                }
            });
            row.addView(handle);weight(row,text(a.title,15,ink,false));
            CheckBox check=new CheckBox(this);check.setContentDescription(a.title);check.setButtonTintList(ColorStateList.valueOf(accent));
            String key="settings:enabled:"+a.id;check.setChecked(prefs.getBoolean(key,true));check.setMinHeight(d(48));check.setMinWidth(d(48));
            check.setOnCheckedChangeListener((v,on)->{
                if(!on&&orderedActions(true).size()<=1){v.setChecked(true);toast("Keep one action enabled");return;}
                if(!on&&a.id.equals(wordAction())){
                    prefs.edit().putBoolean(GEMINI_TAPS,false).putString("settings:word","Dictionary").apply();toast("Word taps now open Dictionary");
                }
                prefs.edit().putBoolean(key,on).apply();
            });row.addView(check);touch(row,Color.TRANSPARENT,6,check::toggle);add(list,row);
        }
        gap(col,10);option(col,"Create action","",()->customEditor(customActions().length()));
        option(col,"Edit custom actions","",this::customMenu);
        option(col,"Meaning review model",config("research").provider,()->editProvider("research","Meaning review model"));
    }
    private void numberOption(LinearLayout col,String label,String key,int def,int min,int max,String unit){
        int value=prefs.getInt(key,def);
        option(col,label,value==0?"Off":value+" "+ui(unit),()->{
            LinearLayout form=studioForm();EditText input=studioField(form,ui(unit)+" ("+min+"–"+max+")",String.valueOf(value),false);
            input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
            formSheet(ui(label),form,dlg->{
                try{int next=Integer.parseInt(input.getText().toString());if(next<min||next>max)throw new NumberFormatException();
                    prefs.edit().putInt(key,next).apply();dlg.dismiss();showSettings();
                }catch(NumberFormatException e){input.setError(min+"–"+max);}
            });
        });
    }
    private void storageOptions(LinearLayout col){
        category(col,"Backup & data");
        option(col,"Create backup","",()->backupAction(0));option(col,"Import backup","",()->backupAction(1));
        option(col,"Vocabulary import & export","JSON",()->sheetMenu(ui("Vocabulary import & export"),new String[]{"Export vocabulary","Import vocabulary"},i->backupAction(2+i)));
        category(col,"Advanced");
        choice(col,"Text encoding","settings:encoding","UTF-8",ENCODINGS);
        optionNote(col,"Default for new text files. Existing books and drafts keep their settings.");
        option(col,"Manage storage","Temporary files",()->confirmSheet("Delete temporary files?","Remove the downloaded installer and temporary AI results. Prepared translations, books, words and dictionaries stay on this device.","Delete",()->{
            cache.edit().clear().apply();File file=updateFile();toast(!file.exists()||file.delete()?"Temporary files cleared":"Could not remove installer");
        }));
        option(col,"Reset settings","",()->confirmSheet("Reset settings?","Restore reading, audio, interface, action and connection defaults. Keep provider profiles, free-only safeguards, custom actions and library data.","Reset",()->{
            SharedPreferences.Editor edit=prefs.edit();
            for(String key:prefs.getAll().keySet())if(SettingRules.resettable(key))edit.remove(key);
            edit.apply();parallel=true;readerSize=Design.THAI;initSpeech();settingsPage(0);
        }));
    }
    private void aboutOptions(LinearLayout col){
        category(col,"Software update");
        option(col,"Check for updates",hasUpdate()?ui("Update available"):installedVersion(),this::checkUpdates);
        flag(col,"Automatic update checks","Check about every 12 hours, even when closed. You choose when to install.","settings:autoUpdates",true);
        flag(col,"Download updates automatically","With automatic checks on, download signed updates on unmetered connections. You approve installation.","settings:autoDownload",true);
        option(col,"Update notifications",getSystemService(NotificationManager.class).areNotificationsEnabled()?"On":"Off",this::enableAlerts);
        if(!prefs.getString("update:token","").isEmpty())option(col,"Remove old update token","",()->confirmSheet("Remove token?","Public updates work without a token.","Remove",()->{prefs.edit().remove("update:token").apply();showSettings();}));
        option(col,"What’s new",installedVersion(),()->showReleaseNotes(false));
        option(col,"Release page","GitHub",()->openUrl(OnlineBooks.RELEASE));
        category(col,"About app");
        option(col,"Help","",this::settingsHelp);
        option(col,"Typography & icon credits","",this::visualCredits);
        option(col,"Privacy policy","",this::privacyNotice);
        category(col,"Privacy");
        flag(col,"Usage analytics","Count screen visits on this device.","settings:usage",false);
        flag(col,"Crash reports","Keep the exception type and location locally.","settings:crash",false);
        option(col,"Local diagnostics","",()->{
            StringBuilder report=new StringBuilder();
            String[] screens={"Library","Reader","Dictionary","Settings","Editor","Catalogue","Review","Progress","Read shelf"};
            for(int i=0;i<screens.length;i++)report.append(screens[i]).append(" · ").append(prefs.getInt("diagnostic:"+i,0)).append("\n");
            report.append("Last crash · ").append(prefs.getString("diagnostic:last","None"));
            confirmSheet("Local diagnostics",report.toString(),"Clear",()->{
                SharedPreferences.Editor edit=prefs.edit();for(String k:prefs.getAll().keySet())if(k.startsWith("diagnostic:"))edit.remove(k);edit.apply();
            });
        });
    }
    private void settingsHelp(){
        LinearLayout form=studioForm();
        for(String[] pair:new String[][]{
            {"Start reading","Add a book in Library. Tap a word while reading, or select a phrase to save it in your personal dictionary."},
            {"Build your dictionary","Open Research to copy a prompt into ChatGPT. Come back to paste the reply, or review it after Google Sheets syncs."},
            {"Practise","Open Study in Dictionary to review saved words or learn a supported alphabet."},
            {"Read offline","Download a dictionary in Languages. Your books and saved entries stay available offline."}}){
            add(form,sectionTitle(ui(pair[0])));gap(form,6);note(form,pair[1]);gap(form,10);
        }
        formSheet(ui("Help"),form,"Done",Dialog::dismiss);
    }
    private void privacyNotice(){
        alert().setTitle(ui("Privacy policy")).setMessage("Books, reading positions, tap recommendations and vocabulary are stored on this device. Optional diagnostics stay here too. Backups you export contain reading data, without API keys.\n\nGoogle ML Kit downloads language models and translates on device. Google may collect SDK diagnostics. Cloud AI requests send selected text and relevant context to your chosen provider. Gemini on tap can send a request when you select a word. Linking Google Sheets allows vocabulary and research to sync with your spreadsheet. Network voices may send speech text to the speech engine. Online dictionaries, catalogues, public downloads and updates contact their respective services.").setPositiveButton("Done",null).show();
    }
    private static synchronized void installDiagnostics(SharedPreferences store){
        if(diagnosticsReady)return;
        Thread.UncaughtExceptionHandler previous=Thread.getDefaultUncaughtExceptionHandler();if(previous==null)return;
        Thread.setDefaultUncaughtExceptionHandler((thread,error)->{
            try{
                if(store.getBoolean("settings:crash",false)){
                    StackTraceElement[] stack=error.getStackTrace();
                    store.edit().putString("diagnostic:last",error.getClass().getSimpleName()+(stack.length==0?"":" · "+stack[0])).commit();
                }
            }finally{previous.uncaughtException(thread,error);}
        });diagnosticsReady=true;
    }
    private static boolean diagnosticsReady;
    private JSONArray taps(){
        try{return new JSONArray(prefs.getString("recommendations","[]"));}catch(JSONException ignored){return new JSONArray();}
    }
    private void recordTap(Book book,String word){
        if(word.length()>100||findEntry(book,word)!=null)return;
        try{
            JSONArray history=taps();String id=personalIdentity(book.source,book.target,word);int count=1;
            for(int i=history.length()-1;i>=0;i--){
                JSONObject entry=history.optJSONObject(i);
                if(entry!=null&&id.equals(entry.optString("id"))){count=entry.optInt("count")+1;history.remove(i);break;}
            }
            history.put(new JSONObject().put("word",word).put("id",id).put("count",count));
            while(history.length()>250)history.remove(0);
            prefs.edit().putString("recommendations",history.toString()).apply();
        }catch(JSONException ignored){}
    }
    @Override public boolean dispatchKeyEvent(KeyEvent e){
        int key=e.getKeyCode();
        if(screen==1&&readerScroll!=null&&appearanceFrame==null&&dictionaryFrame==null&&prefs.getBoolean("reader:keys",false)
                &&(key==KeyEvent.KEYCODE_VOLUME_UP||key==KeyEvent.KEYCODE_VOLUME_DOWN)){
            if(e.getAction()==KeyEvent.ACTION_DOWN&&e.getRepeatCount()==0){
                int dir=key==KeyEvent.KEYCODE_VOLUME_DOWN?1:-1;
                if(readerScroll.canScrollVertically(dir)){
                    int dy=dir*Math.max(d(48),readerScroll.getHeight()-d(36));
                    if(motion())readerScroll.smoothScrollBy(0,dy);else readerScroll.scrollBy(0,dy);
                }else if(!continuousReading()&&page+dir>=0&&page+dir<pageCount(current))jumpParagraph((page+dir)*PAGE);
            }return true;
        }
        return super.dispatchKeyEvent(e);
    }
    private Ai.Config actionProfile(StudioAction action,Ai.Config fallback){
        JSONObject j=action.custom;if(j==null||j.optString("provider").isEmpty())return fallback;
        Ai.Config c=providerProfile(j.optString("provider"));
        return new Ai.Config(c.provider,DictionaryFormats.first(j.optString("model"),c.model),c.key);
    }
    private void visualCredits(){actionMenu("Typography & icons",new String[]{"book","files","file-text"},new String[]{"Noto fonts · SIL OFL 1.1","Lucide 0.456.0 · ISC / Feather notices","View packaged license notices"},i->{if(i==0)openUrl("https://fonts.google.com/noto");else if(i==1)openUrl("https://lucide.dev/license");else{LinearLayout content=studioForm();try{String[] files=getAssets().list("notices");if(files!=null)for(String f:files){if(!f.endsWith(".txt"))continue;add(content,text(f,Design.LABEL,ink,true));try(InputStream in=getAssets().open("notices/"+f)){TextView notice=text(read(in,150000),Design.CAPTION,muted,false);notice.setTextIsSelectable(true);add(content,notice);}gap(content,12);}}catch(Exception ex){add(content,text("Notices unavailable in this build",Design.BODY,muted,false));}Dialog dialog=new Dialog(this);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);LinearLayout shell=vertical();shell.setBackground(sheetShape());LinearLayout header=horizontal();header.setPadding(d(16),0,d(8),0);weight(header,text("Open-source notices",Design.SECTION,ink,true));header.addView(iconButton("close","Close",dialog::dismiss));add(shell,header);shell.addView(studioScroll(content),new LinearLayout.LayoutParams(-1,0,1));dialog.setContentView(shell);showSheet(dialog,panelHeight(.8f));}});}
    private void editProvider(String task,String title){selectProvider(task,title,()->{if(screen==3)showSettings();});}

    private EditText field(String hint,String value){EditText e=new EditText(this);e.setTextColor(ink);e.setHintTextColor(muted);e.setTextSize(Design.BODY);e.setTypeface(type().ui(value,false));e.setSingleLine(true);e.setMinHeight(d(Design.TOUCH));e.setHint(hint);e.setText(value);e.setPadding(d(Design.X3),d(Design.X2),d(Design.X3),d(Design.X2));GradientDrawable fieldBg=shape(paper,Design.RADIUS);fieldBg.setStroke(1,line);GradientDrawable focused=shape(paper,Design.RADIUS);focused.setStroke(d(1),accent);android.graphics.drawable.StateListDrawable states=new android.graphics.drawable.StateListDrawable();states.addState(new int[]{android.R.attr.state_focused},focused);states.addState(new int[]{},fieldBg);e.setBackground(states);return e;}

    private static String read(InputStream in,int limit)throws IOException{ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] a=new byte[8192];int n;while((n=in.read(a))!=-1){if(b.size()+n>limit)throw new IOException("Text file is too large for this prototype");b.write(a,0,n);}return b.toString("UTF-8");}
    @Override protected void onActivityResult(int req,int result,Intent data){super.onActivityResult(req,result,data);if(req==601||req==602){pictureResult(req==602,result,data);return;}
        if(req==SYNC_AUTH){
            if(!pilotBusy)return;
            // A failed Google resolution can carry an ApiException even with RESULT_CANCELED.
            if(data==null){pilotAuthFailure(null);return;}
            try{
                String token=Identity.getAuthorizationClient(this).getAuthorizationResultFromIntent(data).getAccessToken();
                if(result!=RESULT_OK||token==null||token.isEmpty()){pilotAuthFailure(null);return;}
                pilotAccess(token);
            }catch(Exception ex){pilotAuthFailure(ex);}
            return;
        }
        if(req==SHEETS_AUTH){
            if(result!=RESULT_OK||data==null){clearSheetRequest();return;}
            try{finishSheetAccess(Identity.getAuthorizationClient(this).getAuthorizationResultFromIntent(data).getAccessToken());}
            catch(Exception e){sheetAuthError();}
            return;
        }
        if(req>=190&&req<=196){if(result==RESULT_OK&&data!=null&&data.getData()!=null)researchResult(req,data.getData());return;}if(req>=CSV_ALL&&req<=PDF_FILTERED){if(result==RESULT_OK&&data!=null&&data.getData()!=null)exportWords(req,data.getData());return;}if(req==DICT_IMPORT){if(result==RESULT_OK&&data!=null&&data.getData()!=null)importDictionaryResult(data.getData());return;}if(req>=EXPORT_BACKUP&&req<=IMPORT_WORDS){if(result==RESULT_OK&&data!=null&&data.getData()!=null)portableResult(req,data.getData());return;}if(req==INSTALL_ACCESS){if(getPackageManager().canRequestPackageInstalls())launchInstaller();else toast("Installation permission not granted. You can still download in your browser.");return;}if(req==FULL_BOOK){if(result==RESULT_OK&&data!=null&&data.getData()!=null)importWholeBook(data.getData());return;}if(req==BOOK_TEXT){if(result==RESULT_OK&&data!=null&&data.getData()!=null)handleBookFile(data.getData());return;}if(req==FONT_IMPORT||req==WALLPAPER_IMPORT){if(result==RESULT_OK&&data!=null&&data.getData()!=null)importAppearance(req,data.getData());return;}if(req!=IMPORT||result!=RESULT_OK||data==null||data.getData()==null)return;android.net.Uri uri=data.getData();String title="Imported text";try(android.database.Cursor cursor=getContentResolver().query(uri,null,null,null,null)){if(cursor!=null&&cursor.moveToFirst()){int i=cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);if(i>=0)title=cursor.getString(i).replaceFirst("(?i)\\.txt$","");}}catch(Exception ignored){}final String fileTitle=title;io.execute(()->{try(InputStream in=getContentResolver().openInputStream(uri)){if(in==null)throw new IOException("Cannot open file");String content=read(in,2_000_000).replace("\uFEFF","").trim();if(content.isEmpty())throw new IOException("File is empty");runOnUiThread(()->importDialog(fileTitle,content));}catch(Exception e){runOnUiThread(()->toast(e.getMessage()));}});}
    private void importDialog(String title,String content){LinearLayout form=vertical();form.setPadding(d(20),0,d(20),d(10));EditText name=field("Book title",title),source=field("Source language (name or BCP-47 tag)",study.suggested("",content)),target=field("Translation language",study.target);add(form,name);gap(form,8);add(form,source);gap(form,8);add(form,target);alert().setTitle("Add to your library").setView(form).setNegativeButton("Cancel",null).setPositiveButton("Import",(a,b)->{String n=name.getText().toString().trim(),s=source.getText().toString().trim(),t=target.getText().toString().trim();if(n.isEmpty()||s.isEmpty()||t.isEmpty()){toast("All fields are required");return;}ArrayList<String> p=new ArrayList<>();for(String chunk:content.split("\\r?\\n+")){String z=chunk.trim();if(!z.isEmpty())splitParagraph(p,z,locale(s));}if(p.isEmpty()){toast("No text found");return;}Book book=new Book(UUID.randomUUID().toString(),n,s,t,p);try{saveBook(book);books.add(book);if(current==null)selectCurrentBook();showLibrary();}catch(Exception e){toast("Could not save book");}}).show();}
    private void splitParagraph(ArrayList<String> out,String value,Locale loc){
        if(value.length()<=1800){out.add(value);return;}
        BreakIterator it=BreakIterator.getWordInstance(loc);it.setText(value);int start=0;
        while(start<value.length()){int end=Math.min(start+1800,value.length());if(end<value.length()){int boundary=it.preceding(end+1);if(boundary>start)end=boundary;else {BreakIterator chars=BreakIterator.getCharacterInstance(loc);chars.setText(value);end=chars.following(start);if(end==BreakIterator.DONE)end=value.length();}}String part=value.substring(start,end).trim();if(!part.isEmpty())out.add(part);start=end;}
    }
    // Reader-specific settings; global application preferences remain unchanged.
    // Continue using the existing night profile. Keep legacy day choices intact on disk.
    private String ap(String key){return "reader:dark:"+key;}
    private void migrateReaderPalette(){
        if(prefs.getBoolean("migration:editorialPalette2",false))return;
        android.content.SharedPreferences.Editor e=prefs.edit();
        for(String mode:new String[]{"light","dark"}){String prefix="reader:"+mode+":";
            if(prefs.getString(prefix+"preset","Classic").equals("Forest"))e.putString(prefix+"preset","Classic");
            for(String role:ReaderPalette.ROLES){String key=prefix+"color:"+role;if(prefs.contains(key)&&ReaderPalette.greenTint(prefs.getInt(key,0)))e.remove(key);}
        }e.putBoolean("migration:editorialPalette2",true).apply();
    }
    private int readerColor(String role,int fallback){return prefs.getInt(ap("color:"+role),fallback);}
    private int themeBackground(){
        return switch(prefs.getString(ap("preset"),"Classic")){
            case "Paper" -> hex("#28241F");
            case "Slate" -> hex("#222C34");
            case "High contrast" -> Color.BLACK;
            default -> Design.DARK_BG;
        };
    }
    private int themeInk(){return prefs.getString(ap("preset"),"Classic").equals("High contrast")?Color.WHITE:Design.DARK_INK;}
    private CoverPalette matchedPage;
    private String samplingCover="";
    private int samplingGeneration=-1;
    private String matchKey(){return "matchCover:"+current.id;}
    private boolean matchEnabled(){return current!=null&&prefs.getBoolean(matchKey(),false);}
    private static CoverPalette.Art sampleJacket(Bitmap image){
        Bitmap scaled=Bitmap.createScaledBitmap(image,42,60,true);
        int[] pixels=new int[42*60];
        scaled.getPixels(pixels,0,42,0,0,42,60);
        if(scaled!=image)scaled.recycle();
        return new CoverPalette.Art(pixels);
    }
    private final android.util.LruCache<String,CoverPalette.Art> coverArt=new android.util.LruCache<>(5);
    private CoverPalette.Art jacketArt(){
        return jacketArt(current,art->{
            if(appearanceFrame!=null&&appearancePage.isEmpty())renderAppearance();
            else if(matchEnabled())refreshLiveReader();
        });
    }
    private CoverPalette.Art jacketArt(Book book,java.util.function.Consumer<CoverPalette.Art> display){
        String name=book.cover,key=name.isEmpty()?"illustration:"+book.id:name;
        CoverPalette.Art ready=coverArt.get(key);
        if(ready!=null)return ready;
        if(name.isEmpty()){
            Bitmap sample=Bitmap.createBitmap(CoverPalette.W,CoverPalette.H,Bitmap.Config.ARGB_8888);
            ShelfCover illustration=new ShelfCover(this,book.id);
            illustration.layout(0,0,sample.getWidth(),sample.getHeight());
            illustration.draw(new Canvas(sample));
            CoverPalette.Art generated=sampleJacket(sample);
            coverArt.put(key,generated);
            return generated;
        }
        int token=generation;
        if(samplingGeneration!=token||!samplingCover.equals(name)){
            samplingGeneration=token;samplingCover=name;
            pictureIo.execute(()->{
                Bitmap image=smallCover(name,false);
                if(image==null)return;
                CoverPalette.Art art=sampleJacket(image);
                image.recycle();
                coverArt.put(key,art);
                runOnUiThread(()->{
                    if(isDestroyed()||isFinishing()||token!=generation||!name.equals(book.cover))return;
                    display.accept(art);
                });
            });
        }
        return null;
    }
    private CoverPalette themePreview(){
        CoverPalette.Art art=jacketArt();
        if(art==null)return null;
        int level=prefs.getInt("coverLevel:"+current.id,1);
        if(matchedPage!=null&&matchedPage.art==art&&matchedPage.level==level&&matchedPage.night)return matchedPage;
        return new CoverPalette(art,true,level);
    }
    private void fadeSurface(View view,android.graphics.drawable.Drawable next){
        android.graphics.drawable.Drawable old=view.getBackground();
        if(old instanceof android.graphics.drawable.TransitionDrawable)
            old=((android.graphics.drawable.TransitionDrawable)old).getDrawable(1);
        if(old!=null&&view.isShown()&&motion()){
            android.graphics.drawable.TransitionDrawable fade=new android.graphics.drawable.TransitionDrawable(
                new android.graphics.drawable.Drawable[]{old,next});
            view.setBackground(fade);fade.startTransition(220);
        }else view.setBackground(next);
    }
    private BitmapDrawable atmosphere(int[] pixels){
        Bitmap image=Bitmap.createBitmap(pixels,CoverPalette.W,pixels.length/CoverPalette.W,Bitmap.Config.ARGB_8888);
        BitmapDrawable result=new BitmapDrawable(getResources(),image);
        result.setFilterBitmap(true);result.setGravity(Gravity.FILL);return result;
    }
    private void readerSky(){
        if(readerChrome==null||matchedPage==null)return;
        readerChrome.setBackground(atmosphere(matchedPage.header));
        if(readerProgress!=null)readerProgress.setProgressTintList(ColorStateList.valueOf(matchedPage.saved));
    }
    private void coverIntensity(LinearLayout col){
        String key="coverLevel:"+current.id;
        int level=prefs.getInt(key,1);
        SeekBar seek=new SeekBar(this);seek.setMax(2);seek.setProgress(level);
        seek.setMinimumHeight(d(48));seek.setThumbTintList(ColorStateList.valueOf(accent));
        seek.setProgressTintList(ColorStateList.valueOf(accent));seek.setProgressBackgroundTintList(ColorStateList.valueOf(line));
        String[] labels={"Subtle","Balanced","Immersive"};
        seek.setContentDescription("Cover intensity, "+labels[level]);
        LinearLayout names=horizontal();
        TextView[] choices=new TextView[3];
        for(int i=0;i<3;i++){
            int n=i;
            TextView label=link(labels[i],()->seek.setProgress(n));
            label.setPadding(0,0,0,0);label.setTextSize(Design.LABEL);
            label.setTextColor(level==i?accent:muted);label.setSelected(level==i);
            label.setTypeface(type().ui(label.getText(),level==i));choices[i]=label;
            weight(names,label);
        }
        add(col,names);
        LinearLayout lineRow=horizontal();int inset=Math.max(0,getResources().getConfiguration().screenWidthDp/6-22);
        lineRow.setPadding(d(inset),0,d(inset),0);weight(lineRow,seek);add(col,lineRow);divider(col);
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar bar,int n,boolean user){
                prefs.edit().putInt(key,n).apply();
                refreshLiveReader();
                bar.setContentDescription("Cover intensity, "+labels[n]);
                for(int i=0;i<3;i++){
                    choices[i].setSelected(n==i);choices[i].setTextColor(n==i?accent:muted);
                    choices[i].setTypeface(type().ui(choices[i].getText(),n==i));
                }
            }
            public void onStartTrackingTouch(SeekBar bar){}
            public void onStopTrackingTouch(SeekBar bar){}
        });
    }
    private AtmospherePalette readingPalette;
    // Resolve both layers from the same book choices, even before a cover loads.
    private AmbientMode readingAtmosphere(){
        AmbientMode mode=atmosphereMode();
        if(mode==AmbientMode.STILLNESS||!prefs.getBoolean(mode.reading,true)||matchEnabled()
                ||prefs.contains(ap("color:Background"))||!"None".equals(prefs.getString(ap("wallpaper"),"None"))
                ||!"Classic".equals(prefs.getString(ap("preset"),"Classic")))return AmbientMode.STILLNESS;
        return mode;
    }
    private AtmospherePalette readingPalette(AmbientMode mode){
        if(mode==AmbientMode.STILLNESS||!prefs.getBoolean(mode.matchText,false))return null;
        return switch(mode){
            case FIREFLIES -> switch(glowChoice()){
                case Fireflies.AMBER -> AtmospherePalette.AMBER;
                case Fireflies.GREEN -> AtmospherePalette.FERN;
                default -> AtmospherePalette.GROVE;
            };
            case GALAXY -> AtmospherePalette.GALAXY;
            case STARLIGHT -> AtmospherePalette.STARLIGHT;
            case OLD_LIBRARY -> AtmospherePalette.LIBRARY;
            case MOONLIGHT -> AtmospherePalette.MOONLIGHT;
            default -> null;
        };
    }
    private void readerColors(){
        colors();
        readingPalette=readingPalette(readingAtmosphere());
        matchedPage=matchEnabled()?themePreview():null;
        if(matchedPage!=null){
            bg=matchedPage.background;paper=matchedPage.surface;
            line=matchedPage.line;tint=matchedPage.tint;
        }else if(readingPalette!=null){
            bg=readingPalette.background;paper=readingPalette.surface;
            ink=readingPalette.text;muted=readingPalette.translation;
            line=readingPalette.line;tint=readingPalette.highlight;
        }
        accent=roleColor("Buttons");
    }
    private void coverThemeControl(LinearLayout col){
        CoverPalette preview=matchedPage!=null?matchedPage:themePreview();
        LinearLayout row=horizontal(),details=vertical(),swatches=horizontal();
        row.setPadding(d(4),d(12),d(4),d(12));
        row.addView(cover(current,false),d(35),d(50));space(row,14);
        add(details,text("Match book cover",Design.BODY,ink,true));gap(details,5);
        if(preview!=null)for(int colour:preview.swatches){
            View swatch=new View(this);swatch.setBackground(shape(colour,2));swatches.addView(swatch,d(11),d(12));space(swatches,3);
        }
        space(swatches,5);weight(swatches,text("This book only",Design.CAPTION,muted,false));
        add(details,swatches);weight(row,details);space(row,8);
        Switch toggle=new Switch(this);toggle.setChecked(matchEnabled());
        toggle.setContentDescription("Match book cover for "+current.title);
        toggle.setMinHeight(d(48));toggle.setMinWidth(d(48));
        toggle.setThumbTintList(ColorStateList.valueOf(toggle.isChecked()&&preview!=null?preview.buttons:muted));
        toggle.setTrackTintList(ColorStateList.valueOf(toggle.isChecked()&&preview!=null?preview.highlight:line));
        toggle.setOnCheckedChangeListener((button,on)->{
            prefs.edit().putBoolean(matchKey(),on).apply();
            renderAppearance();
        });
        row.addView(toggle);touch(row,Color.TRANSPARENT,Design.RADIUS,toggle::toggle);
        row.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        add(col,row);divider(col);
    }
    private void appearanceHome(LinearLayout col){
        coverThemeControl(col);
        if(!matchEnabled()){
            AmbientMode mode=readingAtmosphere();
            if(mode!=AmbientMode.STILLNESS)
                flag(col,"Match text to atmosphere",mode.label,mode.matchText,false,on->renderAppearance());
            optionRow(col,"Theme",prefs.getString(ap("preset"),"Classic"),()->changeAppearance("Theme"));
            optionRow(col,"Colours","",()->changeAppearance("Colours"));
            optionRow(col,"Wallpaper",prefs.getString(ap("wallpaper"),"None"),()->changeAppearance("Wallpaper"));
        }else{
            coverIntensity(col);
        }
        optionRow(col,"Fonts & languages","",()->changeAppearance("Fonts"));
        if(isThai(current.source))optionRow(col,"Thai word spacing",wordSpacing(current),()->changeAppearance("Word spacing"));
        optionRow(col,"Paragraph","",()->changeAppearance("Paragraph"));
        optionRow(col,"Clean reading preset","",this::cleanReadingPreset);
    }


    private int colorDefault(String role){
        if(screen==1&&readingPalette!=null)return readingPalette.role(role);
        return switch(role){
            case "Background" -> themeBackground();
            case "Translation" -> Design.DARK_MUTED;
            case "Buttons" -> Design.DARK_ACCENT;
            case "Saved words" -> hex("#F6D37A");
            case "Learned words" -> hex("#A4B7D1");
            case "Highlighting" -> hex("#354A65");
            default -> themeInk();
        };
    }
    private int roleColor(String role){return screen==1&&matchedPage!=null?matchedPage.role(role):readerColor(role,colorDefault(role));}
    private String langKey(String lang){return "typography:"+(lang.equals("Default")?"default":locale(lang).toLanguageTag())+":";}
    private String fontPref(String lang,String field,String fallback){return prefs.getString(langKey(lang)+field,prefs.getString(langKey("Default")+field,fallback));}
    private float numberPref(String lang,String field,float fallback){return prefs.getFloat(langKey(lang)+field,prefs.getFloat(langKey("Default")+field,fallback));}
    private Typeface readingFont(String lang){String family=fontPref(lang,"font","Editorial");Typeface editorial=type().choice(family,locale(lang).getLanguage());if(editorial!=null)return editorial;if(family.startsWith("Imported:")){String file=family.substring(9);try{return Typeface.createFromFile(new File(getFilesDir(),file));}catch(Exception ignored){return Typeface.DEFAULT;}}switch(family){case "Serif":return Typeface.create("serif",Typeface.NORMAL);case "Sans serif":return Typeface.create("sans-serif",Typeface.NORMAL);case "Light":return Typeface.create("sans-serif-light",Typeface.NORMAL);case "Medium":return Typeface.create("sans-serif-medium",Typeface.NORMAL);case "Condensed":return Typeface.create("sans-serif-condensed",Typeface.NORMAL);case "Monospace":return Typeface.MONOSPACE;default:return Typeface.DEFAULT;}}
    private float readingDefault(String lang,boolean translation){return translation?Design.TRANSLATION:locale(lang).getLanguage().equals("th")?readerSize:Math.min(readerSize,Design.READING);}
    private float readingSpacing(String lang,boolean translation){return translation?2:locale(lang).getLanguage().equals("th")?4:3;}
    private void styleReading(TextView v,String lang,boolean translation){v.setTypeface(readingFont(lang));v.setTextLocale(locale(lang));v.setTextSize(numberPref(lang,"size",readingDefault(lang,translation)));v.setLineSpacing(d(numberPref(lang,"spacing",readingSpacing(lang,translation))),1.02f);v.setTextColor(roleColor(translation?"Translation":"Text"));v.setHighlightColor(roleColor("Highlighting"));String align=fontPref(lang,"align","Start");v.setGravity((align.equals("Center")?Gravity.CENTER_HORIZONTAL:align.equals("End")?Gravity.END:Gravity.START)|Gravity.TOP);v.setJustificationMode(align.equals("Justified")?android.graphics.text.LineBreaker.JUSTIFICATION_MODE_INTER_WORD:android.graphics.text.LineBreaker.JUSTIFICATION_MODE_NONE);v.setIncludeFontPadding(true);}
    private String learnedKey(Book b,String word){return "learned:"+locale(b.source).toLanguageTag()+":"+word;}
    private boolean savedWord(Book b,String word){return findEntry(b,word)!=null;}
    private final String[] presets={"Classic","Paper","Slate","High contrast"};
    private final String[] wallpapers={"None","Fine paper","Linen","Parchment","Custom image"};
    private Bitmap wallpaperBitmap(){String choice=prefs.getString(ap("wallpaper"),"None");if(choice.equals("None"))return null;if(choice.equals("Custom image")){try{return BitmapFactory.decodeFile(new File(getFilesDir(),prefs.getString(ap("image"),"missing")).getPath());}catch(Exception ignored){return null;}}int size=d(160);Bitmap b=Bitmap.createBitmap(size,size,Bitmap.Config.ARGB_8888);int[] px=new int[size*size];Random r=new Random(913);int base=roleColor("Background");for(int y=0;y<size;y++)for(int x=0;x<size;x++){int noise=r.nextInt(13)-6;if(choice.equals("Linen"))noise+=(x%4==0||y%4==0)?-7:1;if(choice.equals("Parchment"))noise+=(int)(5*Math.sin(x*.06)*Math.cos(y*.05));px[y*size+x]=Color.rgb(Math.max(0,Math.min(255,Color.red(base)+noise)),Math.max(0,Math.min(255,Color.green(base)+noise)),Math.max(0,Math.min(255,Color.blue(base)+noise)));}b.setPixels(px,0,size,0,0,size,size);return b;}
    private void applyWallpaper(View v){
        if(matchedPage!=null){fadeSurface(v,atmosphere(matchedPage.page));return;}
        Bitmap b=wallpaperBitmap();if(b==null){fadeSurface(v,new android.graphics.drawable.ColorDrawable(roleColor("Background")));return;}BitmapDrawable drawable=new BitmapDrawable(getResources(),b);if(!prefs.getString(ap("wallpaper"),"None").equals("Custom image")){drawable.setTileModeXY(Shader.TileMode.REPEAT,Shader.TileMode.REPEAT);}else{drawable.setGravity(Gravity.FILL);}v.setBackground(drawable);}
    private final class BookScroll extends ScrollView {
        private final ReaderTap tap=new ReaderTap(ViewConfiguration.get(getContext()).getScaledTouchSlop(),
            ViewConfiguration.getLongPressTimeout());
        private final android.graphics.Rect bounds=new android.graphics.Rect();
        BookScroll(){super(MainActivity.this);}

        private boolean onParagraphControl(MotionEvent event){
            for(LiveRow row:liveRows){
                if(row.actions.isShown()&&row.actions.getGlobalVisibleRect(bounds)
                    &&bounds.contains((int)event.getRawX(),(int)event.getRawY()))return true;
            }
            return false;
        }

        @Override public boolean dispatchTouchEvent(MotionEvent event){
            int action=event.getActionMasked();
            if(dictionaryFrame==null||readerScroll!=this||event.getPointerCount()!=1){
                tap.cancel();
            }else if(action==MotionEvent.ACTION_DOWN){
                tap.cancel();
                if(!onParagraphControl(event))tap.begin(event.getX(),event.getY(),event.getEventTime());
            }else if(action==MotionEvent.ACTION_MOVE){
                tap.move(event.getX(),event.getY());
            }else if(action==MotionEvent.ACTION_CANCEL){
                tap.cancel();
            }else if(action==MotionEvent.ACTION_UP&&tap.finish(event.getX(),event.getY(),event.getEventTime())){
                // Give the child its normal drag and long-press events, but no second lookup on release.
                MotionEvent cancel=MotionEvent.obtain(event);
                cancel.setAction(MotionEvent.ACTION_CANCEL);
                try{super.dispatchTouchEvent(cancel);}finally{cancel.recycle();}
                for(LiveRow row:liveRows){
                    TextView v=row.original;
                    if(!v.isShown()||!v.getGlobalVisibleRect(bounds)||!bounds.contains((int)event.getRawX(),(int)event.getRawY()))continue;
                    int[] loc=new int[2];v.getLocationOnScreen(loc);
                    float x=event.getRawX()-loc[0]-v.getTotalPaddingLeft()+v.getScrollX();
                    int y=(int)event.getRawY()-loc[1]-v.getTotalPaddingTop()+v.getScrollY();
                    android.text.Layout layout=v.getLayout();
                    if(layout==null||y<0||y>=layout.getHeight())break;
                    int ln=layout.getLineForVertical(y);
                    if(x<layout.getLineLeft(ln)||x>=layout.getLineRight(ln))break;
                    int off=layout.getOffsetForHorizontal(ln,x);
                    if(off>layout.getLineStart(ln)&&layout.getPrimaryHorizontal(off)>x&&layout.getParagraphDirection(ln)>0)off--;
                    if(lookupWord(row.book,row.index,tappedOffset(v,off)))return true;
                    break;
                }
                closeDictionary();
                return true;
            }
            return super.dispatchTouchEvent(event);
        }
    }
    private ScrollView readerScroll;
    private void redrawReader(){ReaderAnchor a=captureAnchor();if(a!=null)pendingParagraph=a.index;openReader();if(a!=null)restoreAnchor(a,true);}
    // Appearance is an inline split view, not a modal or a separate sample.
    private LinearLayout appearanceFrame,appearanceHeader,appearanceContent,readerColumn,readerChrome,readerFooter,readerModes;
    private final ArrayList<TextView> readerModeOptions=new ArrayList<>();
    private String appearancePage="",appearanceLang="Default",wallpaperState="";
    private String pendingAppearanceKey="";
    private static final int FONT_IMPORT=12, WALLPAPER_IMPORT=13;
    private LinearLayout dictionaryFrame;
    private int panelHeight(float fraction){int h=root.getHeight()-root.getPaddingTop()-root.getPaddingBottom();if(h<=0)h=getResources().getDisplayMetrics().heightPixels-d(56);return Math.min(Math.max(d(120),h-d(96)),Math.max(d(120),(int)(h*fraction)));}
    private View dragHandle(LinearLayout frame,Runnable dismiss){FrameLayout target=new FrameLayout(this);target.setMinimumHeight(d(24));View bar=new View(this);bar.setBackground(shape(muted,2));bar.setAlpha(.45f);target.addView(bar,new FrameLayout.LayoutParams(d(28),d(3),Gravity.CENTER));target.setContentDescription("Resize panel. Tap to expand or collapse; drag down to dismiss.");target.setFocusable(true);target.setOnClickListener(v->resizePanel(frame,frame==dictionaryFrame?nextLookupHeight(frame.getHeight()):frame.getHeight()<panelHeight(.60f)?panelHeight(.72f):panelHeight(.46f)));final float[] start={0};final int[] height={0};final boolean[] drag={false};final ReaderAnchor[] anchored={null};target.setOnTouchListener((v,e)->{switch(e.getActionMasked()){case MotionEvent.ACTION_DOWN:if(panelAnimator!=null)panelAnimator.cancel();anchored[0]=captureAnchor();start[0]=e.getRawY();height[0]=frame.getHeight();drag[0]=false;return true;case MotionEvent.ACTION_MOVE:float dy=e.getRawY()-start[0];if(Math.abs(dy)>d(6))drag[0]=true;if(drag[0]){readerLayoutBusy=true;setPanelHeight(frame,Math.max(d(72),Math.min(panelHeight(.78f),height[0]-(int)dy)));}return true;case MotionEvent.ACTION_UP:if(!drag[0]){v.performClick();return true;}int h=frame.getHeight();if(frame==dictionaryFrame){
            int stop=ReaderLookup.snap(h,lookupHeight(0),lookupHeight(1),lookupHeight(2));
            if(stop<0)dismiss.run();else resizePanel(frame,lookupHeight(stop),anchored[0]);return true;
        }if(h<panelHeight(.28f)){dismiss.run();return true;}resizePanel(frame,h<panelHeight(.57f)?panelHeight(.50f):panelHeight(.72f),anchored[0]);return true;case MotionEvent.ACTION_CANCEL:resizePanel(frame,height[0],anchored[0]);return true;}return true;});return target;}
    private void setPanelHeight(View frame,int h){if(frame.getParent()!=root)return;ViewGroup.LayoutParams lp=frame.getLayoutParams();lp.height=h;frame.setLayoutParams(lp);}
    private android.animation.ValueAnimator panelAnimator;
    private void resizePanel(View frame,int h){resizePanel(frame,h,captureAnchor());}
    private void resizePanel(View frame,int h,ReaderAnchor a){if(frame.getParent()!=root)return;if(panelAnimator!=null)panelAnimator.cancel();if(!motion()){setPanelHeight(frame,h);restoreAnchor(a,false);return;}readerLayoutBusy=true;android.animation.ValueAnimator anim=android.animation.ValueAnimator.ofInt(frame.getHeight(),h);panelAnimator=anim;anim.setDuration(180);anim.setInterpolator(SharedMotion.EASE);anim.addUpdateListener(v->setPanelHeight(frame,(Integer)v.getAnimatedValue()));anim.addListener(new android.animation.AnimatorListenerAdapter(){public void onAnimationEnd(android.animation.Animator value){if(panelAnimator==anim){panelAnimator=null;if(frame.getParent()==root)restoreAnchor(a,false);}}});anim.start();}
    private void mountDictionary(LinearLayout shell){
        ReaderAnchor a=captureAnchor();boolean fresh=dictionaryFrame==null;
        String mode=prefs.getString("settings:height","Standard");
        int h=lookupHeight(mode.equals("Expanded")?2:mode.equals("Compact")?0:1);
        if(!fresh&&dictionaryFrame.getHeight()>0)h=dictionaryFrame.getHeight();
        if(!fresh){
            if(panelAnimator!=null)panelAnimator.cancel();
            root.removeView(dictionaryFrame);
        }
        if(audioBar!=null)audioBar.setVisibility(View.GONE);
        if(atmosphereScene!=null)atmosphereScene.panel=shell;
        dictionaryFrame=shell;shell.setElevation(0);if(readerFooter!=null)readerFooter.setVisibility(View.GONE);if(readerModes!=null)((View)readerModes.getParent()).setVisibility(View.GONE);root.addView(shell,new LinearLayout.LayoutParams(-1,h));restoreAnchor(a,false);if(fresh)enter(shell,18,false,185);else enter(shell,0,false,115);
        // Carry the selection colour into the top edge of the inspector, aligned to the tapped word.
        if(selectedIndex>=0&&selectedStart>=0){
            View marker=new View(this);
            marker.setBackground(shape(accent,2));marker.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            shell.addView(marker,0,new LinearLayout.LayoutParams(d(30),d(2)));
            androidx.core.view.OneShotPreDrawListener.add(shell,()->{
                if(dictionaryFrame!=shell||selectedStart<0)return;
                float x=shell.getWidth()/2f;
                for(LiveRow row:liveRows)if(row.index==selectedIndex){
                    TextView t=row.original;android.text.Layout layout=t.getLayout();
                    if(layout==null)break;
                    int from=displayStart(t,selectedStart),z=displayEnd(t,selectedEnd);
                    if(from<0||z>t.length()||z<from)break;
                    int[] loc=new int[2],host=new int[2];t.getLocationInWindow(loc);shell.getLocationInWindow(host);
                    float start=layout.getPrimaryHorizontal(from);
                    float end=layout.getLineForOffset(from)==layout.getLineForOffset(z)?layout.getPrimaryHorizontal(z):start;
                    x=loc[0]-host[0]+t.getTotalPaddingLeft()+(start+end)/2;break;
                }
                marker.setX(Math.max(d(20),Math.min(shell.getWidth()-d(50),x-d(15))));
                if(motion()){marker.setScaleX(.25f);marker.animate().scaleX(1).setDuration(175).setInterpolator(SharedMotion.EASE).start();}
            });
        }
    }
    private void closeDictionary(){if(dictionaryFrame==null)return;ReaderAnchor a=captureAnchor();root.removeView(dictionaryFrame);dictionaryFrame=null;if(atmosphereScene!=null)atmosphereScene.panel=null;if(audioBar!=null)audioBar.setVisibility(View.VISIBLE);selectedIndex=selectedStart=selectedEnd=-1;updateLookupHighlight();if(readerFooter!=null)readerFooter.setVisibility(View.VISIBLE);if(readerModes!=null)((View)readerModes.getParent()).setVisibility(View.VISIBLE);restoreAnchor(a,false);}
    /** Material behaviour, Lingua visual layer. Limited to option menus for now. */
    private void showDraggableMenu(Dialog dialog,LinearLayout shell,int height){
        CoordinatorLayout container=new CoordinatorLayout(this);container.setBackgroundColor(Color.TRANSPARENT);
        View outside=new View(this);outside.setContentDescription("Dismiss menu");outside.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);outside.setOnClickListener(v->dialog.dismiss());container.addView(outside,new CoordinatorLayout.LayoutParams(-1,-1));
        BottomSheetBehavior<LinearLayout> behavior=new BottomSheetBehavior<>();behavior.setFitToContents(true);behavior.setHideable(true);behavior.setSkipCollapsed(true);behavior.setDraggable(true);behavior.setPeekHeight(height);behavior.setState(BottomSheetBehavior.STATE_EXPANDED);
        CoordinatorLayout.LayoutParams lp=new CoordinatorLayout.LayoutParams(-1,height);lp.setBehavior(behavior);container.addView(shell,lp);shell.setClickable(true);
        behavior.addBottomSheetCallback(new BottomSheetBehavior.BottomSheetCallback(){@Override public void onStateChanged(View view,int state){if(state==BottomSheetBehavior.STATE_HIDDEN&&dialog.isShowing())dialog.dismiss();}@Override public void onSlide(View view,float offset){}});
        dialog.setContentView(container);
        if(atmosphereScene!=null)atmosphereScene.menu(dialog,shell);
        Window w=dialog.getWindow();if(w!=null){w.setBackgroundDrawableResource(android.R.color.transparent);w.addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);w.setDimAmount(.30f);w.setGravity(Gravity.BOTTOM);w.setWindowAnimations(0);}dialog.show();if(w!=null){w.setLayout(-1,-1);w.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE);}if(motion())androidx.core.view.OneShotPreDrawListener.add(shell,()->{if(dialog.isShowing())enter(shell,12,false,SharedMotion.CHANGE);});
    }
    private void sheetMenu(String title,String[] items,java.util.function.IntConsumer choice){
        sheetMenu(title,items,-2,choice);
    }
    private void sheetMenu(String title,String[] items,int selected,java.util.function.IntConsumer choice){
        ToolMenu menu=new ToolMenu(title);
        LinearLayout options=vertical();
        if(items.length>12){
            EditText search=shelfSearch("Search options","");
            watchField(search,value->{
                String query=value.trim().toLowerCase(Locale.ROOT);
                int visible=0;
                for(int i=0;i<items.length;i++){
                    boolean match=items[i].toLowerCase(Locale.ROOT).contains(query);
                    if(match)visible++;
                    options.getChildAt(i).setVisibility(match?View.VISIBLE:View.GONE);
                }
                options.getChildAt(items.length).setVisibility(visible==0?View.VISIBLE:View.GONE);
                ((NestedScrollView)menu.rows.getParent()).scrollTo(0,0);
            });
            LinearLayout.LayoutParams inset=new LinearLayout.LayoutParams(-1,-2);
            inset.setMargins(d(20),d(4),d(20),d(8));
            menu.shell.addView(clearableSearch(search),menu.shell.getChildCount()-1,inset);
        }
        if(items.length==0)add(options,text("No options available",14,muted,false));
        for(int n=0;n<items.length;n++){
            int index=n;
            LinearLayout item=vertical();
            Runnable choose=()->{menu.dialog.dismiss();choice.accept(index);};
            if(selected!=-2)choiceRow(item,items[n],selected==n,choose);
            else toolRow(item,null,items[n],false,choose);
            if(n<items.length-1)divider(item);
            add(options,item);
        }
        if(items.length>12){
            TextView empty=text("No matches. Try a shorter search or clear the search box.",Design.BODY,muted,false);empty.setPadding(0,d(16),0,d(16));empty.setVisibility(View.GONE);add(options,empty);
        }
        add(menu.rows,options);
        menu.show();
    }
    private LinearLayout contentSheet(int maxHeight,int percent){
        LinearLayout shell=new LinearLayout(this){
            @Override protected void onMeasure(int width,int height){
                int cap=Math.min(d(maxHeight),getResources().getDisplayMetrics().heightPixels*percent/100);
                if(MeasureSpec.getMode(height)!=MeasureSpec.UNSPECIFIED)cap=Math.min(cap,MeasureSpec.getSize(height));
                super.onMeasure(width,MeasureSpec.makeMeasureSpec(cap,MeasureSpec.AT_MOST));
            }
        };
        shell.setOrientation(LinearLayout.VERTICAL);
        return shell;
    }
    private void confirmSheet(String title,String message,String action,Runnable confirmed){Dialog dialog=new Dialog(this);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);LinearLayout shell=contentSheet(440,80);shell.setBackground(sheetShape());shell.setPadding(d(20),d(8),d(20),d(4));LinearLayout head=horizontal();weight(head,sectionTitle(title));if(Build.VERSION.SDK_INT>=28)shell.setAccessibilityPaneTitle(title);head.addView(iconButton("close","Cancel",dialog::dismiss));add(shell,head);divider(shell);LinearLayout content=vertical();TextView detail=text(message,14,muted,false);detail.setPadding(0,d(12),0,d(12));add(content,detail);ScrollView sc=studioScroll(content);shell.addView(sc,new LinearLayout.LayoutParams(-1,0,1));divider(shell);LinearLayout footer=horizontal();footer.addView(inspectorAction("Cancel",dialog::dismiss));flexible(footer);footer.addView(inspectorAction(action,()->{dialog.dismiss();confirmed.run();}));add(shell,footer);dialog.setContentView(shell);showSheet(dialog,ViewGroup.LayoutParams.WRAP_CONTENT,false);}
    private void formSheet(String title,LinearLayout form,java.util.function.Consumer<Dialog> save){formSheet(title,form,"Save",save);}
    private Dialog formSheet(String title,LinearLayout form,String action,java.util.function.Consumer<Dialog> save){
        return formSheet(title,form,action,save,null);
    }
    private Dialog formSheet(String title,LinearLayout form,String action,java.util.function.Consumer<Dialog> save,EntryPages pages){
        return formSheet(title,form,action,save,pages,null);
    }
    private Dialog formSheet(String title,LinearLayout form,String action,java.util.function.Consumer<Dialog> save,EntryPages pages,View choices){
        Dialog dialog=new Dialog(this);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout shell=contentSheet(680,85);
        shell.setBackground(sheetShape());LinearLayout header=horizontal();header.setPadding(d(20),d(4),d(8),0);weight(header,sectionTitle(title));
        if(Build.VERSION.SDK_INT>=28)shell.setAccessibilityPaneTitle(title);
        boolean done=action.equals("Done")||action.equals(ui("Done"));
        boolean linked=pages!=null&&!exploration.isEmpty();
        if(linked)header.addView(iconButton("back","Return to previous entry",dialog::dismiss),0);
        else header.addView(iconButton("close",ui(done?"Close":"Cancel"),dialog::dismiss));
        add(shell,header);divider(shell);
        ScrollView sc=pages!=null&&pages.paged()?pages.viewport():studioScroll(form);
        shell.addView(sc,new LinearLayout.LayoutParams(-1,0,1));divider(shell);
        LinearLayout footer=horizontal();footer.setPadding(d(16),0,d(16),0);
        if(choices!=null){choices.setPadding(d(12),0,d(12),0);add(shell,choices);}
        if(pages!=null&&pages.paged())pages.controls(footer);
        if(!done){
            footer.setPadding(d(20),d(8),d(20),d(8));
            add(footer,action(action,true,()->save.accept(dialog)));
        }else{if(pages==null||!pages.paged())flexible(footer);else space(footer,16);footer.addView(link(action,()->save.accept(dialog)));}
        add(shell,footer);shell.setFocusableInTouchMode(true);shell.requestFocus();dialog.setContentView(shell);showSheet(dialog,ViewGroup.LayoutParams.WRAP_CONTENT,!title.equals(ui("Atmosphere")));if(dialog.getWindow()!=null)dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);return dialog;}
    private final ArrayList<LiveRow> liveRows=new ArrayList<>();
    private static final class LiveRow {
        final Book book;final int index;final TextView original,translation,chapter,phrase;
        final LinearLayout translate;
        TextView inline;boolean inlineOpen,inlineBusy,inlineReady;
        final LinearLayout actions,audio,panel;final View separator;final boolean followed;
        String spans="";boolean manuallyShown=false;ProgressBar loading;TextView readingLine;ImageView attribution;LinearLayout targetAudio;
        LiveRow(Book b,int i,TextView o,TextView t,TextView c,LinearLayout a,LinearLayout au,LinearLayout tr,TextView ph,LinearLayout p,View sep,boolean f){
            book=b;index=i;original=o;translation=t;chapter=c;actions=a;audio=au;translate=tr;phrase=ph;panel=p;separator=sep;followed=f;
        }
    }
    private TextView readerLink(String title,Runnable click){TextView v=link(title,click);v.setTextSize(Design.LABEL);v.setTypeface(type().ui(title,false));return v;}
    private float sideInset(String side){return prefs.getFloat("reader:"+side,prefs.getFloat("reader:margin",Design.INSET));}
    private void setReaderInsets(){if(readerColumn!=null){int l=d(sideInset("left")),r=d(sideInset("right")),v=d(prefs.getFloat("reader:vertical",12));if(readerColumn.getPaddingLeft()!=l||readerColumn.getPaddingRight()!=r||readerColumn.getPaddingTop()!=v||readerColumn.getPaddingBottom()!=v)readerColumn.setPadding(l,v,r,v);}}
    private void refreshReaderWallpaper(){
        if(readerScroll==null)return;
        String wallpaper=prefs.getString(ap("wallpaper"),"None");
        AmbientMode mode=readingAtmosphere();
        int colour=roleColor("Background");
        boolean show=mode!=AmbientMode.STILLNESS;
        String key=System.identityHashCode(matchedPage)+":"+colour+":"+wallpaper+":"+prefs.getString(ap("image"),"")+":"+show;
        if(key.equals(wallpaperState))return;
        wallpaperState=key;
        if(readerLights!=null&&!show){
            if(readerLights.getParent() instanceof ViewGroup host)host.removeView(readerLights);
            readerLights=null;atmosphereScene=null;
        }
        if(readerLights==null){
            root.setBackgroundColor(colour);
            if(show)mountAtmosphere(1);
        }else{
            // Tint the paper under a mounted sky or room without replacing it.
            android.graphics.drawable.Drawable base=root.getBackground();
            if(base instanceof android.graphics.drawable.LayerDrawable layers)base=layers.getDrawable(0);
            if(base instanceof android.graphics.drawable.ColorDrawable page)page.setColor(colour);
        }
        if(show)atmosphereScene.matchInk=readingPalette!=null;
        if(show&&(mode==AmbientMode.MOONLIGHT||mode==AmbientMode.OLD_LIBRARY||mode==AmbientMode.GALAXY&&atmosphereScene.focus>.26f)){
            body.setBackground(null);readerScroll.setBackground(null);
        }else{
            body.setBackgroundColor(colour);applyWallpaper(readerScroll);
        }
    }
    private void applyLiveRow(LiveRow r){applyLiveRow(r,!paragraphTranslation(r.book,r.index).isEmpty());}
    private void applyLiveRow(LiveRow r,boolean has){
        styleReading(r.original,r.book.source,false);styleReading(r.translation,r.book.target,true);
        String signature=roleColor("Text")+":"+roleColor("Highlighting")+":"+roleColor("Saved words")+":"+roleColor("Learned words")+":"+prefs.getFloat("reader:indent",0)+":"+wordSpacing(r.book)+":"+segmentationRevision+":"+prefs.getBoolean("thai:compounds",true);
        if(!signature.equals(r.spans)){r.spans=signature;setReaderText(r.original,r.book,r.index);}
        boolean only=prefs.getBoolean("reader:translationOnly",false);
        r.original.setVisibility(only&&has&&!r.inlineOpen?View.GONE:View.VISIBLE);
        r.translation.setVisibility(parallel||only&&has||r.manuallyShown?View.VISIBLE:View.GONE);
        r.attribution.setVisibility(has&&r.translation.getVisibility()==View.VISIBLE&&isGoogleResult(r.book,r.index,r.translation.getText())?View.VISIBLE:View.GONE);
        if(!has){r.translation.setTextSize(Design.LABEL);if(!r.manuallyShown)r.translation.setVisibility(View.GONE);else r.translation.setVisibility(View.VISIBLE);}
        if(r.readingLine!=null){boolean show=isThai(r.book.source)&&prefs.getBoolean("thai:readingLine",false)&&r.original.getVisibility()==View.VISIBLE;r.readingLine.setVisibility(show?View.VISIBLE:View.GONE);if(show){String line=pronunciationLine(r.book,r.index);if(!line.contentEquals(r.readingLine.getText()))r.readingLine.setText(line);r.readingLine.setTextColor(roleColor("Translation"));}}if(r.chapter!=null)r.chapter.setTextColor(roleColor("Text"));
        r.original.setHighlightColor(roleColor("Highlighting"));boolean menus=!prefs.getBoolean("reader:hideMarginMenus",true);
        r.audio.setVisibility(prefs.getBoolean(study.key("settings:speakText"),true)?View.VISIBLE:View.GONE);
        r.targetAudio.setVisibility(has&&prefs.getBoolean(study.key("settings:speakTarget"),false)?View.VISIBLE:View.GONE);
        r.translate.setVisibility(prefs.getBoolean("reader:hideGemini",false)?View.GONE:View.VISIBLE);
        r.inline.setVisibility(r.inlineOpen?View.VISIBLE:View.GONE);
        if(r.inlineOpen){
            r.translation.setVisibility(View.GONE);r.attribution.setVisibility(View.GONE);
            r.targetAudio.setVisibility(r.inlineReady&&prefs.getBoolean(study.key("settings:speakTarget"),false)?View.VISIBLE:View.GONE);
            styleReading(r.inline,r.book.target,true);
            if(!r.inlineReady)r.inline.setTextSize(13);
        }
        Glyph symbol=(Glyph)r.translate.getChildAt(0);
        String kind=r.inlineOpen?"next":"languages";
        if(!kind.equals(symbol.kind))symbol.setKind(kind);
        symbol.setRotation(r.inlineOpen?-90:0);symbol.color=accent;symbol.invalidate();
        r.translate.setContentDescription((r.inlineOpen?"Hide Gemini translation":"Translate with Gemini")+", paragraph "+(r.index+1));
        r.phrase.setVisibility(menus?View.VISIBLE:View.GONE);
        r.actions.setVisibility(!immersive&&(menus||r.translate.getVisibility()==View.VISIBLE||r.audio.getVisibility()==View.VISIBLE||r.targetAudio.getVisibility()==View.VISIBLE)?View.VISIBLE:View.GONE);
        r.phrase.setTextColor(accent);
        int iconSize=d(prefs.getFloat("reader:buttonSize",18));if(symbol.getLayoutParams().width!=iconSize)symbol.setLayoutParams(new LinearLayout.LayoutParams(iconSize,iconSize));r.phrase.setTextSize(prefs.getFloat("reader:buttonSize",18));View glyph=r.audio.getChildAt(0);if(glyph instanceof Glyph){((Glyph)glyph).color=accent;glyph.invalidate();ViewGroup.LayoutParams lp=glyph.getLayoutParams();if(lp.width!=iconSize){lp.width=iconSize;lp.height=iconSize;glyph.setLayoutParams(lp);}}
        boolean div=r.followed&&prefs.getBoolean("reader:dividers",false);int gap=r.followed?d(prefs.getFloat("reader:gap",12)):0;
        r.panel.setPadding(0,0,0,gap/2);if(r.followed){LinearLayout.LayoutParams lp=(LinearLayout.LayoutParams)r.separator.getLayoutParams();int h=div?1:0,m=gap-gap/2;if(lp.height!=h||lp.bottomMargin!=m){lp.height=h;lp.bottomMargin=m;r.separator.setLayoutParams(lp);}r.separator.setBackgroundColor(div?line:Color.TRANSPARENT);}
    }
    private void refreshLiveReader(){
        if(readerColumn==null||screen!=1)return;
        int oldInk=ink,oldMuted=muted;
        ReaderAnchor anchor=pendingReflowAnchor!=null?pendingReflowAnchor:captureAnchor();readerColors();setReaderInsets();refreshReaderWallpaper();
        for(LiveRow row:liveRows)applyLiveRow(row);if(audioPlaying)paintSpeech(true);restoreAnchor(anchor,false);recolorReaderChrome(readerChrome,oldInk,oldMuted);recolorReaderChrome(readerFooter,oldInk,oldMuted);readerSky();recolorReaderChrome(audioBar,oldInk,oldMuted);if(audioBar!=null){stylePlayer();updateAudio();}
        getWindow().setStatusBarColor(paper);getWindow().setNavigationBarColor(paper);
        boolean light=Color.luminance(paper)>.5;getWindow().getDecorView().setSystemUiVisibility((light?View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR:0)|(Color.luminance(paper)>.5?View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR:0));
    }
    private void appearance(){
        if(appearanceFrame!=null){closeAppearance();return;}if(dictionaryFrame!=null)closeDictionary();
        if(audioBar!=null){pauseAudio();audioBar.setVisibility(View.GONE);}
        appearancePage="";appearanceLang="Default";
        appearanceFrame=vertical();appearanceFrame.setPadding(d(16),d(4),d(16),d(4));appearanceFrame.setBackground(sheetShape());
        if(atmosphereScene!=null)atmosphereScene.panel=appearanceFrame;
        appearanceFrame.setElevation(d(4));add(appearanceFrame,dragHandle(appearanceFrame,this::closeAppearance));appearanceHeader=vertical();add(appearanceFrame,appearanceHeader);
        ScrollView sc=new ScrollView(this);sc.setVerticalScrollBarEnabled(false);sc.setFillViewport(false);appearanceContent=vertical();sc.addView(appearanceContent);appearanceFrame.addView(sc,new LinearLayout.LayoutParams(-1,0,1));
        int available=root.getHeight()-root.getPaddingTop()-root.getPaddingBottom();if(available<=0)available=getResources().getDisplayMetrics().heightPixels-d(64);
        int height=panelHeight(.48f);
        if(readerChrome!=null)readerChrome.setVisibility(View.GONE);if(readerFooter!=null)readerFooter.setVisibility(View.GONE);
        ReaderAnchor anchor=captureAnchor();root.addView(appearanceFrame,new LinearLayout.LayoutParams(-1,height));renderAppearance();restoreAnchor(anchor,false);enter(appearanceFrame,24,false,240);
    }
    private String appearanceParent(){return appearancePage.equals("Typography")?"Fonts":appearancePage.startsWith("Colour:")?"Colours":"";}
    private boolean returnAppearance;
    private void closeAppearance(){
        if(appearanceFrame==null)return;ReaderAnchor anchor=captureAnchor();root.removeView(appearanceFrame);if(atmosphereScene!=null)atmosphereScene.panel=null;appearanceFrame=null;appearanceHeader=null;appearanceContent=null;
        if(returnAppearance){returnAppearance=false;settingsPage(SettingsDirectory.READING);return;}
        if(audioBar!=null)audioBar.setVisibility(View.VISIBLE);
        // Rebuild chrome only if necessary to adopt the final palette; preserve actual reader position.
        if(readerChrome!=null)readerChrome.setVisibility(View.VISIBLE);if(readerFooter!=null)readerFooter.setVisibility(View.VISIBLE);
        refreshLiveReader();restoreAnchor(anchor,false);if(readerModes!=null){readerModes.setBackgroundColor(Color.TRANSPARENT);for(int i=0;i<readerModeOptions.size();i++){styleTab(readerModeOptions.get(i),(i==1)==parallel);}}
    }
    private void recolorReaderChrome(View v){recolorReaderChrome(v,ink,muted);}
    private void recolorReaderChrome(View v,int oldInk,int oldMuted){if(v==null)return;if(v instanceof Glyph){((Glyph)v).color=accent;v.invalidate();}else if(v instanceof TextView){TextView t=(TextView)v;int old=t.getCurrentTextColor();if(old==oldInk)t.setTextColor(ink);else if(old==oldMuted)t.setTextColor(muted);else t.setTextColor(accent);}else if(v instanceof ProgressBar){((ProgressBar)v).setProgressTintList(ColorStateList.valueOf(accent));((ProgressBar)v).setProgressBackgroundTintList(ColorStateList.valueOf(line));}else if(v instanceof ViewGroup){ViewGroup g=(ViewGroup)v;for(int i=0;i<g.getChildCount();i++)recolorReaderChrome(g.getChildAt(i),oldInk,oldMuted);}if(v==readerFooter||v==readerChrome)v.setBackgroundColor(paper);}
    private void changeAppearance(String sub){if(appearancePage.equals(sub))return;boolean back=sub.equals(appearanceParent());appearancePage=sub;renderAppearance();if(appearanceContent!=null){View parent=(View)appearanceContent.getParent();if(parent instanceof ScrollView)((ScrollView)parent).scrollTo(0,0);enter(appearanceContent,back?-10:10,true,180);}}
    private void optionRow(LinearLayout col,String label,String detail,Runnable onClick){groupRow(col,label,detail,onClick);divider(col);}

    private void choiceRow(LinearLayout parent,String label,boolean selected,Runnable select){
        LinearLayout row=horizontal();row.setMinimumHeight(d(48));row.setSelected(selected);
        TextView name=text(label,Design.BODY,selected?accent:ink,selected);
        name.setPadding(0,d(9),d(12),d(9));weight(row,name);
        if(selected)row.addView(new Glyph("check",accent),d(20),d(20));
        touch(row,Color.TRANSPARENT,6,select);add(parent,row);
    }
    private void choices(LinearLayout col,String[] labels,String selected,java.util.function.Consumer<String> cb){
        for(String label:labels){choiceRow(col,label,label.equals(selected),()->cb.accept(label));divider(col);}
    }
    private void sliderSetting(LinearLayout col,String label,float value,int min,int max,java.util.function.Consumer<Float> cb){
        LinearLayout header=horizontal();weight(header,text(label,Design.LABEL,ink,false));TextView number=text(""+Math.round(value),Design.LABEL,muted,false);header.addView(number);add(col,header);
        SeekBar seek=new SeekBar(this);seek.setMax(max-min);seek.setProgress(Math.max(0,Math.min(max-min,Math.round(value)-min)));seek.setProgressTintList(ColorStateList.valueOf(accent));seek.setThumbTintList(ColorStateList.valueOf(accent));seek.setContentDescription(label);seek.setMinimumHeight(d(48));
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){public void onProgressChanged(SeekBar bar,int n,boolean user){number.setText(""+(n+min));if(user){cb.accept((float)(n+min));refreshLiveReader();}}public void onStartTrackingTouch(SeekBar bar){}public void onStopTrackingTouch(SeekBar bar){}});add(col,seek);gap(col,4);
    }
    private void toggleReader(LinearLayout col,String label,String key){Switch sw=new Switch(this);sw.setText(label);sw.setTextSize(Design.BODY);sw.setTextColor(ink);sw.setThumbTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{accent,muted}));sw.setTrackTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked},new int[]{}},new int[]{tint,line}));sw.setMinHeight(d(48));sw.setChecked(prefs.getBoolean(key,key.equals("reader:hideMarginMenus")));sw.setOnCheckedChangeListener((v,on)->{prefs.edit().putBoolean(key,on).apply();refreshLiveReader();});add(col,sw);divider(col);}
    private void fontGrid(LinearLayout col,String lang,String k){
        ArrayList<String> fonts=new ArrayList<>();fonts.add("Editorial");if(isThai(lang))Collections.addAll(fonts,"Noto Sans Thai Looped","Noto Serif Thai","Noto Sans Thai");else if(EditorialType.latinLanguage(locale(lang).getLanguage()))Collections.addAll(fonts,"Noto Sans","Noto Serif");Collections.addAll(fonts,"System","Serif","Sans serif","Light","Medium","Condensed","Monospace");
        String sample=isThai(lang)?"ความสงบของจิตใจ":EditorialType.latinLanguage(locale(lang).getLanguage())?"A new chapter · ā à â á ǎ":"Aa";
        String active=fontPref(lang,"font","Editorial");if(active.startsWith("Imported:"))add(col,text("Custom font selected",Design.CAPTION,muted,false));
        for(String f:fonts){boolean selected=active.equals(f);LinearLayout row=horizontal();row.setPadding(0,d(7),0,d(7));row.setMinimumHeight(d(48));LinearLayout name=vertical();add(name,text(f,Design.BODY,ink,false));TextView specimen=text(sample,isThai(lang)?19:16,muted,false);Typeface face=type().choice(f,locale(lang).getLanguage());if(face==null){switch(f){case "Serif":face=Typeface.create("serif",Typeface.NORMAL);break;case "Sans serif":face=Typeface.create("sans-serif",Typeface.NORMAL);break;case "Light":face=Typeface.create("sans-serif-light",Typeface.NORMAL);break;case "Medium":face=Typeface.create("sans-serif-medium",Typeface.NORMAL);break;case "Condensed":face=Typeface.create("sans-serif-condensed",Typeface.NORMAL);break;case "Monospace":face=Typeface.MONOSPACE;break;default:face=Typeface.DEFAULT;}}specimen.setTypeface(face);specimen.setIncludeFontPadding(true);add(name,specimen);weight(row,name);if(selected)row.addView(new Glyph("check",accent),new LinearLayout.LayoutParams(d(20),d(20)));row.setSelected(selected);touch(row,Color.TRANSPARENT,Design.RADIUS,()->{prefs.edit().putString(k+"font",f).apply();renderAppearance();});add(col,row);divider(col);}
    }
    private void renderAppearance(){if(appearanceContent==null)return;refreshLiveReader();LinearLayout col=appearanceContent;col.removeAllViews();col.setBackgroundColor(paper);appearanceFrame.setBackground(sheetShape());appearanceHeader.removeAllViews();
        LinearLayout header=horizontal();if(!appearancePage.isEmpty())header.addView(iconButton("back","Back",()->changeAppearance(appearanceParent())));
        String title=appearancePage.isEmpty()?"Reading appearance":appearancePage.equals("Typography")?appearanceLang:appearancePage.startsWith("Colour:")?appearancePage.substring(7):appearancePage;
        weight(header,text(title,Design.SECTION,ink,true));header.addView(readerLink("Done",this::closeAppearance));add(appearanceHeader,header);divider(appearanceHeader);gap(col,8);
        if(appearancePage.startsWith("Colour:")){renderLiveColour(col,appearancePage.substring(7));return;}
        switch(appearancePage){
        case "":appearanceHome(col);break;
        case "Word spacing":choices(col,WordSpacing.MODES,wordSpacing(current),v->{prefs.edit().putString("thai:wordSpacing",v).apply();renderAppearance();});add(col,text("Choose Bars to show a short line between Thai words. The original text stays intact. If a boundary looks wrong, long-press to select the phrase.",Design.CAPTION,muted,false));break;
        case "Colours":for(String role:new String[]{"Background","Text","Translation","Saved words","Buttons","Highlighting","Learned words"}){LinearLayout r=horizontal();weight(r,text(role,16,ink,false));View swatch=new View(this);GradientDrawable sw=shape(roleColor(role),18);sw.setStroke(d(1),line);swatch.setBackground(sw);r.addView(swatch,new LinearLayout.LayoutParams(d(32),d(32)));r.setPadding(d(12),d(8),d(10),d(8));r.setMinimumHeight(d(52));touch(r,Color.TRANSPARENT,12,()->changeAppearance("Colour:"+role)); // ripple applies to row, not swatch
            add(col,r);divider(col);}add(col,link("Reset reader colours",()->{android.content.SharedPreferences.Editor e=prefs.edit();for(String role:new String[]{"Background","Text","Translation","Saved words","Buttons","Highlighting","Learned words"})e.remove(ap("color:"+role));e.apply();renderAppearance();}));break;
        case "Fonts":{LinkedHashSet<String> langs=new LinkedHashSet<>();langs.add(current.source);langs.add(current.target);for(String lang:langs)optionRow(col,lang,fontPref(lang,"font","Editorial").startsWith("Imported:")?"Custom font":fontPref(lang,"font","Editorial"),()->{appearanceLang=lang;changeAppearance("Typography");});add(col,text("These controls apply directly to the languages in the open book. Show parallel text to see translation typography.",Design.CAPTION,muted,false));break;}
        case "Typography":{String l=appearanceLang,k=langKey(l);float baseSize=readingDefault(l,l.equals(current.target));sliderSetting(col,"Text size",numberPref(l,"size",baseSize),12,48,n->prefs.edit().putFloat(k+"size",n).apply());sliderSetting(col,"Line spacing",numberPref(l,"spacing",readingSpacing(l,l.equals(current.target))),0,24,n->prefs.edit().putFloat(k+"spacing",n).apply());add(col,eyebrow("ALIGNMENT"));choices(col,new String[]{"Start","Center","End","Justified"},fontPref(l,"align","Start"),v->{prefs.edit().putString(k+"align",v).apply();renderAppearance();});gap(col,10);add(col,eyebrow("TYPEFACE"));fontGrid(col,l,k);add(col,link("Import font (.ttf / .otf)",()->{pendingAppearanceKey=k+"font";Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,FONT_IMPORT);}));add(col,link("Reset this language",()->{prefs.edit().remove(k+"size").remove(k+"spacing").remove(k+"align").remove(k+"font").apply();renderAppearance();}));break;}
        case "Wallpaper":choices(col,wallpapers,prefs.getString(ap("wallpaper"),"None"),v->{if(v.equals("Custom image")){pendingAppearanceKey=ap("image");Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("image/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,WALLPAPER_IMPORT);}else{prefs.edit().putString(ap("wallpaper"),v).apply();renderAppearance();}});add(col,link("Remove custom wallpaper",()->{prefs.edit().remove(ap("image")).putString(ap("wallpaper"),"None").apply();renderAppearance();}));break;
        case "Paragraph":toggleReader(col,"Hide margin menus (use Reading tools)","reader:hideMarginMenus");toggleReader(col,"Translation only when available","reader:translationOnly");toggleReader(col,"Paragraph dividers","reader:dividers");toggleReader(col,"Hide translation in paragraph menu","reader:hideTranslate");toggleReader(col,"Hide audio in paragraph menu","reader:hideAudio");toggleReader(col,"Hide phrase lookup in paragraph menu","reader:hidePhrase");
            sliderSetting(col,"Margin menu icon size (when shown)",prefs.getFloat("reader:buttonSize",18),12,28,n->prefs.edit().putFloat("reader:buttonSize",n).apply());
            sliderSetting(col,"Left margin",sideInset("left"),0,48,n->prefs.edit().putFloat("reader:left",n).apply());sliderSetting(col,"Right margin",sideInset("right"),0,48,n->prefs.edit().putFloat("reader:right",n).apply());
            sliderSetting(col,"Vertical margin",prefs.getFloat("reader:vertical",12),0,40,n->prefs.edit().putFloat("reader:vertical",n).apply());
            sliderSetting(col,"Paragraph spacing",prefs.getFloat("reader:gap",12),0,40,n->prefs.edit().putFloat("reader:gap",n).apply());sliderSetting(col,"First-line indent",prefs.getFloat("reader:indent",0),0,36,n->prefs.edit().putFloat("reader:indent",n).apply());break;
        case "Theme":choices(col,presets,prefs.getString(ap("preset"),"Classic"),v->{android.content.SharedPreferences.Editor e=prefs.edit().putString(ap("preset"),v);for(String role:new String[]{"Background","Text","Translation","Saved words","Buttons","Highlighting","Learned words"})e.remove(ap("color:"+role));e.apply();renderAppearance();});break;
        }gap(col,14);
    }
    private void cleanReadingPreset(){confirmSheet("Apply Clean preset?","This resets reading colours, fonts and spacing.","Apply",()->{android.content.SharedPreferences.Editor e=prefs.edit().remove(matchKey()).putString(ap("preset"),"Classic").putString(ap("wallpaper"),"None").putFloat("reader:left",18).putFloat("reader:right",18).putFloat("reader:vertical",10).putFloat("reader:gap",12).putFloat("reader:indent",0).putBoolean("reader:dividers",false).putBoolean("reader:hideMarginMenus",true).putFloat("reader:buttonSize",15);for(String role:new String[]{"Background","Text","Translation","Saved words","Buttons","Highlighting","Learned words"})e.remove(ap("color:"+role));for(String lang:new LinkedHashSet<String>(Arrays.asList(current.source,current.target))){String k=langKey(lang);boolean target=lang.equals(current.target);e.putString(k+"font","Editorial").putString(k+"align","Start").putFloat(k+"size",target?13.5f:isThai(lang)?18.5f:17).putFloat(k+"spacing",target?1:3);}e.apply();if(appearanceContent!=null)renderAppearance();else refreshLiveReader();});}
    private void renderLiveColour(LinearLayout col,String role){
        EditText value=field("#RRGGBB",String.format(Locale.ROOT,"#%06X",roleColor(role)&0xffffff));value.setSingleLine(true);
        int[] palette={0xFFFDFCF9,0xFFF4ECD9,0xFF15171A,0xFF1D2024,0xFF345989,0xFFA4C4EF,0xFF986111,0xFFF6D37A,0xFF354A65,0xFFA6ABB3,0xFFDCE7F4,0xFFE5EDF1};
        for(int i=0;i<3;i++){LinearLayout r=horizontal();for(int j=0;j<4;j++){int c=palette[i*4+j];TextView cell=text("",14,ink,false);cell.setMinHeight(d(48));GradientDrawable sw=shape(c,8);sw.setStroke(d(1),line);cell.setBackground(sw);cell.setContentDescription(String.format(Locale.ROOT,"#%06X",c&0xffffff));cell.setOnClickListener(v->{prefs.edit().putInt(ap("color:"+role),c).apply();value.setText(String.format(Locale.ROOT,"#%06X",c&0xffffff));refreshLiveReader();if(role.equals("Buttons"))recolorReaderChrome(appearanceHeader);});weight(r,cell);if(j<3)space(r,6);}add(col,r);gap(col,6);}
        add(col,value);add(col,readerLink("Apply custom colour",()->{String raw=value.getText().toString().trim();if(!raw.matches("#[0-9a-fA-F]{6}")){value.setError("Use #RRGGBB");return;}prefs.edit().putInt(ap("color:"+role),Color.parseColor(raw)).apply();refreshLiveReader();if(role.equals("Buttons"))recolorReaderChrome(appearanceHeader);}));
        add(col,readerLink("Restore default",()->{prefs.edit().remove(ap("color:"+role)).apply();renderAppearance();}));
    }
    private void importAppearance(int req,android.net.Uri uri){String pref=pendingAppearanceKey;if(pref.isEmpty())return;String name="reader-"+UUID.randomUUID()+(req==FONT_IMPORT?".ttf":".jpg");File f=new File(getFilesDir(),name);try{if(req==FONT_IMPORT){try(InputStream in=getContentResolver().openInputStream(uri);FileOutputStream out=new FileOutputStream(f)){if(in==null)throw new IOException("Cannot open font");byte[] buf=new byte[8192];int n,total=0;while((n=in.read(buf))!=-1){total+=n;if(total>20_000_000)throw new IOException("Font exceeds 20 MB");out.write(buf,0,n);}}Typeface.createFromFile(f);prefs.edit().putString(pref,"Imported:"+name).apply();}else{BitmapFactory.Options opt=new BitmapFactory.Options();opt.inJustDecodeBounds=true;try(InputStream in=getContentResolver().openInputStream(uri)){BitmapFactory.decodeStream(in,null,opt);}if(opt.outWidth<=0||opt.outHeight<=0)throw new IOException("Unsupported image");opt.inSampleSize=1;while(Math.max(opt.outWidth,opt.outHeight)/opt.inSampleSize>1800)opt.inSampleSize*=2;opt.inJustDecodeBounds=false;Bitmap b;try(InputStream in=getContentResolver().openInputStream(uri)){b=BitmapFactory.decodeStream(in,null,opt);}if(b==null)throw new IOException("Cannot decode image");try(FileOutputStream out=new FileOutputStream(f)){if(!b.compress(Bitmap.CompressFormat.JPEG,90,out))throw new IOException("Cannot save image");}b.recycle();prefs.edit().putString(pref,name).putString(pref.replace(":image",":wallpaper"),"Custom image").apply();}if(appearanceContent!=null)renderAppearance();else if(screen==1)openReader();toast("Imported");}catch(Exception e){f.delete();toast("Import failed: "+e.getMessage());}}

    private void motionPreview(){
        LinearLayout form=studioForm();
        note(form,motion()?"Tap a confirmation to replay it. Your words and clipboard stay unchanged.":
            "Android animations are off. SerenReader shows the final check immediately.");
        String[] names={"Save a word","Copy research prompt","Review results"};
        CompletionMark.Kind[] kinds={CompletionMark.Kind.SAVE,CompletionMark.Kind.COPY,CompletionMark.Kind.CHECK};
        for(int i=0;i<names.length;i++){
            LinearLayout row=horizontal();
            row.setMinimumHeight(d(64));
            FrameLayout preview=new FrameLayout(this);
            row.addView(preview,d(40),d(40));space(row,14);
            weight(row,text(ui(names[i]),Design.BODY,ink,false));
            CompletionMark.Kind kind=kinds[i];
            Runnable replay=()->{
                preview.removeAllViews();
                preview.addView(new CompletionMark(this,kind,accent,paper),-1,-1);
            };
            replay.run();
            if(motion()){
                row.addView(new Glyph("repeat",accent),d(18),d(18));
                touch(row,Color.TRANSPARENT,6,replay);
            }
            add(form,row);if(i<names.length-1)divider(form);
        }
        formSheet(ui("Motion preview"),form,ui("Done"),Dialog::dismiss);
    }

    private View receipt;
    private void acknowledge(String message){acknowledge(message,CompletionMark.Kind.CHECK);}
    private void acknowledge(String message,CompletionMark.Kind kind){
        FrameLayout host=findViewById(android.R.id.content);
        if(receipt!=null){receipt.animate().cancel();host.removeView(receipt);}
        LinearLayout bar=horizontal();
        receipt=bar;
        bar.setBackground(shape(ink,Design.RADIUS));
        bar.setPadding(d(14),d(10),d(18),d(10));
        View tick=new CompletionMark(this,kind,bg,ink);
        bar.addView(tick,d(36),d(36));space(bar,12);
        TextView notice=text(message,Design.BODY,bg,true);
        notice.setMaxWidth(Math.max(d(80),getResources().getDisplayMetrics().widthPixels-d(120)));
        bar.addView(notice);
        // Stay clear of Android's clipboard preview and the reader's bottom panel.
        FrameLayout.LayoutParams lp=new FrameLayout.LayoutParams(-2,-2,Gravity.TOP|Gravity.CENTER_HORIZONTAL);
        lp.setMargins(d(20),d(18)+root.getPaddingTop(),d(20),0);
        host.addView(bar,lp);
        bar.announceForAccessibility(message);
        enter(bar,-12,false,155);
        bar.postDelayed(()->{
            if(receipt!=bar)return;
            Runnable remove=()->{host.removeView(bar);if(receipt==bar)receipt=null;};
            if(motion())bar.animate().translationY(-d(12)).alpha(0).setDuration(180).withEndAction(remove).start();
            else remove.run();
        },confirmationTime());
    }
    private int confirmationTime(){
        android.view.accessibility.AccessibilityManager a=getSystemService(android.view.accessibility.AccessibilityManager.class);
        if(Build.VERSION.SDK_INT>=29&&a!=null)return a.getRecommendedTimeoutMillis(2200,android.view.accessibility.AccessibilityManager.FLAG_CONTENT_TEXT);
        return 2200;
    }
    private void toast(String s){Toast.makeText(this,s==null?"Something went wrong":s,Toast.LENGTH_SHORT).show();}
    private static final int BOOK_TEXT=21;
    private static final String[] SEPARATORS={"Empty line","Line break","End of sentence","Punctuation symbols","Custom regex"};
    private static final String[] ENCODINGS={"UTF-8","UTF-16","windows-874","TIS-620","windows-1252","ISO-8859-1"};
    private BookDraft draft;
    private ChapterDraft pendingChapter;
    private boolean pendingTranslation=false, importingBook=false;
    private String libraryFolder="", libraryQuery="";
    private boolean showAllFolders=true;
    private ArrayList<String> folders(){ArrayList<String> result=new ArrayList<>();try{JSONArray arr=new JSONArray(prefs.getString("library:folders","[]"));for(int i=0;i<arr.length();i++)result.add(arr.getString(i));}catch(Exception ignored){}return result;}
    private static final ExecutorService draftIo=Executors.newSingleThreadExecutor();
    private boolean draftEdited,draftPending;
    private final Runnable persistDraft=this::flushDraft;
    private android.util.AtomicFile draftFile(){
        return new android.util.AtomicFile(new File(getNoBackupFilesDir(),"new-reading.json"));
    }
    private void editDraft(){
        draftEdited=draftPending=true;
        mainHandler.removeCallbacks(persistDraft);
        mainHandler.postDelayed(persistDraft,380);
    }
    private void flushDraft(){
        mainHandler.removeCallbacks(persistDraft);
        if(!draftPending||draft==null)return;
        draftPending=false;
        BookDraft copy=draft.snapshot();
        android.util.AtomicFile file=draftFile();
        draftIo.execute(()->{
            FileOutputStream out=null;
            try{
                byte[] data=copy.json().toString().getBytes(StandardCharsets.UTF_8);
                out=file.startWrite();out.write(data);file.finishWrite(out);
            }catch(Exception error){
                if(out!=null)file.failWrite(out);
                runOnUiThread(()->{
                    if(!isDestroyed()&&draft!=null&&draft.id.equals(copy.id)){
                        draftPending=true;toast("Couldn’t save the draft. Check available storage.");
                    }
                });
            }
        });
    }
    private void forgetDraft(boolean discard){
        mainHandler.removeCallbacks(persistDraft);
        String cover=draft==null?"":draft.cover;
        draft=null;draftPending=draftEdited=false;pendingChapter=null;
        android.util.AtomicFile file=draftFile();
        File dir=getFilesDir();
        draftIo.execute(()->{
            file.delete();
            if(discard&&cover.matches("cover-[a-fA-F0-9-]{36}[.]jpg"))new File(dir,cover).delete();
        });
    }
    private void restoreDraft(boolean reopening,int pending,boolean translation){
        int token=generation;
        android.util.AtomicFile file=draftFile();
        draftIo.execute(()->{
            BookDraft saved=null;
            try(InputStream in=file.openRead()){
                saved=BookDraft.read(new JSONObject(new String(BookFormats.bytes(in,20_000_000),StandardCharsets.UTF_8)));
            }catch(FileNotFoundException empty){
                // No work in progress.
            }catch(Exception error){
                runOnUiThread(()->{
                    choosingBook=false;if(isDestroyed()||generation!=token)return;
                    confirmSheet("Can’t read this draft","You can keep the draft or discard it and start again.",
                        "Discard draft",()->{forgetDraft(true);addChoices();});
                });
                return;
            }
            BookDraft restored=saved;
            runOnUiThread(()->{
                choosingBook=false;if(isDestroyed()||isFinishing()||generation!=token)return;
                draft=restored;draftEdited=draft!=null;
                if(draft!=null&&new File(getFilesDir(),"books/"+draft.id+".json").exists())forgetDraft(false);
                if(!reopening){addChoices();return;}
                if(draft==null)beginBook(false);
                if(pending>=0&&pending<draft.chapters.size()){
                    pendingChapter=draft.chapters.get(pending);pendingTranslation=translation;
                }
                if(restored!=null)showComposer();
                if(deferredChapter!=null){android.net.Uri uri=deferredChapter;deferredChapter=null;handleBookFile(uri);}
            });
        });
    }
    private android.net.Uri deferredChapter;
    private boolean choosingBook;
    private void chooseAdd(){
        if(choosingBook)return;
        choosingBook=true;restoreDraft(false,-1,false);
    }
    private void addChoices(){
        ToolMenu menu=new ToolMenu("Add to library");
        if(draft!=null){
            addChoice(menu,"history","Continue draft",draft.displayTitle(),this::showComposer);
            menu.group("Start a new book");
        }
        addChoice(menu,"file-up","Import a book","EPUB, PDF, TXT or FB2",this::pickWholeBook);
        addChoice(menu,"clipboard-paste","Paste text","Read what you’ve copied",()->beginBook(true));
        addChoice(menu,"notebook-pen","Create a book","Write, add chapters or pair a translation",()->beginBook(false));
        addChoice(menu,"book","Browse free books","Practice texts and Project Gutenberg",()->{
            catalogLang=study.from;catalogQuery="";showCatalogue();
        });
        menu.show();
    }
    private void addChoice(ToolMenu menu,String icon,String name,String note,Runnable go){
        if(menu.rows.getChildCount()>0)divider(menu.rows);
        LinearLayout row=horizontal(),labels=vertical();
        row.setPadding(0,d(15),0,d(15));row.addView(new Glyph(icon,accent),d(22),d(22));space(row,16);
        add(labels,text(name,Design.SECTION,ink,true));gap(labels,3);
        TextView desc=text(note,Design.LABEL,muted,false);desc.setMaxLines(2);desc.setEllipsize(TextUtils.TruncateAt.END);
        add(labels,desc);weight(row,labels);space(row,10);row.addView(new Glyph("next",muted),d(16),d(16));
        touch(row,Color.TRANSPARENT,Design.RADIUS,()->{
            menu.dialog.dismiss();
            if(draft==null||icon.equals("history"))go.run();
            else confirmSheet("Discard your draft?","Starting another book will remove “"+draft.displayTitle()+"”.",
                "Discard draft",()->{forgetDraft(true);go.run();});
        });
        add(menu.rows,row);
    }
    private void newFolder(){
        LinearLayout form=studioForm();
        EditText name=field("Folder name","");add(form,name);
        formSheet("New folder",form,"Create",dialog->{
            String n=name.getText().toString().trim();
            if(n.isEmpty()){name.setError("Enter a folder name");return;}
            ArrayList<String> fs=folders();
            if(n.equalsIgnoreCase("Unfiled")||n.equalsIgnoreCase("All books")||fs.stream().anyMatch(n::equalsIgnoreCase)){
                name.setError("Choose a different folder name");return;
            }
            fs.add(n);prefs.edit().putString("library:folders",new JSONArray(fs).toString()).apply();
            dialog.dismiss();openCollection(n,0);
        });
    }
    private void chooseFolder(boolean filter,java.util.function.Consumer<String> apply){ArrayList<String> names=folders();names.add(0,"Unfiled");if(filter)names.add(0,"All books");sheetMenu(filter?"Folders":screen==4?"Folder":"Move to folder",names.toArray(new String[0]),b->apply.accept(filter&&b==0?"\u0001":b==(filter?1:0)?"":names.get(b)));}
    private void bookMenu(Book b){
        ToolMenu menu=new ToolMenu(b.title);
        menu.item("book","Open book",false,()->openShelfBook(b));
        if(!b.originals.isEmpty())menu.item("file-text","Original text",true,()->viewOriginal(b));
        if(!b.chapterTitles.isEmpty())menu.item("library","Contents",true,()->{current=b;chapterMenu();});
        menu.item("download","Prepare offline",true,()->offlineMenu(b));
        if(screen==READ_SHELF){
            menu.item("skip-back","Restart reading",false,()->restartBook(b));
            bookRemovalOption(menu,b);menu.show();return;
        }
        menu.group("Manage book");
        menu.item("image",b.cover.isEmpty()?"Add cover":"Change cover",true,()->chooseCover(b));
        menu.item("circle-check",bookState(b)==3?"Mark as reading":"Mark as finished",false,()->{if(bookState(b)==3)prefs.edit().remove("finished:"+b.id).putLong("opened:"+b.id,System.currentTimeMillis()).apply();
            else prefs.edit().putBoolean("finished:"+b.id,true).apply();
            showLibrary();});
        menu.item("folder-input","Move to folder",true,()->chooseFolder(false,f->{
            moveBook(b,f);
        }));
        menu.item("pencil","Edit book details",true,()->editBookDetails(b));
        menu.item("skip-back","Restart reading",false,()->restartBook(b));
        bookRemovalOption(menu,b);menu.show();
    }
    private void bookRemovalOption(ToolMenu menu,Book book){
        gap(menu.rows,8);divider(menu.rows);gap(menu.rows,4);
        menu.item("trash-2","Delete book",false,()->confirmSheet("Delete book?",
            "Remove “"+book.title+"” from Library and Read on this device? Its progress, bookmarks and highlights will be deleted. Your personal dictionary and the original file will stay intact.",
            "Delete",()->deleteLibraryBook(book)));
    }
    private void deleteLibraryBook(Book book){
        if(!books.contains(book))return;
        for(Book other:books)if(other!=book&&other.id.equals(book.id)){
            toast("Two books share this ID. Neither was deleted.");return;
        }
        if(!BookRemoval.remove(getFilesDir(),book.id)){toast("Could not delete this book");return;}
        if(audioBook==book)closeAudio();
        books.remove(book);
        SharedPreferences.Editor edit=prefs.edit();
        JSONArray marks=readingMarks();
        for(int i=marks.length()-1;i>=0;i--){
            JSONObject mark=marks.optJSONObject(i);
            if(mark!=null&&book.id.equals(mark.optString("book")))marks.remove(i);
        }
        edit.putString("reading:marks",marks.toString());
        for(String prefix:new String[]{"page:","paragraph:","visited:","opened:","finished:","book:folder:","firstCover:"})
            edit.remove(prefix+book.id);
        for(String key:prefs.getAll().keySet())if(key.startsWith("boundary:"+book.id+":"))edit.remove(key);
        if(visitedBook.equals(book.id))visitedBook="";
        String last=prefs.getString("last","");
        if(last.equals(book.id))edit.remove("last");
        if(current==book)selectCurrentBook();
        Set<String> retained=new HashSet<>();
        if(draft!=null)retained.add(draft.cover);
        for(Book other:books){
            retained.add(other.cover);retained.add(prefs.getString("firstCover:"+other.id,""));
        }
        for(String cover:new String[]{book.cover,prefs.getString("firstCover:"+book.id,"")})
            if(BookRemoval.removeCover(getFilesDir(),cover,retained))edit.remove("coverSource:"+cover).remove("jacketHue:"+cover);
        edit.apply();
        if(screen==READ_SHELF)showReadShelf();else showLibrary();
        acknowledge("Book deleted");
    }
    private void watchField(EditText e,java.util.function.Consumer<String> change){e.addTextChangedListener(new TextWatcher(){public void beforeTextChanged(CharSequence s,int a,int c,int f){}public void onTextChanged(CharSequence s,int st,int before,int count){change.accept(s.toString());}public void afterTextChanged(Editable e){}});}
    private void formField(LinearLayout col,String title,String value,java.util.function.Consumer<String> change){add(col,text(title,Design.LABEL,muted,true));gap(col,Design.X1);EditText e=field(title,value);watchField(e,change);add(col,e);gap(col,12);}
    private void pickLanguage(String title,java.util.function.Consumer<String> apply){ArrayList<String> names=new ArrayList<>();TreeMap<String,String> tags=new TreeMap<>();for(String code:Locale.getISOLanguages()){Locale l=Locale.forLanguageTag(code);String name=l.getDisplayLanguage(Locale.ENGLISH);if(!name.isEmpty())tags.put(name,code);}tags.values().remove("pi");tags.put("Pāli","pi");names.addAll(tags.keySet());LinearLayout form=vertical();form.setPadding(d(20),0,d(20),d(12));EditText search=field("Search languages","");add(form,search);ListView list=new ListView(this);form.addView(list,new LinearLayout.LayoutParams(-1,d(340)));ArrayAdapter<String> adapter=new ArrayAdapter<String>(this,android.R.layout.simple_list_item_1,new ArrayList<>(names)){@Override public View getView(int position,View convertView,android.view.ViewGroup parent){TextView row=(TextView)super.getView(position,convertView,parent);row.setTextColor(ink);row.setTextSize(Design.BODY);row.setMinHeight(d(Design.TOUCH));return row;}};list.setAdapter(adapter);Dialog dialog=new Dialog(this);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);LinearLayout shell=vertical();shell.setBackground(sheetShape());LinearLayout header=horizontal();header.setPadding(d(18),0,d(8),0);weight(header,sectionTitle(title));header.addView(iconButton("close","Cancel",dialog::dismiss));add(shell,header);divider(shell);form.removeView(list);form.addView(list,new LinearLayout.LayoutParams(-1,0,1));shell.addView(form,new LinearLayout.LayoutParams(-1,0,1));dialog.setContentView(shell);watchField(search,q->adapter.getFilter().filter(q.equalsIgnoreCase("pali")?"Pāli":q));list.setOnItemClickListener((p,v,pos,id)->{String n=adapter.getItem(pos);dialog.dismiss();apply.accept(n);});showSheet(dialog,panelHeight(.72f));if(dialog.getWindow()!=null)dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);}
    private void pickOption(String title,String[] values,java.util.function.Consumer<String> apply){sheetMenu(title,values,i->apply.accept(values[i]));}
    private String activeFolder(){return showAllFolders?"":libraryFolder;}
    private void beginBook(boolean paste){
        BookDraft a=new BookDraft();a.encoding=prefs.getString("settings:encoding","UTF-8");a.source=a.defaultSource=study.source;a.target=study.target;
        if(prefs.getBoolean("reader:original",true))a.separator="Line break";
        a.folder=activeFolder();a.paste=paste;
        ChapterDraft c=new ChapterDraft();a.chapters.add(c);draft=a;
        if(paste){
            String value=pasteReading();
            if(value!=null){c.original=value;editDraft();}
        }
        showComposer();
    }
    private String pasteReading(){
        try{
            ClipData data=getSystemService(android.content.ClipboardManager.class).getPrimaryClip();
            if(data!=null&&data.getItemCount()>0){
                CharSequence value=data.getItemAt(0).getText();
                if(value!=null&&value.length()>BookFormats.MAX_TEXT){toast("Paste up to one million characters at a time.");return null;}
                if(value!=null&&BookDraft.hasText(value.toString()))return value.toString();
            }
        }catch(RuntimeException denied){/* Keep manual paste available. */}
        toast("Copy some text first, or type it here.");return null;
    }
    private void languageMenu(){
        ToolMenu menu=new ToolMenu("Reading languages");
        menu.item("book","Original · "+draft.source,true,()->pickLanguage("Original language",v->{
            draft.source=v;draft.fixedLanguage=true;changedBook();
        }));
        menu.item("languages","Translation · "+draft.target,true,()->pickLanguage("Translation language",v->{
            draft.target=v;changedBook();
        }));
        if(draft.fixedLanguage)menu.item("rotate-ccw","Detect from text",false,()->{
            draft.fixedLanguage=false;draft.defaultSource=study.source;changedBook();
        });
        menu.show();
    }
    private void changedBook(){editDraft();showComposer();}
    private void cancelDraft(){
        if(importingBook)return;
        if(draft==null||!draftEdited){draft=null;showLibrary();return;}
        ToolMenu menu=new ToolMenu("Leave this book?");
        menu.item("notebook-pen","Keep editing",false,()->{});
        menu.item("history","Save draft and leave",false,()->{flushDraft();showLibrary();acknowledge("Draft saved");});
        menu.item("trash-2","Discard draft",false,()->confirmSheet("Discard draft?",
            "This removes the draft and its cover from this device.","Discard",()->{forgetDraft(true);showLibrary();}));
        menu.show();
    }
    // Keep the native field's cursor, selection gestures and accessibility handling.
    private void addManuscript(LinearLayout parent,EditText editor){
        FrameLayout viewport=new FrameLayout(this){
            @Override public boolean dispatchTouchEvent(MotionEvent event){
                if(event.getActionMasked()==MotionEvent.ACTION_DOWN&&(editor.canScrollVertically(1)||editor.canScrollVertically(-1)))
                    requestDisallowInterceptTouchEvent(true);
                return super.dispatchTouchEvent(event);
            }
        };
        viewport.addView(editor,-1,-2);add(parent,viewport);
    }
    private EditText manuscript(String hint,String value,int lines){
        EditText editor=field(hint,"");
        editor.setSingleLine(false);
        editor.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        editor.setMinLines(lines);editor.setMaxLines(9);editor.setGravity(Gravity.TOP|Gravity.START);
        editor.setTextSize(16);editor.setLineSpacing(d(3),1f);editor.setVerticalScrollBarEnabled(true);
        editor.setText(value);editor.setSaveEnabled(false);
        editor.setFilters(new InputFilter[]{new InputFilter.LengthFilter(BookFormats.MAX_TEXT)});
        return editor;
    }
    private void showComposer(){
        if(draft==null){showLibrary();return;}
        BookDraft a=draft;
        if(draftEdited)editDraft();
        ChapterDraft chapter=a.chapters.get(a.active);
        base(4);
        LinearLayout header=horizontal();header.setPadding(d(4),d(6),d(12),d(2));
        header.addView(iconButton("back","Back to library",this::cancelDraft));
        weight(header,heading(a.paste?"New reading":"New book"));
        if(a.chapters.size()>1)header.addView(link(getString(R.string.book_alignment,a.active+1,a.chapters.size())+" ▾",this::draftChapters));
        add(body,header);
        LinearLayout col=scroll();
        LinearLayout languages=horizontal();languages.setMinimumHeight(d(48));
        languages.addView(new Glyph("languages",accent),d(19),d(19));space(languages,10);
        TextView pair=text("",Design.BODY,accent,true);weight(languages,pair);
        languages.addView(new Glyph("next",accent),d(16),d(16));
        touch(languages,Color.TRANSPARENT,6,this::languageMenu);add(col,languages);
        TextView currentChapter=text("",Design.SECTION,ink,true);
        currentChapter.setMaxLines(2);currentChapter.setEllipsize(TextUtils.TruncateAt.END);
        if(a.chapters.size()>1){
            LinearLayout nav=horizontal();
            currentChapter.setText(chapter.title.isEmpty()?"Chapter "+(a.active+1):chapter.title);
            weight(nav,currentChapter);
            if(a.active>0)nav.addView(iconButton("back","Previous chapter",()->{a.active--;showComposer();}));
            if(a.active+1<a.chapters.size())nav.addView(iconButton("next","Next chapter",()->{a.active++;showComposer();}));
            add(col,nav);
        }
        EditText editor=manuscript("Paste or type text",chapter.original,5);addManuscript(col,editor);
        LinearLayout tools=horizontal();
        TextView count=text("",Design.CAPTION,muted,false);weight(tools,count);
        TextView paste=link("Paste text",()->{
            String value=pasteReading();if(value==null)return;
            int from=Math.max(0,editor.getSelectionStart()),to=Math.max(0,editor.getSelectionEnd());
            if(editor.length()+value.length()-Math.abs(from-to)>BookFormats.MAX_TEXT){toast("This text is too long to paste here.");return;}
            editor.getText().replace(Math.min(from,to),Math.max(from,to),value);
        });
        TextView cleanup=link("Clean up",()->cleanupMenu(chapter));
        tools.addView(paste);tools.addView(cleanup);add(col,tools);
        divider(col);gap(col,16);
        LinearLayout preview=horizontal(),info=vertical();
        Book sample=new Book(a.id,"",a.source,a.target,Collections.emptyList());sample.cover=a.cover;
        View jacket=cover(sample,false);
        jacket.setContentDescription("Choose book cover");jacket.setOnClickListener(v->chooseCover(null));
        preview.addView(jacket,d(62),d(88));space(preview,16);
        add(info,text("Title",Design.LABEL,muted,true));gap(info,4);
        EditText title=field("Optional",a.title);title.setContentDescription("Book title");add(info,title);
        title.setOnFocusChangeListener((v,focused)->{
            if(focused&&title.length()==0&&!a.displayTitle().equals("Untitled book")){
                title.setText(a.displayTitle());title.selectAll();
            }
        });
        LinearLayout artwork=horizontal();
        TextView author=text(a.author,Design.LABEL,muted,false);author.setMaxLines(1);author.setEllipsize(TextUtils.TruncateAt.END);
        weight(artwork,author);artwork.addView(link(a.cover.isEmpty()?"Add cover":"Change cover",()->chooseCover(null)));
        add(info,artwork);weight(preview,info);add(col,preview);gap(col,8);divider(col);
        LinearLayout chapters=vertical(),options=vertical();
        disclosureRow(col,chapters,"Chapters and translation",a.details,v->a.details=v);
        formField(chapters,"Chapter title",chapter.title,v->{chapter.title=v;currentChapter.setText(v.isEmpty()?"Chapter "+(a.active+1):v);editDraft();if(a.title.isEmpty())title.setHint(a.displayTitle());});
        toolRow(chapters,"file-up","Import original text file",true,()->pickChapterFile(chapter,false));
        gap(chapters,8);add(chapters,text("Parallel translation",Design.LABEL,muted,true));gap(chapters,6);
        EditText translated=manuscript("Optional translation",chapter.translation,3);addManuscript(chapters,translated);
        toolRow(chapters,"file-up","Import translated text file",true,()->pickChapterFile(chapter,true));
        divider(chapters);
        toolRow(chapters,"plus","Add chapter",false,this::addDraftChapter);
        if(a.chapters.size()>1)toolRow(chapters,"trash-2","Remove this chapter",false,()->
            confirmSheet("Remove chapter "+(a.active+1)+"?","This removes its original text and translation.","Remove",()->{
                a.chapters.remove(a.active);a.active=Math.min(a.active,a.chapters.size()-1);changedBook();
            }));
        divider(col);disclosureRow(col,options,"More options",a.options,v->a.options=v);
        formField(options,"Author",a.author,v->{a.author=v;author.setText(v);editDraft();});
        groupRow(options,"Folder",a.folder.isEmpty()?"Unfiled":a.folder,()->chooseFolder(false,v->{a.folder=v;changedBook();}));
        divider(options);
        groupRow(options,"Split paragraphs",a.separator,()->pickOption("Split paragraphs",SEPARATORS,v->{a.separator=v;changedBook();}));
        if(a.separator.equals("Custom regex"))formField(options,"Separator expression (RE2)",a.regex,v->{a.regex=v;editDraft();});
        divider(options);
        groupRow(options,"Text file encoding",a.encoding,()->pickOption("For chapter text files",ENCODINGS,v->{a.encoding=v;changedBook();}));
        gap(options,8);add(options,text("Applies to the next text file you add to a chapter.",Design.LABEL,muted,false));
        LinearLayout footer=vertical();footer.setBackgroundColor(paper);footer.setPadding(d(20),d(8),d(20),d(8));
        TextView state=text("",Design.LABEL,muted,false);state.setGravity(Gravity.CENTER);state.setMinHeight(d(48));
        TextView save=action("Start reading",true,this::finishBook);
        add(footer,state);add(footer,save);divider(body);add(body,footer);
        StudyProfile profile=new StudyProfile(a.defaultSource,a.target);
        Runnable refresh=()->{
            boolean empty=!BookDraft.hasText(chapter.original);
            if(!a.fixedLanguage)a.source=BookDraft.language(profile,a.chapters.get(0).original);
            pair.setText(getString(a.fixedLanguage?R.string.book_languages:R.string.book_auto_languages,a.source,a.target));
            title.setHint(a.displayTitle().equals("Untitled book")?"Optional":a.displayTitle());
            count.setText(empty?getString(R.string.book_original):getResources().getQuantityString(R.plurals.book_characters,chapter.original.length(),chapter.original.length()));
            paste.setVisibility(empty?View.VISIBLE:View.GONE);
            cleanup.setVisibility(empty&&chapter.before.isEmpty()?View.GONE:View.VISIBLE);
            int missing=a.missing();
            String reason=a.length()>BookFormats.MAX_TEXT?"Shorten this book to one million characters.":
                missing<0?"":a.chapters.size()==1?"Add text to start reading":"Add text to chapter "+(missing+1);
            state.setText(reason);state.setVisibility(reason.isEmpty()?View.GONE:View.VISIBLE);
            save.setVisibility(reason.isEmpty()?View.VISIBLE:View.GONE);
        };
        watchField(editor,v->{chapter.original=v;refresh.run();editDraft();});
        watchField(translated,v->{chapter.translation=v;refresh.run();editDraft();});
        watchField(title,v->{a.title=v;editDraft();});refresh.run();
    }
    private void disclosureRow(LinearLayout col,LinearLayout contents,String label,boolean expanded,java.util.function.Consumer<Boolean> remember){
        LinearLayout heading=vertical();add(col,heading);add(col,contents);
        Runnable update=new Runnable(){
            public void run(){
                heading.removeAllViews();
                boolean shown=contents.getVisibility()==View.VISIBLE;
                lookupDisclosure(heading,label,shown,()->{
                    remember.accept(!shown);contents.setVisibility(shown?View.GONE:View.VISIBLE);
                    if(!shown)enter(contents,7,true,150);
                    run();
                });
            }
        };
        contents.setVisibility(expanded?View.VISIBLE:View.GONE);update.run();
    }
    private void addDraftChapter(){
        if(draft.chapters.size()>=600){toast("A book can have up to 600 chapters.");return;}
        draft.chapters.add(new ChapterDraft());draft.active=draft.chapters.size()-1;changedBook();
    }
    private void draftChapters(){
        String[] names=new String[draft.chapters.size()];
        for(int i=0;i<names.length;i++)names[i]=(i+1)+"   "+draft.chapters.get(i).title;
        sheetMenu("Chapters",names,i->{draft.active=i;showComposer();});
    }
    private void cleanupMenu(ChapterDraft c){
        String value=c.original;
        int token=generation;
        io.execute(()->{
            String clean=BookDraft.cleaned(value);
            runOnUiThread(()->{
                if(isDestroyed()||generation!=token||c.original!=value)return;
                LinearLayout form=studioForm();
                boolean changes=!value.equals(clean)&&BookDraft.sameContent(value,clean);
                if(changes){
                    add(form,text("Extra blank lines and formatting marks are removed on this device. The original stays with your book.",Design.LABEL,muted,false));
                    for(int i=0;i<2;i++){
                        gap(form,14);add(form,text(i==0?"Before":"After",Design.LABEL,accent,true));gap(form,6);
                        EditText sample=manuscript("",i==0?value:clean,2);
                        sample.setKeyListener(null);sample.setTextIsSelectable(true);sample.setMaxLines(5);
                        addManuscript(form,sample);
                    }
                }else add(form,text("No extra formatting found.",Design.BODY,muted,false));
                Dialog[] dialog={null};
                if(!c.before.isEmpty())toolRow(form,"undo-2","Restore original text",false,()->
                    confirmSheet("Restore original?","This replaces any edits since the first cleanup.","Restore",()->{
                        dialog[0].dismiss();c.restore();changedBook();
                    }));
                if(value.length()<=6000&&BookDraft.hasText(value)){
                    toolRow(form,"sliders-horizontal","Clean up with AI",true,()->{dialog[0].dismiss();askCleanup(c);});
                }else if(value.length()>6000){
                    gap(form,8);add(form,text("AI cleanup is available for chapters up to 6,000 characters.",Design.LABEL,muted,false));
                }
                dialog[0]=formSheet("Clean up text",form,changes?"Use cleaned text":"Done",d->{
                    d.dismiss();if(changes){c.clean(clean);changedBook();}
                });
            });
        });
    }
    private void askCleanup(ChapterDraft chapter){
        Ai.Config cfg=definitionProfile();
        if(!cfg.ready()||cfg.device()||(Ai.freeOnly.getAsBoolean()&&!cfg.free())){
            wordProvider(()->{});return;
        }
        String original=chapter.original,language=draft.source;
        int token=generation;
        confirmSheet("Clean up with "+cfg.provider+"?","Send this chapter to "+cfg.provider+
            " to repair spacing and line breaks. You’ll compare both versions before deciding.","Send chapter",()->{
            Dialog working=bookBusy("Checking formatting…");
            working.setCancelable(true);
            io.execute(()->{
                try{
                    String result=Ai.ask(cfg,language,language,original,"",
                        "Return only the original text in its original language. Repair broken line wraps, spaces and Markdown heading or bold markers. Preserve every word, punctuation mark and paragraph in order. Do not translate or rewrite.").trim();
                    boolean safe=BookDraft.sameContent(original,result);
                    runOnUiThread(()->{
                        if(!activeImport(working,token)||chapter.original!=original)return;
                        if(!safe||original.equals(result)){
                            toast(safe?"No formatting changes needed.":"The wording changed. Your original has been kept.");return;
                        }
                        LinearLayout form=studioForm();
                        for(int i=0;i<2;i++){
                            add(form,text(i==0?"Before":"After",Design.LABEL,accent,true));gap(form,6);
                            add(form,text(i==0?original:result,Design.BODY,ink,false));gap(form,16);
                        }
                        formSheet("Review AI cleanup",form,"Use cleaned text",d->{d.dismiss();chapter.clean(result);changedBook();});
                    });
                }catch(Exception error){runOnUiThread(()->{
                    if(activeImport(working,token))toast("AI cleanup unavailable. Your text is unchanged.");
                });}
            });
        });
    }
    private Dialog bookBusy(String title){
        Dialog dialog=new Dialog(this);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout row=horizontal();row.setBackground(sheetShape());row.setPadding(d(20),d(24),d(20),d(24));
        ProgressBar progress=new ProgressBar(this);progress.setIndeterminateTintList(ColorStateList.valueOf(accent));
        row.addView(progress,d(24),d(24));space(row,16);weight(row,sectionTitle(title));
        dialog.setContentView(row);showSheet(dialog,-2,false);dialog.setCancelable(false);return dialog;
    }
    private boolean activeImport(Dialog dialog,int token){
        if(isDestroyed()||isFinishing()||!dialog.isShowing())return false;
        dialog.dismiss();return generation==token;
    }
    private void viewOriginal(Book b){
        List<String> labels=new ArrayList<>(),originals=new ArrayList<>();
        for(int i=0;i<b.originals.size();i++){
            if(!b.originals.get(i).isEmpty()){
                labels.add(i<b.chapterTitles.size()?b.chapterTitles.get(i):"Chapter "+(i+1));originals.add(b.originals.get(i));
            }
        }
        java.util.function.IntConsumer open=i->{
            LinearLayout form=studioForm();
            TextView content=text(originals.get(i),16,ink,false);
            content.setTextIsSelectable(true);add(form,content);
            formSheet("Original text",form,"Done",Dialog::dismiss);
        };
        if(labels.size()==1)open.accept(0);else sheetMenu("Original text",labels.toArray(new String[0]),open);
    }
    private void pickChapterFile(ChapterDraft c,boolean translation){
        Runnable choose=()->{
            pendingChapter=c;pendingTranslation=translation;
            Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("text/*");
            i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,BOOK_TEXT);
        };
        if(!(translation?c.translation:c.original).isEmpty())
            confirmSheet("Replace this text?","Choosing a file will replace the "+(translation?"translation.":"original text."),"Choose file",choose);
        else choose.run();
    }
    private void handleBookFile(android.net.Uri uri){
        if(draft==null){deferredChapter=uri;return;}
        ChapterDraft c=pendingChapter;pendingChapter=null;
        if(c==null)return;
        boolean trans=pendingTranslation;String encoding=draft.encoding;int token=generation;
        Dialog progress=bookBusy("Reading text…");
        io.execute(()->{
            try(InputStream in=getContentResolver().openInputStream(uri)){
                String value=new String(BookFormats.bytes(in,2_000_000),java.nio.charset.Charset.forName(encoding)).replace("\uFEFF","");
                if(!BookDraft.hasText(value)||value.length()>BookFormats.MAX_TEXT)throw new IOException();
                runOnUiThread(()->{
                    if(!activeImport(progress,token))return;
                    if(trans)c.translation=value;else{c.original=value;c.before="";}
                    changedBook();
                });
            }catch(Exception ex){runOnUiThread(()->{
                if(activeImport(progress,token))toast("Choose a readable text file under 2 MB and one million characters.");
            });}
        });
    }
    private ArrayList<String> chapterParts(String value,String separator,Locale lang,String regexExpression){ArrayList<String> raw=new ArrayList<>();if(separator.equals("Custom regex")){if(regexExpression.length()>300)throw new IllegalArgumentException("Separator expression exceeds 300 characters");raw.addAll(Arrays.asList(com.google.re2j.Pattern.compile(regexExpression).split(value)));}else if(separator.equals("End of sentence")){BreakIterator it=BreakIterator.getSentenceInstance(lang);it.setText(value);for(int a=it.first(),b=it.next();b!=BreakIterator.DONE;a=b,b=it.next())raw.add(value.substring(a,b));}else{String regex=separator.equals("Empty line")?"(?:\\r?\\n[\\t ]*){2,}":separator.equals("Punctuation symbols")?"(?<=[.!?。！？;；ฯ])|\\r?\\n":"\\r?\\n";raw.addAll(Arrays.asList(value.split(regex)));}ArrayList<String> result=new ArrayList<>();for(String s:raw)if(!s.trim().isEmpty())result.add(s.trim());return result;}
    private void finishBook(){
        if(draft==null||importingBook)return;
        flushDraft();importingBook=true;
        BookDraft snapshot=draft.snapshot();snapshot.title=snapshot.displayTitle();
        Dialog progress=bookBusy("Preparing book…");int token=generation;
        io.execute(()->{try{ArrayList<String> paragraphs=new ArrayList<>(),translations=new ArrayList<>(),titles=new ArrayList<>();ArrayList<Integer> starts=new ArrayList<>();long total=0;boolean autoAligned=false;
        for(int i=0;i<snapshot.chapters.size();i++){ChapterDraft c=snapshot.chapters.get(i);total+=(long)c.original.length()+c.translation.length();if(total>1_000_000)throw new IllegalArgumentException("Book exceeds 1 million characters");if(c.original.trim().isEmpty())throw new IllegalArgumentException("Add original text to chapter "+(i+1));ArrayList<String> p=chapterParts(c.original,snapshot.separator,locale(snapshot.source),snapshot.regex),t=chapterParts(c.translation,snapshot.separator,locale(snapshot.target),snapshot.regex);if(p.isEmpty())throw new IllegalArgumentException("No readable text in chapter "+(i+1));starts.add(paragraphs.size());titles.add(c.title.trim().isEmpty()?"Chapter "+(i+1):c.title.trim());
            if(t.isEmpty()){for(String text:p){ArrayList<String> parts=new ArrayList<>();splitParagraph(parts,text,locale(snapshot.source));for(String part:parts){paragraphs.add(part);translations.add("");}}}else{autoAligned|=p.size()!=t.size();for(ParallelAlign.Pair pair:ParallelAlign.align(p,t)){if(pair.original.length()>6000||pair.translation.length()>12000)throw new IllegalArgumentException("An aligned section is too long; split chapter "+(i+1)+" into smaller pieces");paragraphs.add(pair.original);translations.add(pair.translation);}}}
        Book book=new Book(snapshot.id,snapshot.title,snapshot.source,snapshot.target,paragraphs);
        book.author=snapshot.author.trim();book.cover=snapshot.cover;book.translations=translations;
        book.chapterTitles=titles;book.chapterStarts=starts;
        for(ChapterDraft c:snapshot.chapters)if(!c.before.isEmpty()){
            for(ChapterDraft part:snapshot.chapters)book.originals.add(part.before);
            break;
        }
        final boolean review=autoAligned;
        runOnUiThread(()->{
            importingBook=false;
            if(!activeImport(progress,token))return;
            if(review)reviewAlignment(book,snapshot.folder);else commitBook(book,snapshot.folder);
        });
        }catch(Exception e){runOnUiThread(()->{
            importingBook=false;if(activeImport(progress,token))toast(e.getMessage());
        });}});
    }
    private void commitBook(Book book,String folder){
        importingBook=true;
        Dialog progress=bookBusy("Saving book…");int token=generation;
        draftIo.execute(()->{
            try{
                saveBook(book);
                prefs.edit().putString("book:folder:"+book.id,folder).apply();
                runOnUiThread(()->{
                    importingBook=false;
                    if(!activeImport(progress,token))return;
                    books.add(book);forgetDraft(false);
                    searchingLibrary=browseFolders=false;shelfLanguage=shelfAuthor=libraryQuery="";
                    libraryFolder=folder;showAllFolders=folder.isEmpty();shelfStatus=0;
                    libraryOrigin=book.id;openShelfBook(book);acknowledge("Book saved");
                });
            }catch(Exception e){runOnUiThread(()->{
                importingBook=false;if(activeImport(progress,token))toast("Couldn’t save this book. Your draft is still available.");
            });}
        });
    }
    private void reviewAlignment(Book book,String folder){
        int[] at={0};
        while(at[0]<book.translations.size()-1&&book.translations.get(at[0]).isEmpty())at[0]++;
        LinearLayout form=studioForm();
        add(form,text("Sections were paired by length and order. Check the matches, or close to edit.",Design.LABEL,muted,false));
        gap(form,12);
        LinearLayout controls=horizontal();
        TextView label=text("",Design.LABEL,accent,true),original=text("",18,ink,false),translated=text("",15,ink,false);
        label.setGravity(Gravity.CENTER);
        Runnable update=()->{
            label.setText(getString(R.string.book_alignment,at[0]+1,book.paragraphs.size()));
            original.setText(book.paragraphs.get(at[0]));
            translated.setText(book.translations.get(at[0]));
            controls.getChildAt(0).setEnabled(at[0]>0);
            controls.getChildAt(2).setEnabled(at[0]+1<book.paragraphs.size());
        };
        controls.addView(iconButton("back","Previous section",()->{at[0]--;update.run();}));
        weight(controls,label);
        controls.addView(iconButton("next","Next section",()->{at[0]++;update.run();}));
        add(form,controls);divider(form);gap(form,12);
        add(form,text(book.source,Design.LABEL,accent,true));gap(form,6);add(form,original);gap(form,16);
        add(form,text(book.target,Design.LABEL,accent,true));gap(form,6);add(form,translated);
        update.run();
        formSheet("Check translations",form,"Accept and read",d->{d.dismiss();commitBook(book,folder);});
    }
    private void chapterMenu(){if(current==null)return;Book b=current;if(b.chapterTitles.isEmpty()){toast("This book has no chapter list");return;}int at=Math.max(0,prefs.getInt("page:"+b.id,0))*PAGE;String[] labels=new String[b.chapterTitles.size()];for(int n=0;n<labels.length;n++){int start=b.chapterStarts.get(n),end=n+1<labels.length?b.chapterStarts.get(n+1):b.paragraphs.size();labels[n]=b.chapterTitles.get(n)+" · "+(start/PAGE+1)+(at+PAGE>start&&at<end?"  • Current page":"");}sheetMenu("Contents",labels,i->jumpParagraph(b.chapterStarts.get(i)));}
    private static final int FULL_BOOK=55;
    private void pickWholeBook(){Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT);i.setType("*/*");i.addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(i,FULL_BOOK);}
    private String displayName(android.net.Uri u){try(android.database.Cursor c=getContentResolver().query(u,null,null,null,null)){if(c!=null&&c.moveToFirst()){int i=c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME);if(i>=0)return c.getString(i);}}catch(Exception ignored){}return "Imported book";}
    private void importWholeBook(android.net.Uri uri){loadWholeBook(uri,prefs.getString("settings:encoding","UTF-8"));}
    private void loadWholeBook(android.net.Uri uri,String encoding){
        int token=generation;
        Dialog progress=bookBusy("Reading book…");
        io.execute(()->{
            try(InputStream in=getContentResolver().openInputStream(uri)){
                String name=displayName(uri),mime=getContentResolver().getType(uri);
                boolean plain=name.toLowerCase(Locale.ROOT).endsWith(".txt")||"text/plain".equals(mime);
                BookFormats.Result parsed=BookFormats.parse(this,in,name,mime,encoding);
                BookDraft book=fromImported(parsed);book.encoding=encoding;
                runOnUiThread(()->{
                    if(!activeImport(progress,token))return;
                    if(!plain){draft=book;changedBook();return;}
                    LinearLayout form=studioForm();
                    String value=book.chapters.get(0).original;
                    add(form,text(book.title,Design.SECTION,ink,true));gap(form,6);
                    add(form,text(book.source+" → "+book.target,Design.LABEL,muted,false));gap(form,12);
                    TextView excerpt=text(value.substring(0,Math.min(800,value.length())),16,ink,false);
                    excerpt.setMaxLines(6);excerpt.setEllipsize(TextUtils.TruncateAt.END);add(form,excerpt);gap(form,12);divider(form);
                    Dialog[] preview={null};
                    groupRow(form,"Text encoding",encoding,()->pickOption("Text encoding",ENCODINGS,v->{
                        preview[0].dismiss();loadWholeBook(uri,v);
                    }));
                    if(value.indexOf(0xfffd)>=0||value.indexOf(0)>=0)
                        add(form,text("Some characters look unreadable. Try another encoding.",Design.LABEL,muted,false));
                    preview[0]=formSheet("Preview text",form,"Continue",d->{d.dismiss();draft=book;changedBook();});
                });
            }catch(Exception e){runOnUiThread(()->{
                if(activeImport(progress,token))confirmSheet("Couldn’t open book",
                    (e instanceof IOException&&e.getMessage()!=null?e.getMessage():"Try a readable EPUB, PDF, TXT or FB2 file."),
                    "Choose another file",this::pickWholeBook);
            });}
        });
    }
    private BookDraft fromImported(BookFormats.Result r){BookDraft b=new BookDraft();b.title=r.title;b.author=r.author;StudyProfile pair=study;b.folder=activeFolder();b.defaultSource=pair.source;b.fixedLanguage=!r.language.isEmpty()&&!r.language.equalsIgnoreCase("und");b.source=pair.suggested(r.language,r.chapters.isEmpty()?"":r.chapters.get(0).text);b.target=pair.target;b.separator=prefs.getBoolean("reader:original",true)?"Line break":"End of sentence";for(BookFormats.Chapter c:r.chapters){ChapterDraft d=new ChapterDraft();d.title=c.title;d.original=c.text;b.chapters.add(d);}if(r.cover!=null){File file=new File(getFilesDir(),"cover-"+UUID.randomUUID()+".jpg");try{BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;BitmapFactory.decodeByteArray(r.cover,0,r.cover.length,opts);opts.inSampleSize=1;while(Math.max(opts.outWidth,opts.outHeight)/opts.inSampleSize>1000)opts.inSampleSize*=2;opts.inJustDecodeBounds=false;Bitmap bitmap=BitmapFactory.decodeByteArray(r.cover,0,r.cover.length,opts);if(bitmap!=null){try(FileOutputStream out=new FileOutputStream(file)){bitmap.compress(Bitmap.CompressFormat.JPEG,88,out);}bitmap.recycle();b.cover=file.getName();}}catch(Exception ignored){file.delete();}}return b;}
    private String catalogLang="th",catalogQuery="";private int catalogRequest=0;
    private void showCatalogue(){
        base(5);LinearLayout col=scroll();topTitle(col,"Free books","Library",this::showLibrary);
        add(col,sectionTitle("Project Gutenberg"));gap(col,5);
        add(col,text("Available titles vary by language. Check local copyright rules before downloading.",Design.LABEL,muted,false));
        groupRow(col,"Language",catalogLang.isEmpty()?"All languages":StudyProfile.name(catalogLang),()->
            sheetMenu("Catalogue language",new String[]{study.source,"All languages","Choose language"},i->{
                if(i==2)pickLanguage("Catalogue language",v->{catalogLang=StudyProfile.code(v);showCatalogue();});
                else{catalogLang=i==0?study.from:"";showCatalogue();}
            }));
        EditText search=field("Search title or author",catalogQuery);watchField(search,q->catalogQuery=q);add(col,search);
        gap(col,10);LinearLayout results=vertical();
        add(col,action("Search catalogue",true,()->searchCatalogue(results,"")));gap(col,18);
        add(col,sectionTitle("Practice books"));gap(col,4);
        add(col,text("Thai → English  ·  Available offline",Design.LABEL,muted,false));
        toolRow(col,"book","A walk by the river",true,()->starterBook(0));
        toolRow(col,"book","At the market",true,()->starterBook(1));
        divider(col);gap(col,16);add(col,sectionTitle("Catalogue results"));gap(col,8);
        add(col,results);searchCatalogue(results,"");
    }
    private void searchCatalogue(LinearLayout results,String next){int request=++catalogRequest;String lang=catalogLang,q=catalogQuery;results.removeAllViews();add(results,text("Loading books…",15,muted,false));io.execute(()->{try{JSONObject data=next.isEmpty()?OnlineBooks.catalogue(lang,q):OnlineBooks.json(next,"");JSONArray arr=data.getJSONArray("results");String more=data.optString("next","");runOnUiThread(()->{if(screen!=5||request!=catalogRequest)return;results.removeAllViews();int available=0;for(int i=0;i<arr.length();i++){JSONObject book=arr.optJSONObject(i);if(book==null||book.optBoolean("copyright",true))continue;String url=OnlineBooks.epubUrl(book);if(url.isEmpty())continue;available++;String title=book.optString("title","Untitled"),author="";JSONArray authors=book.optJSONArray("authors");if(authors!=null&&authors.length()>0&&authors.optJSONObject(0)!=null)author=authors.optJSONObject(0).optString("name");LinearLayout card=vertical();card.setBackground(shape(paper,Design.GROUP));card.setPadding(d(Design.X4),d(Design.X3),d(Design.X4),0);add(card,text(title,Design.EMPHASIS,ink,true));add(card,text(author,Design.LABEL,muted,false));add(card,link("Import EPUB",()->downloadCatalogue(book)));add(results,card);gap(results,8);}if(available==0)add(results,text("No downloadable books on this page. Try another language or search.",15,muted,false));if(more.startsWith("https://gutendex.com/"))add(results,action("Next page",false,()->searchCatalogue(results,more)));});}catch(Exception e){runOnUiThread(()->{if(screen!=5||request!=catalogRequest)return;results.removeAllViews();add(results,text("Catalogue unavailable: "+e.getMessage(),15,muted,false));add(results,action("Retry",false,()->searchCatalogue(results,next)));});}});}
    private void downloadCatalogue(JSONObject book){
        String url=OnlineBooks.epubUrl(book);
        confirmSheet("Download this book?",book.optString("title")+" · Project Gutenberg","Download",()->{
            Dialog progress=bookBusy("Downloading book…");int token=generation;
            io.execute(()->{
                try{
                    byte[] data=OnlineBooks.get(url,"","application/epub+zip",BookFormats.MAX_FILE);
                    BookDraft imported=fromImported(BookFormats.parse(this,new ByteArrayInputStream(data),"book.epub","application/epub+zip","UTF-8"));
                    runOnUiThread(()->{if(activeImport(progress,token)){draft=imported;changedBook();}});
                }catch(Exception e){runOnUiThread(()->{
                    if(activeImport(progress,token))confirmSheet("Download failed","Check your connection or choose another book.","Retry",()->downloadCatalogue(book));
                });}
            });
        });
    }
    private String installedVersion(){try{return getPackageManager().getPackageInfo(getPackageName(),0).versionName;}catch(Exception e){return "unknown";}}
    private long installedCode(){try{return getPackageManager().getPackageInfo(getPackageName(),0).versionCode;}catch(Exception e){return 0;}}
    private void openUrl(String url){try{startActivity(new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(url)));}catch(Exception e){toast("Cannot open browser");}}
    private View updateDot,settingsNav;
    private boolean checkingRelease;
    private int checkSerial;
    private final Runnable releaseTimer=this::automaticUpdate;
    private boolean hasUpdate(){return prefs.getLong("release:latest",0)>installedCode();}
    private void openUpdateNotice(Intent intent){
        if(intent!=null&&UpdateJob.OPEN.equals(intent.getAction())){
            intent.setAction(null);
            if(hasUpdate())checkUpdates();
        }
    }
    private void enableAlerts(){
        if(Build.VERSION.SDK_INT>=33&&checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED
                &&(!prefs.getBoolean("askedUpdateAlerts",false)||shouldShowRequestPermissionRationale(android.Manifest.permission.POST_NOTIFICATIONS))){
            prefs.edit().putBoolean("askedUpdateAlerts",true).apply();
            requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},7413);
        }else startActivity(new Intent(android.provider.Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(android.provider.Settings.EXTRA_APP_PACKAGE,getPackageName()));
    }
    @Override public void onRequestPermissionsResult(int request,String[] names,int[] results){
        super.onRequestPermissionsResult(request,names,results);
        if(request==7413){
            UpdateJob.announce(this,prefs,prefs.getLong("release:latest",0));
            if(screen==3)settingsPage(section);
        }
    }
    private void automaticUpdate(){
        mainHandler.removeCallbacks(releaseTimer);
        if(!foreground||checkingRelease||!prefs.getBoolean("settings:autoUpdates",true))return;
        long wait=ReleaseCheck.waitTime(System.currentTimeMillis(),prefs.getLong("release:checked",0));
        if(wait>0){mainHandler.postDelayed(releaseTimer,wait);return;}
        checkingRelease=true;
        int serial=++checkSerial;
        java.util.concurrent.CompletableFuture.runAsync(()->{
            long code=0;
            try{code=ReleaseCheck.code(OnlineBooks.release("").getString("tag_name"));}catch(Exception offline){}
            long result=code;
            mainHandler.post(()->{
                checkingRelease=false;
                if(isDestroyed()||isFinishing()||!prefs.getBoolean("settings:autoUpdates",true))return;
                if(serial==checkSerial&&result>0)recordRelease(result);
                if(foreground)mainHandler.postDelayed(releaseTimer,result==0?3600000:ReleaseCheck.PERIOD);
            });
        });
    }
    private void recordRelease(long code){
        UpdateJob.announce(this,prefs,code);
        boolean changed=hasUpdate()!=(code>installedCode());
        prefs.edit().putLong("release:checked",System.currentTimeMillis()).putLong("release:latest",code).apply();
        if(updateDot!=null){
            updateDot.setVisibility(hasUpdate()?View.VISIBLE:View.GONE);
            settingsNav.setContentDescription(ui("Settings")+(hasUpdate()?", update available":""));
        }
        if(changed&&screen==3&&((section==0&&settingsQuery.isEmpty())||section==SettingsDirectory.ABOUT))settingsPage(section);
    }
    private void showReleaseNotes(boolean automatic){
        long version=installedCode();
        if(automatic){
            if(prefs.getLong("release:seen",0)>=version)return;
            try{
                android.content.pm.PackageInfo pkg=getPackageManager().getPackageInfo(getPackageName(),0);
                if(pkg.firstInstallTime==pkg.lastUpdateTime){
                    prefs.edit().putLong("release:seen",version).apply();return;
                }
            }catch(Exception unavailable){return;}
            if(getIntent().getData()!=null)return;
        }
        statusIo.execute(()->{
            try{
                List<String[]> notes=ReleaseNotes.read(getAssets().open(ReleaseNotes.FILE));
                runOnUiThread(()->{
                    if(!foreground||isFinishing()||isDestroyed()||notes.isEmpty())return;
                    if(automatic&&prefs.getLong("release:seen",0)>=version)return;
                    releaseSheet(notes,false);
                    prefs.edit().putLong("release:seen",version).apply();
                });
            }catch(IOException unavailable){if(!automatic)runOnUiThread(()->toast("Release notes unavailable"));}
        });
    }
    private void releaseSheet(List<String[]> notes,boolean install){
        ToolMenu sheet=new ToolMenu(install?"Ready to install":"What’s new");
        LinearLayout col=sheet.rows;gap(col,14);
        add(col,text(install?"What’s new in this update":"SerenReader  "+installedVersion(),13,accent,true));
        for(String[] entry:notes){
            gap(col,16);add(col,text(entry[0],16,ink,true));gap(col,4);
            add(col,text(entry[1],14,muted,false));
        }
        if(install&&notes.isEmpty())add(col,text("A verified update is ready.",14,ink,false));
        gap(col,20);
        add(col,action(install?"Install update":"Got it",true,()->{sheet.dialog.dismiss();if(install)requestInstall();}));
        if(install)add(col,link("Check latest",()->{sheet.dialog.dismiss();checkLatestRelease();}));
        sheet.show();
    }
    private void checkUpdates(){
        File ready=updateFile();
        if(!ready.isFile()){checkLatestRelease();return;}
        int request=++checkSerial;
        long version=hasUpdate()?prefs.getLong("release:latest",0):0;
        io.execute(()->{
            try{verifyUpdate(ready,version);}
            catch(Exception stale){
                runOnUiThread(()->{if(request==checkSerial&&!isDestroyed()&&!isFinishing())checkLatestRelease();});
                return;
            }
            List<String[]> notes=ReleaseNotes.downloaded(ready);
            runOnUiThread(()->{
                if(request==checkSerial&&!isDestroyed()&&!isFinishing())releaseSheet(notes,true);
            });
        });
    }
    private void checkLatestRelease(){String token="";++checkSerial;ProgressDialog progress=new ProgressDialog(this,R.style.LinguaDialogDark);progress.setMessage("Checking release…");progress.setCancelable(false);progress.show();io.execute(()->{try{JSONObject release=OnlineBooks.release(token);String tag=release.getString("tag_name");long version=ReleaseCheck.code(tag);boolean newer=version>installedCode();runOnUiThread(()->{if(isDestroyed()||isFinishing())return;progress.dismiss();recordRelease(version);AlertDialog.Builder box=alert().setTitle(newer?"Update available":"You're up to date").setMessage("Installed: "+installedVersion()+"\nLatest: "+release.optString("name",tag));if(newer)box.setPositiveButton("Download & install",(a,b)->downloadUpdate(release,token,version)).setNeutralButton("Browser",(a,b)->openUrl(OnlineBooks.RELEASE)).setNegativeButton("Later",null);else box.setPositiveButton("Done",null);box.show();});}catch(Exception e){runOnUiThread(()->{if(isDestroyed()||isFinishing())return;progress.dismiss();alert().setTitle("Could not check updates").setMessage(e.getMessage()+". Try again later or open the release page.").setPositiveButton("Open release",(a,b)->openUrl(OnlineBooks.RELEASE)).setNegativeButton("Cancel",null).show();});}});}
    private static final int INSTALL_ACCESS=56;
    private File updateFile(){return UpdateJob.file(this);}
    private void requestInstall(){if(getPackageManager().canRequestPackageInstalls())launchInstaller();else alert().setTitle("Allow app installation").setMessage("Android needs permission to open the signed update. You can disable it after installing.").setNegativeButton("Later",null).setPositiveButton("Open settings",(a,b)->{try{startActivityForResult(new Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,android.net.Uri.parse("package:"+getPackageName())),INSTALL_ACCESS);}catch(Exception e){toast("Use the browser download instead");}}).show();}
    private void downloadUpdate(JSONObject release,String token,long version){
        ProgressDialog progress=new ProgressDialog(this,R.style.LinguaDialogDark);
        progress.setTitle("Software update");progress.setMessage("Downloading signed update…");
        progress.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);progress.setMax(100);progress.setCancelable(false);progress.show();
        io.execute(()->{
            try{
                UpdateJob.fetch(getApplicationContext(),release,token,version,n->runOnUiThread(()->{
                    if(progress.isShowing())progress.setProgress(n);
                }));
                List<String[]> notes=ReleaseNotes.downloaded(updateFile());
                runOnUiThread(()->{if(!isFinishing()&&!isDestroyed()){progress.dismiss();releaseSheet(notes,true);}});
            }catch(Exception e){runOnUiThread(()->{
                if(isFinishing()||isDestroyed())return;
                progress.dismiss();alert().setTitle("Update download failed").setMessage(e.getMessage())
                    .setNegativeButton("Cancel",null).setPositiveButton("Open browser",(a,b)->openUrl(OnlineBooks.RELEASE)).show();
            });}
        });
    }
    private void verifyUpdate(File file,long expected)throws Exception{UpdateJob.verify(this,file,expected);}
    private void launchInstaller(){try{File file=updateFile();verifyUpdate(file,0);android.net.Uri uri=androidx.core.content.FileProvider.getUriForFile(this,getPackageName()+".updates",file);Intent intent=new Intent(Intent.ACTION_VIEW);intent.setDataAndType(uri,"application/vnd.android.package-archive");intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);startActivity(intent);}catch(Exception e){toast("Cannot launch installer: "+e.getMessage());}}
    private void starterBook(int index){BookDraft b=new BookDraft();b.title=index==0?"A walk by the river":"At the market";b.author="SerenReader · original practice text";b.separator="Line break";ChapterDraft c=new ChapterDraft();c.title=b.title;if(index==0){c.original="ตอนเย็นฉันไปเดินเล่นริมแม่น้ำ\nลมพัดเบาๆ และอากาศไม่ร้อนมาก\nฉันหยุดพักใต้ต้นไม้ แล้วมองดูน้ำที่ไหลไปช้าๆ";c.translation="In the evening I go for a walk by the river.\nA gentle breeze blows, and it is not very hot.\nI stop to rest under a tree and watch the water flowing slowly.";}else{c.original="เช้าวันนี้ฉันไปตลาดกับเพื่อน\nที่ตลาดมีผักและผลไม้หลายชนิด\nฉันซื้อกล้วยหนึ่งหวี แล้วกลับบ้าน";c.translation="This morning I go to the market with a friend.\nThere are many kinds of vegetables and fruit at the market.\nI buy a bunch of bananas and then go home.";}b.chapters.add(c);b.folder=activeFolder();b.fixedLanguage=true;draft=b;changedBook();}
    // Dictionary & AI Studio: shared profiles, action-specific cache, editable entries.
    private String readSecret(String name){try{return Ai.decrypt(prefs.getString(name,""));}catch(Exception e){return "";}}
    private Ai.Config providerProfile(String provider){int n=Math.max(0,Arrays.asList(Ai.PROVIDERS).indexOf(provider));String k="profile:"+provider+":";if(prefs.contains(k+"model"))return new Ai.Config(provider,prefs.getString(k+"model",Ai.MODELS[n]),readSecret(k+"key"));for(String task:new String[]{"word","paragraph"})if(prefs.getString(task+":provider","OpenAI").equals(provider)){String key=readSecret(task+":key");if(!key.isEmpty())return new Ai.Config(provider,prefs.getString(task+":model",Ai.MODELS[n]),key);}return new Ai.Config(provider,Ai.MODELS[n],"");}
    private String providerCatalog(String provider){switch(provider){case "OpenRouter":return "https://openrouter.ai/collections/free-models";case "Groq":return "https://console.groq.com/docs/models";case "NVIDIA":return "https://build.nvidia.com/";case "Gemini":return "https://ai.google.dev/gemini-api/docs/models";case "OpenAI":return "https://platform.openai.com/docs/models";case "Claude":return "https://console.anthropic.com/";case "DeepSeek":return "https://platform.deepseek.com/";default:return "";}}
    private void speedMenu(){
        String[] providers={TranslationPolicy.DEVICE,"OpenRouter","Gemini","Groq"};
        String[] labels=new String[providers.length];
        for(int i=0;i<providers.length;i++){
            String name=providers[i];
            labels[i]=name;
        }
        sheetMenu("Translation speed",labels,i->speedSample(providers[i]));
    }
    private void speedSample(String provider){
        boolean local=TranslationPolicy.DEVICE.equals(provider);
        String model=SpeedSample.model(provider);
        Ai.Config sample=local?Ai.DEVICE:new Ai.Config(provider,model,providerProfile(provider).key);
        if(!sample.ready()){profileEditor(provider,()->speedSample(provider));return;}
        Dialog dialog=new Dialog(this);
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout shell=vertical();shell.setBackground(sheetShape());
        LinearLayout head=horizontal();head.setPadding(d(16),d(4),d(8),0);
        weight(head,text(provider,Design.SECTION,ink,true));
        head.addView(iconButton("close","Close",dialog::dismiss));add(shell,head);divider(shell);
        LinearLayout form=studioForm();
        boolean combined=provider.equals("Gemini");
        final StudyProfile pair=study;
        String[] example=SpeedSample.words(pair.from);
        String word=example[0],sentence=example[1];
        note(form,pair.label()+(combined?" · Translation, explanation and definitions in one request":""));
        add(form,text(word,Design.WORD,ink,false));gap(form,6);
        note(form,sentence);
        divider(form);gap(form,14);
        boolean blocked=Ai.freeOnly.getAsBoolean()&&!sample.free();
        note(form,local?"Runs on this device. The first run may download a language model.":
            blocked?"Free models only is on. SerenReader cannot verify this account’s billing status. Direct tests are blocked.":
            sample.free()?"One free request with this sample only. No retry or saved result.":
            "One sample request. Confirm your account is on the free tier with no billing linked. Paid accounts can incur charges.");
        TextView status=text("",Design.BODY,ink,false);
        status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(form,status);
        if(!blocked){
            TextView run=link(sample.free()?"Run test":"I use an unbilled account · Run test",()->{});
            add(form,run);
            java.util.concurrent.atomic.AtomicBoolean closed=new java.util.concurrent.atomic.AtomicBoolean();
            dialog.setOnDismissListener(d->closed.set(true));
            run.setOnClickListener(v->{
                run.setEnabled(false);status.setText("Translating…");
                io.execute(()->{
                    if(closed.get()||Thread.currentThread().isInterrupted())return;
                    long start=android.os.SystemClock.elapsedRealtime();
                    String result;
                    try{
                        String raw=Ai.ask(sample,pair.source,pair.target,word,sentence,combined?pair.lookupPrompt():TRANSLATE_WORD);
                        String answer=combined?GeminiStudy.parse(raw,word,sentence).answer("Translation")+" · All three ready":raw;
                        result=SpeedSample.elapsed(android.os.SystemClock.elapsedRealtime()-start)+"   ·   "+answer;
                    }catch(java.net.SocketTimeoutException timeout){result="Timed out. Try again later.";}
                    catch(Exception failure){
                        String detail=failure.getMessage();
                        result=detail!=null&&(detail.startsWith("Provider returned HTTP ")||detail.startsWith(provider+" reached a rate"))?
                            detail:"Test failed. Check your connection, model access and free quota.";
                    }
                    String message=result;
                    runOnUiThread(()->{
                        if(closed.get()||!dialog.isShowing()||isDestroyed()||isFinishing())return;
                        status.setText(message);run.setEnabled(true);
                    });
                });
            });
        }
        shell.addView(studioScroll(form),new LinearLayout.LayoutParams(-1,0,1));
        dialog.setContentView(shell);
        showSheet(dialog,Math.min(d(420),getResources().getDisplayMetrics().heightPixels*85/100));
    }
    private void profilesMenu(){String[] labels=new String[Ai.PROVIDERS.length];for(int i=0;i<labels.length;i++){Ai.Config c=providerProfile(Ai.PROVIDERS[i]);labels[i]=c.provider+" · "+(c.ready()?c.model:"Not configured");}sheetMenu("Provider profiles",labels,i->profileEditor(Ai.PROVIDERS[i],()->{if(screen==3)showSettings();}));}
    private LinearLayout studioForm(){LinearLayout form=vertical();form.setPadding(d(Design.INSET),d(Design.X2),d(Design.INSET),d(Design.X3));return form;}
    private ScrollView studioScroll(LinearLayout content){ScrollView sc=new ScrollView(this);sc.setVerticalScrollBarEnabled(false);sc.addView(content);return sc;}
    private EditText studioField(LinearLayout form,String label,String value,boolean multi){add(form,text(label,Design.LABEL,muted,true));gap(form,Design.X1);EditText input=field(label,value);if(multi){input.setSingleLine(false);input.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);input.setGravity(Gravity.TOP|Gravity.START);input.setMinLines(2);input.setMaxLines(5);}add(form,input);gap(form,Design.X3);return input;}
    private void profileEditor(String provider,Runnable done){Ai.Config old=providerProfile(provider);LinearLayout form=studioForm();EditText model=studioField(form,"Model ID",old.model,false),key=studioField(form,"API key",old.key,false);key.setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD|android.text.InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS);add(form,text("Stored encrypted on this device. Model IDs are editable. Free allowances depend on your account. Strict free mode only permits OpenRouter free IDs. Set a provider-side spending limit.",Design.CAPTION,muted,false));if(provider.equals("OpenAI")){
            add(form,text("OpenAI API usage is billed separately from ChatGPT subscriptions.",Design.LABEL,muted,false));
            add(form,link("OpenAI API keys",()->openUrl("https://platform.openai.com/api-keys")));
        }else if(provider.equals("Gemini")||provider.equals("Groq")){
            boolean google=provider.equals("Gemini");
            note(form,google?"Choose a free-tier project without linked billing. Google may use free-tier content to improve its products.":"Check your organization is on the Free plan before use.");
            add(form,link(google?"Google AI Studio keys":"Groq API keys",()->openUrl(google?"https://aistudio.google.com/api-keys":"https://console.groq.com/keys")));
            add(form,link("Use "+SpeedSample.model(provider),()->model.setText(SpeedSample.model(provider))));
        }else if(provider.equals("OpenRouter")){
            add(form,text("Use openrouter/free with an OpenRouter API key. Free models have availability and rate limits.",Design.LABEL,muted,false));
            add(form,link("Use free models",()->model.setText(R.string.free_model_id)));
            add(form,link("OpenRouter API keys",()->openUrl("https://openrouter.ai/settings/keys")));
        }
        String catalog=providerCatalog(provider);if(!catalog.isEmpty())add(form,link("Provider account & model catalogue ›",()->openUrl(catalog)));formSheet(provider,form,dialog->{try{String m=model.getText().toString().trim(),k=key.getText().toString().trim();if(m.isEmpty()&&!k.isEmpty()){model.setError("Enter a model ID");return;}String prefix="profile:"+provider+":";prefs.edit().putString(prefix+"model",m).putString(prefix+"key",Ai.encrypt(k)).apply();dialog.dismiss();done.run();}catch(Exception e){toast("Could not encrypt key");}});}
    private void selectProvider(String task,String title,Runnable done){
        boolean device=!task.equals("research")&&!(task.equals("translator")&&"Definition".equals(prefs.getString("settings:translator","Translation")));
        ArrayList<String> labels=new ArrayList<>();
        if(device)labels.add("Google ML Kit · Free on device");
        for(String name:Ai.PROVIDERS){
            Ai.Config c=providerProfile(name);
            labels.add(name+" · "+(c.ready()?c.model:name.equals("OpenRouter")?"Free models · Set up":"Set up"));
        }
        sheetMenu(title,labels.toArray(new String[0]),n->{
            if(device&&n==0){
                prefs.edit().putBoolean("settings:device:"+task,true).apply();done.run();return;
            }
            String provider=Ai.PROVIDERS[n-(device?1:0)];
            Runnable choose=()->taskModel(task,provider,done);
            if(providerProfile(provider).ready())choose.run();else profileEditor(provider,choose);
        });
    }
    private void taskModel(String task,String provider,Runnable done){Ai.Config profile=providerProfile(provider),previous=cloudConfig(task);LinearLayout form=studioForm();EditText model=studioField(form,"Model override (optional)",previous.provider.equals(provider)&&!previous.model.equals(profile.model)?previous.model:"",false);add(form,text("Leave blank to use the shared profile model: "+profile.model+". Paragraphs and word explanations can use different models with the same key.",Design.CAPTION,muted,false));alert().setTitle(provider+" model").setView(studioScroll(form)).setNegativeButton("Cancel",null).setPositiveButton("Use model",(a,b)->{String m=model.getText().toString().trim();android.content.SharedPreferences.Editor editor=prefs.edit().putBoolean("settings:device:"+task,false).putString(task+":provider",provider).putBoolean(task+":shared",true);if(m.isEmpty())editor.remove(task+":modelOverride");else editor.putString(task+":modelOverride",m);editor.apply();done.run();}).show();}
    private static final String[] STUDIO_ACTIONS={"Meaning","Grammar","Examples","Definitions","Transcription","Initial form","Synonyms","Etymology","Thai tones & particles","Buddhist terminology","Concise meaning","Translation","Explanation (en)","Etymology (en)","Explanation","Definitions (en)"};
    private static final String[] STUDIO_PROMPTS={"Give up to four brief contextual meanings, one per line. Put the best meaning first. Do not number the lines.","Explain part of speech, grammar, register and usage in this passage. Be concise.","Give three natural short examples with translations, appropriate to the selected expression.","Give alternative dictionary meanings and note which apply in context. One meaning per line.","Provide pronunciation, transliteration and, for Thai, tones by syllable. Note uncertainties.","Give the dictionary or root form and explain the morphological relationship. Do not invent a root.","Give close synonyms with distinctions in meaning and register.","Explain word formation and any well-established etymology. Say when uncertain.","Explain Thai tones, particles, politeness and relevant spelling rules. If not Thai, explain pronunciation and particles where relevant.","Explain relevant Buddhist or Pali-derived terminology and distinguish ordinary usage from technical usage. Do not assume a Buddhist meaning without evidence.","Return only one concise target-language equivalent appropriate to the selected word in context. If ambiguous, state uncertainty briefly.",TRANSLATE_WORD,"Explain this expression and its use in English.","Give the established etymology in English. State uncertainties.","Explain this expression in the target language.","Give brief dictionary definitions in English, one per line."};
    private JSONArray customActions(){try{return new JSONArray(prefs.getString("studio:custom","[]"));}catch(Exception e){return new JSONArray();}}
    private void customMenu(){JSONArray arr=customActions();ArrayList<String> titles=new ArrayList<>();for(int n=0;n<arr.length();n++){JSONObject j=arr.optJSONObject(n);titles.add(j==null?"Untitled":j.optString("title"));}titles.add("+ New action");sheetMenu("Custom AI actions",titles.toArray(new String[0]),n->customEditor(n));}
    private void customEditor(int index){JSONArray arr=customActions();JSONObject old=arr.optJSONObject(index);LinearLayout form=studioForm();EditText name=studioField(form,"Action name",old==null?"":old.optString("title"),false),prompt=studioField(form,"Instructions",old==null?"":old.optString("prompt"),true);EditText providerField=studioField(form,"Provider override (optional)",old==null?"":old.optString("provider"),false),modelField=studioField(form,"Model override (optional)",old==null?"":old.optString("model"),false);add(form,link("Choose provider profile",()->sheetMenu("Provider",Ai.PROVIDERS,n->providerField.setText(Ai.PROVIDERS[n]))));add(form,text("Blank provider uses the active word profile. The selected text, languages and surrounding passage are included automatically.",Design.CAPTION,muted,false));AlertDialog.Builder builder=alert().setTitle(old==null?"New action":"Edit action").setView(studioScroll(form)).setNegativeButton("Cancel",null).setPositiveButton("Save",null);if(old!=null)builder.setNeutralButton("Delete",(a,b)->alert().setMessage("Delete this custom action?").setNegativeButton("Cancel",null).setPositiveButton("Delete",(x,y)->{arr.remove(index);prefs.edit().putString("studio:custom",arr.toString()).apply();if(orderedActions(true).isEmpty())prefs.edit().putBoolean("settings:enabled:Meaning",true).apply();if(screen==3&&section==6)showSettings();else customMenu();}).show());AlertDialog dialog=builder.create();dialog.setOnShowListener(v->dialog.getButton(-1).setOnClickListener(w->{String t=name.getText().toString().trim(),p=prompt.getText().toString().trim();if(t.isEmpty()||t.length()>60||p.isEmpty()||p.length()>2000){toast("Use a name of 1–60 and prompt of 1–2000 characters");return;}try{if(old==null&&arr.length()>=30){toast("Up to 30 custom actions");return;}String provider=providerField.getText().toString().trim(),model=modelField.getText().toString().trim();if(!provider.isEmpty()&&!Arrays.asList(Ai.PROVIDERS).contains(provider)){providerField.setError("Choose a known provider");return;}if(provider.isEmpty()&&!model.isEmpty()){providerField.setError("Choose the provider for this model");return;}arr.put(index,new JSONObject().put("id",old==null?UUID.randomUUID().toString():old.optString("id","legacy:"+old.optString("title")+":"+old.optString("prompt").hashCode())).put("title",t).put("prompt",p).put("provider",provider).put("model",model));prefs.edit().putString("studio:custom",arr.toString()).apply();dialog.dismiss();if(screen==3&&section==6)showSettings();else customMenu();}catch(Exception e){toast("Could not save action");}}));dialog.show();}
    private String studioKey(Ai.Config c,Book b,int i,String word,String prompt){return "studio:"+cacheKey(c,b,i,word+"\nACTION\n"+prompt,true);}
    private JSONObject findEntry(Book b,String word){return findPersonal(b.source,b.target,word);}
    private final android.util.LruCache<String,String> languageKeys=new android.util.LruCache<>(64);
    private String languageIdentity(String value){
        String key=languageKeys.get(value);
        if(key==null){
            String tag=locale(value).toLanguageTag();
            key=PersonalLexicon.languageKey(tag.equals("und")?value:tag);
            languageKeys.put(value,key);
        }
        return key;
    }
    private String personalIdentity(String source,String target,String word){
        return languageIdentity(source)+"\u0000"+languageIdentity(target)+"\u0000"+PersonalLexicon.spelling(word);
    }
    private JSONObject findPersonal(String source,String target,String word){String id=personalIdentity(source,target,word);for(int n=0;n<vocab.length();n++){JSONObject j=vocab.optJSONObject(n);if(j!=null&&identity(j).equals(id))return j;}return null;}
    // Keep per-sense credit alongside the older entry-wide source string, including on backup.
    private void creditSense(JSONObject entry,String definition,String origin)throws JSONException{
        if(origin.isEmpty()||origin.equals("My Dictionary"))return;
        JSONObject sources=entry.optJSONObject("meaningSources");
        if(sources==null){sources=new JSONObject();entry.put("meaningSources",sources);}
        for(String line:PersonalLexicon.meanings(definition))
            sources.put(line,WordSenses.mergeSources(sources.optString(line),origin));
    }

    private void retainCredits(JSONObject entry,String definition,boolean manual)throws JSONException{
        JSONObject sources=entry.optJSONObject("meaningSources");
        List<String> before=PersonalLexicon.meanings(entry.optString("meaning"));
        JSONObject kept=new JSONObject();
        for(String line:PersonalLexicon.meanings(definition)){
            if(sources!=null&&sources.has(line))kept.put(line,sources.optString(line));
            else if(manual&&!before.contains(line))kept.put(line,"Personal");
        }
        entry.put("meaningSources",kept);
    }

    private String meaningCredit(JSONObject entry,String line){
        JSONObject sources=entry.optJSONObject("meaningSources");
        return sources==null?"":sources.optString(PersonalLexicon.spelling(line));
    }

    private WordSenses.Sense personalSense(JSONObject entry){
        String first=preferred(entry);
        StringJoiner details=new StringJoiner("\n");
        String definition=ResearchFile.detail(entry,first).optString("definition");
        if(!definition.isEmpty())details.add(definition);
        String credit=meaningCredit(entry,first);
        if(!credit.isEmpty())details.add(credit);
        for(String line:PersonalLexicon.meanings(entry.optString("meaning"))){
            if(first.equals(line))continue;
            String source=meaningCredit(entry,line);
            details.add(glossLabel(entry,line)+(source.isEmpty()?"":" · "+source));
        }
        return new WordSenses.Sense("My Dictionary",first,ResearchFile.role(entry,first),details.toString());
    }

    private String preferred(JSONObject j){return PersonalLexicon.preferred(j.optString("meaning"),j.optString("preferredMeaning"));}
    private void recordRevision(JSONObject j,String next,String reason)throws JSONException{
        String before=j.optString("meaning");if(before.isEmpty()||before.equals(next))return;
        JSONArray history=j.optJSONArray("meaningHistory");if(history==null)history=new JSONArray();while(history.length()>=12)history.remove(0);
        history.put(new JSONObject().put("at",System.currentTimeMillis()).put("meaning",before.length()>3500?before.substring(0,3500):before).put("preferred",preferred(j)).put("reason",reason).put("status",j.optString("meaningReviewStatus")).put("evidence",clip(j.optString("meaningReviewEvidence"),2000)).put("model",j.optString("meaningReviewModel")));
        j.put("meaningHistory",history);j.remove("meaningReviewStatus");j.remove("meaningReviewEvidence");j.remove("meaningReviewModel");
    }
    private void choosePreferred(JSONObject j){List<String> meanings=PersonalLexicon.meanings(j.optString("meaning"));if(meanings.isEmpty())return;sheetMenu("Preferred meaning",glossChoices(j,meanings),n->{try{String next=PersonalLexicon.promote(j.optString("meaning"),meanings.get(n));recordRevision(j,next,"Changed preferred sense");j.put("meaning",next).put("preferredMeaning",meanings.get(n));saveReviews();showWords();}catch(Exception e){toast("Could not update preferred meaning");}});}
    private void showMeaningHistory(JSONObject j){LinearLayout form=studioForm();add(form,text(glossLabel(j,preferred(j)),18,ink,false));JSONArray history=j.optJSONArray("meaningHistory");if(history==null||history.length()==0)add(form,text("No earlier revisions recorded.",13,muted,false));else for(int n=history.length()-1;n>=0;n--){JSONObject h=history.optJSONObject(n);if(h==null)continue;divider(form);add(form,text(new java.text.SimpleDateFormat("d MMM yyyy, HH:mm",Locale.getDefault()).format(new Date(h.optLong("at")))+" · "+h.optString("reason"),11,muted,false));add(form,text(h.optString("meaning"),14,ink,false));if(!h.optString("evidence").isEmpty())add(form,text(h.optString("model")+"\n"+h.optString("evidence"),11,muted,false));gap(form,8);}String sources=j.optString("meaningReviewEvidence");if(!sources.isEmpty()){divider(form);add(form,text("Last approved review · "+j.optString("meaningReviewModel"),12,muted,false));add(form,text(sources,12,muted,false));}Dialog dialog=new Dialog(this);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);LinearLayout shell=vertical();shell.setBackground(sheetShape());LinearLayout header=horizontal();header.setPadding(d(16),0,d(8),0);weight(header,text("Meaning history",16,ink,false));header.addView(inspectorIcon("close","Close",dialog::dismiss));add(shell,header);divider(shell);shell.addView(studioScroll(form),new LinearLayout.LayoutParams(-1,0,1));dialog.setContentView(shell);showSheet(dialog,panelHeight(.65f));}

    private void duplicateHeadwords(){HashMap<String,Integer> counts=new HashMap<>();for(int n=0;n<vocab.length();n++){JSONObject j=vocab.optJSONObject(n);if(study.includes(j))counts.merge(identity(j),1,Integer::sum);}ArrayList<JSONObject> duplicates=new ArrayList<>();ArrayList<String> labels=new ArrayList<>();for(int n=0;n<vocab.length();n++){JSONObject j=vocab.optJSONObject(n);if(study.includes(j)&&counts.getOrDefault(identity(j),0)>1){duplicates.add(j);labels.add(j.optString("word")+" · "+j.optString("source")+" → "+j.optString("target")+"\n"+clip(j.optString("meaning"),120));}}if(duplicates.isEmpty()){toast("No duplicate headwords found");return;}sheetMenu("Duplicate entries · choose one to inspect",labels.toArray(new String[0]),n->editEntry(null,-1,"","","","",duplicates.get(n),this::showWords));}
    private void bulkMeaningReview(){ArrayList<JSONObject> queue=new ArrayList<>();HashMap<String,Integer> counts=new HashMap<>();for(int n=0;n<vocab.length();n++){JSONObject j=vocab.optJSONObject(n);if(study.includes(j))counts.merge(identity(j),1,Integer::sum);}for(int n=0;n<vocab.length();n++){JSONObject j=vocab.optJSONObject(n);if(study.includes(j)&&counts.getOrDefault(identity(j),0)==1&&(dictionaryTab!=1||wordQuery.trim().isEmpty()||(j.optString("word")+"\n"+j.optString("meaning")).toLowerCase(Locale.ROOT).contains(wordQuery.trim().toLowerCase(Locale.ROOT))))queue.add(j);}if(queue.isEmpty()){toast("No matching unique saved words. Check duplicates in dictionary tools.");return;}bulkMeaningAt(queue,0);}
    private void bulkMeaningAt(ArrayList<JSONObject> queue,int index){if(index>=queue.size()){showWords();toast("Meaning review complete");return;}JSONObject j=queue.get(index);meaningReview(j.optString("source"),j.optString("target"),j.optString("word"),j.optString("context"),"",this::showWords,()->bulkMeaningAt(queue,index+1));}
    // Separate, explicitly initiated evidence collection and AI inference. No automatic saving.
    private void meaningReview(String source,String target,String word,String passage,String parallelText,Runnable changed,Runnable next){
        String identity=personalIdentity(source,target,word);int matches=0;for(int n=0;n<vocab.length();n++){JSONObject j=vocab.optJSONObject(n);if(j!=null&&identity(j).equals(identity))matches++;}if(matches>1){toast("Duplicate headwords: resolve in My Dictionary tools before AI review");return;}
        Dialog dialog=new Dialog(this);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);LinearLayout shell=vertical();shell.setBackground(sheetShape());LinearLayout header=horizontal();header.setPadding(d(16),0,d(8),0);weight(header,text("Review meaning",16,ink,false));header.addView(inspectorIcon("close","Close",dialog::dismiss));add(shell,header);divider(shell);
        LinearLayout form=studioForm();ScrollView sc=studioScroll(form);shell.addView(sc,new LinearLayout.LayoutParams(-1,0,1));dialog.setContentView(shell);
        final Ai.Config[] selectedModel={config("research")};final boolean[] busy={true},localDone={false};final String[] local={""},localCredit={""},online={""},onlineUrl={""},status={"Checking installed dictionaries…"};final MeaningReview[] result={null};final String[] resultModel={""},resultEvidence={""},resultBefore={""},compare={""};final EditText[] edited={null};final Runnable[] render={null};final boolean[] evidenceExpanded={false},onlineExpanded={false};
        final String lang=locale(source).getDisplayLanguage(Locale.ENGLISH);final String src=locale(source).getLanguage(),dst=locale(target).getLanguage();
        Runnable captureEdit=()->{if(edited[0]!=null&&result[0]!=null){String m=edited[0].getText().toString().trim();if(PersonalLexicon.validMeaning(m))result[0]=new MeaningReview(m,result[0].reason);}};
        render[0]=()->{if(!dialog.isShowing())return;form.removeAllViews();edited[0]=null;TextView wordTitle=text(word,20,ink,false);JSONObject currentEntry=findPersonal(source,target,word);bindReading(wordTitle,word,source,currentEntry);add(form,wordTitle);gap(form,8);add(form,text("My Dictionary",12,muted,false));add(form,text(currentEntry==null?"No saved meaning":preferred(currentEntry),16,ink,false));if(currentEntry!=null&&PersonalLexicon.meanings(currentEntry.optString("meaning")).size()>1){List<String> others=PersonalLexicon.meanings(currentEntry.optString("meaning"));others.remove(preferred(currentEntry));add(form,text("Other senses: "+String.join(" · ",others),12,muted,false));}divider(form);
            add(form,text("Evidence",12,muted,false));if(!passage.isEmpty()){TextView contextView=text(passage,12,muted,false);contextView.setMaxLines(3);add(form,contextView);TextView passageToggle=link("Show full passage",()->{});passageToggle.setOnClickListener(v->{boolean open=contextView.getMaxLines()==3;contextView.setMaxLines(open?Integer.MAX_VALUE:3);passageToggle.setText(open?"Show less":"Show full passage");});add(form,passageToggle);}if(!local[0].isEmpty()){TextView details=text(local[0],13,ink,false);if(!evidenceExpanded[0])details.setMaxLines(7);details.setTextIsSelectable(true);add(form,details);TextView expand=link(evidenceExpanded[0]?"Show less":"Show installed evidence",()->{captureEdit.run();evidenceExpanded[0]=!evidenceExpanded[0];render[0].run();});expand.setEnabled(!busy[0]);add(form,expand);}else if(localDone[0])add(form,text("No installed exact-headword evidence retrieved.",13,muted,false));
            if(!online[0].isEmpty()){add(form,text("Wiktionary · retrieved entry · CC BY-SA 4.0",11,muted,false));TextView onlineDetails=text(online[0],12,ink,false);if(!onlineExpanded[0])onlineDetails.setMaxLines(5);onlineDetails.setTextIsSelectable(true);add(form,onlineDetails);TextView expand=link(onlineExpanded[0]?"Show less":"Show online excerpt",()->{captureEdit.run();onlineExpanded[0]=!onlineExpanded[0];render[0].run();});expand.setEnabled(!busy[0]);add(form,expand);add(form,link("Open source revision",()->openUrl(onlineUrl[0])));}TextView web=link(online[0].isEmpty()?"Retrieve Wiktionary reference":"Refresh reference",()->{captureEdit.run();busy[0]=true;result[0]=null;status[0]="Fetching reference…";render[0].run();dictionaryIo.execute(()->{try{OnlineLexicalReference.Evidence e=OnlineLexicalReference.fetch(word,lang);runOnUiThread(()->{if(!dialog.isShowing())return;online[0]=e.text;onlineUrl[0]=e.url;busy[0]=false;status[0]="Reference retrieved; AI has not reviewed it yet.";render[0].run();});}catch(Exception e){runOnUiThread(()->{if(!dialog.isShowing())return;busy[0]=false;status[0]="Online reference unavailable; no new evidence retrieved. "+e.getMessage();render[0].run();});}});});web.setEnabled(!busy[0]);add(form,web);divider(form);
            TextView model=link("Choose translator ›",()->{captureEdit.run();sheetMenu("Review provider",Ai.PROVIDERS,n->{String provider=Ai.PROVIDERS[n];Runnable use=()->{Ai.Config profile=providerProfile(provider);LinearLayout fields=studioForm();EditText id=studioField(fields,"Model ID",profile.model,false);add(fields,text("Use a specific model ID to compare models from the same provider. Free-only mode accepts only explicitly free OpenRouter IDs.",12,muted,false));formSheet("Review model",fields,formDialog->{String m=id.getText().toString().trim();if(m.isEmpty()){id.setError("Enter a model ID");return;}selectedModel[0]=new Ai.Config(provider,m,profile.key);formDialog.dismiss();render[0].run();});};if(providerProfile(provider).ready())use.run();else profileEditor(provider,use);});});model.setEnabled(!busy[0]);add(form,model);add(form,text("Only the headword is sent to Wiktionary. Asking AI sends the passage, saved senses and retrieved excerpts to the chosen provider. It may charge unless free-only mode is enabled.",11,muted,false));if(!status[0].isEmpty())add(form,text(status[0],12,muted,false));
            TextView ask=link(result[0]==null?"Ask AI for one meaning":"Compare with selected model",()->{Ai.Config cfg=selectedModel[0];if(!cfg.ready()){profileEditor(cfg.provider,()->{selectedModel[0]=providerProfile(cfg.provider);render[0].run();});return;}captureEdit.run();if(result[0]!=null)compare[0]=resultModel[0]+"\n"+result[0].meaning+"\n"+result[0].reason;JSONObject existing=findPersonal(source,target,word);String before=existing==null?"":existing.optString("meaning");String evidence=local[0]+(!online[0].isEmpty()?"\nWiktionary retrieved excerpt (English-language dictionary):\n"+online[0]:"");String credit=localCredit[0]+(!onlineUrl[0].isEmpty()?"\nWiktionary contributors · CC BY-SA 4.0 · "+onlineUrl[0]:"");final String data;try{data=new JSONObject().put("passage",clip(passage,3000)).put("translation",clip(parallelText,1800)).put("existingApprovedSenses",clip(before,3000)).put("preferredMeaning",existing==null?"":preferred(existing)).put("retrievedEvidence",clip(evidence,10500)).toString();}catch(Exception e){toast("Could not prepare review");return;}busy[0]=true;result[0]=null;status[0]="Comparing meanings…";render[0].run();io.execute(()->{try{String key="meaning-review:"+researchHash(cfg.provider+"\n"+cfg.model+"\n"+source+"\n"+target+"\n"+word+"\n"+credit+"\n"+data);String raw=cache.getString(key,"");boolean cached=!raw.isEmpty();if(!cached)raw=Ai.ask(cfg,source,target,word,data,MeaningReview.PROMPT);MeaningReview proposal=MeaningReview.parse(raw);cache.edit().putString(key,raw).apply();runOnUiThread(()->{if(!dialog.isShowing())return;busy[0]=false;result[0]=proposal;resultModel[0]=cfg.provider+" · "+cfg.model;resultEvidence[0]=credit.trim();resultBefore[0]=before;status[0]=(cached?"Cached · ":"")+(credit.trim().isEmpty()?"AI suggestion · no retrieved references":"AI suggestion · based on retrieved references; not independently verified");render[0].run();});}catch(Exception e){runOnUiThread(()->{if(!dialog.isShowing())return;busy[0]=false;status[0]="Review failed: "+e.getMessage();render[0].run();});}});});ask.setEnabled(!busy[0]);add(form,ask);
            if(!compare[0].isEmpty()){divider(form);add(form,text("Previous model suggestion",11,muted,false));add(form,text(compare[0],12,muted,false));}
            if(result[0]!=null){divider(form);add(form,text("Proposed meaning · "+resultModel[0],12,muted,false));edited[0]=studioField(form,"Concise meaning",result[0].meaning,false);add(form,text(result[0].reason,13,ink,false));if(!resultEvidence[0].isEmpty())add(form,text(resultEvidence[0],11,muted,false));gap(form,8);
                Runnable approve=()->{String proposal=edited[0].getText().toString().trim();if(!PersonalLexicon.validMeaning(proposal)){edited[0].setError("Enter one concise meaning, up to 180 characters");return;}JSONObject old=findPersonal(source,target,word);if(!(old==null?"":old.optString("meaning")).equals(resultBefore[0])){toast("Saved meaning changed. Run a new review.");return;}String[] options=old==null?new String[]{"Save preferred meaning"}:new String[]{"Keep current meaning","Add and prefer proposed meaning","Replace preferred sense only"};sheetMenu("Approve meaning",options,n->{if(old!=null&&n==0){dialog.dismiss();if(next!=null)next.run();return;}try{JSONObject j=old==null?new JSONObject():old;String previous=j.optString("meaning"),updated=old!=null&&n==2?PersonalLexicon.replace(previous,preferred(j),proposal):PersonalLexicon.promote(previous,proposal);retainCredits(j,updated,false);creditSense(j,proposal,"AI · "+resultModel[0]);recordRevision(j,updated,"Approved AI-assisted review");j.put("word",old==null?word:old.optString("word")).put("source",old==null?source:old.optString("source")).put("target",old==null?target:old.optString("target")).put("meaning",updated).put("preferredMeaning",proposal).put("meaningReviewStatus",resultEvidence[0].isEmpty()?"Approved AI suggestion":"User approved after reference review").put("meaningReviewEvidence",clip(resultEvidence[0],2000)).put("meaningReviewModel",resultModel[0]);j.put("dictionarySource",WordSenses.mergeSources(j.optString("dictionarySource"),"AI · "+resultModel[0]));
                    if(screen==1&&current!=null&&!j.has("bookId"))j.put("bookId",current.id);
                    if(old==null){j.put("context",passage);vocab.put(j.put("addedAt",System.currentTimeMillis()));}saveReviews();dialog.dismiss();changed.run();if(next!=null)next.run();acknowledge("Dictionary updated",CompletionMark.Kind.SAVE);}catch(Exception ex){toast("Could not save approved meaning");}});};add(form,link("Approve or keep existing ›",approve));}
            if(next!=null){divider(form);TextView skip=link("Skip to next saved word ›",()->{dialog.dismiss();next.run();});skip.setEnabled(!busy[0]);add(form,skip);}
        };
        showSheet(dialog,panelHeight(.83f));render[0].run();dictionaryIo.execute(()->{StringBuilder evidence=new StringBuilder();LinkedHashSet<String> credits=new LinkedHashSet<>();boolean failed=false;try{for(LocalDictionaries.Pack pack:localDictionaries.packs()){if(!pack.source.equals(src)||!pack.target.equals(dst)||!localDictionaries.installed(pack))continue;try{int count=0;for(LocalDictionaries.Hit hit:localDictionaries.lookup(pack,word)){if(count++>=8||evidence.length()>=6000)break;credits.add(pack.label());evidence.append(pack.label()).append(": ").append(clip(hit.meaning,250)).append(" ").append(clip(hit.pos,40)).append("\n").append(clip(hit.detail,350)).append("\n");}}catch(Exception e){failed=true;}}}catch(Exception e){failed=true;}final boolean partial=failed;runOnUiThread(()->{if(!dialog.isShowing())return;local[0]=clip(evidence.toString(),6000);localCredit[0]=String.join("; ",credits);localDone[0]=true;busy[0]=false;status[0]=partial?"Some installed dictionary lookups failed.":"Ready to review.";render[0].run();});});
    }
    private static String clip(String s,int limit){return s.length()<=limit?s:s.substring(0,limit)+" …";}
    private String researchHash(String s)throws Exception{return android.util.Base64.encodeToString(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)),android.util.Base64.NO_WRAP);}
    private String entryMeta(JSONObject j){ArrayList<String> items=new ArrayList<>();for(String k:new String[]{"pronunciation","classification","lemma","dictionarySource","meaningReviewStatus"})if((screen!=2||(!k.equals("classification")&&!k.equals("pronunciation")))&&!j.optString(k).isEmpty()&&!(k.equals("pronunciation")&&isThai(j.optString("source"))))items.add(j.optString(k));String source=meaningCredit(j,preferred(j));
        if(!source.isEmpty()){items.remove(j.optString("dictionarySource"));items.add(source);}
        String learned="learned:"+locale(j.optString("source")).toLanguageTag()+":"+j.optString("word");if(prefs.getBoolean(learned,false))items.add("Learned");return android.text.TextUtils.join(" · ",items);}
    // Compact word inspector. The reader stays mounted; only its inspector changes.
    private TextView inspectorAction(String title,Runnable action){TextView v=text(title,Design.LABEL,accent,false);v.setGravity(Gravity.CENTER);v.setPadding(d(10),0,d(10),0);v.setMinHeight(d(48));touch(v,Color.TRANSPARENT,6,action);return v;}
    private LinearLayout inspectorIcon(String glyph,String label,Runnable action){LinearLayout v=horizontal();v.setGravity(Gravity.CENTER);v.setMinimumWidth(d(48));v.setMinimumHeight(d(48));v.addView(new Glyph(glyph,muted),new LinearLayout.LayoutParams(d(18),d(18)));v.setContentDescription(label);touch(v,Color.TRANSPARENT,6,action);return v;}
    private void inspectorTextStyle(TextView v){v.setIncludeFontPadding(true);v.setLineSpacing(0,1.12f);}
    private TextView studyText(String value,int size,int color,boolean emphasis){
        TextView v=text(value,size,color,emphasis);
        inspectorTextStyle(v);v.setTextIsSelectable(true);
        return v;
    }
    private void studyAnswer(LinearLayout panel,String action,String value,String word,WordSenses.Sense sense){
        int start=panel.getChildCount();
        studyLines(panel,action,value);
        for(int i=start;i<panel.getChildCount();i++)markStudy(panel.getChildAt(i),word,sense);
    }
    private void markStudy(View view,String word,WordSenses.Sense sense){
        if(view instanceof TextView){
            TextView line=(TextView)view;
            line.setText(emphasis(line.getText().toString(),word,sense==null?"":sense.meaning,sense==null?"":sense.pos));
        }else if(view instanceof ViewGroup){
            ViewGroup group=(ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++)markStudy(group.getChildAt(i),word,sense);
        }
    }
    private void studyLines(LinearLayout panel,String action,String value){
        // Keep old, multi-paragraph replies readable without building a view per line.
        String[] lines=value.split("\n",9);
        boolean definitions=StudyAnswer.definitions(action);
        if(!definitions){
            boolean shortLead=lines.length>1&&lines[0].length()<=56;
            add(panel,studyText(lines[0],shortLead?Design.WORD:Design.SECTION,ink,shortLead));
            for(int n=1;n<lines.length;n++){
                String[] pair=n==2&&lines.length==3?StudyAnswer.pair(lines[n]):new String[]{lines[n]};
                gap(panel,10);
                if(pair.length==2){
                    divider(panel);gap(panel,10);
                    add(panel,studyText(pair[0],Design.SECTION,ink,false));gap(panel,4);
                    add(panel,studyText(pair[1],Design.BODY,muted,false));
                }else add(panel,studyText(lines[n],Design.EMPHASIS,ink,false));
            }
            return;
        }
        for(int n=0;n<lines.length;n++){
            if(n>0){gap(panel,12);divider(panel);gap(panel,12);}
            String[] pair=StudyAnswer.pair(lines[n]);
            LinearLayout row=horizontal(),body=vertical();row.setGravity(Gravity.TOP);
            if(lines.length>1){
                TextView number=text(String.valueOf(n+1),Design.LABEL,accent,true);
                number.setPadding(0,d(2),d(12),0);row.addView(number);
            }
            weight(row,body);
            add(body,studyText(pair[0],pair.length==2?Design.SECTION:Design.EMPHASIS,ink,pair.length==2));
            if(pair.length==2){gap(body,4);add(body,studyText(pair[1],Design.BODY,muted,false));}
            add(panel,row);
        }
    }
    private String inspectorPos(String pos){switch(pos.trim().toLowerCase(Locale.ROOT)){case "v":case "verb":return "verb";case "n":case "noun":return "noun";case "adj":case "adjective":return "adjective";case "adv":case "adverb":return "adverb";default:return pos;}}
    private void lookupDisclosure(LinearLayout parent,String label,boolean open,Runnable toggle){
        LinearLayout row=horizontal();row.setMinimumHeight(d(48));
        TextView title=text(label,Design.BODY,ink,false);weight(row,title);
        TextView sign=text(open?"−":"+",18,accent,false);sign.setGravity(Gravity.CENTER);
        row.addView(sign,new LinearLayout.LayoutParams(d(28),-2));
        row.setContentDescription(label+(open?", collapse":", expand"));
        touch(row,Color.TRANSPARENT,Design.RADIUS,toggle);add(parent,row);
    }
    private void readerMeanings(LinearLayout panel,JSONObject entry,Book book,int paragraph,Set<String> expanded){
        List<JSONObject> records=new ArrayList<>();records.add(entry);
        String id=identity(entry);
        for(int n=0;n<vocab.length();n++){
            JSONObject other=vocab.optJSONObject(n);
            if(other!=null&&other!=entry&&id.equals(identity(other)))records.add(other);
        }
        String translation=locale(book.target).getLanguage().equals("en")?paragraphTranslation(book,paragraph):"";
        List<ReaderMeanings> list=ReaderMeanings.ranked(records,translation);
        if(list.size()<2){readerGloss(panel,entry,personalSense(entry));return;}
        int n=0;
        for(ReaderMeanings item:list){
            JSONObject e=item.entry;
            String m=item.meaning,key="personal:"+records.indexOf(e)+":"+m;
            JSONObject data=ResearchFile.detail(e,m);
            String function=GrammarUses.function(e,m);
            String credit=meaningCredit(e,m);
            boolean details=!data.optString("definition").isEmpty()||!data.optString("example").isEmpty()||
                    !credit.isEmpty()||!data.optString("grammar").isEmpty();
            boolean open=expanded.contains(key);
            LinearLayout row=horizontal(),label=vertical();
            row.setMinimumHeight(d(48));row.setPadding(0,d(5),0,d(5));
            TextView number=text(Integer.toString(++n),Design.LABEL,muted,false);
            row.addView(number,d(25),-2);
            TextView title=equivalent(m,ResearchFile.role(e,m),Design.BODY,qualifier(e,m));
            inspectorTextStyle(title);labelled(label,title,e,m);
            if(!function.isEmpty()&&qualifier(e,m).isEmpty())add(label,text(function,Design.CAPTION,muted,false));
            weight(row,label);
            add(panel,row);
            if(details){
                Glyph arrow=new Glyph("next",accent);arrow.setRotation(open?-90:90);
                row.addView(arrow,d(16),d(16));
                LinearLayout detail=vertical();detail.setPadding(d(25),0,0,d(12));
                Runnable populate=()->{
                    if(detail.getChildCount()!=0)return;
                    addDefinition(detail,e,m);
                    if(!function.isEmpty())entryNote(detail,"Grammar",GrammarUses.prose(data.optString("grammar")),e,m);
                    for(int j=0;j<ReviewFields.EXAMPLES.length;j++)
                        if(!data.optString(ReviewFields.EXAMPLES[j][0]).isEmpty())entryExample(detail,e,m,j);
                    if(!credit.isEmpty())add(detail,text(credit,Design.CAPTION,muted,false));
                };
                if(open)populate.run();
                detail.setVisibility(open?View.VISIBLE:View.GONE);add(panel,detail);
                row.setContentDescription(m+(open?", collapse":", expand"));
                touch(row,Color.TRANSPARENT,Design.RADIUS,()->{
                    boolean show=SharedMotion.closed(detail);
                    if(show){expanded.add(key);populate.run();}else expanded.remove(key);
                    SharedMotion.fold(detail,arrow,show);
                    row.setContentDescription(m+(show?", collapse":", expand"));
                });
            }
            divider(panel);
        }
    }
    private void readerGloss(LinearLayout panel,JSONObject entry,WordSenses.Sense sense){
        String value=sense.meaning;
        // A long imported gloss may include usage notes. Split only for display.
        int end=value.length();
        for(String boundary:new String[]{"; ","\n"," ("}){
            int at=value.indexOf(boundary);
            if(at>0&&value.length()>38)end=Math.min(end,at);
        }
        String lead=value.substring(0,end).trim();
        gap(panel,12);
        TextView title=equivalent(lead,sense.pos,Design.SECTION,qualifier(entry,value));
        inspectorTextStyle(title);labelled(panel,title,entry,value);
        if(end<value.length()){
            gap(panel,4);
            add(panel,text(value.substring(end).replaceFirst("^;\\s*","").trim(),Design.BODY,muted,false));
        }
        addDefinition(panel,entry,value);
        gap(panel,4);
    }
    private void lookupSense(LinearLayout parent,WordSenses.Sense sense,boolean primary,boolean picking,
                             Set<String> selected,Set<String> expanded,Runnable render){
        String key=sense.key();boolean checked=selected.contains(key),open=expanded.contains(key);
        LinearLayout row=horizontal(),body=vertical();row.setMinimumHeight(d(48));row.setPadding(0,d(7),0,d(8));
        if(picking){
            Glyph check=new Glyph(checked?"circle-check":"circle-dashed",checked?accent:muted);
            row.addView(check,d(19),d(19));space(row,11);row.setSelected(checked);
        }
        TextView meaning=ThaiReading.thai(sense.meaning)?thaiLabel(sense.meaning,primary?18:15,ink):equivalent(sense.meaning,sense.pos,primary?Design.SECTION:Design.BODY);inspectorTextStyle(meaning);add(body,meaning);
        String credit=sense.source;
        gap(body,3);add(body,text(credit,12,muted,false));weight(row,body);
        boolean details=!picking&&!sense.detail.isEmpty();
        if(details){
            TextView mark=text(open?"−":"+",18,accent,false);mark.setGravity(Gravity.CENTER);
            row.addView(mark,new LinearLayout.LayoutParams(d(28),-2));
        }
        row.setContentDescription(sense.meaning+", "+credit+(picking?(checked?", selected":", not selected"):details?(open?", collapse details":", expand details"):""));
        if(picking||details)touch(row,Color.TRANSPARENT,Design.RADIUS,()->{
            Set<String> state=picking?selected:expanded;
            if(!state.add(key))state.remove(key);render.run();
        });
        add(parent,row);
        if(details&&open){
            TextView detail=text(sense.detail,13,muted,false);inspectorTextStyle(detail);
            detail.setTextIsSelectable(true);add(parent,detail);gap(parent,10);
        }
        divider(parent);
    }
    private String lookupSentence(Book b,int index){
        String paragraph=b.paragraphs.get(index);
        int start=0,end=paragraph.length();
        if(selectedIndex==index&&selectedStart>=0&&selectedEnd>selectedStart&&selectedEnd<=end){
            BreakIterator sentences=BreakIterator.getSentenceInstance(locale(b.source));sentences.setText(paragraph);
            start=sentences.preceding(selectedStart+1);end=sentences.following(selectedEnd-1);
            if(start==BreakIterator.DONE)start=0;
            if(end==BreakIterator.DONE)end=paragraph.length();
        }
        return paragraph.substring(start,end);
    }
    private void keepPassage(JSONObject entry,Book b,int index){
        String value=lookupSentence(b,index).trim();
        String original=entry.optString("context");
        if(value.isEmpty()||original.contains(value)||entry.optString("bookContext").contains(value)){toast("Context already saved");return;}
        JSONArray list=entry.optJSONArray("additionalContexts");
        if(list==null)list=new JSONArray();
        for(int n=0;n<list.length();n++)if(value.equals(list.optString(n))){toast("Context already saved");return;}
        if(list.length()>=30||value.length()>4000){toast("Context is too long or the entry is full");return;}
        try{
            if(original.isEmpty())entry.put("context",value);
            else entry.put("additionalContexts",list.put(value));
            saveReviews();acknowledge("Context saved");
        }catch(JSONException e){toast("Could not save context");}
    }
    private void previewWord(Book b,int index,String word,List<WordSenses.Sense> senses,View save){
        LinearLayout form=studioForm();
        String sound=LearnerReading.display(word,readingFor(word,b.source,null));
        if(!sound.isEmpty())add(form,text(sound,Design.LABEL,muted,false));
        for(WordSenses.Sense sense:senses){
            gap(form,12);add(form,equivalent(sense.meaning,sense.pos,Design.SECTION));
            if(!sense.detail.isEmpty()){
                TextView detail=text("",Design.BODY,ink,false);
                detail.setText(emphasis(sense.detail,word,sense.meaning,sense.pos));add(form,detail);
            }
            add(form,text(sense.source,Design.CAPTION,muted,false));gap(form,12);divider(form);
        }
        lookupContext(form,b,index,senses.isEmpty()?null:senses.get(0));
        formSheet(word,form,"Add to dictionary",dialog->{dialog.dismiss();save.performClick();});
    }
    private void lookupContext(LinearLayout panel,Book b,int index,WordSenses.Sense sense){
        String raw=lookupSentence(b,index);
        int start=b.paragraphs.get(index).lastIndexOf(raw,Math.max(0,selectedStart)),end=start+raw.length();
        SpannableString sentence=new SpannableString(raw);
        if(selectedIndex==index&&selectedStart>=start&&selectedEnd<=end&&selectedEnd>selectedStart)
            sentence.setSpan(new android.text.style.StyleSpan(Typeface.BOLD),selectedStart-start,selectedEnd-start,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView original=text("",isThai(b.source)?18:15,ink,false);original.setText(sentence);
        original.setTextLocale(locale(b.source));original.setTextIsSelectable(true);inspectorTextStyle(original);add(panel,original);
        String translation=paragraphTranslation(b,index);
        if(!translation.isEmpty()){
            gap(panel,10);add(panel,text("Paragraph translation",12,muted,true));gap(panel,4);
            TextView translated=text(translation,14,ink,false);if(sense!=null)translated.setText(emphasis(translation,"",sense.meaning,sense.pos));translated.setTextLocale(locale(b.target));
            translated.setTextIsSelectable(true);inspectorTextStyle(translated);add(panel,translated);
        }
        gap(panel,12);divider(panel);
    }
    private int lookupHeight(int stop){
        int full=panelHeight(.74f);
        if(stop==2)return full;
        if(stop==1)return Math.min(full,Math.max(d(330),panelHeight(.49f)));
        return Math.min(full,Math.max(d(178),panelHeight(.245f)));
    }
    private boolean compactLookup(int height){
        return height<(lookupHeight(0)+lookupHeight(1))/2;
    }
    private int nextLookupHeight(int height){
        if(compactLookup(height))return lookupHeight(1);
        if(height<(lookupHeight(1)+lookupHeight(2))/2)return lookupHeight(2);
        return lookupHeight(0);
    }
    private HorizontalScrollView lookupStrip(LinearLayout row){
        HorizontalScrollView strip=new HorizontalScrollView(this);
        strip.setHorizontalScrollBarEnabled(false);strip.setOverScrollMode(View.OVER_SCROLL_NEVER);
        strip.addView(row);return strip;
    }
    private void revealChoice(HorizontalScrollView strip,View item){
        if(item==null)return;strip.post(()->{
            if(!item.isAttachedToWindow()||!item.isSelected())return;
            int left=item.getLeft(),right=item.getRight(),x=strip.getScrollX(),width=strip.getWidth();
            if(left>=x&&right<=x+width)return;
            int dest=Math.max(0,(left+right-width)/2);
            if(motion())strip.smoothScrollTo(dest,0);else strip.scrollTo(dest,0);
        });
    }
    private void lookupHeading(LinearLayout identity,String word,String language,JSONObject entry){
        TextView title=text(word,20,ink,false);title.setTextLocale(locale(language));inspectorTextStyle(title);
        title.setMaxLines(3);title.setEllipsize(TextUtils.TruncateAt.END);title.setGravity(Gravity.START);
        add(identity,title);
        if(isThai(language)&&!prefs.getBoolean("thai:roman",true))return;
        TextView reading=text("",Design.LABEL,muted,false);reading.setGravity(Gravity.START);
        reading.setIncludeFontPadding(true);add(identity,reading);
        Runnable refresh=()->{
            String hint=LearnerReading.display(word,readingFor(word,language,entry));
            reading.setText(hint);reading.setVisibility(hint.isEmpty()?View.GONE:View.VISIBLE);
        };
        refresh.run();
        if((thaiDictionaryBusy||english==null)&&readingBindings.size()<100)
            readingBindings.add(()->{if(reading.isAttachedToWindow())refresh.run();});
        if(isThai(language))readingCaption(identity,word,language,entry);
        ((TextView)identity.getChildAt(identity.getChildCount()-1)).setGravity(Gravity.START);
    }
    private Context brandContext(){
        Configuration cfg=new Configuration(getResources().getConfiguration());
        cfg.uiMode=(cfg.uiMode&~Configuration.UI_MODE_NIGHT_MASK)|Configuration.UI_MODE_NIGHT_YES;
        return createConfigurationContext(cfg);
    }
    private ImageView googleCredit(){
        ImageView badge=new ImageView(brandContext());
        badge.setImageResource(R.drawable.google_attribution);
        badge.setContentDescription("Translated by Google");
        badge.setAdjustViewBounds(true);badge.setMaxHeight(d(10));badge.setMaxWidth(d(110));
        badge.setScaleType(ImageView.ScaleType.FIT_START);
        return badge;
    }
    private int brandResource(String provider){
        switch(provider){
            case TranslationPolicy.DEVICE:return R.drawable.brand_google;
            case "Gemini":return R.drawable.brand_gemini;
            default:return 0;
        }
    }
    // The supplied marks are 640px square. Keep only a small display copy per theme.
    private final Map<String,Bitmap> serviceIcons=new HashMap<>();
    private View serviceMark(String name){
        View mark=new Glyph("book",accent);
        int logo=brandResource(name);
        if(logo!=0){
            ImageView image=new ImageView(this);
            String key=name;
            Bitmap icon=serviceIcons.get(key);
            if(icon==null){
                BitmapFactory.Options options=new BitmapFactory.Options();
                options.inSampleSize=d(22)>80?4:8;
                icon=BitmapFactory.decodeResource(brandContext().getResources(),logo,options);
                serviceIcons.put(key,icon);
            }
            image.setImageBitmap(icon);
            image.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);mark=image;
        }
        return mark;
    }
    private LinearLayout serviceChoice(String name){
        LinearLayout item=vertical();item.setGravity(Gravity.CENTER);item.setMinimumHeight(d(52));item.setMinimumWidth(d(50));
        item.setPadding(0,d(6),0,0);
        String description=name.equals("Local")?"Choose dictionary":name.equals(TranslationPolicy.DEVICE)?"Google Translate on this device":name;
        item.setContentDescription(description);item.setTooltipText(description);
        item.setBackground(new RippleDrawable(ColorStateList.valueOf(0x18FFFFFF),null,shape(Color.WHITE,6)));
        item.addView(serviceMark(name),new LinearLayout.LayoutParams(d(23),d(23)));
        gap(item,8);item.addView(new View(this),new LinearLayout.LayoutParams(d(26),d(2)));
        return item;
    }
    private void selectService(LinearLayout item,boolean active){
        item.setSelected(active);
        item.getChildAt(2).setBackgroundColor(active?accent:Color.TRANSPARENT);
    }
    private Ai.Config wordProfile(StudioAction action,Ai.Config selected){
        if(TranslationPolicy.supports(action.id))return selected;
        if(selected.device()&&Ai.freeOnly.getAsBoolean()){
            Ai.Config router=providerProfile("OpenRouter");
            if(router.ready()&&router.free())return actionProfile(action,router);
        }
        return actionProfile(action,selected.device()?providerProfile("Gemini"):selected);
    }
    private void studioSheet(Book b,int i,String word,Ai.Config initial,boolean fromSelection){
        boolean automatic=geminiOnTap();
        if(appearanceFrame!=null){closeAppearance();if(screen!=1)return;}
        // Decide which rows consume space before measuring the weighted scroll area.
        // A rapid snap can skip intermediate layout passes on slower devices.
        class LookupPanel extends LinearLayout {
            java.util.function.IntConsumer prepare;
            public LookupPanel(android.content.Context context){super(context);setOrientation(VERTICAL);}
            @Override protected void onMeasure(int width,int height){
                if(prepare!=null)prepare.accept(MeasureSpec.getSize(height));
                super.onMeasure(width,height);
            }
        }
        final LookupPanel shell=new LookupPanel(this);
        GradientDrawable inspectorSurface=sheetShape();inspectorSurface.setColor(paper);shell.setBackground(inspectorSurface);
        View grip=dragHandle(shell,this::closeDictionary);grip.setMinimumHeight(d(24));add(shell,grip);
        final LinearLayout fixed=vertical();fixed.setPadding(d(10),0,d(10),0);
        List<StudioAction> enabled=orderedActions(true);
        if(!prefs.contains(study.key("settings:order"))){
            List<String> lead=Arrays.asList("Translation","Explanation","Definitions","Examples");
            enabled.sort(Comparator.comparingInt(a->lead.contains(a.id)?lead.indexOf(a.id):lead.size()));
        }
        if(enabled.isEmpty())enabled.add(new StudioAction("Meaning","Meaning",STUDIO_PROMPTS[0],null));
        StudioAction first=enabled.get(0);
        for(StudioAction option:enabled)if(option.id.equals(wordAction()))first=option;
        final StudioAction[] active={first};
        final Ai.Config[] chosen={wordProfile(first,initial)};final String[] actionName={first.title},prompt={first.prompt},answer={""},pronunciation={""},lemma={""};
        final java.util.concurrent.atomic.AtomicInteger sequence=new java.util.concurrent.atomic.AtomicInteger();final boolean[] busy={false},dictionaryMode={(automatic&&prefs.getBoolean("settings:dictionaryFirst",true))||(findEntry(b,word)!=null&&prefs.getBoolean("settings:personal",!automatic))||wordAction().equals("Dictionary")||wordAction().equals("Listen")},selecting={false};
        String src=locale(b.source).getLanguage(),dst=locale(b.target).getLanguage();
        String sourceKey=ReaderLookup.preference(locale(b.source).toLanguageTag(),locale(b.target).toLanguageTag());
        ArrayList<LocalDictionaries.Pack> packs=new ArrayList<>();
        String[] sourceName={"All sources"};
        final ArrayList<WordSenses.Sense> senses=new ArrayList<>();final LinkedHashSet<String> selected=new LinkedHashSet<>(),expanded=new LinkedHashSet<>();
        final String[] message={""};JSONObject saved=findEntry(b,word);String local="";if(local.isEmpty()&&isThai(b.source)&&locale(b.target).getLanguage().equals("en"))for(String[] pair:DICT)if(pair[0].equals(word)){local=pair[1];break;}final String offline=local;
        WordOrganisation filing=new WordOrganisation(saved);
        String sentence=lookupSentence(b,i);
        int offset=Math.max(0,selectedStart-b.paragraphs.get(i).lastIndexOf(sentence,Math.max(0,selectedStart)));
        String shortText=QuickLookup.window(sentence,offset,Math.min(sentence.length(),offset+word.length()),350);
        String selectedParagraph=b.paragraphs.get(i);
        int focus=selectedIndex==i&&selectedStart>=0?selectedStart:Math.max(0,selectedParagraph.indexOf(word));
        String extended=(i>0?QuickLookup.window(b.paragraphs.get(i-1),b.paragraphs.get(i-1).length(),b.paragraphs.get(i-1).length(),500)+"\n":"")
            +QuickLookup.window(selectedParagraph,focus,Math.min(selectedParagraph.length(),focus+word.length()),950)
            +(i+1<b.paragraphs.size()?"\n"+QuickLookup.window(b.paragraphs.get(i+1),0,0,500):"");
        boolean[] wide={false};
        String[] credit={""},partial={""},status={""},part={""},studySound={""};
        boolean[] reused={false};
        WordSenses.Sense[] instant={saved==null?null:personalSense(saved)};
        boolean[] collecting={false};
        FreeStream[] pending={null};
        TextView streamBody=text("",16,ink,false),streamStatus=text("",12,muted,false);
        inspectorTextStyle(streamBody);
        Runnable stop=()->{
            sequence.incrementAndGet();
            if(pending[0]!=null)pending[0].cancel();
            collecting[0]=false;pending[0]=null;partial[0]="";status[0]="";busy[0]=false;
        };
        shell.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            public void onViewAttachedToWindow(View v){}
            public void onViewDetachedFromWindow(View v){stop.run();}
        });
        java.util.function.Supplier<String> aiPassage=()->wide[0]?extended:shortText;
        java.util.function.BooleanSupplier study=()->StudyAnswer.applies(chosen[0].provider,active[0].id);
        java.util.function.Supplier<String> requestPrompt=()->study.getAsBoolean()?StudyAnswer.instruction(active[0].id,prompt[0]):prompt[0];
        java.util.function.Function<String,String> keyForPrompt=instruction->QuickLookup.key(locale(b.source).toLanguageTag(),locale(b.target).toLanguageTag(),
            word,chosen[0].provider,chosen[0].model,active[0].id+"\n"+instruction,chosen[0].device()?"":aiPassage.get(),wide[0]);
        java.util.function.Supplier<String> lookupKey=()->keyForPrompt.apply(requestPrompt.get());
        java.util.function.Supplier<String> studySection=()->GeminiStudy.section(chosen[0].provider,active[0].id,dst);
        java.util.function.Function<String,String> bundleKey=instruction->QuickLookup.key(locale(b.source).toLanguageTag(),locale(b.target).toLanguageTag(),
            word,chosen[0].provider,chosen[0].model,"study1\n"+instruction,aiPassage.get(),wide[0])+".";
        String studyPrompt=new StudyProfile(b.source,b.target).lookupPrompt();
        java.util.function.Supplier<String> studyKey=()->bundleKey.apply(studyPrompt);
        Runnable[] reload={null};
        LinearLayout head=horizontal(),identity=vertical();
        lookupHeading(identity,word,b.source,saved);
        LinearLayout addWord=inspectorIcon("plus","Save meaning",()->{});
        LinearLayout sound=inspectorIcon("audio","Listen",()->speak(word,b.source));
        ((Glyph)sound.getChildAt(0)).color=accent;
        head.setPadding(d(20),0,d(10),d(6));
        weight(head,identity);head.addView(addWord);head.addView(sound);add(fixed,head);
        LinearLayout nav=tabStrip();nav.setPadding(d(10),0,d(10),0);
        HorizontalScrollView tabs=lookupStrip(nav);
        TextView dict=inspectorAction("Dictionary",()->{});nav.addView(dict);
        final Ai.Config[] manualProfile={null};
        Map<String,TextView> actionTabs=new LinkedHashMap<>();
        for(StudioAction a:enabled){
            TextView tab=inspectorAction(a.title,()->{});
            tab.setContentDescription("AI · "+a.title);actionTabs.put(a.id,tab);nav.addView(tab);
        }
        LinearLayout lookupBody=vertical();add(lookupBody,fixed);add(lookupBody,tabs);divider(lookupBody);
        LinearLayout panel=vertical();panel.setPadding(d(20),d(4),d(20),d(8));add(lookupBody,panel);
        ScrollView scroll=studioScroll(lookupBody);scroll.setFillViewport(false);shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout footer=horizontal(),rail=horizontal();
        LinearLayout localService=serviceChoice("Local");weight(rail,localService);
        Map<String,LinearLayout> providers=new LinkedHashMap<>();
        boolean freeStrip=Ai.freeOnly.getAsBoolean();
        for(String name:LookupBrand.shortcuts(actionTabs.containsKey("Translation"))){
            LinearLayout item=serviceChoice(name);
            providers.put(name,item);weight(rail,item);
        }
        TextView cancel=inspectorAction("Cancel",()->{}),save=inspectorAction("Save",()->{});
        TextView mine=inspectorAction("My meaning",()->{}),run=inspectorAction("Ask AI",()->{});
        LinearLayout more=inspectorIcon("more","Word options",()->{});
        footer.setPadding(d(6),0,d(6),0);weight(footer,rail);footer.addView(more);
        weight(footer,cancel);weight(footer,save);divider(shell);add(shell,footer);
        final Runnable[] render={null};
        Runnable updateFooter=()->{
            boolean picking=selecting[0],dictionary=dictionaryMode[0];
            cancel.setVisibility(picking?View.VISIBLE:View.GONE);save.setVisibility(picking?View.VISIBLE:View.GONE);
            more.setVisibility(picking?View.GONE:View.VISIBLE);rail.setVisibility(picking?View.GONE:View.VISIBLE);
            save.setText(getString(R.string.lookup_save_count,selected.size()));
            save.setEnabled(!busy[0]&&!selected.isEmpty());save.setAlpha(save.isEnabled()?1f:.45f);
            boolean existing=findEntry(b,word)!=null;
            Glyph glyph=(Glyph)addWord.getChildAt(0);glyph.setKind(picking?"close":existing?"check":"plus");glyph.color=accent;
            addWord.setContentDescription(picking?"Cancel selection":existing?"Saved · edit or add meanings":"Add to my dictionary");
            addWord.setEnabled(!busy[0]);addWord.setAlpha(busy[0]?.5f:1);
            styleTab(dict,dictionary);
            for(Map.Entry<String,TextView> item:actionTabs.entrySet())
                styleTab(item.getValue(),!dictionary&&item.getKey().equals(active[0].id));
            selectService(localService,dictionary);
            localService.setContentDescription(dictionary?"Choose dictionary · "+sourceName[0]:"Local dictionaries");
            String pick=chosen[0].provider;
            for(Map.Entry<String,LinearLayout> item:providers.entrySet())
                selectService(item.getValue(),!dictionary&&item.getKey().equals(pick));
            if(!picking){
                revealChoice(tabs,dictionary?dict:actionTabs.get(active[0].id));
            }
        };
        shell.prepare=height->{
            boolean compact=compactLookup(height)&&!selecting[0]&&dictionaryMode[0];
            tabs.setVisibility(compact||selecting[0]?View.GONE:View.VISIBLE);
            if(compact&&footer.getVisibility()==View.VISIBLE)scroll.scrollTo(0,0);
            footer.setVisibility(compact?View.GONE:View.VISIBLE);
        };
        render[0]=()->{
            int oldY=scroll.getScrollY();panel.removeAllViews();
            shell.requestLayout();
            if(!dictionaryMode[0]&&!selecting[0]){
                Ai.Config profile=chosen[0];boolean free=profile.free();
                boolean blocked=Ai.freeOnly.getAsBoolean()&&!free;
                boolean fast=free&&!profile.device();
                if((fast||automatic&&busy[0])&&instant[0]!=null&&answer[0].isEmpty()&&partial[0].isEmpty()){
                    gap(panel,6);
                    TextView meaning=thaiLabel(instant[0].meaning,18,ink);meaning.setMaxLines(2);meaning.setEllipsize(TextUtils.TruncateAt.END);
                    add(panel,meaning);gap(panel,3);add(panel,text(instant[0].source,12,muted,false));gap(panel,10);divider(panel);
                }
                LinearLayout route=horizontal();
                boolean hasResult=!answer[0].isEmpty();
                String maker=profile.provider.equals("OpenRouter")?LookupBrand.maker(hasResult?credit[0]:profile.model):profile.provider;
                if(hasResult&&profile.provider.equals("Gemini")){
                    View mark=serviceMark(maker);
                    mark.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
                    mark.setContentDescription(maker);mark.setTooltipText(maker);
                    LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(d(20),d(20));params.setMarginEnd(d(10));
                    route.addView(mark,params);
                }
                String summary=profile.device()?"On this device":hasResult?(reused[0]?"Saved answer":"Answer"):
                    wide[0]?"Nearby paragraphs":"This sentence";
                if(hasResult&&!providers.containsKey(profile.provider))summary+=" · "+maker;
                TextView model=text(summary,Design.LABEL,muted,false);
                model.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);model.setPadding(0,0,d(6),0);weight(route,model);
                run.setEnabled(!busy[0]&&(!profile.ready()||!blocked));run.setAlpha(run.isEnabled()?1:.45f);
                run.setText(!profile.ready()?"Set up":answer[0].isEmpty()?(actionName[0].equals("Translation")?"Translate":"Ask AI"):"Refresh");
                if(fast&&busy[0]){run.setText("Stop");run.setEnabled(true);run.setAlpha(1);}
                if(run.getParent() instanceof ViewGroup parent)parent.removeView(run);
                route.addView(run);
                if(!busy[0]||fast)add(panel,route);
                if(fast){
                    if(busy[0]){
                        for(TextView line:new TextView[]{streamStatus,streamBody}){
                            if(line.getParent() instanceof ViewGroup parent)parent.removeView(line);
                            add(panel,line);
                        }
                        streamStatus.setText(status[0]);streamBody.setText(partial[0]);
                    }else if(!hasResult&&!busy[0]&&message[0].isEmpty()){
                        add(panel,text("Free through OpenRouter · One retry if needed",12,muted,false));
                    }
                }else if(!busy[0]&&(studySection.get().isEmpty()||!hasResult)&&(!study.getAsBoolean()||!hasResult)&&(!profile.device()||(!busy[0]&&answer[0].isEmpty()&&message[0].isEmpty())))
                    add(panel,text(profile.device()?DEVICE_HINT:blocked?"Choose a free service below.":
                    getString(wide[0]?R.string.ai_nearby_notice:R.string.ai_sentence_notice,profile.provider),12,muted,false));
                if(!studySection.get().isEmpty()&&!hasResult&&!blocked&&profile.ready()&&!busy[0])
                    add(panel,text("Includes translation, explanation and definitions.",12,muted,false));
                gap(panel,10);
            }
            if(busy[0]&&pending[0]==null){LinearLayout row=horizontal();ProgressBar p=new ProgressBar(this,null,android.R.attr.progressBarStyleSmall);p.setIndeterminateTintList(ColorStateList.valueOf(accent));row.addView(p,new LinearLayout.LayoutParams(d(16),d(16)));space(row,8);weight(row,text(dictionaryMode[0]?"Looking up…":chosen[0].device()?DEVICE_WAIT:"Waiting for "+chosen[0].provider+"…",13,muted,false));add(panel,row);}
            if(!message[0].isEmpty()){TextView note=text(message[0],13,muted,false);inspectorTextStyle(note);add(panel,note);}
            if(dictionaryMode[0]||selecting[0]){
                if(selecting[0]){
                    add(panel,text(findEntry(b,word)==null?"Choose meanings to keep":"Choose meanings to add · saved meanings stay",12,muted,false));
                    for(WordSenses.Sense sense:senses)lookupSense(panel,sense,false,true,selected,expanded,render[0]);
                    filing.addTo(panel);
                }else if(!busy[0]){
                    JSONObject entry=findEntry(b,word);
                    String form=entry==null?"":entry.optString("lemma").trim();
                    if(!form.isEmpty()&&!form.equals(word))add(panel,text("Dictionary form · "+form,13,muted,false));
                    boolean personal=entry!=null&&!senses.isEmpty()&&senses.get(0).source.equals("My Dictionary");
                    if(personal)readerMeanings(panel,entry,b,i,expanded);
                    else if(!senses.isEmpty())lookupSense(panel,senses.get(0),true,false,selected,expanded,render[0]);
                    LinearLayout actions=horizontal();
                    if(entry==null){
                        weight(actions,inspectorAction("Add to dictionary",()->{if(senses.isEmpty())mine.performClick();else addWord.performClick();}));
                        if(!senses.isEmpty())weight(actions,inspectorAction("Full entry",()->previewWord(b,i,word,senses,addWord)));
                    }else{
                        weight(actions,inspectorAction("View entry",()->openSaved(entry)));
                        weight(actions,inspectorAction("Save context",()->keepPassage(entry,b,i)));
                    }
                    add(panel,actions);divider(panel);
                    lookupDisclosure(panel,"In this passage",expanded.contains("passage"),()->{
                        if(!expanded.add("passage"))expanded.remove("passage");render[0].run();
                    });
                    if(expanded.contains("passage")){
                        lookupContext(panel,b,i,senses.isEmpty()?null:senses.get(0));
                    }else divider(panel);
                    if(senses.size()>1){
                        lookupDisclosure(panel,(personal?"Other dictionaries (":"Other meanings (")+(senses.size()-1)+")",expanded.contains("others"),()->{
                            if(!expanded.add("others"))expanded.remove("others");render[0].run();
                        });
                        if(expanded.contains("others")){
                            if(dst.equals("en")&&!paragraphTranslation(b,i).isEmpty())
                                add(panel,text("Passage-based ordering is a suggestion.",12,muted,false));
                            for(int n=1;n<senses.size();n++)lookupSense(panel,senses.get(n),false,false,selected,expanded,render[0]);
                        }else divider(panel);
                    }
                }
            }else if(!answer[0].isEmpty()&&study.getAsBoolean()){
                studyAnswer(panel,active[0].id,answer[0],word,senses.isEmpty()?null:senses.get(0));
            }else if(!answer[0].isEmpty()){
                int size=chosen[0].device()||active[0].id.equals("Translation")?18:16;
                TextView result=QuickLookup.thaiOnly(answer[0])?thaiLabel(answer[0],size,ink):text(answer[0],size,ink,false);
                inspectorTextStyle(result);result.setTextIsSelectable(true);add(panel,result);if(chosen[0].device()){gap(panel,4);add(panel,googleCredit());}}
            if(!dictionaryMode[0]&&!selecting[0]&&!chosen[0].device()&&!busy[0]){
                if(!message[0].isEmpty()){
                    gap(panel,12);divider(panel);gap(panel,10);
                    add(panel,text("In this passage",12,muted,true));gap(panel,5);
                    lookupContext(panel,b,i,senses.isEmpty()?null:senses.get(0));
                }else{gap(panel,10);divider(panel);}
                TextView scope=inspectorAction(wide[0]?"Use sentence only":"Extend context",()->{
                    wide[0]=!wide[0];reload[0].run();
                });
                scope.setPadding(0,0,0,0);scope.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);add(panel,scope);
            }
            updateFooter.run();scroll.post(()->{if(scroll.isAttachedToWindow())scroll.scrollTo(0,oldY);});
        };
        Runnable reset=()->{stop.run();selecting[0]=false;senses.clear();selected.clear();expanded.clear();message[0]="";answer[0]="";scroll.scrollTo(0,0);};
        Runnable showAi=()->{reset.run();dictionaryMode[0]=false;if(shell.getHeight()>0&&compactLookup(shell.getHeight()))resizePanel(shell,lookupHeight(1));
            String key=studySection.get().isEmpty()?lookupKey.get():studyKey.get()+studySection.get();
            String cached=cache.getString(key,"");
            if(chosen[0].provider.equals("Gemini")){
                String prefix=studyKey.get();
                part[0]=cache.getString(prefix+"part","");
                studySound[0]=cache.getString(prefix+"sound","");
                if(cached.isEmpty()&&!studySection.get().isEmpty())
                    cached=cache.getString(bundleKey.apply(GeminiStudy.LEGACY_PROMPT)+studySection.get(),"");
            }else if(!chosen[0].device()){part[0]="";studySound[0]="";}
            if(!cached.isEmpty()&&!studySection.get().isEmpty())manualProfile[0]=chosen[0];
            if(cached.isEmpty()&&!studySection.get().isEmpty()){
                key=lookupKey.get();
                cached=cache.getString(key,"");
            }
            if(cached.isEmpty()&&study.getAsBoolean()){
                key=keyForPrompt.apply(prompt[0]);
                cached=cache.getString(key,"");
            }
            if(cached.isEmpty()&&chosen[0].device())cached=cache.getString(studioKey(chosen[0],b,i,word,prompt[0]),"");
            credit[0]=cache.getString(key+".model",chosen[0].model);
            answer[0]=chosen[0].device()?cached:study.getAsBoolean()?StudyAnswer.clean(cached):QuickLookup.clean(cached);reused[0]=!answer[0].isEmpty();
            if(actionName[0].equals("Transcription")&&!cached.isEmpty())pronunciation[0]=cached;
            if(actionName[0].equals("Initial form")&&!cached.isEmpty())lemma[0]=cached;
            render[0].run();
        };
        reload[0]=showAi;
        boolean[] firstLookup={true};
        boolean pali=src.equals("pi")&&dst.equals("en");
        java.util.function.Supplier<String> contextualGloss=()->cache.getString(studyKey.get()+"Translation",
            cache.getString(bundleKey.apply(GeminiStudy.LEGACY_PROMPT)+"Translation",""));
        Runnable showLocal=()->{
            boolean fallback=firstLookup[0]&&fromSelection&&automatic&&chosen[0].ready()&&
                !studySection.get().isEmpty()&&actionTabs.containsKey("Translation")&&!wide[0];
            firstLookup[0]=false;
            reset.run();dictionaryMode[0]=true;busy[0]=true;int request=sequence.get();
            String requested=prefs.getString(sourceKey,"");
            String parallelContext=dst.equals("en")?paragraphTranslation(b,i):"";
            render[0].run();
            dictionaryIo.execute(()->{
                LinkedHashMap<String,LocalDictionaries.Pack> installed=new LinkedHashMap<>();
                List<WordSenses.Sense> found=new ArrayList<>();
                boolean failed=false;
                try{
                    for(LocalDictionaries.Pack p:localDictionaries.packs())
                        if(p.source.equals(src)&&p.target.equals(dst)&&localDictionaries.installed(p))installed.put(p.id,p);
                }catch(Exception e){failed=true;}
                String picked=ReaderLookup.resolve(requested,installed.keySet());
                for(LocalDictionaries.Pack p:installed.values()){
                    if(!picked.isEmpty()&&!p.id.equals(picked))continue;
                    if(Thread.currentThread().isInterrupted())return;
                    try{
                        for(LocalDictionaries.Hit hit:localDictionaries.lookup(p,word))
                            found.add(new WordSenses.Sense(LocalDictionaries.source(p,hit,word),hit.meaning,hit.pos,hit.detail));
                    }catch(Exception e){failed=true;}
                }
                boolean incomplete=failed;
                runOnUiThread(()->{
                    if(dictionaryFrame!=shell||current!=b||isDestroyed())return;
                    if(request!=sequence.get()){
                        if(!dictionaryMode[0]&&instant[0]==null&&!found.isEmpty()){
                            instant[0]=found.get(0);render[0].run();
                        }
                        return;
                    }
                    busy[0]=false;packs.clear();packs.addAll(installed.values());
                    sourceName[0]=picked.isEmpty()?"All sources":installed.get(picked).name;
                    JSONObject personal=findEntry(b,word);
                    if(pali)SenseRanking.pali(found,shortText,contextualGloss.get(),parallelContext);
                    senses.addAll(ReaderLookup.results(personal==null?null:personalSense(personal),found,pali?"":parallelContext,offline,picked.isEmpty()));
                    if(fallback&&senses.isEmpty()&&personal==null&&!selecting[0]&&!incomplete&&
                            (!Ai.freeOnly.getAsBoolean()||!contextualGloss.get().isEmpty())){
                        actionTabs.get("Translation").performClick();return;
                    }
                    instant[0]=senses.isEmpty()?null:senses.get(0);
                    if(incomplete)message[0]="Some sources could not be read. Check Manage dictionaries.";
                    else if(!requested.equals(picked))message[0]="Preferred dictionary unavailable. Showing all sources.";
                    else if(!picked.isEmpty()&&found.isEmpty())message[0]="No match in "+sourceName[0]+". Tap Local and choose All sources.";
                    else if(senses.isEmpty())message[0]=packs.isEmpty()?"Tap Local to add a dictionary, or enter your own meaning.":"No exact match. Try another form or add your own meaning.";
                    render[0].run();
                });
            });
        };
        Runnable verify=()->meaningReview(b.source,b.target,word,b.paragraphs.get(i),paragraphTranslation(b,i),()->{
            if(dictionaryFrame==shell){refreshSelection();showLocal.run();}
        },null);
        Runnable openLocal=()->{if(!dictionaryMode[0])showLocal.run();};
        dict.setOnClickListener(v->openLocal.run());
        localService.setOnClickListener(v->{if(dictionaryMode[0]){
            if(busy[0])return;
            ArrayList<String> labels=new ArrayList<>();labels.add("All sources");
            for(LocalDictionaries.Pack p:packs)labels.add(p.name);
            labels.add("Manage dictionaries");
            sheetMenu(b.source+" → "+b.target,labels.toArray(new String[0]),n->{
                if(dictionaryFrame!=shell)return;
                if(n==labels.size()-1){dictionaryManager();return;}
                prefs.edit().putString(sourceKey,n==0?"":packs.get(n-1).id).apply();
                sourceName[0]=labels.get(n);showLocal.run();
            });
        }else openLocal.run();});
        // The dictionary and the study tabs share one request, independent of local lookup progress.
        class StudyRequest {
            final Set<String> pendingKeys=new HashSet<>();
            final java.util.concurrent.atomic.AtomicBoolean detached=new java.util.concurrent.atomic.AtomicBoolean();
            void start(){
                String key=studyKey.get(),excerpt=aiPassage.get();
                Ai.Config profile=chosen[0];
                if(!pendingKeys.add(key))return;
                io.execute(()->{
                    if(detached.get()||Thread.currentThread().isInterrupted())return;
                    try{
                        String raw=Ai.ask(profile,b.source,b.target,word,excerpt,studyPrompt);
                        GeminiStudy reply=GeminiStudy.parse(raw,word,excerpt);
                        runOnUiThread(()->finish(key,reply,""));
                    }catch(Exception error){
                        runOnUiThread(()->finish(key,null,"Gemini couldn’t load this word. Try again."));
                    }
                });
            }
            void finish(String key,GeminiStudy reply,String error){
                pendingKeys.remove(key);
                if(detached.get()||dictionaryFrame!=shell||current!=b||isDestroyed())return;
                if(reply!=null){
                    SharedPreferences.Editor edits=cache.edit();
                    for(String tab:new String[]{"Translation","Explanation","Definitions"})
                        edits.putString(key+tab,reply.answer(tab));
                    edits.putString(key+"part",reply.pos).putString(key+"sound",reply.pronunciation).apply();
                }
                if(!key.equals(studyKey.get())){
                    if(reply!=null&&chosen[0].device()&&!wide[0]){
                        part[0]=reply.pos;studySound[0]=reply.pronunciation;
                    }
                    return;
                }
                if(reply!=null){part[0]=reply.pos;studySound[0]=reply.pronunciation;}
                if(pali&&reply!=null&&dictionaryMode[0]&&!busy[0]&&!selecting[0]&&expanded.isEmpty()&&
                        !wide[0]&&scroll.getScrollY()==0&&senses.size()>1&&findEntry(b,word)==null){
                    SenseRanking.pali(senses,shortText,reply.answer("Translation"),paragraphTranslation(b,i));
                    if(instant[0]!=senses.get(0)){instant[0]=senses.get(0);render[0].run();}
                }
                if(!collecting[0]||dictionaryMode[0]||studySection.get().isEmpty())return;
                if(reply!=null){
                    credit[0]=chosen[0].model;answer[0]=reply.answer(studySection.get());reused[0]=false;
                }else message[0]=error;
                stop.run();render[0].run();
            }
        }
        StudyRequest sharedStudy=new StudyRequest();
        shell.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener(){
            public void onViewAttachedToWindow(View v){}
            public void onViewDetachedFromWindow(View v){sharedStudy.detached.set(true);}
        });
        Runnable[] ask={null};
        Runnable openAction=()->{
            showAi.run();
            if(ReaderLookup.askOnOpen(automatic,chosen[0].provider,active[0].id,wide[0],!answer[0].isEmpty())
                    &&chosen[0].ready()&&(chosen[0].device()||!Ai.freeOnly.getAsBoolean())&&dictionaryFrame==shell)ask[0].run();
        };
        for(StudioAction a:enabled){
            actionTabs.get(a.id).setOnClickListener(v->{
                if(!dictionaryMode[0]&&active[0]==a)return;
                active[0]=a;actionName[0]=a.title;prompt[0]=a.prompt;
                if(collecting[0]&&!studySection.get().isEmpty()){
                    scroll.scrollTo(0,0);render[0].run();return;
                }
                chosen[0]=wordProfile(a,manualProfile[0]==null?initial:manualProfile[0]);
                openAction.run();
            });
        }
        for(Map.Entry<String,LinearLayout> item:providers.entrySet()){
            String name=item.getKey();
            item.getValue().setOnClickListener(v->{
                if(name.equals(TranslationPolicy.DEVICE))wide[0]=false;
                if(dictionaryMode[0]||name.equals(TranslationPolicy.DEVICE)){
                    for(StudioAction a:enabled)if(a.id.equals("Translation")){active[0]=a;break;}
                    actionName[0]=active[0].title;prompt[0]=active[0].prompt;
                }
                if(!dictionaryMode[0]&&name.equals(chosen[0].provider)&&chosen[0].ready())return;
                Ai.Config profile=name.equals(TranslationPolicy.DEVICE)?Ai.DEVICE:name.equals(initial.provider)&&initial.ready()?initial:providerProfile(name);
                if(!dictionaryMode[0]&&name.equals(chosen[0].provider)&&!chosen[0].ready()){
                    profileEditor(name,()->{
                        if(dictionaryFrame!=shell)return;
                        manualProfile[0]=chosen[0]=providerProfile(name);showAi.run();
                    });return;
                }
                manualProfile[0]=chosen[0]=profile;openAction.run();
            });
        }
        ask[0]=()->{
            if(dictionaryMode[0])return;
            if(busy[0]){if(pending[0]!=null)reload[0].run();return;}
            Ai.Config c=chosen[0];
            if(!c.ready()){
                profileEditor(c.provider,()->{if(dictionaryFrame!=shell)return;manualProfile[0]=chosen[0]=providerProfile(c.provider);showAi.run();});
                return;
            }
            int token=sequence.incrementAndGet();
            boolean fast=c.free()&&!c.device();
            boolean formatStudy=study.getAsBoolean();
            boolean combined=!studySection.get().isEmpty();
            collecting[0]=combined;
            if(combined)manualProfile[0]=c;
            String instruction=combined?studyPrompt:fast?QuickLookup.instruction(active[0].id,prompt[0]):requestPrompt.get();
            String key=combined?studyKey.get():lookupKey.get(),excerpt=aiPassage.get();
            FreeStream stream=fast?new FreeStream(c.model,(model,chunk)->runOnUiThread(()->{
                if(dictionaryFrame!=shell||token!=sequence.get()||!busy[0])return;
                boolean redraw=partial[0].isEmpty()!=chunk.isEmpty();
                partial[0]=chunk;
                status[0]=chunk.isEmpty()?"Trying another free service…":"Writing…";
                if(redraw)render[0].run();
                else {streamStatus.setText(status[0]);streamBody.setText(chunk);}
            })):null;
            pending[0]=stream;status[0]="Looking up…";busy[0]=true;message[0]="";answer[0]="";render[0].run();
            if(combined){sharedStudy.start();return;}
            (c.device()?deviceIo:io).execute(()->{
                try{
                    if(token!=sequence.get()||Thread.currentThread().isInterrupted())return;
                    String raw=Ai.ask(c,b.source,b.target,word,excerpt,instruction,stream);
                    String response=formatStudy?StudyAnswer.clean(raw):raw;
                    if(response.isEmpty())throw new IOException("No readable answer. Please try again.");
                    if(TRANSLATE_WORD.equals(instruction)&&!PersonalLexicon.validMeaning(response))throw new IOException("Try a model that returns one concise meaning.");
                    runOnUiThread(()->{
                        if(dictionaryFrame!=shell||token!=sequence.get()||current!=b||isDestroyed())return;
                        credit[0]=stream==null?c.model:stream.attribution();
                        cache.edit().putString(key,response).putString(key+".model",credit[0]).apply();
                        stop.run();reused[0]=false;answer[0]=response;
                        if(actionName[0].equals("Transcription"))pronunciation[0]=response;
                        if(actionName[0].equals("Initial form"))lemma[0]=response;
                        render[0].run();
                    });
                }catch(Exception e){
                    runOnUiThread(()->{
                        if(dictionaryFrame!=shell||token!=sequence.get()||isDestroyed())return;
                        stop.run();
                        if(e instanceof java.net.SocketTimeoutException)message[0]="The model took too long. Try again later.";
                        else if(e instanceof QuickLookup.Retry)message[0]=e.getMessage();
                        else if(fast)message[0]=e instanceof IOException&&e.getMessage()!=null&&e.getMessage().startsWith("OpenRouter returned HTTP")?e.getMessage():"Couldn’t reach OpenRouter. Check your connection.";
                        else message[0]="Translation unavailable. "+e.getMessage();
                        render[0].run();
                    });
                }
            });
        };
        run.setOnClickListener(v->ask[0].run());
        java.util.function.Supplier<String> suggestedPart=()->part[0].isEmpty()&&instant[0]!=null?inspectorPos(instant[0].pos):part[0];
        Runnable edit=()->editEntry(b,i,word,"",DictionaryFormats.first(pronunciation[0],studySound[0]),lemma[0],suggestedPart.get(),findEntry(b,word),()->{refreshSelection();if(dictionaryFrame==shell)studioSheet(b,i,word,initial,false);});
        mine.setOnClickListener(v->edit.run());
        addWord.setOnClickListener(v->{
            if(selecting[0]){cancel.performClick();return;}
            if((dictionaryMode[0]&&senses.size()==1&&findEntry(b,word)!=null&&senses.get(0).source.equals("My Dictionary"))
                    ||(!dictionaryMode[0]&&answer[0].isEmpty())){edit.run();return;}
            save.performClick();
        });
        more.setOnClickListener(v->{String k=learnedKey(b,word);ArrayList<String> options=new ArrayList<>(Arrays.asList(prefs.getBoolean(k,false)?"Mark as learning":"Mark as learned","Edit vocabulary entry","Pronunciation details","Original passage","Review meaning with AI","Close lookup"));int partCount=0;for(int[] range:lexicalRanges(b,b.paragraphs.get(i)))if(range[0]>=selectedStart&&range[1]<=selectedEnd&&b.paragraphs.get(i).substring(range[0],range[1]).codePoints().anyMatch(Character::isLetterOrDigit))partCount++;if(partCount>1)options.add("Look up individual words");
            if(!dictionaryMode[0]&&!chosen[0].device())options.add("Translator settings");
            if(dictionaryMode[0]&&prefs.getBoolean("settings:shortcut",true)&&actionTabs.containsKey("Translation"))options.add("Translate");
            int anchor=selectedStart;
            lookupActions(word,options,()->listenSentence(b,i,anchor),n->{
                if(options.get(n).equals("Translate")){actionTabs.get("Translation").performClick();return;}
                if(options.get(n).equals("Translator settings")){
                    Ai.Config profile=chosen[0];
                    LinearLayout form=studioForm();EditText id=studioField(form,"Model ID",profile.model,false);
                    note(form,"For this lookup only. Your saved choice stays the same.");
                    formSheet(profile.provider,form,dialog->{
                        String name=id.getText().toString().trim();
                        if(name.isEmpty()||name.length()>160){id.setError("Enter a model ID");return;}
                        if(freeStrip&&!PersonalLexicon.freeRoute(profile.provider,name)){id.setError("Choose a free option");return;}
                        dialog.dismiss();if(dictionaryFrame!=shell||chosen[0]!=profile)return;
                        manualProfile[0]=chosen[0]=new Ai.Config(profile.provider,name,profile.key);
                        showAi.run();
                    });return;
                }
                if(n==0){prefs.edit().putBoolean(k,!prefs.getBoolean(k,false)).apply();refreshSelection();toast(prefs.getBoolean(k,false)?"Marked as learned":"Marked as learning");}if(n==1)edit.run();if(n==4)verify.run();if(n==5)closeDictionary();if(n==6){ArrayList<int[]> parts=new ArrayList<>();ArrayList<String> labels=new ArrayList<>();String p=b.paragraphs.get(i);for(int[] range:lexicalRanges(b,p))if(range[0]>=selectedStart&&range[1]<=selectedEnd&&p.substring(range[0],range[1]).codePoints().anyMatch(Character::isLetterOrDigit)){parts.add(range);labels.add(p.substring(range[0],range[1]));}if(parts.size()<2){toast("Select a multiword phrase first");return;}sheetMenu("Words in selection",labels.toArray(new String[0]),k2->{int[] r=parts.get(k2);lookupSelection(b,i,r[0],r[1]);});}if(n==2||n==3){LinearLayout content=studioForm();if(n==2){if(isThai(b.source))addThaiDetail(content,word,findEntry(b,word));else add(content,text("Listen to the selected word or use AI pronunciation.",13,muted,false));}else{TextView passage=text(b.paragraphs.get(i),14,ink,false);inspectorTextStyle(passage);passage.setTextLocale(locale(b.source));add(content,passage);}Dialog detail=new Dialog(this);detail.requestWindowFeature(Window.FEATURE_NO_TITLE);LinearLayout frame=vertical();frame.setBackground(sheetShape());LinearLayout header=horizontal();header.setPadding(d(16),0,d(8),0);weight(header,text(n==2?"Pronunciation":"Original passage",15,ink,true));header.addView(inspectorIcon("close","Close",detail::dismiss));add(frame,header);frame.addView(studioScroll(content),new LinearLayout.LayoutParams(-1,0,1));detail.setContentView(frame);showSheet(detail,panelHeight(.46f));}});});
        cancel.setOnClickListener(v->{selecting[0]=false;selected.clear();if(!dictionaryMode[0])senses.clear();render[0].run();});
        save.setOnClickListener(v->{if(busy[0])return;if(!selecting[0]){if(!dictionaryMode[0]){senses.clear();if(actionName[0].equals("Translation")||actionName[0].equals("Meaning")||StudyAnswer.definitions(active[0].id)||actionName[0].equals("Concise meaning"))senses.addAll(WordSenses.lines("AI · "+chosen[0].provider+" · "+credit[0],answer[0]));}if(senses.isEmpty()){edit.run();return;}selected.clear();JSONObject old=findEntry(b,word);if(old!=null){Set<String> prior=new HashSet<>(Arrays.asList(old.optString("meaning").split("\\r?\\n")));for(WordSenses.Sense s:senses)if(prior.contains(s.meaning))selected.add(s.key());}if(senses.size()==1)selected.add(senses.get(0).key());if(!ReaderLookup.quickSave(senses,old!=null,dictionaryMode[0])){
                selecting[0]=true;if(shell.getHeight()<lookupHeight(1))resizePanel(shell,lookupHeight(1));scroll.scrollTo(0,0);render[0].run();return;
            }}
            WordSenses.Selection selection=WordSenses.choose(senses,selected);if(selection.meanings.isEmpty())return;JSONObject old=findEntry(b,word);try{JSONObject j=old==null?new JSONObject():old;String merged=WordSenses.merge(old==null?"":old.optString("meaning"),selection.meanings);String previousSource=old==null?"":old.optString("dictionarySource");recordRevision(j,merged,"Saved dictionary senses");
                for(WordSenses.Sense sense:senses)if(selected.contains(sense.key()))creditSense(j,sense.meaning,sense.source);
                j.put("word",word).put("meaning",merged).put("source",b.source).put("target",b.target).put("context",old==null?b.paragraphs.get(i):old.optString("context",b.paragraphs.get(i))).put("dictionarySource",WordSenses.mergeSources(previousSource,selection.sources));if(!j.has("bookId")){
                    j.put("bookId",b.id);
                    if(old!=null)j.put("bookContext",b.paragraphs.get(i));
                }
                if(selecting[0])filing.apply(j);
                if(old==null||j.optString("context").isEmpty())j.put("context",b.paragraphs.get(i)).put("contextOffset",focus);if(old==null){j.put("pronunciation",DictionaryFormats.first(pronunciation[0],studySound[0],readingFor(word,b.source,null)));if(!lemma[0].isEmpty())j.put("lemma",lemma[0]);j.put("classification",VocabularyDetails.part(DictionaryFormats.first(inspectorPos(selection.pos),suggestedPart.get())));vocab.put(j.put("addedAt",System.currentTimeMillis()));}prefs.edit().putString("vocab",vocab.toString()).apply();selecting[0]=false;selected.clear();if(!dictionaryMode[0])senses.clear();refreshSelection();if(dictionaryMode[0])showLocal.run();else render[0].run();acknowledge("Saved to dictionary",CompletionMark.Kind.SAVE);}catch(Exception e){toast("Could not save vocabulary");}});
        mountDictionary(shell);
        if(dictionaryMode[0]){
            showLocal.run();
            if(automatic&&fromSelection&&chosen[0].ready()&&!studySection.get().isEmpty()
                    &&!(saved!=null&&prefs.getBoolean("settings:personal",false))){
                String prefix=studyKey.get();
                part[0]=cache.getString(prefix+"part","");
                studySound[0]=cache.getString(prefix+"sound","");
                if(!cache.contains(prefix+"Translation")&&!cache.contains(bundleKey.apply(GeminiStudy.LEGACY_PROMPT)+"Translation")
                        &&!cache.contains(lookupKey.get()))sharedStudy.start();
            }
        }
        else if(fromSelection)openAction.run();
        else showAi.run();
    }
    private void phraseSheet(Book b,int i){LinearLayout form=studioForm();TextView passage=text(b.paragraphs.get(i),Design.READING,ink,false);passage.setTextLocale(locale(b.source));passage.setTextIsSelectable(true);add(form,passage);gap(form,Design.X3);EditText phrase=studioField(form,"Paste or type a phrase from the passage","",true);add(form,text("Long-press the passage to copy a phrase, then paste it below.",Design.CAPTION,muted,false));formSheet("Look up a phrase",form,"Look up",dlg->{String q=phrase.getText().toString().trim();if(q.isEmpty()||q.length()>300||!b.paragraphs.get(i).contains(q)){phrase.setError("Choose up to 300 characters from this passage");return;}dlg.dismiss();wordSheet(b,i,q);});}
    // Keep the newline list for older readers. Additional fields belong to the exact sense.
    private final class SenseFields {
        final LinearLayout rows=vertical();
        final List<EditText[]> inputs=new ArrayList<>();
        final JSONObject original;
        JSONObject details;
        SenseFields(LinearLayout form,JSONObject entry,String initial){
            original=entry;add(form,rows);
            List<String> meanings=entry==null?PersonalLexicon.meanings(initial):ResearchFile.senses(entry);
            if(meanings.isEmpty())addRow("");else for(String value:meanings)addRow(value);
            add(form,link("＋ Add another meaning",()->{addRow("");inputs.get(inputs.size()-1)[0].requestFocus();}));
        }
        void addRow(String value){
            LinearLayout block=vertical(),top=horizontal(),more=vertical();add(rows,block);
            EditText[] fields=new EditText[ResearchFile.SENSE.length+1];inputs.add(fields);
            TextView title=text("",Design.LABEL,muted,true);weight(top,title);
            top.addView(link("Remove",()->{
                if(inputs.size()==1){toast("Keep at least one meaning");return;}
                inputs.remove(fields);rows.removeView(block);number();
            }));
            add(block,top);number();
            fields[0]=field("One precise translation",value);add(block,fields[0]);gap(block,6);
            JSONObject info=ResearchFile.detail(original,value);
            fields[0].setTag(info);

            fields[1]=field("Definition",info.optString("definition"));
            fields[1].setInputType(android.text.InputType.TYPE_CLASS_TEXT|android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE);
            fields[1].setSingleLine(false);fields[1].setMaxLines(4);add(block,fields[1]);
            TextView toggle=link("Usage and examples",()->{});add(block,toggle);
            more.setVisibility(View.GONE);add(block,more);
            toggle.setOnClickListener(v->{
                boolean open=more.getVisibility()==View.GONE;
                if(open&&more.getChildCount()==0){
                    EditText scope=studioField(more,"Sense qualifier (optional)",info.optString("qualifier"),false);
                    scope.setHint("Only when it clarifies the meaning");scope.setTag("qualifier");
                    studioField(more,"Part of speech for this meaning",info.optString("role"),false).setTag("role");
                    fields[0].setTag(R.string.vocabulary_meaning,more);
                    for(int i=1;i<ResearchFile.SENSE.length;i++)if(!ResearchFile.SENSE[i].equals("breakdown")){
                        fields[i+1]=studioField(more,ResearchFile.LABELS[i],EntryText.researchValue(ResearchFile.SENSE[i],info.optString(ResearchFile.SENSE[i])),true);
                        if(i==2)usageEditor(more,fields[i+1]);
                        if("grammar".equals(ResearchFile.SENSE[i])){
                            String grammar=info.optString("grammar");
                            fields[i+1].setText(GrammarUses.prose(grammar));
                            EditText function=studioField(more,"Grammatical use (optional)",GrammarUses.label(grammar),false);
                            function.setHint("For example, Permission");function.setTag("functionLabel");
                            function.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(55)});
                        }
                    }
                }
                more.setVisibility(open?View.VISIBLE:View.GONE);toggle.setText(open?"Hide usage and examples":"Usage and examples");
            });
            divider(block);
        }
        void number(){
            for(int i=0;i<rows.getChildCount();i++){
                LinearLayout block=(LinearLayout)rows.getChildAt(i);
                LinearLayout header=(LinearLayout)block.getChildAt(0);
                ((TextView)header.getChildAt(0)).setText(getString(R.string.vocabulary_meaning,i+1));
                header.getChildAt(1).setVisibility(rows.getChildCount()>1?View.VISIBLE:View.GONE);
            }
        }
        String collect(){
            details=new JSONObject();
            List<String> values=new ArrayList<>();
            for(EditText[] row:inputs){
                String label=PersonalLexicon.spelling(row[0].getText().toString());
                if(label.isEmpty()||details.has(label)||label.matches("(?s).*\\R.*")){
                    row[0].setError("Enter one distinct translation");row[0].requestFocus();return "";
                }
                try{
                    JSONObject fields=new JSONObject();
                    View detailsView=(View)row[0].getTag(R.string.vocabulary_meaning);
                    for(String key:new String[]{"role","qualifier"}){
                        String extra=detailsView==null?((JSONObject)row[0].getTag()).optString(key):
                            ((EditText)detailsView.findViewWithTag(key)).getText().toString().trim();
                        if(key.equals("qualifier"))extra=EntryText.qualifier(extra);
                        if(!extra.isEmpty())fields.put(key,extra);
                    }
                    for(int i=1;i<row.length;i++){
                        String field=row[i]==null?((JSONObject)row[0].getTag()).optString(ResearchFile.SENSE[i-1])
                            :row[i].getText().toString().trim();
                        if(i==3&&row[i]!=null)field=UsageLabels.format(usageSelection(row[i]),field);
                        if(detailsView!=null&&"grammar".equals(ResearchFile.SENSE[i-1])){
                            EditText function=detailsView.findViewWithTag("functionLabel");
                            String name=function.getText().toString().replace("[","").replace("]","").trim();
                            if(!name.isEmpty())field=("[Function: "+name+"] "+field).trim();
                        }
                        if(!field.isEmpty())fields.put(ResearchFile.SENSE[i-1],field);
                    }
                    details.put(label,fields);values.add(label);
                }catch(JSONException e){return "";}
            }
            return String.join("\n",values);
        }
    }

    private void addDefinition(LinearLayout col,JSONObject entry,String translation){
        String definition=ResearchFile.detail(entry,translation).optString("definition");
        if(!definition.isEmpty()){gap(col,4);add(col,linguistic(definition,Design.BODY,ink,entry,translation));}
    }
    private void editEntry(Book b,int i,String word,String meaning,String pronunciation,String lemma,JSONObject old,Runnable done){
        editEntry(b,i,word,meaning,pronunciation,lemma,"",old,done);
    }
    private void editEntry(Book b,int i,String word,String meaning,String pronunciation,String lemma,String part,JSONObject old,Runnable done){
        editEntry(b,i,word,meaning,pronunciation,lemma,part,old,done,b==current&&selectedIndex==i?selectedStart:-1);
    }
    private void editEntry(Book b,int i,String word,String meaning,String pronunciation,String lemma,String part,JSONObject old,Runnable done,int offset){
        String source=old==null?b.source:old.optString("source"),target=old==null?b.target:old.optString("target");
        String passage=old==null?b.paragraphs.get(i):old.optString("context"),original=old==null?word:old.optString("word");
        String existing=old==null?"":old.optString("pronunciation");
        if(ReadingQuality.invalid(original,existing))existing="";
        LinearLayout form=studioForm(),head=horizontal();
        add(form,text("Word or phrase",Design.LABEL,muted,true));gap(form,4);
        EditText w=field("Word or phrase",original);w.setTextLocale(locale(source));w.setTextSize(18);
        weight(head,w);head.addView(inspectorIcon("audio","Listen to word",()->speak(w.getText().toString().trim(),source)));
        TextView pictureHint=text("Choose a picture after saving",13,accent,false);
        pictureHint.setVisibility(View.GONE);
        head.addView(inspectorIcon("image","Choose a picture after saving",()->{
            pictureHint.setVisibility(pictureHint.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE);
            pictureHint.announceForAccessibility(pictureHint.getVisibility()==View.VISIBLE?"Choose a picture after saving":"Picture selection cancelled");
        }));
        add(form,head);add(form,pictureHint);
        TextView roman=text("",15,accent,false);roman.setPadding(0,d(4),0,0);add(form,roman);gap(form,10);
        LinearLayout row=horizontal(),left=vertical(),right=vertical();
        if(getResources().getConfiguration().fontScale>1.15f||getResources().getConfiguration().screenWidthDp<350){
            add(form,left);add(form,right);
        }else{weight(row,left);space(row,10);weight(row,right);add(form,row);}
        String reading=readingFor(original,source,old);
        EditText p=studioField(left,"Pronunciation",DictionaryFormats.first(existing,ReadingQuality.invalid(original,pronunciation)?"":pronunciation,reading),false);
        p.setHint("Pronunciation");
        EditText cl=studioField(right,"Part of speech",DictionaryFormats.first(old==null?"":old.optString("classification"),VocabularyDetails.part(part)),false);
        cl.setHint("Choose");cl.setFocusable(false);cl.setCursorVisible(false);
        cl.setOnClickListener(v->{
            String[] choices=Arrays.copyOf(VocabularyDetails.PARTS,VocabularyDetails.PARTS.length+2);
            choices[choices.length-2]="Write your own";choices[choices.length-1]="Clear";
            pickOption("Part of speech",choices,value->{
                if(value.equals("Write your own")){
                    LinearLayout custom=studioForm();EditText entry=studioField(custom,"Part of speech",cl.getText().toString(),false);
                    formSheet("Part of speech",custom,"Use",dialog->{
                        String customPart=entry.getText().toString().trim();
                        if(customPart.isEmpty()){entry.setError("Enter a part of speech");return;}
                        cl.setText(customPart);dialog.dismiss();
                    });
                }else cl.setText(value.equals("Clear")?"":value);
            });
        });
        SenseFields meanings=new SenseFields(form,old,!meaning.isEmpty()?meaning:old==null?"":old.optString("meaning"));
        String initialType=ReadingQuality.type(original,old==null?"":old.optString("entryType"));
        if(old==null&&b!=null&&initialType.equals("Word")&&lexicalRanges(b,original).size()>1)initialType="Expression";
        String[] type={initialType};
        LinearLayout typeRow=vertical();add(form,typeRow);
        new Runnable(){public void run(){
            typeRow.removeAllViews();
            groupRow(typeRow,"Entry type",type[0],()->pickOption("Entry type",ReadingQuality.TYPES,v->{type[0]=v;run();}));
        }}.run();
        WordOrganisation filing=new WordOrganisation(old);filing.addTo(form);
        LinearLayout contextHead=horizontal(),contextBody=vertical();
        weight(contextHead,text("Original context",Design.LABEL,muted,true));
        TextView expand=inspectorAction("Edit",()->{});contextHead.addView(expand);add(form,contextHead);
        TextView quote=text("",15,ink,false);quote.setTextLocale(locale(source));quote.setLineSpacing(d(3),1);
        add(form,quote);add(form,contextBody);
        EditText ct=field("Original context",passage);ct.setSingleLine(false);ct.setMinLines(2);ct.setMaxLines(6);ct.setGravity(Gravity.TOP|Gravity.START);add(contextBody,ct);
        if(b!=null)add(contextBody,inspectorAction("Use book passage",()->ct.setText(b.paragraphs.get(i))));
        contextBody.setVisibility(View.GONE);
        Runnable preview=()->{
            String token=w.getText().toString().trim(),full=ct.getText().toString();
            quote.setText(markedContext(full,token,old==null?offset:old.optInt("contextOffset",-1)));
        };
        Runnable toggleContext=()->{
            boolean open=contextBody.getVisibility()!=View.VISIBLE;
            contextBody.setVisibility(open?View.VISIBLE:View.GONE);quote.setVisibility(open?View.GONE:View.VISIBLE);
            expand.setText(open?"Done":"Edit");if(!open)preview.run();
        };
        expand.setOnClickListener(v->toggleContext.run());quote.setOnClickListener(v->toggleContext.run());
        String initialPart=cl.getText().toString(),initialSound=p.getText().toString();
        String[] autoPart={initialPart};
        Runnable updateWord=()->{
            String token=w.getText().toString().trim();
            String hint=token.isEmpty()||token.length()>300?"":readingFor(token,source,token.equals(original)?old:null);
            roman.setText(hint);roman.setVisibility(hint.isEmpty()?View.GONE:View.VISIBLE);
            preview.run();
        };
        updateWord.run();
        watchField(w,value->{
            if(!value.trim().equals(original)){
                if(cl.getText().toString().equals(autoPart[0]))cl.setText("");
                if(p.getText().toString().equals(initialSound))p.setText("");
            }
            updateWord.run();
        });
        if(initialPart.isEmpty())dictionaryIo.execute(()->{
            try{
                for(LocalDictionaries.Pack pack:localDictionaries.packs()){
                    if(!pack.source.equals(locale(source).getLanguage())||!pack.target.equals(locale(target).getLanguage())||!localDictionaries.installed(pack))continue;
                    for(LocalDictionaries.Hit hit:localDictionaries.lookup(pack,original)){
                        if(hit.pos.isEmpty())continue;
                        String suggestion=VocabularyDetails.part(inspectorPos(hit.pos));
                        runOnUiThread(()->{
                            if(cl.isAttachedToWindow()&&cl.length()==0&&w.getText().toString().equals(original)){autoPart[0]=suggestion;cl.setText(suggestion);}
                        });
                        return;
                    }
                }
            }catch(Exception ignored){/* Optional offline suggestion. */}
        });
        gap(form,10);divider(form);
        LinearLayout details=vertical();details.setVisibility(View.GONE);
        TextView toggle=inspectorAction("More details ＋",()->{});
        toggle.setOnClickListener(v->{
            boolean show=details.getVisibility()!=View.VISIBLE;
            details.setVisibility(show?View.VISIBLE:View.GONE);toggle.setText(show?"Fewer details −":"More details ＋");
        });
        add(form,toggle);add(form,details);
        EditText l=studioField(details,"Dictionary form",!lemma.isEmpty()?lemma:old==null?"":old.optString("lemma"),false);
        EditText notes=studioField(details,"Personal notes",old==null?"":old.optString("notes"),true);
        Map<String,EditText> studyFields=new LinkedHashMap<>();
        for(int iField=2;iField<ResearchFile.WORD.length;iField++){
            String key=ResearchFile.WORD[iField],value=old==null?"":old.optString(key);
            if(iField>=3&&iField<=5&&!isThai(source)&&value.isEmpty())continue;
            studyFields.put(key,studioField(details,study.wordLabels()[iField],value,true));
        }
        CheckBox learned=new CheckBox(this);learned.setText("Learned");learned.setTextColor(ink);learned.setChecked(prefs.getBoolean("learned:"+locale(source).toLanguageTag()+":"+(old==null?word:old.optString("word")),false));add(details,learned);
        final EditText thaiManual;if(isThai(source)){String manualValue=old==null?"":old.optString("thaiReading");ThaiReading.Reading ref=thaiReference(old==null?word:old.optString("word"));thaiManual=studioField(details,"Thai reading (optional correction)",manualValue,false);if(ref!=null)add(details,text("Reference format: "+ref.manual,Design.CAPTION,muted,false));add(details,link("Choose a reference reading",()->{List<ThaiReading.Reading> readings=thaiAlternatives(w.getText().toString());if(readings.isEmpty()){ThaiReading.Reading fallback=ThaiReading.starter(w.getText().toString());if(fallback==null){toast("Listen to the word and enter a checked reading in the correction field.");return;}readings=Collections.singletonList(fallback);}final List<ThaiReading.Reading> choices=readings;String[] labels=new String[choices.size()];for(int n=0;n<labels.length;n++)labels[n]=choices.get(n).roman+" · "+choices.get(n).tones;sheetMenu("Choose reading for this context",labels,n->thaiManual.setText(choices.get(n).manual));}));add(details,text("One syllable per space, followed by :M mid, :L low, :F falling, :H high or :R rising. Double long vowels. Only enter a reading you have checked. Leave blank to use the dictionary. The separate pronunciation field is a note, not a verified reading.",Design.CAPTION,muted,false));}else thaiManual=null;
        formSheet(old==null?"Save vocabulary":"Edit vocabulary",form,dlg->{String token=w.getText().toString().trim(),definition=meanings.collect();if(token.isEmpty()||definition.isEmpty()){toast("Word and meaning are required");return;}if(ReadingQuality.invalid(token,p.getText().toString())){p.setError("Enter a reading in letters or clear the field");return;}String manualValue=thaiManual==null?"":thaiManual.getText().toString().trim();if(thaiManual!=null&&!manualValue.isEmpty()&&ThaiReading.manual(manualValue)==null){details.setVisibility(View.VISIBLE);thaiManual.setError("Use syllable:M, :L, :F, :H or :R for each syllable");return;}if(old!=null&&!token.equals(old.optString("word"))&&thaiManual!=null&&!manualValue.isEmpty()&&manualValue.equals(old.optString("thaiReading"))){details.setVisibility(View.VISIBLE);thaiManual.setError("Check pronunciation for the changed spelling, or clear this field");return;}for(int n=0;n<vocab.length();n++){JSONObject x=vocab.optJSONObject(n);if(x!=null&&x!=old&&identity(x).equals(personalIdentity(source,target,token))&&(old==null||!identity(old).equals(personalIdentity(source,target,token)))){toast("This word already exists in your dictionary");return;}}try{JSONObject j=old==null?new JSONObject():old;
            if(!definition.equals(j.optString("meaning"))){
                j.put("dictionarySource",WordSenses.mergeSources(j.optString("dictionarySource"),"Personal"));
            }
            filing.apply(j);
            j.put("entryType",type[0]);
            String priorDetails=ResearchFile.description(j);
            JSONObject beforeEdit=new JSONObject(j.toString());
            j.put("senseDetails",meanings.details);
            for(Map.Entry<String,EditText> item:studyFields.entrySet()){
                String value=item.getValue().getText().toString().trim();
                if(value.isEmpty())j.remove(item.getKey());else j.put(item.getKey(),value);
            }
            retainCredits(j,definition,true);recordRevision(j,definition,"Manual edit");if(old!=null&&!PersonalLexicon.spelling(token).equals(PersonalLexicon.spelling(old.optString("word")))){j.remove("meaningReviewStatus");j.remove("meaningReviewEvidence");j.remove("meaningReviewModel");}j.put("preferredMeaning",PersonalLexicon.preferred(definition,j.optString("preferredMeaning"))).put("word",token).put("meaning",definition).put("source",source).put("target",target).put("context",ct.getText().toString()).put("pronunciation",p.getText().toString().trim()).put("lemma",l.getText().toString().trim()).put("classification",cl.getText().toString().trim()).put("notes",notes.getText().toString().trim());if(!priorDetails.equals(ResearchFile.description(j))){
                ResearchProgress.edited(beforeEdit,j);
                j.remove("meaningReviewStatus");j.remove("meaningReviewEvidence");j.remove("meaningReviewModel");
                if("Reviewed".equals(j.optString("researchStatus")))j.put("researchStatus","Needs research");
            }
            if(thaiManual!=null){j.put("thaiReading",manualValue).put("thaiReadingWord",token);}if(b!=null&&books.contains(b)&&!j.has("bookId"))j.put("bookId",b.id);if(old==null&&offset>=0)j.put("contextOffset",offset);if(j.has("bookContext")&&!ct.getText().toString().equals(passage))j.remove("bookContext");if(old==null)vocab.put(j.put("addedAt",System.currentTimeMillis()));prefs.edit().putString("vocab",vocab.toString()).putBoolean("learned:"+locale(source).toLanguageTag()+":"+token,learned.isChecked()).apply();dlg.dismiss();done.run();acknowledge("Saved to dictionary",CompletionMark.Kind.SAVE);if(pictureHint.getVisibility()==View.VISIBLE)choosePictureSense(j);}catch(Exception e){toast("Could not save entry");}});}
    private void removeEntry(JSONObject entry,int index){
        StudyProfile pair=study;
        boolean linked=pilotPrefs().contains("id")&&pair.includes(entry);
        String detail=linked?"The next sync archives linked rows in Lingua archive before clearing them from Dictionary. Conflicts need review.":"This removes the entry from your personal dictionary.";
        confirmSheet("Delete “"+entry.optString("word")+"”?",detail,"Delete entry",()->{
            if(pair!=study||vocab.optJSONObject(index)!=entry){toast("Entry changed · Open it again");return;}
            vocab.remove(index);prefs.edit().putString("vocab",vocab.toString()).apply();showWords();
        });
    }
    private void entryMenu(int index){JSONObject j=vocab.optJSONObject(index);if(j==null)return;String key="learned:"+locale(j.optString("source")).toLanguageTag()+":"+j.optString("word");
        ToolMenu menu=new ToolMenu(j.optString("word"));
        java.util.function.IntConsumer choose=n->{
            if(n==2)prepareBatch(new ArrayList<>(Collections.singletonList(index)),false,ResearchProgress.ALL,Collections.emptySet());
            if(n==8||n==9){
                String content=j.optString("word")+"\\n"+ResearchFile.description(j);
                if(n==8)copyBatch(content);
                else startActivity(Intent.createChooser(new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT,content),"Share entry"));
            }
            if(n==6)changeResearch(j);
            if(n==7){WordOrganisation filing=new WordOrganisation(j);chooseCollections(filing.tags,()->{
                try{filing.apply(j);saveReviews();showWords();}catch(JSONException e){toast("Could not save collections");}
            });}
            if(n==3)meaningReview(j.optString("source"),j.optString("target"),j.optString("word"),j.optString("context"),"",this::showWords,null);if(n==4)choosePreferred(j);if(n==5)showMeaningHistory(j);if(n==0)editEntry(null,-1,"","","","",j,this::showWords);if(n==1){prefs.edit().putBoolean(key,!prefs.getBoolean(key,false)).apply();showWords();}if(n==10)removeEntry(j,index);
        };
        menu.item("pencil","Edit entry",true,()->choose.accept(0));
        {
            boolean roman=prefs.getBoolean(study.key("exampleRoman"),true);
            menu.item("languages",roman?"Hide example romanisation":"Show example romanisation",false,()->{
                prefs.edit().putBoolean(study.key("exampleRoman"),!roman).apply();openSaved(j);
            });
        }
        menu.item("image","Visual reference",true,()->choosePictureSense(j));
        menu.item("check",prefs.getBoolean(key,false)?"Mark as learning":"Mark as learned",false,()->choose.accept(1));
        if(ResearchFile.senses(j).size()>1)menu.item("book-marked","Preferred meaning",true,()->choose.accept(4));
        menu.item("folders","Collections",true,()->choose.accept(7));
        menu.group("Research");
        menu.item("notebook-pen","Research this word",true,()->choose.accept(2));
        menu.item("circle-dot","Research status",true,()->choose.accept(6));
        menu.item("list-checks","Review meaning with AI",true,()->choose.accept(3));
        menu.item("history","Entry history",true,()->choose.accept(5));
        menu.group("Manage entry");
        menu.item("copy","Copy entry",false,()->choose.accept(8));
        menu.item("share-2","Share entry",false,()->choose.accept(9));
        menu.item("trash-2","Delete entry",false,()->choose.accept(10));
        menu.show();
    }
    private void lookupActions(String word,List<String> options,Runnable sentence,java.util.function.IntConsumer select){
        ToolMenu menu=new ToolMenu(word);
        menu.group("Vocabulary");
        menu.item("check",options.get(0),false,()->select.accept(0));
        menu.item("pencil",options.get(1),true,()->select.accept(1));
        menu.group("This passage");
        menu.item("play","Read sentence",false,sentence);
        menu.item("audio",options.get(2),true,()->select.accept(2));
        menu.item("book",options.get(3),true,()->select.accept(3));
        if(options.contains("Look up individual words"))menu.item("search",options.get(6),true,()->select.accept(6));
        menu.group("Translation");
        menu.item("list-checks",options.get(4),true,()->select.accept(4));
        for(int i=6;i<options.size();i++){
            int index=i;
            if(options.get(i).equals("Translate"))menu.item("languages",options.get(i),false,()->select.accept(index));
            if(options.get(i).equals("Translator settings"))menu.item("settings",options.get(i),true,()->select.accept(index));
        }
        divider(menu.rows);menu.item("close",options.get(5),false,()->select.accept(5));
        menu.show();
    }
    private void actionMenu(String title,String[] icons,String[] labels,java.util.function.IntConsumer select){
        ToolMenu menu=new ToolMenu(title);
        for(int i=0;i<labels.length;i++){
            int index=i;
            menu.item(icons[i],labels[i],false,()->select.accept(index));
        }
        menu.show();
    }
    private void researchFocus(String title,java.util.function.IntConsumer select){
        ToolMenu menu=new ToolMenu(title);
        String[] icons={"languages","files","book","history","list-checks","notebook-pen"};
        for(int i=0;i<ResearchFile.TITLES.length;i++){
            if(i==0)menu.group("Meaning and usage");
            if(i==2)menu.group("Deep research");
            int index=i;
            menu.item(icons[i],study.focus(i),false,()->select.accept(index));
        }
        menu.show();
    }
    private final class ToolMenu {
        final Dialog dialog=new Dialog(MainActivity.this);
        final LinearLayout shell=vertical(),rows=vertical();
        ToolMenu(String title){
            if(Build.VERSION.SDK_INT>=28)shell.setAccessibilityPaneTitle(title);
            dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);shell.setBackground(sheetShape());
            FrameLayout grip=new FrameLayout(MainActivity.this);
            View handle=new View(MainActivity.this);
            handle.setBackground(shape(muted,2));handle.setAlpha(.45f);
            grip.addView(handle,new FrameLayout.LayoutParams(d(28),d(3),Gravity.CENTER));
            shell.addView(grip,new LinearLayout.LayoutParams(-1,d(20)));
            grip.setMinimumHeight(d(20));
            LinearLayout head=horizontal();head.setPadding(d(20),0,d(8),0);
            weight(head,sectionTitle(title));head.addView(iconButton("close","Close",dialog::dismiss));add(shell,head);divider(shell);
            NestedScrollView scroll=new NestedScrollView(MainActivity.this);
            rows.setPadding(d(20),0,d(20),d(16));scroll.addView(rows);
            shell.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        }
        void group(String title){
            if(rows.getChildCount()>0){gap(rows,8);divider(rows);}
            gap(rows,16);TextView label=eyebrow(title);
            if(Build.VERSION.SDK_INT>=28)label.setAccessibilityHeading(true);
            add(rows,label);gap(rows,4);
        }
        void item(String icon,String label,boolean deeper,Runnable action){
            toolRow(rows,icon,label,deeper,()->{dialog.dismiss();action.run();});
        }
        void show(){
            android.util.DisplayMetrics dm=getResources().getDisplayMetrics();
            int width=View.MeasureSpec.makeMeasureSpec(dm.widthPixels,View.MeasureSpec.EXACTLY);
            int free=View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED);
            rows.measure(width,free);
            int height=rows.getMeasuredHeight()+d(4);
            for(int i=0;i<shell.getChildCount()-1;i++){
                View fixed=shell.getChildAt(i);
                ViewGroup.MarginLayoutParams lp=(ViewGroup.MarginLayoutParams)fixed.getLayoutParams();
                fixed.measure(View.MeasureSpec.makeMeasureSpec(dm.widthPixels-lp.leftMargin-lp.rightMargin,View.MeasureSpec.EXACTLY),free);
                height+=(lp.height>=0?lp.height:fixed.getMeasuredHeight())+lp.topMargin+lp.bottomMargin;
            }
            showDraggableMenu(dialog,shell,Math.min(height,dm.heightPixels*88/100));
        }
    }
    private void toolRow(LinearLayout parent,String icon,String label,boolean deeper,Runnable action){
        LinearLayout row=horizontal();row.setMinimumHeight(d(48));
        if(icon!=null){row.addView(new Glyph(icon,accent),d(19),d(19));space(row,14);}
        TextView name=text(label,Design.BODY,ink,false);name.setPadding(0,d(9),0,d(9));weight(row,name);
        if(deeper){space(row,8);row.addView(new Glyph("next",muted),d(16),d(16));}
        touch(row,Color.TRANSPARENT,Design.RADIUS,action);add(parent,row);
    }
    private void readingShortcut(LinearLayout row,ToolMenu menu,String icon,String title,Runnable handler){
        LinearLayout button=vertical();button.setGravity(Gravity.CENTER);
        button.setPadding(0,d(14),0,d(12));
        button.addView(new Glyph(icon,accent),d(22),d(22));gap(button,6);
        TextView label=text(title,Design.LABEL,ink,true);label.setGravity(Gravity.CENTER);add(button,label);
        touch(button,Color.TRANSPARENT,6,()->{menu.dialog.dismiss();handler.run();});weight(row,button);
    }
    private void readerTools(Book b){
        ToolMenu menu=new ToolMenu("Reading tools");
        ReaderAnchor anchor=captureAnchor();int at=anchor==null?page*PAGE:anchor.index;
        LinearLayout shortcuts=horizontal();
        readingShortcut(shortcuts,menu,"bookmark","Bookmark",()->{
            prefs.edit().putInt("page:"+b.id,at/PAGE).putInt("paragraph:"+b.id,at).apply();markReading(b,at,0,0);
        });
        readingShortcut(shortcuts,menu,"headphones","Listen",()->audioMenu(b,at));
        readingShortcut(shortcuts,menu,"list-checks","Contents",()->{
            if(!b.chapterTitles.isEmpty()){chapterMenu();return;}
            String[] sections=new String[pageCount(b)];
            for(int n=0;n<sections.length;n++){
                String p=b.paragraphs.get(n*PAGE);
                sections[n]="Page "+(n+1)+"  ·  "+p.substring(0,Math.min(44,p.length()));
            }
            sheetMenu("Contents",sections,at/PAGE,n->jumpParagraph(n*PAGE));
        });
        add(menu.rows,shortcuts);divider(menu.rows);gap(menu.rows,12);
        LinearLayout modes=horizontal();
        Runnable changed=()->{menu.dialog.dismiss();redrawReader();};
        weight(modes,modeChoice(true,changed));space(modes,12);weight(modes,modeChoice(false,changed));add(menu.rows,modes);
        menu.item("maximize","Immersive reading",false,this::focusReading);
        divider(menu.rows);
        menu.item("more","Current paragraph",true,()->{
            for(LiveRow r:liveRows)if(r.index==at){paragraphTools(b,at,r.translation,generation);return;}
        });
        menu.item("languages","Translation",true,()->translationTools(b));
        menu.item("sliders-horizontal","Reading assistance",true,()->{
            ToolMenu aids=new ToolMenu("Reading assistance");
            aids.item("book-open","Reading appearance",true,this::appearance);
            aids.item("headphones","Playback settings",true,this::audioSettings);
            if(isThai(b.source))aids.item("languages","Thai reading assistance",true,this::thaiSettings);
            aids.show();
        });
        menu.item("book","Book details",true,()->{
            ToolMenu options=new ToolMenu("Book details");
            gap(options.rows,12);add(options.rows,bookTitle(b,18));gap(options.rows,6);
            add(options.rows,text(b.source+" · "+b.target+"  ·  "+remainingTime(b),Design.LABEL,muted,false));gap(options.rows,8);
            options.item("image",b.cover.isEmpty()?"Add cover":"Change cover",true,()->chooseCover(b));
            options.item("pencil","Edit book details",true,()->editBookDetails(b));
            options.item("pencil","Edit paragraph",true,()->chooseEditParagraph(b));
            options.item("download","Prepare offline",true,()->offlineMenu(b));
            options.item("skip-back","Restart reading",false,()->restartBook(b));options.show();
        });
        menu.show();
    }
    private void translationTools(Book b){
        ToolMenu menu=new ToolMenu("Translation");
        menu.group("By paragraph");
        boolean hidden=prefs.getBoolean("reader:hideGemini",false);
        menu.item("languages",hidden?"Show Gemini buttons":"Hide Gemini buttons",false,()->{
            prefs.edit().putBoolean("reader:hideGemini",!hidden).apply();redrawReader();
        });
        menu.item("settings","Gemini settings",true,()->profileEditor("Gemini",this::redrawReader));
        menu.item("sliders-horizontal","Paragraph tool provider",true,()->{stopAuto();selectProvider("paragraph","Paragraph translation",this::redrawReader);});
        menu.group("Whole book");
        menu.item("book",parallel?"Show original only":"Show parallel translation",false,()->{
            parallel=!parallel;if(!parallel)stopAuto();prefs.edit().putBoolean("parallel",parallel).apply();redrawReader();
        });
        menu.item(auto?"pause":"play",auto?"Stop automatic translation":"Start automatic translation",false,this::toggleAuto);
        menu.item("settings","Automatic translation settings",true,this::prefetchSettings);
        menu.item("download","Prepare offline",true,()->offlineMenu(b));menu.show();
    }
    private void chooseEditParagraph(Book b){int start=page*PAGE,end=Math.min(start+PAGE,b.paragraphs.size());String[] labels=new String[end-start];for(int n=start;n<end;n++){String q=b.paragraphs.get(n);labels[n-start]=(n+1)+" · "+q.substring(0,Math.min(80,q.length()));}sheetMenu("Edit paragraph on this page",labels,n->editParagraph(b,start+n));}
    private void editParagraph(Book b,int i){if(audioBook==b)closeAudio();stopAuto();LinearLayout form=studioForm();String original=b.paragraphs.get(i),translation=i<b.translations.size()?b.translations.get(i):"";EditText source=studioField(form,"Original",original,true),target=studioField(form,"Manual translation",translation,true);add(form,text("Changing the text invalidates nearby AI results. Existing vocabulary entries retain their original saved context.",Design.CAPTION,muted,false));formSheet("Edit paragraph",form,dlg->{String o=source.getText().toString().trim(),t=target.getText().toString().trim();if(o.isEmpty()||o.length()>6000||t.length()>12000){toast("Original must contain 1–6,000 characters; translation up to 12,000");return;}ArrayList<String> old=new ArrayList<>(b.translations);File oldFile=offlineFile(b,i);String oldKey=cacheKey(config("paragraph"),b,i,original,false);b.paragraphs.set(i,o);while(b.translations.size()<=i)b.translations.add("");b.translations.set(i,t);try{saveBook(b);if(!translation.equals(t)||!original.equals(o)){oldFile.delete();cache.edit().remove(oldKey).remove(cacheKey(config("paragraph"),b,i,o,false)).apply();}dlg.dismiss();redrawReader();}catch(Exception e){b.paragraphs.set(i,original);b.translations=old;toast("Could not save paragraph");}});}
    private void restartBook(Book b){alert().setTitle("Restart reading?").setMessage("Return to the first page. Saved words and translations will remain.").setNegativeButton("Cancel",null).setPositiveButton("Restart",(a,n)->{prefs.edit().remove("finished:"+b.id).putInt("page:"+b.id,0).putInt("paragraph:"+b.id,0).apply();if(screen==1)readBook(b);else showLibrary();}).show();}
    private void editBookDetails(Book b){LinearLayout form=studioForm();EditText title=studioField(form,"Title",b.title,false),author=studioField(form,"Author",b.author,false);ArrayList<EditText> chapters=new ArrayList<>();for(int n=0;n<b.chapterTitles.size();n++)chapters.add(studioField(form,"Chapter "+(n+1),b.chapterTitles.get(n),false));formSheet("Book details",form,dlg->{String t=title.getText().toString().trim();if(t.isEmpty()){title.setError("Title required");return;}String previous=b.title,oldAuthor=b.author;ArrayList<String> oldNames=new ArrayList<>(b.chapterTitles);b.title=t;b.author=author.getText().toString().trim();for(int n=0;n<chapters.size();n++){String value=chapters.get(n).getText().toString().trim();if(!value.isEmpty())b.chapterTitles.set(n,value);}try{saveBook(b);dlg.dismiss();if(screen==1)redrawReader();else showLibrary();}catch(Exception e){b.title=previous;b.author=oldAuthor;b.chapterTitles=oldNames;toast("Could not save book details");}});}
    private File offlineFile(Book b,int i){String hash=cacheKey(new Ai.Config("offline","v1",""),b,i,b.paragraphs.get(i),false).replace('/','_').replace('+','-').replace('=','_');return new File(new File(getFilesDir(),"offline-translations"),hash+".txt");}
    private String offlineValue(Book b,int i){File f=offlineFile(b,i);if(!f.isFile())return "";try(FileInputStream in=new FileInputStream(f)){return read(in,500_000);}catch(Exception e){return "";}}
    private void storeOffline(Book b,int i,String value)throws Exception{File f=offlineFile(b,i),dir=f.getParentFile();if(!dir.exists()&&!dir.mkdirs()&&!dir.exists())throw new IOException("Cannot create offline folder");android.util.AtomicFile a=new android.util.AtomicFile(f);FileOutputStream out=a.startWrite();try{out.write(value.getBytes(StandardCharsets.UTF_8));a.finishWrite(out);}catch(Exception e){a.failWrite(out);throw e;}}
    private String providedTranslation(Book b,int i){if(i<b.translations.size()&&!b.translations.get(i).isEmpty())return b.translations.get(i);return "";}
    private void offlineMenu(Book b){ArrayList<String> scopes=new ArrayList<>();ArrayList<int[]> ranges=new ArrayList<>();scopes.add("Entire book · "+b.paragraphs.size()+" paragraphs");ranges.add(new int[]{0,b.paragraphs.size()});for(int n=0;n<b.chapterTitles.size();n++){int start=b.chapterStarts.get(n),end=n+1<b.chapterStarts.size()?b.chapterStarts.get(n+1):b.paragraphs.size();scopes.add(b.chapterTitles.get(n)+" · "+(end-start)+" paragraphs");ranges.add(new int[]{start,end});}sheetMenu("Prepare for offline reading",scopes.toArray(new String[0]),n->{int[] r=ranges.get(n);offlineConfirm(b,r[0],r[1]);});}
    private void offlineConfirm(Book b,int start,int end){Ai.Config c=config("automatic");LinearLayout form=studioForm();add(form,text(c.provider+" · "+c.model,Design.EMPHASIS,ink,true));gap(form,Design.X2);add(form,text("Up to "+(end-start)+" paragraphs. Existing imported translations and prepared results are skipped. Cached AI translations are copied locally without another request.",Design.BODY,muted,false));gap(form,Design.X3);EditText cap=studioField(form,"Maximum new translations (0–500)",cachedOnly()?"0":"25",false);cap.setEnabled(!cachedOnly());cap.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);add(form,text(c.device()?DEVICE_HINT:"This is a request limit, not a money limit. Selected paragraphs and nearby text will be sent to the provider. Charges vary by model and text length. Keep this screen open; cancel stops after the current request.",Design.CAPTION,muted,false));AlertDialog dlg=alert().setTitle("Download translations").setView(studioScroll(form)).setNegativeButton("Cancel",null).setPositiveButton("Start",null).create();dlg.setOnShowListener(v->dlg.getButton(-1).setOnClickListener(w->{int count;try{count=Integer.parseInt(cap.getText().toString());if(count<0||count>500)throw new IllegalArgumentException();}catch(Exception e){cap.setError("Enter 0–500");return;}if(count>0&&!c.ready()){toast("Configure paragraph provider in Settings, or use 0 for cached results only");return;}dlg.dismiss();runOffline(b,start,end,c,count);}));dlg.show();}
    private void runOffline(Book b,int start,int end,Ai.Config c,int limit){stopAuto();pauseAudio();java.util.concurrent.atomic.AtomicBoolean stop=new java.util.concurrent.atomic.AtomicBoolean(false);ProgressDialog p=new ProgressDialog(this,R.style.LinguaDialogDark);p.setTitle("Preparing offline");p.setMessage("Checking existing translations…");p.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);p.setMax(end-start);p.setCancelable(false);p.setButton(DialogInterface.BUTTON_NEGATIVE,"Cancel",(a,n)->{});p.show();p.getButton(DialogInterface.BUTTON_NEGATIVE).setOnClickListener(v->{stop.set(true);p.getButton(DialogInterface.BUTTON_NEGATIVE).setEnabled(false);p.setMessage("Stopping after the current request…");});io.execute(()->{int requests=0,done=0,missing=0;String error="";try{for(int i=start;i<end&&!stop.get()&&!Thread.currentThread().isInterrupted();i++){String value=offlineValue(b,i);if(value.isEmpty())value=providedTranslation(b,i);if(value.isEmpty()){String k=cacheKey(c,b,i,b.paragraphs.get(i),false);value=cache.getString(k,"");if(value.isEmpty()&&(prefs.contains("automatic:provider")||prefs.contains("settings:device:automatic")))value=cache.getString(cacheKey(config("paragraph"),b,i,b.paragraphs.get(i),false),"");if(value.isEmpty()&&requests<limit){requests++;value=Ai.translate(c,b.source,b.target,b.paragraphs.get(i),context(b,i),false);cache.edit().putString(k,value).apply();}if(!value.isEmpty())storeOffline(b,i,value);}if(value.isEmpty())missing++;done++;final int progress=done,used=requests;runOnUiThread(()->{if(p.isShowing()){p.setProgress(progress);if(!stop.get())p.setMessage(used+" / "+limit+" new requests used");}});}}catch(Exception ex){error=ex.getMessage()==null?"Unexpected error":ex.getMessage();}final int available=done-missing,used=requests,remaining=missing+(end-start-done);final String failure=error;runOnUiThread(()->{if(isFinishing()||isDestroyed())return;p.dismiss();if(screen==1&&current==b)redrawReader();alert().setTitle(stop.get()?"Preparation stopped":failure.isEmpty()?"Offline preparation finished":"Preparation interrupted").setMessage(available+" / "+(end-start)+" paragraphs available in this pass.\n"+used+" new requests attempted.\n"+remaining+" still missing or unchecked."+(failure.isEmpty()?"":"\n\n"+failure)+"\n\nSaved translations are kept. Run preparation again to continue.").setPositiveButton("Done",null).show();});});}

    // Phase 3: local study and portable data. No network calls during review.
    private static final int EXPORT_BACKUP=71,IMPORT_BACKUP=72,EXPORT_WORDS=73,IMPORT_WORDS=74;
    private String wordFilter="All",wordQuery="";private int wordLimit=60;private Runnable wordSearchPending;
    private boolean isLearned(JSONObject j){return prefs.getBoolean("learned:"+locale(j.optString("source")).toLanguageTag()+":"+j.optString("word"),false);}
    private ReviewSchedule.State reviewState(JSONObject j){return new ReviewSchedule.State(j.optInt("reviewInterval"),j.optInt("reviewCount"),j.optInt("reviewLapses"),j.optLong("reviewDue"));}
    private int dueCount(){int n=0;long now=System.currentTimeMillis();for(int i=0;i<vocab.length();i++){JSONObject j=vocab.optJSONObject(i);if(study.includes(j)&&ReviewSchedule.due(reviewState(j),now))n++;}return n;}
    private void saveReviews(){prefs.edit().putString("vocab",vocab.toString()).apply();}
    private void reviewSession(boolean practice){
        ArrayList<JSONObject> session=new ArrayList<>();long now=System.currentTimeMillis();
        int style=practice?practiceStyle():0;
        for(int index:matchingWords()){
            JSONObject entry=vocab.optJSONObject(index);
            if(pictureStyle(style)){
                for(String meaning:ResearchFile.senses(entry))if((usageFilter.isEmpty()||meaning.equals(usageSense(entry)))&&pictures().contains(pictureKey(entry,meaning))){
                    JSONObject copy=new JSONObject();
                    try{
                        for(Iterator<String> it=entry.keys();it.hasNext();){
                            String key=it.next();copy.put(key,entry.opt(key));
                        }
                        session.add(copy.put("preferredMeaning",meaning));
                    }catch(JSONException ignored){}
                }
            }else if(practice||ReviewSchedule.due(reviewState(entry),now))session.add(entry);
        }
        if(session.isEmpty()){showWords();return;}
        if(practice)Collections.shuffle(session);
        else{
            session.sort(Comparator.comparingLong(j->reviewState(j).due));
            if(session.size()>reviewLimit())session=new ArrayList<>(session.subList(0,reviewLimit()));
        }
        reviewCard(new Cards(study.id,session,practice,style),0);
    }
    private static final class Cards {
        final String pair;
        final ArrayList<JSONObject> items;
        final StudyPlan.Results results=new StudyPlan.Results();
        final boolean practice;
        final int style;
        int index;
        boolean revealed;
        Cards(String pair,ArrayList<JSONObject> items,boolean practice,int style){
            this.pair=pair;this.items=items;this.practice=practice;this.style=style;
        }
    }
    private Cards reviewing;
    @Override public Object onRetainNonConfigurationInstance(){
        return screen==6?(playing!=null?playing:reviewing):null;
    }
    private void restorePractice(){
        Object state=getLastNonConfigurationInstance();
        if(state instanceof Practice.Round round&&round.pair.equals(study.id))new Game(round).render();
        else if(state instanceof Cards cards&&cards.pair.equals(study.id))reviewCard(cards,cards.index);
        else showWords();
    }
    private JSONObject liveCard(JSONObject snapshot){
        JSONObject match=null;
        String id=snapshot.optString("researchId"),key=identity(snapshot);
        for(int i=0;i<vocab.length();i++){
            JSONObject current=vocab.optJSONObject(i);
            if(current==snapshot)return current;
            if(!study.includes(current)||!id.isEmpty()&&!id.equals(current.optString("researchId"))||
                !key.equals(identity(current))||!snapshot.optString("meaning").equals(current.optString("meaning")))continue;
            if(match!=null)return null;
            match=current;
        }
        return match;
    }
    private boolean pictureStyle(int style){return style==2||style==3;}
    private void reviewCard(Cards cards,int index){
        boolean same=reviewing==cards;
        int previous=cards.index;
        if(index!=previous)cards.revealed=false;
        cards.index=index;reviewing=cards;
        ArrayList<JSONObject> session=cards.items;
        boolean practice=cards.practice;
        base(6);
        if(index>=session.size()){
            LinearLayout end=scroll();topTitle(end,"Session complete","Flashcards",this::showWords);
            ArrayList<JSONObject> missed=cards.results.retry(session);
            resultSummary(end,index-missed.size(),index,missed.isEmpty()?"All recalled":"Recalled without difficulty");
            TextView detail=text(practice?"Free practice · Review dates unchanged":dueCount()+" due across your dictionary",14,muted,false);
            detail.setGravity(Gravity.CENTER);add(end,detail);gap(end,24);
            if(!missed.isEmpty())add(end,action("Practise missed cards · "+missed.size(),true,()->reviewCard(new Cards(study.id,missed,true,cards.style),0)));
            add(end,action("Repeat in free practice",missed.isEmpty(),()->reviewCard(new Cards(study.id,session,true,cards.style),0)));
            add(end,link("Back to Study",()->{cardsOpen=false;showWords();}));return;
        }
        JSONObject entry=session.get(index);
        ReviewSchedule.State before=reviewState(entry);
        String token=entry.optString("word"),source=entry.optString("source");
        LinearLayout header=horizontal();header.setPadding(d(8),d(4),d(20),d(4));
        header.addView(iconButton("back","End review",this::showWords));
        weight(header,text(practice?"Free practice":"Scheduled review",Design.SECTION,ink,true));
        header.addView(text((index+1)+" of "+session.size(),Design.LABEL,muted,false));
        add(body,header);
        ProgressBar progress=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        progress.setPadding(0,0,0,0);progress.setMax(session.size());progress.setProgress(index+1);
        progress.setProgressTintList(ColorStateList.valueOf(accent));progress.setProgressBackgroundTintList(ColorStateList.valueOf(line));
        body.addView(progress,new LinearLayout.LayoutParams(-1,d(3)));

        StudyViews.CardScroll viewport=new StudyViews.CardScroll(this);viewport.setFillViewport(true);
        body.addView(viewport,new LinearLayout.LayoutParams(-1,0,1));
        LinearLayout card=vertical();card.setGravity(Gravity.CENTER_VERTICAL);
        card.setPadding(d(24),d(16),d(24),d(16));viewport.addView(card);
        TextView stage=text(source+"   ·   "+ReviewSchedule.stage(before),Design.LABEL,muted,false);
        stage.setGravity(Gravity.CENTER);add(card,stage);gap(card,8);
        int style=cards.style;
        boolean hideWord=style==1||style==2||style==4;
        String primary=pictureStyle(style)||usageSense(entry).isEmpty()?preferred(entry):usageSense(entry),picture=pictureKey(entry,primary);
        if(pictureStyle(style))showPicture(card,picture,Math.max(116,Math.min(224,getResources().getConfiguration().screenHeightDp/4)));
        LinearLayout prompt=vertical();add(card,prompt);
        LinearLayout word=vertical();add(card,word);word.setVisibility(hideWord?View.GONE:View.VISIBLE);
        TextView head=text(token,32,ink,false);head.setTextLocale(locale(source));head.setGravity(Gravity.CENTER);
        head.setIncludeFontPadding(true);add(word,head);
        TextView reading=text("",17,accent,false);reading.setIncludeFontPadding(true);reading.setGravity(Gravity.CENTER);add(word,reading);
        Runnable paint=()->{
            String hint=ThaiReading.thai(token)?learnerSound(entry):"";
            if(hint.isEmpty())hint=LearnerReading.display(token,readingFor(token,source,entry));
            reading.setText(hint);reading.setVisibility(hint.isEmpty()?View.GONE:View.VISIBLE);
        };
        paint.run();readingBindings.add(()->{if(reading.isAttachedToWindow())paint.run();});
        LinearLayout audio=horizontal();audio.setGravity(Gravity.CENTER);
        audio.addView(iconButton("audio","Listen to word",()->speak(token,source)));add(style==4?card:word,audio);
        if(style==4)audio.post(()->{if(audio.isAttachedToWindow())speak(token,source);});

        LinearLayout answer=vertical();answer.setVisibility(View.GONE);add(card,answer);
        TextView meaning=equivalent(primary,ResearchFile.role(entry,primary),Design.WORD,qualifier(entry,primary));meaning.setGravity(Gravity.CENTER);
        meaning.setTextLocale(locale(entry.optString("target")));labelled(style==1?prompt:answer,meaning,entry,primary);
        if(!pictureStyle(style))showPicture(answer,picture,124);
        addDefinition(answer,entry,primary);
        String full=entry.optString("context");
        if(full.isEmpty())full=entry.optString("bookContext");
        if(!full.isEmpty()){
            gap(answer,18);divider(answer);gap(answer,14);
            TextView example=text("",isThai(source)?18:16,muted,false);
            example.setTextLocale(locale(source));example.setLineSpacing(d(4),1);example.setGravity(Gravity.CENTER);
            example.setText(markedContext(full,token,entry.optInt("contextOffset",-1)));add(answer,example);
        }
        LinearLayout extra=vertical();extra.setVisibility(View.GONE);
        ArrayList<String> other=new ArrayList<>(PersonalLexicon.meanings(entry.optString("meaning")));
        other.remove(primary);
        if(!full.isEmpty()&&full.length()>token.length()+72)add(extra,linguistic(full,Design.BODY,muted,entry,primary));
        for(String alternate:other){
            labelled(extra,equivalent(alternate,ResearchFile.role(entry,alternate),Design.BODY,qualifier(entry,alternate)),entry,alternate);addDefinition(extra,entry,alternate);
        }
        JSONObject detail=ResearchFile.detail(entry,primary);
        for(String key:new String[]{"family","distinction","antonyms"})relations(extra,key,detail.optString(key),entry,primary,false);
        for(int n=1;n<ResearchFile.SENSE.length;n++)if((n!=2||!UsageLabels.strip(detail.optString("usage"),null).isEmpty())&&!WordRelations.field(ResearchFile.SENSE[n])&&!ResearchFile.SENSE[n].equals("breakdown")&&!EntryText.researchValue(ResearchFile.SENSE[n],detail.optString(ResearchFile.SENSE[n])).isEmpty()&&
            !(!prefs.getBoolean(study.key("exampleRoman"),true)&&Arrays.asList("exampleReading","reading2","reading3").contains(ResearchFile.SENSE[n])))
            add(extra,linguistic(ResearchFile.LABELS[n]+" · "+GrammarUses.display(ResearchFile.SENSE[n],EntryText.researchValue(ResearchFile.SENSE[n],detail.optString(ResearchFile.SENSE[n]))),Design.BODY,ink,entry,primary));
        for(int n=2;n<ResearchFile.WORD.length;n++)if(!entry.optString(ResearchFile.WORD[n]).isEmpty())
            add(extra,text(study.wordLabels()[n]+" · "+entry.optString(ResearchFile.WORD[n]),Design.LABEL,muted,false));
        if(isThai(source))addThaiDetail(extra,token,entry);
        if(!entry.optString("notes").isEmpty())add(extra,text(entry.optString("notes"),Design.BODY,ink,false));
        String meta=entryMeta(entry);
        if(!meta.isEmpty())add(extra,text(meta,Design.LABEL,muted,false));
        TextView details=link("More details",()->{});
        details.setVisibility(View.GONE);add(card,details);add(card,extra);
        details.setOnClickListener(v->{
            boolean open=extra.getVisibility()==View.GONE;
            extra.setVisibility(open?View.VISIBLE:View.GONE);details.setText(open?"Less detail":"More details");
        });

        LinearLayout footer=vertical();footer.setPadding(d(20),d(10),d(20),d(16));add(body,footer);
        TextView reveal=action(hideWord?"Show word":"Show meaning",true,()->{});add(footer,reveal);
        LinearLayout grades=vertical();grades.setVisibility(View.GONE);add(footer,grades);
        String[] names={"Again","Hard","Good","Easy"};
        Configuration cfg=getResources().getConfiguration();
        int columns=cfg.screenWidthDp/cfg.fontScale<340?2:4;
        LinearLayout row=null;
        if(practice){
            LinearLayout controls=horizontal();add(grades,controls);
            Runnable again=()->{
                cards.results.mark(index,true);reviewCard(cards,index+1);
            };
            Runnable gotIt=()->{
                cards.results.mark(index,false);studyFeedback(grades,true);reviewCard(cards,index+1);
            };
            if(index>0)controls.addView(iconButton("back","Previous card",()->reviewCard(cards,index-1)));
            weight(controls,action("Again",false,again));space(controls,8);
            weight(controls,action("Got it",true,gotIt));
            TextView hint=text("Swipe left for Again, right for Got it",Design.CAPTION,muted,false);
            hint.setGravity(Gravity.CENTER);gap(grades,6);add(grades,hint);
            viewport.left=again;viewport.right=gotIt;
        }else for(int g=0;g<4;g++){
            if(g%columns==0){row=horizontal();add(grades,row);}
            else space(row,4);
            final int grade=g;
            int days=ReviewSchedule.rate(before,g,System.currentTimeMillis()).interval;
            String delay=g==0?"10 min":days==1?"1 day":days+" days";
            LinearLayout button=vertical();button.setMinimumHeight(d(60));button.setGravity(Gravity.CENTER);
            TextView name=text(names[g],Design.BODY,accent,true),time=text(delay,Design.CAPTION,muted,false);
            name.setGravity(Gravity.CENTER);time.setGravity(Gravity.CENTER);
            add(button,name);gap(button,3);add(button,time);weight(row,button);
            button.setContentDescription(names[g]+", review in "+delay);
            touch(button,paper,Design.RADIUS,()->{
                if(!button.isAttachedToWindow())return;
                try{
                    long now=System.currentTimeMillis();ReviewSchedule.State next=ReviewSchedule.rate(before,grade,now);
                    JSONObject current=liveCard(entry);
                    if(current==null){toast("This word changed. Reopen the review to see it.");showWords();return;}
                    current.put("reviewInterval",next.interval).put("reviewCount",next.reviews)
                        .put("reviewLapses",next.lapses).put("reviewDue",next.due).put("reviewLast",now);
                    cards.results.mark(index,grade<=ReviewSchedule.HARD);
                    if(grade>=ReviewSchedule.GOOD)studyFeedback(button,true);
                    saveReviews();reviewCard(cards,index+1);
                }catch(JSONException e){toast("Could not save review");}
            });
            if(g==1&&columns==2)gap(grades,4);
        }
        Runnable revealAnswer=()->{
            if(reviewing!=cards||cards.index!=index||reveal.getVisibility()!=View.VISIBLE)return;
            boolean animate=motion()&&!cards.revealed;
            cards.revealed=true;
            word.setVisibility(View.VISIBLE);reveal.setVisibility(View.GONE);answer.setVisibility(View.VISIBLE);grades.setVisibility(View.VISIBLE);
            if(extra.getChildCount()>0)details.setVisibility(View.VISIBLE);
            if(animate){
                card.setCameraDistance(d(1800));card.setRotationY(-12);card.setScaleX(.95f);
                card.animate().rotationY(0).scaleX(1).setDuration(220).setInterpolator(SharedMotion.EASE).start();
                enter(answer,6,false,160);
            }
            androidx.core.view.OneShotPreDrawListener.add(viewport,()->{
                viewport.scrollTo(0,hideWord?word.getTop():Math.max(0,answer.getTop()-viewport.getHeight()/3));
                meaning.announceForAccessibility(hideWord?token:primary);
            });
        };
        reveal.setOnClickListener(v->revealAnswer.run());
        Runnable left=viewport.left,right=viewport.right;
        viewport.left=()->{if(!cards.revealed)revealAnswer.run();else if(left!=null)left.run();};
        viewport.right=()->{if(!cards.revealed)revealAnswer.run();else if(right!=null)right.run();};
        if(cards.revealed)revealAnswer.run();
        else if(same)enter(card,previous>index?-14:14,true,165);
    }
    private final class VocabularyAdapter extends RecyclerView.Adapter<VocabularyAdapter.Holder>{
        private final View header;private final ArrayList<Integer> indices=new ArrayList<>();
        final Map<Integer,List<Integer>> groups=new HashMap<>();
        int scope;
        VocabularyAdapter(View header){this.header=header;}
        final class Holder extends RecyclerView.ViewHolder{final FrameLayout frame;Holder(FrameLayout frame){super(frame);this.frame=frame;}}
        @Override public int getItemCount(){return 1+Math.max(1,indices.size());}
        @Override public int getItemViewType(int position){return position==0?0:1;}
        @Override public Holder onCreateViewHolder(ViewGroup parent,int kind){FrameLayout frame=new FrameLayout(MainActivity.this);frame.setLayoutParams(new RecyclerView.LayoutParams(-1,-2));return new Holder(frame);}
        @Override public void onBindViewHolder(Holder holder,int position){holder.frame.removeAllViews();if(position==0){if(header.getParent() instanceof ViewGroup)((ViewGroup)header.getParent()).removeView(header);holder.frame.addView(header,new FrameLayout.LayoutParams(-1,-2));return;}if(indices.isEmpty()){
                LinearLayout empty=vertical();
                empty.setGravity(Gravity.CENTER_HORIZONTAL);
                gap(empty,24);
                empty.addView(dictionaryArt(),new LinearLayout.LayoutParams(d(96),d(84)));
                gap(empty,12);
                boolean first=dictionarySize()==0;
                empty.addView(sectionTitle(first?"Your personal dictionary":"No matching words"));
                gap(empty,6);
                TextView hint=text(first?"Tap the bookmark beside a meaning to keep it here.":"Try a different search or clear your filters.",Design.BODY,muted,false);
                hint.setGravity(Gravity.CENTER);add(empty,hint);
                empty.addView(link(first?"Look up a word":"Clear filters",()->{
                    if(first){dictionaryTab=0;lookupQuery="";}
                    else clearWordFilters();
                    showWords();
                }));
                holder.frame.addView(empty,new FrameLayout.LayoutParams(-1,-2));return;
            }int index=indices.get(position-1);JSONObject j=vocab.optJSONObject(index);if(j!=null)holder.frame.addView(vocabularyRow(index,j,groups.get(index),this),new FrameLayout.LayoutParams(-1,-2));}
        void replaceRows(List<Integer> values){int old=Math.max(1,indices.size());indices.clear();groups.clear();
            Map<String,Integer> heads=new HashMap<>();
            for(int index:values){
                String key=identity(vocab.optJSONObject(index));
                if(!heads.containsKey(key)){heads.put(key,index);indices.add(index);}
                groups.computeIfAbsent(heads.get(key),k->new ArrayList<>()).add(index);
            }
            int next=Math.max(1,indices.size());int shared=Math.min(old,next);notifyItemRangeChanged(1,shared);if(old>next)notifyItemRangeRemoved(1+next,old-next);else if(next>old)notifyItemRangeInserted(1+old,next-old);}
    }
    private CharSequence markedContext(String full,String token,int offset){
        String sample=VocabularyDetails.excerpt(full,token,offset);
        if(sample.isEmpty())sample=full.trim().isEmpty()?"Add a sentence":clip(full,100);
        SpannableString marked=new SpannableString(sample);
        if(!token.isEmpty())for(int at=sample.indexOf(token);at>=0;at=sample.indexOf(token,at+token.length())){
            marked.setSpan(new android.text.style.StyleSpan(Typeface.BOLD),at,at+token.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);

        }
        return marked;
    }
    private SpannableString emphasis(String value,String word,String meaning,String part){
        SpannableString result=new SpannableString(value);
        for(String term:new String[]{word,meaning})
            for(int[] r:EntryText.ranges(value,term,term.equals(word)?"":part))
                result.setSpan(new android.text.style.StyleSpan(Typeface.BOLD),r[0],r[1],Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        return result;
    }
    private TextView exampleReadingLine(String value,JSONObject entry){
        String sound=learnerSound(entry);
        SpannableString line=new SpannableString(value);
        for(int[] span:ReadingQuality.ranges(value,sound))
            line.setSpan(new android.text.style.StyleSpan(Typeface.BOLD),span[0],span[1],Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        TextView view=text("",Design.LABEL,muted,false);
        view.setText(line);view.setLineSpacing(d(2),1);return view;
    }
    private TextView linguistic(String value,int size,int color,JSONObject entry,String meaning){
        TextView line=text("",size,color,false);
        line.setText(emphasis(value,entry.optString("word"),meaning,ResearchFile.role(entry,meaning)));
        line.setLineSpacing(d(2),1);return line;
    }
    private String qualifier(JSONObject entry,String meaning){
        return EntryText.qualifier(ResearchFile.detail(entry,meaning).optString("qualifier"));
    }
    // Keep qualifiers out of identity, selection, sync and stored translations.
    private String glossLabel(JSONObject entry,String meaning){
        return EntryText.gloss(meaning,qualifier(entry,meaning));
    }
    private String[] glossChoices(JSONObject entry,List<String> senses){
        String[] labels=new String[senses.size()];
        for(int n=0;n<labels.length;n++)labels[n]=glossLabel(entry,senses.get(n));
        return labels;
    }
    private void linkedWord(LinearLayout parent,JSONObject entry,String compare){
        LinearLayout row=horizontal(),body=vertical();
        row.setPadding(0,d(10),0,d(10));row.setMinimumHeight(d(56));
        String word=entry.optString("word"),sound=learnerSound(entry);
        add(body,text(word,Design.WORD,ink,false));
        if(!sound.isEmpty())add(body,text(sound,Design.LABEL,muted,false));
        List<String> senses=GrammarUses.main(entry);
        String focus=preferred(entry);
        if(senses.contains(compare))focus=compare;
        else if(!senses.contains(focus)&&!senses.isEmpty())focus=senses.get(0);
        gap(body,4);add(body,equivalent(focus,ResearchFile.role(entry,focus),Design.BODY,qualifier(entry,focus)));
        weight(row,body);
        row.addView(iconButton("audio","Listen to "+word,()->speak(word,entry.optString("source"))));
        row.addView(new Glyph("next",muted),d(16),d(16));
        touch(row,Color.TRANSPARENT,Design.RADIUS,()->openSaved(entry));
        add(parent,row);
    }
    private TextView equivalent(String value,String part,int size){
        return equivalent(value,part,size,"");
    }
    private TextView equivalent(String value,String part,int size,String scope){
        String suffix=EntryText.suffix(scope);
        String marker=EntryText.marker(part);
        SpannableString line=new SpannableString(value+(marker.isEmpty()?"":"  "+marker)+suffix);
        line.setSpan(new android.text.style.StyleSpan(Typeface.BOLD),0,value.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        if(line.length()>value.length()){
            line.setSpan(new android.text.style.RelativeSizeSpan(size<=14?.90f:.81f),value.length(),line.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            line.setSpan(new android.text.style.ForegroundColorSpan(muted),value.length(),line.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        TextView view=text("",size,ink,false);view.setText(line);return view;
    }
    private void savedMeaning(LinearLayout parent,JSONObject entry,String meaning,String prefix,int size){
        savedMeaning(parent,entry,meaning,prefix,size,false);
    }
    private void savedMeaning(LinearLayout parent,JSONObject entry,String meaning,String prefix,int size,boolean inline){
        int split=meaning.indexOf(" — ");
        boolean hasNote=split>0&&split+3<meaning.length();
        String head=hasNote?meaning.substring(0,split):meaning;
        labelled(parent,equivalent(prefix+head,ResearchFile.role(entry,meaning),size,qualifier(entry,meaning)),entry,meaning,inline);
        String reading=ResearchFile.detail(entry,meaning).optString("senseReading");
        if(!reading.isEmpty()&&!reading.equals(entry.optString("pronunciation"))){
            gap(parent,3);
            add(parent,text(LearnerReading.display(entry.optString("word"),reading),Design.LABEL,muted,false));
        }
        if(hasNote){
            gap(parent,4);
            add(parent,linguistic(meaning.substring(split+3),14,muted,entry,meaning));
        }
    }
    private String learnerSound(JSONObject entry){
        String word=entry.optString("word");
        if(userThaiReading(word,entry)!=null)return thaiDisplay(word,entry);
        if(ReadingQuality.invalid(word,entry.optString("pronunciation"))){
            ThaiReading.Reading ref=thaiReference(word);
            return ref==null?thaiDisplay(word,entry):ref.roman;
        }
        return LearnerReading.display(word,entry.optString("pronunciation").trim());
    }
    private void entryToneFlow(LinearLayout form,JSONObject entry){
        String word=entry.optString("word"),lang=entry.optString("source");
        if(!isThai(lang)||word.isEmpty()){entryReading(form,entry);return;}
        ThaiReading.Reading custom=userThaiReading(word,entry);
        ThaiReading.Reading ref=custom!=null?custom:thaiReference(word);
        if(ref==null){entryReading(form,entry);return;}
        LinearLayout details=vertical();
        LinearLayout row=horizontal(),reading=vertical();
        reading.setTag("entry-reading");
        entryReading(reading,entry);weight(row,reading);
        TextView label=text("Tone flow",Design.LABEL,accent,false);
        row.addView(label);label.setPadding(d(8),0,d(4),0);
        Glyph sign=new Glyph("next",accent);sign.setRotation(90);row.addView(sign,d(15),d(15));
        row.setMinimumHeight(d(48));details.setVisibility(View.GONE);
        label.setContentDescription("Tone flow, collapsed");
        touch(row,Color.TRANSPARENT,Design.RADIUS,()->{
            boolean open=SharedMotion.closed(details);
            if(open&&details.getChildCount()==0){
                ToneFlow sample=new ToneFlow(word,Collections.singletonList(new int[]{0,word.length()}),w->ref);
                if(sample.words.isEmpty())return;
                ToneRibbon chart=new ToneRibbon(this,accent,muted,ink,i->speak(word,lang));
                chart.bind(sample);add(details,chart);
                StringJoiner names=new StringJoiner(" · ");
                for(int tone:sample.words.get(0).tones)names.add(tone<0?"":ToneFlow.NAMES[tone]);
                TextView tones=text(names.toString(),Design.LABEL,muted,false);
                tones.setGravity(Gravity.CENTER);add(details,tones);
            }
            SharedMotion.fold(details,sign,open);
            label.setContentDescription("Tone flow"+(open?", expanded":", collapsed"));
        });
        add(form,row);add(form,details);
    }
    private void entryReading(LinearLayout parent,JSONObject entry){
        String sound=learnerSound(entry);
        if(sound.isEmpty())sound=LearnerReading.display(entry.optString("word"),readingFor(entry.optString("word"),entry.optString("source"),entry));
        if(!sound.isEmpty()){gap(parent,3);add(parent,text(sound,Design.BODY,muted,false));}
    }
    private void entrySection(LinearLayout parent,String label,LinearLayout details){
        entrySection(parent,label,details,false);
    }
    private void entrySection(LinearLayout parent,String label,LinearLayout details,boolean expanded){
        entrySection(parent,label,details,expanded,"",null);
    }
    private void entrySection(LinearLayout parent,String label,LinearLayout details,boolean expanded,String photo,Runnable prepare){
        if(details.getChildCount()==0)return;
        details.setVisibility(expanded?View.VISIBLE:View.GONE);
        LinearLayout row=horizontal();row.setMinimumHeight(d(48));
        if(!photo.isEmpty()){
            row.setMinimumHeight(d(60));
            row.addView(thumbnail(photo),d(40),d(40));space(row,12);
        }
        weight(row,text(label,Design.BODY,ink,true));
        Glyph sign=new Glyph("next",muted);sign.setRotation(expanded?-90:90);row.addView(sign,d(18),d(18));
        row.setContentDescription(label+(expanded?", expanded":", collapsed"));
        if(expanded&&prepare!=null)prepare.run();
        touch(row,Color.TRANSPARENT,Design.RADIUS,()->{
            boolean open=SharedMotion.closed(details);
            if(open&&prepare!=null)prepare.run();
            SharedMotion.fold(details,sign,open);
            row.setContentDescription(label+(open?", expanded":", collapsed"));
        });
        gap(details,16);add(parent,row);add(parent,details);divider(parent);
    }
    private void entrySource(LinearLayout parent,String value){
        if(value.isEmpty())return;
        String host=ReviewFields.sourceHost(value);
        if(host.isEmpty()){gap(parent,4);add(parent,text("Source · "+value,Design.CAPTION,muted,false));return;}
        TextView url=link("Source · "+host,()->openUrl(value));
        url.setTextSize(Design.LABEL);url.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);url.setPadding(0,0,0,0);add(parent,url);
    }
    private void entryExample(LinearLayout parent,JSONObject entry,String meaning,int n){
        JSONObject detail=ResearchFile.detail(entry,meaning);
        String[] keys=ReviewFields.EXAMPLES[n];
        for(int k=0;k<3;k++){
            if(k==1&&!prefs.getBoolean(study.key("exampleRoman"),true))continue;
            String value=ReviewFields.exampleText(detail,keys,k);if(value.isEmpty())continue;
            gap(parent,k==0?14:4);
            add(parent,k==1?exampleReadingLine(value,entry):linguistic(value,k==0?Design.SECTION:Design.BODY,ink,entry,meaning));
        }
        entrySource(parent,detail.optString(keys[3]));
    }
    private void entryNote(LinearLayout parent,String label,String value,JSONObject entry,String meaning){
        if(value.isEmpty())return;
        noteHeading(parent,label);
        noteParts(parent,value,entry,meaning);
    }
    private void noteHeading(LinearLayout parent,String label){
        if(parent.getChildCount()>0){gap(parent,14);divider(parent);}
        gap(parent,12);add(parent,text(label,Design.LABEL,accent,true));
    }
    private void noteParts(LinearLayout parent,String value,JSONObject entry,String meaning){
        for(String part:NoteSections.split(value)){
            gap(parent,8);
            TextView bodyText=linguistic(part,Design.BODY,ink,entry,meaning);
            bodyText.setLineSpacing(d(2),1f);
            add(parent,bodyText);
        }
    }
    private void relations(LinearLayout parent,String key,String raw,JSONObject entry,String meaning,boolean save){
        if(raw.trim().isEmpty()||raw.trim().equals("-"))return;
        List<WordRelations> rows;
        try{rows=WordRelations.parse(key,raw);}
        catch(IOException old){
            if(!key.equals("family"))noteHeading(parent,key.equals("antonyms")?"Antonyms":"Similar words");
            for(String line:raw.split("\\s*\\|\\|\\s*|\\r?\\n|; +")){
                if(line.trim().isEmpty())continue;
                if(parent.getChildCount()>0){gap(parent,8);divider(parent);}
                noteParts(parent,line.replace("~"," · "),entry,meaning);
            }
            return;
        }
        String previous="";
        for(WordRelations r:rows){
            String label=r.role.equals("Negative")?"Negated form":r.role.equals("Opposite")?"Lexical opposite":
                r.role.equals("Synonym")?"Synonyms":r.role;
            if(!label.equals(previous))noteHeading(parent,label);
            else{divider(parent);gap(parent,6);}
            previous=label;
            LinearLayout row=horizontal(),title=vertical();
            add(title,text(r.word,Design.WORD,ink,false));
            add(title,text(LearnerReading.display(r.word,r.reading),Design.LABEL,muted,false));weight(row,title);
            String source=entry.optString("source"),target=entry.optString("target");
            row.addView(iconButton("audio","Listen to "+r.word,()->speak(r.word,source)));
            JSONObject saved=save?findPersonal(source,target,r.word):null;
            if(save){
                if(saved!=null){
                    touch(row,Color.TRANSPARENT,Design.RADIUS,()->openSaved(saved));
                    row.addView(new Glyph("next",muted),d(18),d(18));
                }
                else{
                    Book draft=new Book("","",source,target,new ArrayList<>(Collections.singletonList("")));
                    row.addView(iconButton("plus","Save "+r.word,()->{
                        JSONObject existing=findPersonal(source,target,r.word);
                        if(existing!=null){openSaved(existing);return;}
                        editEntry(draft,0,r.word,r.english,r.reading,"",key.equals("family")?r.role:"",null,()->{
                            row.removeViewAt(row.getChildCount()-1);
                            row.addView(iconButton("check","Open saved "+r.word,()->openSaved(findPersonal(source,target,r.word))));
                            if(dictionaryTab==1&&visibleWordRows!=null&&visibleWordCount!=null)wordRows(visibleWordRows,visibleWordCount);
                        });
                    }));
                }
            }
            add(parent,row);gap(parent,5);add(parent,equivalent(r.english,"",Design.SECTION,qualifier(saved,r.english)));
            gap(parent,4);add(parent,text(r.note,Design.BODY,muted,false));entrySource(parent,r.url);
        }
    }
    private void senseBody(LinearLayout parent,JSONObject entry,String meaning){
        JSONObject detail=ResearchFile.detail(entry,meaning);
        String literal=EntryText.literal(detail.optString("literalMeaning"));
        String subtitle=(literal.isEmpty()?"":"[lit. “"+literal+"”]");
        if(!subtitle.isEmpty()){gap(parent,3);add(parent,text(subtitle,Design.LABEL,muted,false));}
        addDefinition(parent,entry,meaning);entryExample(parent,entry,meaning,0);
    }
    private void ideaParts(LinearLayout parent,JSONObject entry,String meaning,String value){
        if(!IdeaComparison.valid(value))return;
        String[] parts=value.split("~");
        String[] labels={locale(entry.optString("source")).getDisplayLanguage(Locale.ENGLISH),
                locale(entry.optString("target")).getDisplayLanguage(Locale.ENGLISH),"What changes"};
        for(int i=0;i<parts.length;i++)entryNote(parent,labels[i],parts[i].trim(),entry,meaning);
    }
    // Only the heading is part of a newly opened entry. Build the selectable text once,
    // immediately before the disclosure measures its expanded height.
    private void deferredSection(LinearLayout parent,String label,Dialog[] dialog,java.util.function.Consumer<LinearLayout> populate){
        LinearLayout details=vertical(),content=vertical();add(details,content);
        entrySection(parent,label,details,false,"",()->{
            if(content.getChildCount()>0)return;
            populate.accept(content);
            selectableEntry(content,dialog);
        });
    }
    private void entrySections(LinearLayout parent,JSONObject entry,String meaning,boolean shared,Dialog[] dialog){
        JSONObject detail=ResearchFile.detail(entry,meaning);
        gap(parent,14);divider(parent);
        if(EntryExtras.usage(entry,detail,shared))
            deferredSection(parent,"Usage and examples",dialog,usage->entryUsage(usage,entry,meaning,shared,detail));
        String comparison=detail.optString("breakdown");
        if(IdeaComparison.valid(comparison))
            deferredSection(parent,IdeaComparison.TITLE,dialog,body->ideaParts(body,entry,meaning,comparison));
        if(EntryExtras.present(detail,"family"))
            deferredSection(parent,"Word forms and family",dialog,body->relations(body,"family",detail.optString("family"),entry,meaning,true));
        if(EntryExtras.present(detail,"distinction")||EntryExtras.present(detail,"antonyms"))
            deferredSection(parent,"Synonyms and antonyms",dialog,body->{
                relations(body,"distinction",detail.optString("distinction"),entry,meaning,true);
                relations(body,"antonyms",detail.optString("antonyms"),entry,meaning,true);
            });
        if(shared||detail.has("references")||detail.has("originSource")||EntryExtras.present(detail,"researchNotes")||EntryExtras.present(detail,"equivalence")||!meaningCredit(entry,meaning).isEmpty())
            deferredSection(parent,"Research and sources",dialog,research->entryResearch(research,entry,meaning,shared,detail));
    }
    private void entryUsage(LinearLayout usage,JSONObject entry,String meaning,boolean shared,JSONObject detail){
        entryNote(usage,"Distinction",detail.optString("usageDistinction"),entry,meaning);
        boolean firstLink=true;
        for(String related:detail.optString("relatedEntries").split("[|]",25)){
            if(related.trim().isEmpty())continue;
            JSONObject other=findPersonal(entry.optString("source"),entry.optString("target"),related.trim());
            if(other==null||other==entry)continue;
            if(firstLink){noteHeading(usage,"Compare with");firstLink=false;}
            linkedWord(usage,other,meaning);
        }
        for(String key:new String[]{"usage","grammar"}){
            String label=ResearchFile.LABELS[Arrays.asList(ResearchFile.SENSE).indexOf(key)];
            entryNote(usage,label,GrammarUses.display(key,detail.optString(key)),entry,meaning);
        }
        for(int n=1;n<=2;n++){
            if(!detail.optString(ReviewFields.EXAMPLES[n][0]).isEmpty())noteHeading(usage,"Example "+(n+1));
            entryExample(usage,entry,meaning,n);
        }
        if(shared){
            savedContext(usage,entry);
            JSONArray extra=entry.optJSONArray("additionalContexts");
            if(extra!=null)for(int i=0;i<extra.length();i++){
                gap(usage,8);add(usage,linguistic(extra.optString(i),Design.BODY,muted,entry,meaning));
            }
        }
        if(usage.getChildCount()==0)add(usage,text("No linked words in this dictionary.",Design.LABEL,muted,false));
    }
    private void entryResearch(LinearLayout research,JSONObject entry,String meaning,boolean shared,JSONObject detail){
        entryNote(research,"Research notes",detail.optString("researchNotes"),entry,meaning);
        String label=ResearchFile.LABELS[Arrays.asList(ResearchFile.SENSE).indexOf("equivalence")];
        entryNote(research,label,detail.optString("equivalence"),entry,meaning);
        for(int k=2;k<ResearchFile.WORD.length;k++){
            String field=ResearchFile.WORD[k],value=entry.optString(field);
            if(k>=6){
                if(shared||detail.has(field)){
                    String citations=detail.optString(field,value);
                    for(String line:citations.split("\n",21))entrySource(research,line.trim());
                }
            }else if(shared)entryNote(research,study.wordLabels()[k],value,entry,meaning);
        }
        if(shared){
            if(isThai(entry.optString("source"))){
                String original=entry.optString("pronunciation").trim();
                if(!ReadingQuality.invalid(entry.optString("word"),original)&&!original.isEmpty()&&!original.equals(learnerSound(entry)))
                    entryNote(research,"Original transcription",original,entry,meaning);
                addThaiDetail(research,entry.optString("word"),entry);
            }
            entryNote(research,"Entry information",entryMeta(entry),entry,meaning);
            entryNote(research,"Collections",String.join(" · ",memberships(entry)),entry,meaning);
            add(research,link("Entry history",()->showMeaningHistory(entry)));
        }
        entrySource(research,meaningCredit(entry,meaning));
    }
    private final ExecutorService pictureIo=Executors.newFixedThreadPool(3);
    private String pictureTarget="",cameraName="",newPicture="";
    private SharedPreferences pictures(){return getSharedPreferences("pictures",MODE_PRIVATE);}
    private String pictureKey(JSONObject entry,String sense){
        return PictureStore.key(entry.optString("researchId"),entry.optString("word"),sense);
    }
    private void choosePictureSense(JSONObject entry){
        List<String> senses=ResearchFile.senses(entry);
        if(senses.size()==1)pictureMenu(entry,senses.get(0));
        else sheetMenu("Choose a meaning",glossChoices(entry,senses),i->pictureMenu(entry,senses.get(i)));
    }
    private void pictureMenu(JSONObject entry,String sense){
        if(entry.optString("researchId").isEmpty()&&!ensureResearchIds())return;
        String key=pictureKey(entry,sense);
        ToolMenu menu=new ToolMenu("Visual reference");
        menu.group(sense);
        menu.item("search","Find on Google Images",true,()->pickGoogleImage(entry,sense));
        menu.item("search","Find on Wikimedia Commons",true,()->findPicture(key,entry.optString("word"),entry.optString("source")));
        menu.item("image","Choose from device",true,()->pickPicture(key,false));
        menu.item("camera","Take a photo",true,()->pickPicture(key,true));
        menu.item("clipboard-paste","Paste picture",false,()->pastePicture(key));
        if(pictures().contains(key)){
            boolean expand=prefs.getBoolean("expandPictures",false);
            menu.group("Saved pictures");
            menu.item("book-open","View pictures",true,()->{newPicture=key;openSaved(entry);});
            menu.item("image",expand?"Collapse pictures by default":"Show pictures by default",false,()->{
                prefs.edit().putBoolean("expandPictures",!expand).apply();openSaved(entry);
            });
        }
        menu.show();
    }
    @Override protected void onNewIntent(Intent intent){
        super.onNewIntent(intent);
        openUpdateNotice(intent);
        receivePicture(intent);
    }
    private void receivePicture(Intent intent){
        if(!Intent.ACTION_SEND.equals(intent.getAction()))return;
        if(intent==getIntent())setIntent(new Intent(this,MainActivity.class));
        if(googleSheet==null||!alivePicture(googleSheet)||screen!=2){
            toast("Open Google Images from a saved word first");return;
        }
        android.net.Uri uri=intent.getData();
        if(!PictureShareActivity.allowed(this,uri)){toast("Share the image itself or choose a downloaded picture");return;}
        loadPicture(googleSense,uri,null,googleSheet);
    }
    private static final String COVER_KEY="jacket:";
    private Book coverBook(String key){
        for(Book book:books)if(key.equals(COVER_KEY+book.id))return book;
        return null;
    }
    private boolean coverDraft(String key){
        return screen==4&&draft!=null&&key.equals(draft.coverKey);
    }
    private void chooseCover(Book book){
        boolean creating=book==null;
        if(creating&&draft==null)return;
        String key=creating?draft.coverKey:COVER_KEY+book.id;
        String title=creating?draft.displayTitle():book.title,author=creating?draft.author:book.author;
        String source=creating?draft.source:book.source,name=creating?draft.cover:book.cover;
        ToolMenu menu=new ToolMenu("Book cover");
        menu.group("Find a picture");
        menu.item("search","Google Images",true,()->{
            LinearLayout form=studioForm();
            EditText query=studioField(form,"Search words",CoverLayout.terms(title,author),false);
            add(form,text("Only these search words will be sent to Google.",Design.LABEL,muted,false));
            formSheet("Find a cover",form,"Search",dialog->{
                try{
                    String address=ImageSearch.google(query.getText().toString());
                    dialog.dismiss();
                    googlePicker(key,address,()->openUrl(address));
                }catch(IllegalArgumentException invalid){query.setError("Enter 1 to 180 characters");}
            });
        });
        menu.item("search","Wikimedia Commons",true,()->findPicture(key,title,source));
        menu.group("Your pictures");
        menu.item("image","Choose from device",true,()->pickPicture(key,false));
        menu.item("camera","Take a photo",true,()->pickPicture(key,true));
        menu.item("clipboard-paste","Paste picture",false,()->pastePicture(key));
        String original=creating?"":prefs.getString("firstCover:"+book.id,"");
        if(!name.isEmpty()||!original.isEmpty()){
            menu.group("Current cover");
            String url=prefs.getString("coverSource:"+name,"");
            if(!url.isEmpty()&&!ReviewFields.sourceHost(url).isEmpty())
                menu.item("info","Image source",true,()->openUrl(url));
            String reset=original.isEmpty()||name.equals(original)?"Use illustrated cover":"Restore original cover";
            menu.item("rotate-ccw",reset,true,()->confirmSheet(reset+"?",
                "Your book and reading position will stay the same.","Restore",()->
                saveCover(key,null,false,name.equals(original)?"":original,"")));
        }
        menu.show();
    }
    private void previewCover(String key,Bitmap image,String source,String credit,Dialog... origin){
        Book book=coverBook(key);
        if(book==null&&!coverDraft(key))return;
        LinearLayout form=studioForm(),frame=horizontal();
        frame.setGravity(Gravity.CENTER);gap(form,8);
        ImageView view=new ImageView(this);
        view.setBackgroundColor(0xff22262d);view.setImageBitmap(image);
        view.setContentDescription("Book cover preview");
        frame.addView(view,d(154),d(220));add(form,frame);gap(form,12);
        LinearLayout controls=tabStrip();
        TextView fit=link("Fit",()->{}),fill=link("Fill",()->{});
        weight(controls,fit);weight(controls,fill);add(form,controls);divider(form);
        TextView hint=text("",Design.LABEL,muted,false);gap(form,10);add(form,hint);
        boolean[] crop={false};
        java.util.function.Consumer<Boolean> display=value->{
            crop[0]=value;styleTab(fit,!value);styleTab(fill,value);
            view.setScaleType(value?ImageView.ScaleType.CENTER_CROP:ImageView.ScaleType.FIT_CENTER);
            hint.setText(value?"Fill the cover and trim the edges.":"Keep the whole picture in view.");
        };
        fit.setOnClickListener(v->display.accept(false));fill.setOnClickListener(v->display.accept(true));
        display.accept(false);
        gap(form,6);
        int w=image.getWidth(),h=image.getHeight();
        add(form,text(w+" × "+h+" px"+(Math.min(w,h)<320?"  ·  Small image":""),Design.CAPTION,muted,false));
        if(!credit.isEmpty()){gap(form,6);add(form,text(credit,Design.CAPTION,muted,false));entrySource(form,source);}
        formSheet("Preview cover",form,"Use cover",dialog->{
            dialog.dismiss();
            for(Dialog parent:origin)if(parent!=null)parent.dismiss();
            saveCover(key,image,crop[0],"",source);
        });
    }
    private void saveCover(String key,Bitmap image,boolean fill,String restore,String source){
        Book book=coverBook(key);
        if(book==null&&!coverDraft(key))return;
        String previous=book==null?draft.cover:book.cover;
        String name=image==null?restore:"cover-"+UUID.randomUUID()+".jpg";
        if(!name.isEmpty()&&!name.matches("cover-[0-9a-fA-F-]{36}[.]jpg"))return;
        if(book!=null&&!book.id.matches("[a-fA-F0-9-]{36}")){
            toast("This book cannot be edited");return;
        }
        ProgressDialog progress=new ProgressDialog(this,R.style.LinguaDialogDark);
        progress.setMessage("Saving cover…");progress.setCancelable(false);progress.show();
        pictureIo.execute(()->{
            File file=new File(getFilesDir(),name);
            try{
                if(image!=null){
                    CoverLayout c=new CoverLayout(image.getWidth(),image.getHeight(),fill);
                    Bitmap jpeg=Bitmap.createBitmap(c.width,c.height,Bitmap.Config.ARGB_8888);
                    Canvas canvas=new Canvas(jpeg);canvas.drawColor(0xff22262d);
                    canvas.drawBitmap(image,null,new RectF(c.left,c.top,c.right,c.bottom),new Paint(Paint.FILTER_BITMAP_FLAG));
                    try(FileOutputStream out=new FileOutputStream(file)){
                        if(!jpeg.compress(Bitmap.CompressFormat.JPEG,92,out))throw new IOException();
                        coverArt.put(name,sampleJacket(jpeg));
                    }finally{jpeg.recycle();}
                }else if(!name.isEmpty()&&!file.isFile())throw new IOException();
                if(book!=null)saveBook(book,name);
                if(book!=null&&!name.isEmpty()){
                    Bitmap preview=smallCover(name,true);
                    if(preview!=null)cacheJacket(name,preview,true);
                }
                runOnUiThread(()->{
                    if(!alivePicture(progress)||(book==null&&!coverDraft(key))){
                        if(image!=null&&book==null)file.delete();
                        return;
                    }
                    progress.dismiss();
                    if(book==null){
                        draft.cover=name;
                    }else{
                        book.cover=name;
                    }
                    if(source.startsWith("https://commons.wikimedia.org/")&&source.length()<=2048)
                        prefs.edit().putString("coverSource:"+name,source).apply();
                    if(book!=null&&!prefs.contains("firstCover:"+book.id))
                        prefs.edit().putString("firstCover:"+book.id,previous).apply();
                    if(!previous.isEmpty()&&!name.equals(previous)&&previous.matches("cover-[0-9a-fA-F-]{36}[.]jpg")
                            &&(book==null||!previous.equals(prefs.getString("firstCover:"+book.id,"")))){
                        boolean used=false;
                        for(Book b:books)if(previous.equals(b.cover)||previous.equals(prefs.getString("firstCover:"+b.id,"")))used=true;
                        if(!used){new File(getFilesDir(),previous).delete();prefs.edit().remove("coverSource:"+previous).remove("jacketHue:"+previous).apply();}
                    }
                    if(book==null)changedBook();else if(screen==0)replaceJacket(book);else if(screen==1&&current==book&&matchEnabled())refreshLiveReader();
                    acknowledge("Cover updated");
                });
            }catch(Exception error){
                if(image!=null)file.delete();
                runOnUiThread(()->{if(alivePicture(progress)){progress.dismiss();toast("Could not save cover");}});
            }
        });
    }
    private void pickGoogleImage(JSONObject entry,String sense){
        String word=entry.optString("word"),key=pictureKey(entry,sense);
        String address;
        try{address=ImageSearch.google(word);}catch(IllegalArgumentException e){googlePictures(entry,sense,null);return;}
        googlePicker(key,address,()->googlePictures(entry,sense,null));
    }
    private void googlePicker(String key,String address,Runnable browser){
        Dialog dialog=new Dialog(this);dialog.requestWindowFeature(Window.FEATURE_NO_TITLE);
        LinearLayout shell=vertical(),bar=horizontal();shell.setBackgroundColor(paper);
        bar.setPadding(d(8),0,d(8),0);
        TextView status=text("Tap a picture to preview it",Design.LABEL,muted,false);
        status.setPadding(d(20),0,d(20),d(10));status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        ImagePickerWeb web;
        try{
            web=new ImagePickerWeb(this,pictureIo,status::setText,(bitmap,url)->{
                if(alivePicture(dialog))previewPicture(key,bitmap,url,url.isEmpty()?"":"Google Images",dialog);
            });
        }catch(RuntimeException unavailable){browser.run();return;}
        bar.addView(iconButton("back","Back",()->{if(web.canGoBack())web.goBack();else dialog.dismiss();}));
        weight(bar,text("Google Images",Design.SECTION,ink,true));
        bar.addView(iconButton("rotate-ccw","Retry search",()->web.start(address)));
        bar.addView(link("Browser",()->{dialog.dismiss();browser.run();}));
        bar.addView(iconButton("close","Close",dialog::dismiss));
        add(shell,bar);add(shell,status);divider(shell);
        shell.addView(web,new LinearLayout.LayoutParams(-1,0,1));
        dialog.setContentView(shell);
        dialog.setOnKeyListener((dlg,code,event)->{
            if(code!=KeyEvent.KEYCODE_BACK||!web.canGoBack())return false;
            if(event.getAction()==KeyEvent.ACTION_UP)web.goBack();
            return true;
        });
        dialog.setOnDismissListener(dlg->web.closePicker());
        showSheet(dialog,-1,false);web.start(address);
    }
    private Dialog googleSheet;
    private String googleSense="";
    private EditText googleTerms;
    private void restoreImageSearch(Bundle state){
        String key=state.getString("googleSense","");
        if(key.isEmpty()||screen!=2)return;
        for(int i=0;i<vocab.length();i++){
            JSONObject entry=vocab.optJSONObject(i);if(entry==null)continue;
            for(String sense:ResearchFile.senses(entry))if(key.equals(pictureKey(entry,sense))){
                googlePictures(entry,sense,state.getString("googleTerms"));return;
            }
        }
    }
    private void googlePictures(JSONObject entry,String sense,String restored){
        String key=pictureKey(entry,sense);
        LinearLayout form=studioForm();
        String word=entry.optString("word");
        add(form,text(word,Design.WORD,ink,false));gap(form,3);
        add(form,text(sense,Design.BODY,muted,false));gap(form,16);divider(form);gap(form,14);
        EditText terms=studioField(form,"Search words",restored==null?word:restored,false);
        terms.setTextLocale(locale(entry.optString("source")));
        add(form,text("Hold a picture, tap Share image and choose SerenReader. You can preview it before saving.",Design.BODY,muted,false));
        gap(form,12);
        Runnable browseImages=()->{
            try{
                Intent browse=new Intent(Intent.ACTION_VIEW,android.net.Uri.parse(ImageSearch.google(terms.getText().toString())));
                // A null session requests a Custom Tab without binding a browser service.
                Bundle tab=new Bundle();
                tab.putBinder("android.support.customtabs.extra.SESSION",null);
                tab.putInt("android.support.customtabs.extra.TOOLBAR_COLOR",paper);
                browse.putExtras(tab);
                startActivity(browse);
            }catch(IllegalArgumentException e){terms.setError("Enter up to 180 characters");}
            catch(ActivityNotFoundException e){toast("No browser available");}
        };
        add(form,link("Choose a downloaded picture",()->{googleSheet.dismiss();pickPicture(key,false);}));
        googleTerms=terms;googleSense=key;
        add(form,link("Paste copied picture",()->pastePicture(key,googleSheet)));
        googleSheet=formSheet("Google Images",form,"Open Google Images",dialog->browseImages.run());
        googleSheet.setOnDismissListener(dialog->{
            if(googleSheet==dialog){googleSheet=null;googleTerms=null;googleSense="";}
        });
    }
    private void pastePicture(String key,Dialog... origin){
        ClipData clip=((android.content.ClipboardManager)getSystemService(CLIPBOARD_SERVICE)).getPrimaryClip();
        android.net.Uri uri=clip==null||clip.getItemCount()==0?null:clip.getItemAt(0).getUri();
        if(uri==null){toast("Choose Copy image, not Copy link");return;}
        loadPicture(key,uri,null,origin);
    }
    private void discardPicture(String name){
        if(!name.isEmpty()&&!pictureIo.isShutdown())pictureIo.execute(()->{try{PictureStore.file(this,name).delete();}catch(IOException ignored){}});
    }
    private void pickPicture(String key,boolean camera){
        pictureTarget=key;
        try{
            if(!camera){
                startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("image/*"),601);
                return;
            }
            File dir=new File(getCacheDir(),"capture");dir.mkdirs();
            File file=File.createTempFile("photo",".jpg",dir);cameraName=file.getName();
            android.net.Uri uri=androidx.core.content.FileProvider.getUriForFile(this,getPackageName()+".capture",file);
            Intent take=new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE).putExtra(android.provider.MediaStore.EXTRA_OUTPUT,uri);
            take.setClipData(ClipData.newRawUri("Picture",uri));
            take.addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION|Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(take,602);
        }catch(Exception e){pictureResult(camera,RESULT_CANCELED,null);toast("No app available for this action");}
    }
    private void pictureResult(boolean camera,int result,Intent data){
        File file=camera&&cameraName.matches("photo[0-9-]+[.]jpg")?new File(new File(getCacheDir(),"capture"),cameraName):null;
        if(file!=null)revokeUriPermission(androidx.core.content.FileProvider.getUriForFile(this,getPackageName()+".capture",file),Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        String key=pictureTarget;pictureTarget="";cameraName="";
        if(result==RESULT_OK&&!key.isEmpty())loadPicture(key,data==null?null:data.getData(),file);
        else if(file!=null)file.delete();
    }
    private void loadPicture(String key,android.net.Uri uri,File camera,Dialog... origin){
        if(camera==null&&(uri==null||!"content".equals(uri.getScheme())||uri.getAuthority()==null||uri.getAuthority().startsWith(getPackageName()))){
            toast("Choose or copy an image first");return;
        }
        LinearLayout form=studioForm();add(form,text("Opening picture…",Design.BODY,muted,false));
        Dialog loading=formSheet(key.startsWith(COVER_KEY)?"Book cover":"Visual reference",form,"Cancel",Dialog::dismiss);
        pictureIo.execute(()->{
            try{
                Bitmap bitmap=camera!=null?PictureStore.decode(PictureStore.read(new FileInputStream(camera),16000000),1200)
                    :PictureStore.fromUri(this,uri);
                runOnUiThread(()->{if(alivePicture(loading)){loading.dismiss();previewPicture(key,bitmap,"","",origin);}});
            }catch(Exception e){runOnUiThread(()->{if(alivePicture(loading)){loading.dismiss();toast(e instanceof FileNotFoundException?"Picture expired. Try Share image or choose a download.":
                    e instanceof SecurityException?"No access to the image. Choose a downloaded picture.":"Couldn’t open image. Try another under 16 MB.");}});}
            finally{if(camera!=null)camera.delete();}
        });
    }
    private boolean alivePicture(Dialog dialog){return !isFinishing()&&!isDestroyed()&&dialog.isShowing();}
    private void findPicture(String key,String word,String source){
        LinearLayout form=studioForm(),results=vertical();
        EditText query=studioField(form,"Search Wikimedia Commons",word,false);
        query.setTextLocale(locale(source));
        add(form,text("Only the search words are sent when you tap Search.",Design.LABEL,muted,false));gap(form,12);add(form,results);
        int[] search={0};
        formSheet("Find a picture",form,"Search",dialog->{
            String words=query.getText().toString().trim();
            if(words.isEmpty()||words.length()>120){query.setError("Enter a short search");return;}
            int ticket=++search[0];results.removeAllViews();
            ((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(query.getWindowToken(),0);
            add(results,text("Finding pictures…",Design.BODY,muted,false));
            pictureIo.execute(()->{
                try{
                    List<PictureStore.Photo> hits=PictureStore.search(words);
                    runOnUiThread(()->{
                        if(!alivePicture(dialog)||ticket!=search[0])return;
                        results.removeAllViews();
                        if(hits.isEmpty())add(results,text("No photographs found. Try different words.",Design.BODY,muted,false));
                        else{
                            add(results,text(hits.size()==1?"One picture found. Try another search for more.":"Choose a picture  ·  "+hits.size(),Design.LABEL,muted,true));
                            gap(results,8);
                        }
                        LinearLayout row=null;
                        for(int i=0;i<hits.size();i++){
                            if(i%2==0){row=horizontal();add(results,row);gap(results,6);}else space(row,6);
                            PictureStore.Photo hit=hits.get(i);
                            ImageView tile=new ImageView(this);tile.setBackgroundColor(line);tile.setContentDescription(hit.title);
                            tile.setScaleType(ImageView.ScaleType.CENTER_CROP);row.addView(tile,new LinearLayout.LayoutParams(0,d(112),1));
                            pictureIo.execute(()->{
                                try{
                                    Bitmap image=PictureStore.thumbnail(hit);
                                    runOnUiThread(()->{
                                        if(!alivePicture(dialog)||ticket!=search[0])return;
                                        tile.setImageBitmap(image);
                                        tile.setOnClickListener(v->previewPicture(key,image,hit.source,hit.credit,dialog));
                                    });
                                }catch(Exception e){runOnUiThread(()->{if(alivePicture(dialog))tile.setImageResource(android.R.drawable.ic_dialog_alert);});}
                            });
                        }
                    });
                }catch(Exception ex){runOnUiThread(()->{
                    if(!alivePicture(dialog)||ticket!=search[0])return;
                    results.removeAllViews();add(results,text("Couldn’t reach Commons. Try again or choose a picture from your device.",Design.BODY,muted,false));
                });}
            });
        });
    }
    private void previewPicture(String key,Bitmap image,String source,String credit,Dialog... origin){
        if(key.startsWith(COVER_KEY)){previewCover(key,image,source,credit,origin);return;}
        LinearLayout form=studioForm();ImageView view=new ImageView(this);view.setImageBitmap(image);
        form.addView(view,-1,d(216));gap(form,12);
        CheckBox crop=new CheckBox(this);crop.setText("Crop to a square");crop.setTextColor(ink);crop.setMinHeight(d(48));add(form,crop);
        int w=image.getWidth(),h=image.getHeight(),s=Math.min(w,h);
        Bitmap square=Bitmap.createBitmap(image,(w-s)/2,(h-s)/2,s,s);
        TextView size=text("",Design.LABEL,muted,false);
        add(form,size);gap(form,8);
        java.util.function.Consumer<Bitmap> display=selected->{
            view.setImageBitmap(selected);
            int width=selected.getWidth(),height=selected.getHeight();
            size.setText(width+" × "+height+" px"+(Math.max(width,height)<480?"  ·  Small image":""));
        };
        display.accept(image);
        crop.setOnCheckedChangeListener((button,on)->display.accept(on?square:image));
        if(!credit.isEmpty()){add(form,text(credit,Design.LABEL,muted,false));entrySource(form,source);}
        add(form,text("Saved on this device only. Pictures are excluded from exports and backups.",Design.LABEL,muted,false));
        boolean[] saving={false};
        formSheet("Visual reference",form,"Save picture",dialog->{
            if(saving[0])return;
            saving[0]=true;boolean cropped=crop.isChecked();
            pictureIo.execute(()->{
                try{
                    String name=PictureStore.save(this,cropped?square:image);
                    runOnUiThread(()->{
                        if(alivePicture(dialog)){
                            for(int i=0;i<vocab.length();i++){
                                JSONObject j=vocab.optJSONObject(i);if(j==null)continue;
                                for(String meaning:ResearchFile.senses(j))if(key.equals(pictureKey(j,meaning))){
                                    List<String> album=album(key).names;
                                    SharedPreferences.Editor edit=pictures().edit();
                                    if(!album.isEmpty()&&!pictures().contains(key+"album")){
                                        String old=album.get(0);
                                        edit.putString(old+"credit",pictures().getString(key+"credit",""))
                                            .putString(old+"source",pictures().getString(key+"source",""))
                                            .remove(key+"credit").remove(key+"source");
                                    }
                                    album.add(name);
                                    edit.putString(key+"album",String.join(",",album))
                                        .putString(name+"source",source)
                                        .putString(name+"credit",credit+(cropped&&!credit.isEmpty()?" · Cropped":""));
                                    if(album.size()==1)edit.putString(key,name);
                                    edit.apply();refreshPictures();previewName=name;
                                    dialog.dismiss();for(Dialog parent:origin)parent.dismiss();
                                    newPicture=key;openSaved(j);return;
                                }
                            }
                            dialog.dismiss();toast("This meaning has changed");
                        }
                        if(!isDestroyed())discardPicture(name);
                    });
                }catch(IOException ex){runOnUiThread(()->{saving[0]=false;if(alivePicture(dialog))toast("Couldn’t save picture");});}
            });
        });
    }
    private final android.util.LruCache<String,Bitmap> wordPhotos=bitmapCache(1024);
    private ImageView thumbnail(String name){
        ImageView image=new ImageView(this);
        image.setContentDescription("Visual reference");
        image.setBackground(shape(line,Design.RADIUS));
        image.setClipToOutline(true);
        image.setScaleType(ImageView.ScaleType.CENTER_CROP);
        Bitmap cached=wordPhotos.get(name);
        if(cached!=null)image.setImageBitmap(cached);
        else image.post(()->{
            if(!image.isAttachedToWindow()||pictureIo.isShutdown())return;
            pictureIo.execute(()->{
                try{
                    Bitmap small=PictureStore.local(this,name,256);
                    wordPhotos.put(name,small);
                    runOnUiThread(()->{if(!isDestroyed())image.setImageBitmap(small);});
                }catch(IOException|RuntimeException missing){
                    runOnUiThread(()->image.setImageResource(R.drawable.lucide_image));
                }
            });
        });
        return image;
    }
    private void illustratedRow(LinearLayout item,LinearLayout copy,String photo,String word){
        LinearLayout row=horizontal();
        row.setGravity(Gravity.TOP);
        add(item,row);weight(row,copy);
        ImageView thumb=thumbnail(photo);
        thumb.setBackground(shape(line,8));
        GradientDrawable edge=shape(Color.TRANSPARENT,8);edge.setStroke(1,0x38ffffff);
        thumb.setForeground(edge);
        LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(d(64),d(64));
        size.topMargin=d(6);size.setMarginStart(d(10));row.addView(thumb,size);
        LinearLayout preview=vertical();preview.setVisibility(View.GONE);add(item,preview);
        String expand="Show picture for "+word,collapse="Hide picture for "+word;
        thumb.setContentDescription(expand);
        thumb.setOnClickListener(v->{
            boolean open=SharedMotion.closed(preview);
            thumb.setContentDescription(open?collapse:expand);
            if(open&&preview.getChildCount()==0){
                gap(preview,12);
                ImageView photoView=new ImageView(this);
                if(thumb.getDrawable() instanceof BitmapDrawable small)photoView.setImageBitmap(small.getBitmap());
                photoView.setScaleType(ImageView.ScaleType.FIT_CENTER);
                photoView.setContentDescription(collapse);
                photoView.setOnClickListener(t->thumb.performClick());
                preview.addView(photoView,-1,d(210));
                pictureIo.execute(()->{
                    try{
                        Bitmap image=PictureStore.local(this,photo,1024);
                        runOnUiThread(()->{if(photoView.isAttachedToWindow())photoView.setImageBitmap(image);});
                    }catch(IOException|RuntimeException missing){
                        runOnUiThread(()->{if(photoView.isShown())toast("Picture unavailable");});
                    }
                });
            }
            SharedMotion.fold(preview,null,open);
            preview.postDelayed(()->{
                if(!preview.isAttachedToWindow()||SharedMotion.folding(preview))return;
                if(SharedMotion.closed(preview))preview.removeAllViews();
                else if(open)preview.requestRectangleOnScreen(new android.graphics.Rect(0,0,preview.getWidth(),preview.getHeight()),false);
            },SharedMotion.CHANGE+24);
        });
    }
    private int photoVersion;
    private void refreshPictures(){
        photoVersion++;
        if(screen==2&&dictionaryTab==1&&visibleWordRows!=null){
            VocabularyAdapter rows=visibleWordRows;
            rows.notifyItemRangeChanged(1,rows.indices.size());
        }
    }
    private void showPicture(LinearLayout parent,String key,int height){
        String name=pictures().getString(key,"");if(name.isEmpty())return;
        int at=parent.getChildCount();
        displayPicture(parent,name,height);
        ImageView photo=(ImageView)parent.getChildAt(at);
        photo.setScaleType(ImageView.ScaleType.FIT_CENTER);
        photo.setClipToOutline(true);photo.setBackground(shape(paper,Design.RADIUS));
        photo.setContentDescription("Enlarge visual reference");
        photo.setOnClickListener(v->{
            LinearLayout full=studioForm();
            displayPicture(full,name,Math.round(getResources().getConfiguration().screenHeightDp*.55f));
            formSheet("Visual reference",full,"Done",Dialog::dismiss);
        });
    }
    private void displayPicture(LinearLayout parent,String name,int height){
        ImageView image=new ImageView(this);image.setContentDescription("Visual reference");
        parent.addView(image,-1,d(height));gap(parent,8);
        image.post(()->{
            if(!image.isAttachedToWindow()||pictureIo.isShutdown())return;
            pictureIo.execute(()->{
                try{
                    Bitmap bitmap=PictureStore.local(this,name);
                    runOnUiThread(()->{if(image.isAttachedToWindow())image.setImageBitmap(bitmap);});
                }catch(IOException ignored){runOnUiThread(()->image.setImageResource(android.R.drawable.ic_dialog_alert));}
            });
        });
    }
    private String previewName="";
    private PictureAlbum album(String key){
        return new PictureAlbum(pictures().getString(key,""),pictures().getString(key+"album",""),previewName);
    }
    private void pictureSection(LinearLayout parent,JSONObject entry,String sense,Dialog[] dialog){
        String key=pictureKey(entry,sense);
        if(!pictures().contains(key))return;
        gap(parent,14);divider(parent);
        PictureAlbum album=album(key);
        List<String> names=album.names;
        LinearLayout details=vertical(),nav=horizontal(),photo=vertical();
        TextView position=text("",Design.LABEL,muted,false);position.setGravity(Gravity.CENTER);
        Runnable render=()->{
            String name=album.current();
            photo.removeAllViews();
            position.setText((album.index+1)+" of "+names.size()+(name.equals(pictures().getString(key,""))?" · Main":""));
            displayPicture(photo,name,180);
            String meta=pictures().contains(key+"album")?name:key;
            String credit=pictures().getString(meta+"credit","");
            if(!credit.isEmpty()){
                add(photo,text(credit,Design.LABEL,muted,false));
                entrySource(photo,pictures().getString(meta+"source",""));
            }
            if(!name.equals(pictures().getString(key,"")))add(photo,link("Use for entry and flashcards",()->{
                pictures().edit().putString(key,name).apply();refreshPictures();previewName=name;newPicture=key;
                dialog[0].dismiss();openSaved(entry);
            }));
        };
        if(names.size()>1){
            nav.addView(iconButton("back","Previous picture",()->{album.turn(-1);render.run();}));
            weight(nav,position);
            nav.addView(iconButton("next","Next picture",()->{album.turn(1);render.run();}));
            add(details,nav);
        }
        add(details,photo);
        LinearLayout tools=horizontal();
        weight(tools,link("Add picture",()->{dialog[0].dismiss();pictureMenu(entry,sense);}));
        tools.addView(iconButton("trash-2","Remove this picture",()->confirmSheet("Remove this picture?","Your word and any other pictures will stay saved.","Remove",()->{
            String name=names.remove(album.index);
            SharedPreferences.Editor edit=pictures().edit().remove(name+"credit").remove(name+"source");
            if(names.isEmpty())edit.remove(key).remove(key+"album").remove(key+"source").remove(key+"credit");
            else{
                edit.putString(key+"album",String.join(",",names));
                edit.putString(key,album.remainingMain());
                newPicture=key;
            }
            edit.apply();refreshPictures();discardPicture(name);dialog[0].dismiss();openSaved(entry);
        })));
        add(details,tools);
        entrySection(parent,"Visual reference"+(names.size()>1?"  ·  "+names.size():""),details,key.equals(newPicture)||prefs.getBoolean("expandPictures",false),
            pictures().getString(key,""),()->{if(photo.getChildCount()==0)render.run();});
        if(key.equals(newPicture)){newPicture="";previewName="";}
    }
    // Keep the original entry and its scroll position while following links. A book jump
    // ends the stack, and following a cycle returns to the already open entry.
    private final LinkedHashMap<Dialog,String> exploration=new LinkedHashMap<>();
    private void rememberSheet(Dialog dialog,String key,Future<?> pending){
        exploration.put(dialog,key);
        dialog.setOnDismissListener(x->{
            exploration.remove(dialog);
            if(pending!=null)pending.cancel(true);
        });
    }
    private void dismissAfter(Dialog keep){
        List<Dialog> stack=new ArrayList<>(exploration.keySet());
        Collections.reverse(stack);
        for(Dialog dialog:stack){
            if(dialog==keep)break;
            exploration.remove(dialog);dialog.dismiss();
        }
    }
    private void exploreRow(LinearLayout parent,String icon,String label,Runnable open){
        LinearLayout row=horizontal();row.setMinimumHeight(d(52));
        row.addView(new Glyph(icon,accent),d(19),d(19));space(row,12);
        weight(row,text(label,Design.BODY,ink,false));
        row.addView(new Glyph("next",muted),d(16),d(16));
        touch(row,Color.TRANSPARENT,Design.RADIUS,open);add(parent,row);divider(parent);
    }
    private void inBooks(JSONObject entry){
        String word=entry.optString("word").trim(),lang=languageIdentity(entry.optString("source"));
        List<Book> library=new ArrayList<>();
        for(Book b:books)if(lang.equals(languageIdentity(b.source)))library.add(b);
        if(library.remove(current))library.add(0,current);
        LinearLayout form=studioForm();
        add(form,text(word,Design.WORD,ink,false));gap(form,4);
        TextView summary=text("Searching your library…",Design.LABEL,muted,false);
        summary.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        add(form,summary);gap(form,16);divider(form);
        Dialog dialog=formSheet(getString(R.string.explore_books),form,"Done",Dialog::dismiss);
        int version=generation;
        Set<String> compounds=readerCompounds(entry.optString("source"),entry.optString("target"));
        Future<?> search=io.submit(()->{
            Map<Book,List<BookOccurrences>> results=new LinkedHashMap<>();
            for(Book b:library){
                List<BookOccurrences> hits=new ArrayList<>();
                for(int i=0;i<b.paragraphs.size();i++){
                    if(Thread.currentThread().isInterrupted())return;
                    String p=b.paragraphs.get(i);
                    if(!word.isEmpty()&&p.contains(word))
                        BookOccurrences.collect(hits,i,p,word,lexicalRanges(b,p,compounds));
                }
                if(!hits.isEmpty())results.put(b,hits);
            }
            runOnUiThread(()->{
                if(isDestroyed()||version!=generation||!dialog.isShowing())return;
                int total=0;
                for(List<BookOccurrences> matches:results.values())total+=matches.size();
                summary.setText(total==0?getString(R.string.no_book_matches):total+
                        (total==1?" match in ":" matches in ")+results.size()+(results.size()==1?" book":" books"));
                if(total==0)return;
                Book firstBook=results.keySet().iterator().next();
                for(Book b:results.keySet()){
                    List<BookOccurrences> hits=results.get(b);
                    LinearLayout list=vertical(),row=horizontal();
                    row.setMinimumHeight(d(56));row.setPadding(0,d(8),0,d(8));
                    weight(row,text(b.title,Design.SECTION,ink,true));space(row,8);
                    row.addView(text(""+hits.size(),Design.LABEL,muted,false));space(row,10);
                    Glyph arrow=new Glyph("next",accent);row.addView(arrow,d(16),d(16));
                    list.setVisibility(View.GONE);
                    Runnable toggle=()->{
                        boolean show=SharedMotion.closed(list);
                        if(show&&list.getChildCount()==0)passagePage(list,b,hits,0,entry);
                        SharedMotion.fold(list,arrow,show);
                        row.setContentDescription(b.title+", "+hits.size()+(show?", expanded":", collapsed"));
                    };
                    touch(row,Color.TRANSPARENT,Design.RADIUS,toggle);
                    add(form,row);add(form,list);divider(form);
                    if(b==firstBook)toggle.run();
                    else arrow.setRotation(90);
                }
            });
        });
        rememberSheet(dialog,"",search);
    }
    private void passagePage(LinearLayout list,Book book,List<BookOccurrences> hits,int from,JSONObject entry){
        int until=Math.min(from+5,hits.size());
        for(int i=from;i<until;i++){
            BookOccurrences hit=hits.get(i);
            String source=book.paragraphs.get(hit.paragraph);
            int[] bounds=hit.window(source);
            String sample=source.substring(bounds[0],bounds[1]);
            String prefix=bounds[0]>0?"…":"";
            SpannableString marked=new SpannableString(prefix+sample+(bounds[1]<source.length()?"…":""));
            int a=prefix.length()+hit.start-bounds[0],z=a+hit.end-hit.start;
            marked.setSpan(new android.text.style.StyleSpan(Typeface.BOLD),a,z,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            marked.setSpan(new android.text.style.ForegroundColorSpan(accent),a,z,Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            LinearLayout item=vertical(),meta=horizontal();
            int chapter=Collections.binarySearch(book.chapterStarts,hit.paragraph);
            if(chapter<0)chapter=-chapter-2;
            String where=(chapter>=0&&chapter<book.chapterTitles.size()?book.chapterTitles.get(chapter)+" · ":"")+"Paragraph "+(hit.paragraph+1);
            weight(meta,text(where,Design.LABEL,muted,false));
            meta.addView(iconButton("audio","Listen to passage",()->speak(sample,book.source)));
            add(item,meta);
            TextView quote=text("",Design.SECTION,ink,false);quote.setText(marked);
            quote.setTextLocale(locale(book.source));quote.setLineSpacing(d(3),1f);add(item,quote);
            if(languageIdentity(book.target).equals(languageIdentity(entry.optString("target")))){
                String translation=paragraphTranslation(book,hit.paragraph);
                if(!translation.isEmpty()){
                    gap(item,8);
                    if(bounds[0]!=0||bounds[1]!=source.length())add(item,text("Paragraph translation",Design.CAPTION,muted,false));
                    TextView tr=text(translation,Design.BODY,muted,false);
                    if(translation.length()>240){
                        tr.setMaxLines(4);tr.setEllipsize(TextUtils.TruncateAt.END);
                        touch(tr,Color.TRANSPARENT,0,()->tr.setMaxLines(tr.getMaxLines()==4?Integer.MAX_VALUE:4));
                    }
                    add(item,tr);
                }
            }
            TextView go=link("Open in book  ›",()->openOccurrence(book,hit,source));
            go.setGravity(Gravity.START|Gravity.CENTER_VERTICAL);go.setPadding(0,0,0,0);
            add(item,go);add(list,item);
            if(i+1<hits.size())divider(list);
        }
        if(until<hits.size()){
            TextView more=link("Show more  ·  "+(hits.size()-until)+" left",()->{});
            more.setOnClickListener(v->{list.removeView(v);passagePage(list,book,hits,until,entry);});add(list,more);
        }
    }
    private void openOccurrence(Book book,BookOccurrences hit,String original){
        if(!books.contains(book)||hit.paragraph>=book.paragraphs.size()||!original.equals(book.paragraphs.get(hit.paragraph))){
            toast("This passage has changed. Search again.");return;
        }
        dismissAfter(null);closeAudio();stopAuto();manualQueue.clear();
        immersive=false;libraryOrigin="";current=book;pendingParagraph=hit.paragraph;page=hit.paragraph/PAGE;
        prefs.edit().putLong("opened:"+book.id,System.currentTimeMillis()).apply();position();
        openReader();prepareReaderVoice();restoreAnchor(new ReaderAnchor(hit.paragraph,hit.start,-d(32)),true);
        for(LiveRow row:liveRows)if(row.index==hit.paragraph){
            TextView view=row.original;
            if(view.getText() instanceof Spannable){
                Spannable body=(Spannable)view.getText();
                android.text.style.BackgroundColorSpan mark=new android.text.style.BackgroundColorSpan(roleColor("Highlighting"));
                body.setSpan(mark,displayStart(view,hit.start),displayEnd(view,hit.end),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
                view.postDelayed(()->body.removeSpan(mark),5000);
            }
            break;
        }
    }
    private void connections(JSONObject entry){
        String word=entry.optString("word"),source=entry.optString("source"),target=entry.optString("target");
        String src=languageIdentity(source),dst=languageIdentity(target);
        List<VocabularyLinks.Field> fields=new ArrayList<>();
        Map<String,JSONObject> saved=new LinkedHashMap<>();
        for(int i=0;i<vocab.length();i++){
            JSONObject other=vocab.optJSONObject(i);
            if(other==null||!src.equals(languageIdentity(other.optString("source")))||
                    !dst.equals(languageIdentity(other.optString("target"))))continue;
            String owner=other.optString("word");
            saved.putIfAbsent(PersonalLexicon.spelling(owner),other);
            JSONObject details=other.optJSONObject("senseDetails");
            if(details==null)continue;
            for(String meaning:ResearchFile.senses(other)){
                JSONObject detail=details.optJSONObject(meaning);
                if(detail==null)continue;
                for(int k=0;k<VocabularyLinks.KEYS.length;k++){
                    String raw=detail.optString(VocabularyLinks.KEYS[k]);
                    if(!raw.isEmpty()&&!raw.equals("-"))fields.add(new VocabularyLinks.Field(owner,meaning,k,raw));
                }
            }
        }
        LinearLayout form=studioForm();add(form,text(word,Design.WORD,ink,false));
        String sound=learnerSound(entry);
        if(!sound.isEmpty())add(form,text(sound,Design.LABEL,muted,false));
        gap(form,12);
        TextView status=text("Finding related words…",Design.BODY,muted,false);add(form,status);
        Dialog dialog=formSheet(getString(R.string.explore_links),form,"Done",Dialog::dismiss);
        int version=generation;
        Future<?> task=io.submit(()->{
            List<VocabularyLinks> links=VocabularyLinks.collect(word,fields);
            runOnUiThread(()->{
                if(isDestroyed()||version!=generation||!dialog.isShowing())return;
                if(links.isEmpty()){
                    status.setText(R.string.no_vocabulary_links);
                    return;
                }
                form.removeView(status);
                LinearLayout tabs=tabStrip(),body=vertical();add(form,tabs);divider(form);add(form,body);
                for(int k=0;k<VocabularyLinks.KEYS.length;k++){
                    int group=k;
                    if(links.stream().noneMatch(l->l.field.group==group))continue;
                    TextView tab=link(VocabularyLinks.LABELS[group],()->{
                        body.removeAllViews();
                        for(int j=0;j<tabs.getChildCount();j++)styleTab((TextView)tabs.getChildAt(j),tabs.getChildAt(j).getTag().equals(group));
                        String last="";
                        for(boolean incoming:new boolean[]{false,true})for(VocabularyLinks l:links){
                            if(l.field.group!=group||l.incoming!=incoming)continue;
                            String heading=incoming?(l.relation==null?"Mentioned in saved notes":"Linked from saved words"):"Meaning · "+glossLabel(entry,l.field.meaning);
                            if(tabs.getChildCount()==1&&!incoming)heading=VocabularyLinks.LABELS[group]+" · "+glossLabel(entry,l.field.meaning);
                            if(!heading.equals(last)){gap(body,16);add(body,text(heading,Design.LABEL,accent,true));last=heading;}
                            if(l.relation==null&&!incoming){
                                RelatedNotes notes=new RelatedNotes(l.field.raw);
                                for(String[] part:notes.rows){
                                    String term=part[0];
                                    if(term.isEmpty()){
                                        noteParts(body,part[2],entry,l.field.meaning);gap(body,10);continue;
                                    }
                                    LinearLayout line=horizontal(),info=vertical();
                                    line.setPadding(0,d(12),0,d(12));
                                    add(info,text(term,Design.WORD,ink,false));
                                    String pronunciation=LearnerReading.display(term,part[1]);
                                    if(!pronunciation.isEmpty())add(info,text(pronunciation,Design.LABEL,muted,false));
                                    weight(line,info);line.addView(iconButton("audio","Listen to "+term,()->speak(term,source)));
                                    JSONObject related=saved.get(PersonalLexicon.spelling(term));
                                    if(related!=null&&!term.equals(word)){
                                        gap(info,4);add(info,text(glossLabel(related,preferred(related)),Design.BODY,ink,true));
                                        line.addView(new Glyph("next",muted),d(18),d(18));
                                        touch(line,Color.TRANSPARENT,Design.RADIUS,()->openSaved(related));
                                    }else if(related==null){
                                        line.addView(iconButton("plus","Save "+term,()->{
                                            Book draft=new Book("","",source,target,Collections.singletonList(""));
                                            editEntry(draft,0,term,"",pronunciation,"",null,()->{
                                                dialog.dismiss();connections(entry);
                                                if(dictionaryTab==1&&visibleWordRows!=null&&visibleWordCount!=null)wordRows(visibleWordRows,visibleWordCount);
                                            });
                                        }));
                                    }
                                    add(body,line);
                                    if(!part[2].isEmpty()){add(body,text(part[2],Design.BODY,ink,false));gap(body,12);}
                                    divider(body);
                                }
                                for(String url:notes.sources)entrySource(body,url);
                                continue;
                            }
                            WordRelations r=l.relation;
                            String term=incoming?l.field.owner:r.word;
                            JSONObject match=saved.get(PersonalLexicon.spelling(term));
                            LinearLayout row=horizontal(),title=vertical();row.setPadding(0,d(12),0,d(12));
                            add(title,text(term,Design.WORD,ink,false));
                            String reading=incoming?learnerSound(match):LearnerReading.display(term,r.reading);
                            if(!reading.isEmpty())add(title,text(reading,Design.LABEL,muted,false));
                            String translation=incoming?l.field.meaning:r.english;
                            gap(title,4);add(title,equivalent(translation,"",Design.BODY,qualifier(match,translation)));
                            if(!incoming&&group!=1)add(title,text(r.role,Design.LABEL,muted,false));
                            weight(row,title);row.addView(iconButton("audio","Listen to "+term,()->speak(term,source)));
                            if(match!=null){
                                row.addView(new Glyph("next",muted),d(18),d(18));
                                touch(row,Color.TRANSPARENT,Design.RADIUS,()->openSaved(match));
                            }else{
                                row.addView(iconButton("plus","Save "+term,()->{
                                    JSONObject existing=findPersonal(source,target,term);
                                    if(existing!=null){openSaved(existing);return;}
                                    Book draft=new Book("","",source,target,Collections.singletonList(""));
                                    editEntry(draft,0,term,r.english,r.reading,"",group==0?r.role:"",null,()->{
                                        dialog.dismiss();connections(entry);
                                        if(dictionaryTab==1&&visibleWordRows!=null&&visibleWordCount!=null)wordRows(visibleWordRows,visibleWordCount);
                                    });
                                }));
                            }
                            add(body,row);
                            if(!incoming){add(body,text(r.note,Design.BODY,muted,false));entrySource(body,r.url);}
                            divider(body);
                        }
                        ((ScrollView)form.getParent()).scrollTo(0,0);
                    });
                    tab.setTag(group);weight(tabs,tab);
                }
                if(tabs.getChildCount()==1){
                    tabs.setVisibility(View.GONE);
                }
                tabs.getChildAt(0).performClick();
            });
        });
        rememberSheet(dialog,"",task);
    }
    private boolean isExpression(JSONObject entry){
        return ResearchPhrases.type(entry.optString("entryType"))||
            (!entry.has("entryType")&&entry.optString("classification").equalsIgnoreCase("Verb construction"));
    }
    private void phraseLinks(LinearLayout form,JSONObject entry,Dialog[] dialog){
        String term=entry.optString("word"),root=entry.optString("phraseOf");
        List<JSONObject> matches=new ArrayList<>();
        StudyProfile pair=new StudyProfile(entry.optString("source"),entry.optString("target"));
        for(int n=0;n<vocab.length();n++){
            JSONObject other=vocab.optJSONObject(n);
            if(other==null||other==entry)continue;
            String word=other.optString("word");
            boolean base=!root.isEmpty()&&word.equals(root);
            if(!base&&!other.optString("phraseOf").equals(term)&&!isExpression(other))continue;
            if(!pair.includes(other))continue;
            if(base){
                noteHeading(form,"Base word");linkedWord(form,other,"");
            }else if(other.optString("phraseOf").equals(term)||
                (isExpression(other)&&!term.equals(word)&&!term.isEmpty()&&
                (pair.thai()?word.contains(term):!EntryText.ranges(word,term,"").isEmpty()))){
                matches.add(other);
            }
        }
        if(!matches.isEmpty())deferredSection(form,"Expressions containing "+term,dialog,links->{
            for(JSONObject other:matches){
                if(links.getChildCount()>0)divider(links);
                linkedWord(links,other,"");
            }
        });
    }
    private void videoExamples(String word,String source){
        String language=locale(source).getDisplayLanguage(Locale.ENGLISH).toLowerCase(Locale.ROOT);
        LinearLayout form=studioForm();
        add(form,text(word,Design.WORD,ink,false));gap(form,10);
        add(form,text("Only the expression is shared when you choose a site.",14,muted,false));gap(form,12);
        if(Arrays.asList("arabic","chinese","dutch","english","french","german","greek","hebrew","hindi",
                "italian","japanese","korean","polish","portuguese","russian","spanish","swedish","thai","turkish","vietnamese").contains(language)){
            groupRow(form,"YouGlish","Spoken examples",()->openUrl("https://youglish.com/pronounce/"+android.net.Uri.encode(word)+"/"+language));
            divider(form);
        }
        groupRow(form,"YouTube","Video search",()->openUrl("https://www.youtube.com/results?search_query="+android.net.Uri.encode("\""+word+"\"")));
        add(form,text("YouTube results may match a title or description. Spoken matches aren’t guaranteed.",13,muted,false));
        formSheet("In real life",form,"Done",Dialog::dismiss);
    }
    private final class EntryPages {
        final VocabularyAdapter order;
        final LinearLayout form=studioForm();
        final Dialog[] dialog=new Dialog[1];
        int position;
        View previous,next;
        TextView number;
        EntryScroll scroll;
        EntryPages(VocabularyAdapter order,int index){
            this.order=order;
            position=order==null?-1:order.indices.indexOf(index);
        }
        boolean paged(){return position>=0&&order.indices.size()>1;}
        ScrollView viewport(){
            scroll=new EntryScroll(MainActivity.this);scroll.onPage(this::turn);
            scroll.addView(form);
            return scroll;
        }
        void controls(LinearLayout footer){
            previous=iconButton("back","Previous word",()->turn(-1));
            next=iconButton("next","Next word",()->turn(1));
            number=text("",Design.LABEL,muted,false);
            number.setGravity(Gravity.CENTER);
            footer.addView(previous);weight(footer,number);footer.addView(next);
            update();
        }
        void update(){
            number.setText(getString(R.string.entry_position,position+1,order.indices.size()));
            previous.setEnabled(position>0);next.setEnabled(position+1<order.indices.size());
            previous.setAlpha(previous.isEnabled()?1f:.28f);next.setAlpha(next.isEnabled()?1f:.28f);
        }
        // Build at most the two adjacent, collapsed pages. Recycler filters replace
        // their record lists, so a different list can never reuse an old page.
        final IdentityHashMap<List<Integer>,LinearLayout> ready=new IdentityHashMap<>();
        int request,preparedPhotos,preparedGeneration;
        String preparedWords;
        LinearLayout page(List<Integer> records){
            LinearLayout page=vertical();
            fillEntry(records,page,dialog);
            return page;
        }
        boolean current(){
            return preparedWords==prefs.getString("vocab","")&&preparedPhotos==photoVersion
                &&preparedGeneration==generation;
        }
        void prepareNeighbors(int first){
            if(!paged())return;
            ready.clear();
            preparedWords=prefs.getString("vocab","");
            preparedPhotos=photoVersion;
            preparedGeneration=generation;
            int token=++request;
            prepare(first,token,170);
            prepare(-first,token,355);
        }
        void prepare(int direction,int token,int delay){
            if(EntryNavigation.target(position,direction,order.indices.size())<0)return;
            mainHandler.postDelayed(()->{
                if(token!=request||!form.isAttachedToWindow())return;
                Looper.myQueue().addIdleHandler(()->{
                    if(token!=request||!current()||!foreground||!form.hasWindowFocus()||
                        !form.isAttachedToWindow()||!newPicture.isEmpty())return false;
                    int target=EntryNavigation.target(position,direction,order.indices.size());
                    if(target<0)return false;
                    List<Integer> records=order.groups.get(order.indices.get(target));
                    if(records==null||records.isEmpty())return false;
                    for(int index:records)if(!study.includes(vocab.optJSONObject(index)))return false;
                    LinearLayout neighbor=page(records);
                    int width=form.getWidth()-form.getPaddingLeft()-form.getPaddingRight();
                    if(width>0)neighbor.measure(View.MeasureSpec.makeMeasureSpec(width,View.MeasureSpec.EXACTLY),
                        View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED));
                    ready.put(records,neighbor);
                    return false;
                });
            },delay);
        }
        void turn(int direction){
            if(dialog[0]==null||!dialog[0].isShowing())return;
            // A refresh may have changed the filtered order while this sheet was open.
            String currentKey=exploration.get(dialog[0]);
            if(currentKey==null)return;
            if(position>=order.indices.size()||!matches(position,currentKey)){
                position=0;
                while(position<order.indices.size()&&!matches(position,currentKey))position++;
                if(position==order.indices.size()){dialog[0].dismiss();return;}
            }
            int target=EntryNavigation.target(position,direction,order.indices.size());
            if(target<0){update();return;}
            List<Integer> records=order.groups.get(order.indices.get(target));
            if(records==null||records.isEmpty())return;
            JSONObject head=vocab.optJSONObject(records.get(0));
            if(head==null||!study.includes(head)){dialog[0].dismiss();return;}
            position=target;
            exploration.put(dialog[0],identity(head));
            scroll.scrollTo(0,0);
            LinearLayout content=current()?ready.remove(records):null;
            if(content==null)content=page(records);
            form.removeAllViews();
            add(form,content);update();
            enter(form,direction*9,true,125);
            prepareNeighbors(direction);
            number.announceForAccessibility(head.optString("word")+", "+number.getText());
        }
        boolean matches(int i,String key){
            JSONObject e=vocab.optJSONObject(order.indices.get(i));
            return e!=null&&key.equals(identity(e));
        }
    }
    private void fullEntry(List<Integer> records,VocabularyAdapter order){
        if(records.isEmpty())return;
        String key=identity(vocab.optJSONObject(records.get(0)));
        for(Map.Entry<Dialog,String> item:exploration.entrySet()){
            if(item.getKey().isShowing()&&key.equals(item.getValue())){dismissAfter(item.getKey());return;}
        }
        EntryPages pages=new EntryPages(order,records.get(0));
        add(pages.form,pages.page(records));
        pages.dialog[0]=formSheet("Dictionary entry",pages.form,"Done",Dialog::dismiss,pages);
        rememberSheet(pages.dialog[0],key,null);
        pages.prepareNeighbors(1);
    }
    private void fillEntry(List<Integer> records,LinearLayout form,Dialog[] dialog){
        int total=0,n=0;
        for(int i:records)total+=GrammarUses.main(vocab.optJSONObject(i)).size();
        for(int i:records){
            JSONObject entry=vocab.optJSONObject(i);
            String word=entry.optString("word"),source=entry.optString("source");
            LinearLayout row=horizontal();
            if(i==records.get(0)){
                TextView term=text(word,Design.WORD,ink,false);term.setTextLocale(locale(source));weight(row,term);
                row.addView(iconButton("audio","Pronounce word",()->speak(word,source)));
            }else{gap(form,16);weight(row,text("Saved entry",Design.LABEL,muted,false));}
            row.addView(iconButton("image","Visual reference",()->{dialog[0].dismiss();choosePictureSense(entry);}));
            row.addView(link("Edit",()->{dialog[0].dismiss();editEntry(null,-1,"","","","",entry,()->{if(screen==2)showWords();else{closeDictionary();refreshSelection();}});}));
            row.addView(iconButton("more","More options",()->{dialog[0].dismiss();if(screen!=2){closeDictionary();dictionaryTab=1;showWords();}entryMenu(i);}));
            add(form,row);entryToneFlow(form,entry);
            boolean first=true;
            List<String> mainSenses=GrammarUses.main(entry),functions=GrammarUses.uses(entry);
            functions.removeAll(mainSenses);
            for(String meaning:mainSenses){
                gap(form,first?14:24);
                savedMeaning(form,entry,meaning,total>1?++n+".  ":"",Design.SECTION);
                senseBody(form,entry,meaning);
                gap(form,12);
                LinearLayout status=horizontal();
                boolean done=ResearchProgress.done(entry,meaning);
                boolean waiting=waitingMeanings.getOrDefault(i,Collections.emptyList()).contains(meaning);
                status.addView(new Glyph(waiting?"clock":done?"circle-check":"circle-dashed",waiting||done?accent:muted),d(15),d(15));
                space(status,6);weight(status,text(waiting?"Awaiting results":researchState(entry,meaning),Design.LABEL,muted,false));add(form,status);
                if(first){
                    gap(form,14);divider(form);
                    if(i==records.get(0)){
                        exploreRow(form,"library",getString(R.string.explore_books),()->inBooks(entry));
                        exploreRow(form,"files",getString(R.string.explore_links),()->connections(entry));
                        exploreRow(form,"audio","In real life",()->videoExamples(word,source));
                    }
                    if(!functions.isEmpty())deferredSection(form,"Grammatical uses  ·  "+functions.size(),dialog,grammar->{
                        for(String use:functions){
                            String label=GrammarUses.function(entry,use)+"  ·  "+glossLabel(entry,use);
                            deferredSection(grammar,label,dialog,details->{
                                savedMeaning(details,entry,use,"",Design.SECTION);
                                senseBody(details,entry,use);
                                pictureSection(details,entry,use,dialog);
                                entrySections(details,entry,use,false,dialog);
                            });
                        }
                    });
                    phraseLinks(form,entry,dialog);
                }
                pictureSection(form,entry,meaning,dialog);entrySections(form,entry,meaning,first,dialog);first=false;
            }
        }
        selectableEntry(form,dialog);
    }
    private void selectableEntry(View view,Dialog[] dialog){
        if(view.isClickable()){
            if(view instanceof ViewGroup){
                View reading=view.findViewWithTag("entry-reading");
                if(reading!=null&&reading!=view)selectableEntry(reading,dialog);
            }
            return;
        }
        if(view instanceof ViewGroup){
            ViewGroup group=(ViewGroup)view;
            for(int i=0;i<group.getChildCount();i++)selectableEntry(group.getChildAt(i),dialog);
        }else if(view instanceof TextView&&!view.isClickable()&&!(view instanceof EditText)){
            TextView field=(TextView)view;
            field.setTextIsSelectable(true);
            field.setCustomSelectionActionModeCallback(new ActionMode.Callback(){
                public boolean onCreateActionMode(ActionMode mode,Menu menu){
                    menu.add(0,LOOK_UP_SELECTION,1,"Look up");return true;
                }
                public boolean onPrepareActionMode(ActionMode mode,Menu menu){return false;}
                public void onDestroyActionMode(ActionMode mode){}
                public boolean onActionItemClicked(ActionMode mode,MenuItem item){
                    if(item.getItemId()!=LOOK_UP_SELECTION)return false;
                    int a=field.getSelectionStart(),b=field.getSelectionEnd();
                    if(a<0||b<0)return true;
                    String term=field.getText().subSequence(Math.min(a,b),Math.max(a,b)).toString().trim();
                    if(term.isEmpty()||term.length()>300){toast("Select up to 300 characters.");return true;}
                    mode.finish();
                    JSONObject match=findPersonal(study.source,study.target,term);
                    if(match!=null)openSaved(match);
                    else{dialog[0].dismiss();dictionaryTab=0;lookupQuery=term;showWords();}
                    return true;
                }
            });
        }
    }
    private void openSaved(JSONObject entry){
        if(entry==null)return;
        List<Integer> records=new ArrayList<>();
        for(int i=0;i<vocab.length();i++)if(vocab.optJSONObject(i)==entry)records.add(i);
        if(records.isEmpty())return;
        String key=identity(entry);
        for(int i=0;i<vocab.length();i++){
            JSONObject other=vocab.optJSONObject(i);
            if(other!=null&&other!=entry&&key.equals(identity(other)))records.add(i);
        }
        fullEntry(records,null);
    }
    private String researchState(JSONObject entry,String meaning){
        if(ResearchProgress.done(entry,meaning))return "Researched";
        return "Needs research".equals(entry.optString("researchStatus"))?"Marked for research":"Not researched";
    }
    private void researchNote(LinearLayout form,String label,String value){
        if(value.isEmpty())return;
        gap(form,14);add(form,text(label,Design.LABEL,accent,true));gap(form,4);
        add(form,text(value,Design.BODY,ink,false));
    }
    private void savedContext(LinearLayout item,JSONObject entry){
        String full=entry.optString("context"),token=entry.optString("word");
        if(full.isEmpty()||!full.contains(token))full=entry.optString("bookContext",full);
        if(full.trim().isEmpty())return;
        gap(item,6);
        TextView context=text("",Design.BODY,muted,false);
        context.setTextLocale(locale(entry.optString("source")));context.setLineSpacing(d(2),1);
        context.setText(markedContext(full,token,entry.optInt("contextOffset",-1)));add(item,context);
    }
    private View vocabularyRow(int index,JSONObject entry,List<Integer> records,VocabularyAdapter order){
        LinearLayout item=vertical();item.setPadding(0,d(14),0,d(14));
        LinearLayout head=horizontal();
        TextView term=text(entry.optString("word"),Design.WORD,ink,false);
        term.setTextLocale(locale(entry.optString("source")));
        boolean personal=order!=null;
        LinearLayout identity=vertical(),name=horizontal();
        name.addView(term,new LinearLayout.LayoutParams(-2,-2,1));
        identity.addView(name,-2,-2);
        entryReading(identity,entry);weight(head,identity);
        int count=0,complete=0;
        String photo="";
        for(int i:records){
            JSONObject e=vocab.optJSONObject(i);
            for(String sense:ResearchFile.senses(e)){
                count++;if(ResearchProgress.done(e,sense))complete++;
                if(photo.isEmpty()&&e.has("researchId"))photo=pictures().getString(pictureKey(e,sense),"");
            }
        }
        if(!personal&&!photo.isEmpty()){
            LinearLayout.LayoutParams size=new LinearLayout.LayoutParams(d(44),d(44));
            size.setMarginEnd(d(12));
            head.addView(thumbnail(photo),0,size);
        }
        String state=complete==0?researchState(entry,preferred(entry)):complete==count?"Researched":complete+" of "+count+" researched";
        for(int i:records)if(waitingMeanings.containsKey(i)){state="Awaiting results";break;}
        if(showingReport)head.addView(new Glyph("next",muted),d(16),d(16));
        space(head,6);
        String word=entry.optString("word"),source=entry.optString("source");
        if(!showingReport){
            String icon=state.equals("Awaiting results")?"clock":state.equals("Marked for research")?"bookmark":
                complete==0?"circle-dashed":complete==count?"circle-check":"circle-dot";
            Glyph badge=new Glyph(icon,state.equals("Not researched")?muted:accent);
            badge.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_YES);
            badge.setContentDescription(state);
            badge.setTooltipText(state);
            if(personal){space(name,7);name.addView(badge,d(13),d(13));}
            else head.addView(badge,d(16),d(16));
        }
        head.addView(iconButton("audio","Listen to "+word,()->speak(word,source)));
        boolean illustrated=personal&&!photo.isEmpty();
        LinearLayout copy=illustrated?vertical():item;
        add(copy,head);
        int n=0;
        for(int i:records){
            JSONObject e=vocab.optJSONObject(i);
            List<String> visible=GrammarUses.main(e);
            for(String meaning:visible){
                gap(copy,n==0?6:12);
                savedMeaning(copy,e,meaning,visible.size()>1||records.size()>1?++n+".  ":"",Design.BODY,personal);
            }
            int hidden=ResearchFile.senses(e).size()-visible.size();
            if(hidden>0)add(copy,text(hidden+(hidden==1?" grammatical use":" grammatical uses"),Design.LABEL,muted,false));
        }
        if(illustrated)illustratedRow(item,copy,photo,word);
        if(!showingReport&&(state.equals("Awaiting results")||complete>0&&complete<count)){
            gap(item,8);add(item,text(state,Design.CAPTION,muted,false));
        }
        touch(item,Color.TRANSPARENT,Design.RADIUS,()->fullEntry(records,order));
        LinearLayout wrapper=vertical();add(wrapper,item);divider(wrapper);return wrapper;
    }
    private ArrayList<Integer> matchingWords(){
        Set<String> bookIds=new HashSet<>();
        if(savedBook.equals("-"))for(Book book:books)bookIds.add(book.id);
        ArrayList<Integer> matches=new ArrayList<>();long now=System.currentTimeMillis();String q=wordQuery.trim().toLowerCase(Locale.ROOT);for(int i=vocab.length()-1;i>=0;i--){JSONObject j=vocab.optJSONObject(i);if(!study.includes(j))continue;ReviewSchedule.State state=reviewState(j);if(!savedLanguage.isEmpty()&&!savedLanguage.equals(j.optString("source")))continue;
        if(!usageFilter.isEmpty()&&usageSense(j).isEmpty())continue;
        if(!entryFilter.isEmpty()&&!entryFilter.equals(ReadingQuality.type(j.optString("word"),j.optString("entryType"))))continue;
        if(!collectionFilter.isEmpty()&&!memberships(j).contains(collectionFilter))continue;
        if(!researchFilter.isEmpty()){
            if(researchFilter.equals("Research received")){
                if(ResearchFile.senses(j).stream().noneMatch(m->ResearchProgress.done(j,m)))continue;
            }else if(!researchFilter.equals(j.optString("researchStatus","Unmarked")))continue;
        }
        if(!savedPart.isEmpty()&&!savedPart.equalsIgnoreCase(wordClass(j)))continue;
        if(!WordExport.matches(j.optLong("addedAt"),dateFrom,dateTo))continue;
        if(!savedBook.isEmpty()){
            String linked=j.optString("bookId");
            if(savedBook.equals("-")?bookIds.contains(linked):!savedBook.equals(linked))continue;
        }
        if(wordFilter.equals("Due")&&!ReviewSchedule.due(state,now)||wordFilter.equals("Learned")&&!isLearned(j)||wordFilter.equals("Learning")&&isLearned(j))continue;if(!q.isEmpty()&&!(j.optString("word")+"\n"+j.optString("meaning")+"\n"+j.optString("notes")+"\n"+j.optString("pronunciation")+"\n"+thaiSearch(j)+"\n"+j.optString("source")).toLowerCase(Locale.ROOT).contains(q))continue;matches.add(i);}
        if(alphabetical){
            java.text.Collator order=java.text.Collator.getInstance(locale(savedLanguage.isEmpty()?study.source:savedLanguage));
            matches.sort((a,b)->order.compare(vocab.optJSONObject(a).optString("word"),vocab.optJSONObject(b).optString("word")));
        }
        return matches;
    }
    private void wordRows(VocabularyAdapter list,TextView count){
        list.scope=Objects.hash(study.id,activeFilters(),savedBook,dateTo,alphabetical);
        ArrayList<Integer> matches=matchingWords();
        Set<String> all=new HashSet<>(),shown=new HashSet<>();
        for(int i=0;i<vocab.length();i++)if(study.includes(vocab.optJSONObject(i)))all.add(identity(vocab.optJSONObject(i)));
        if(matches.size()==vocab.length())shown=all;
        else for(int i:matches)shown.add(identity(vocab.optJSONObject(i)));
        count.setText((shown.size()==all.size()?all.size()+(all.size()==1?" saved word":" saved words"):shown.size()+" of "+all.size()+" saved")+
            (usageFilter.isEmpty()?"":" · "+usageFilter)+(entryFilter.isEmpty()?"":" · "+entryFilter)+
            (collectionFilter.isEmpty()?"":" · "+collectionFilter)+(researchFilter.isEmpty()?"":" · "+ResearchProgress.label(researchFilter))+(savedPart.isEmpty()?"":" · "+savedPart)+(dateFrom.isEmpty()?"":" · "+dateLabel())+(savedLanguage.isEmpty()?"":" · "+savedLanguage)+(savedBook.isEmpty()?"":" · "+savedBookLabel()));list.replaceRows(matches);}
    private int statsOrigin=2;
    private void backFromStats(){if(statsOrigin==3)settingsPage(SettingsDirectory.LEARNING);else showWords();}
    private void studyStats(){statsOrigin=screen==3?3:2;base(7);LinearLayout col=scroll();topTitle(col,"Progress",statsOrigin==3?"Settings":"Dictionary",this::backFromStats);int learned=0,established=0,newWords=0,today=0;long reviews=0;Calendar c=Calendar.getInstance();c.set(Calendar.HOUR_OF_DAY,0);c.set(Calendar.MINUTE,0);c.set(Calendar.SECOND,0);c.set(Calendar.MILLISECOND,0);for(int i=0;i<vocab.length();i++){JSONObject j=vocab.optJSONObject(i);if(!study.includes(j))continue;ReviewSchedule.State r=reviewState(j);reviews+=r.reviews;if(r.reviews==0)newWords++;if(r.interval>=21)established++;if(isLearned(j))learned++;if(j.optLong("reviewLast")>=c.getTimeInMillis())today++;}groupTitle(col,"Vocabulary");LinearLayout summary=group();statRow(summary,"Personal dictionary",dictionarySize());statRow(summary,"Marked learned",learned);statRow(summary,"New cards",newWords);statRow(summary,"Established cards",established);statRow(summary,"Due now",dueCount());statRow(summary,"Words reviewed today",today);statRow(summary,"Lifetime review answers",reviews);add(col,summary);gap(col,24);groupTitle(col,"Reading position");LinearLayout reading=group();for(Book b:books){if(!study.matches(b.source,b.target))continue;int last=Math.min(b.paragraphs.size(),Math.max(0,prefs.getInt("paragraph:"+b.id,-1)+1));BitSet reached=reached(b.id);statRow(reading,b.title,last+" / "+b.paragraphs.size()+" · "+reached.cardinality()+" visited");}add(col,reading);gap(col,8);add(col,text("Visited counts are distinct reading anchors recorded since this update, not proof of comprehension or completion.",Design.CAPTION,muted,false));}
    private void statRow(LinearLayout group,String label,Object value){if(group.getChildCount()>0)divider(group);LinearLayout row=horizontal();row.setMinimumHeight(d(Design.ROW));row.setPadding(0,d(8),0,d(8));weight(row,text(label,Design.BODY,ink,false));TextView v=text(String.valueOf(value),Design.LABEL,muted,false);v.setMaxWidth(d(155));v.setGravity(Gravity.END);row.addView(v);add(group,row);}
    private String visitedBook="";private BitSet visitedCache=new BitSet();
    private BitSet reached(String id){try{return BitSet.valueOf(android.util.Base64.decode(prefs.getString("visited:"+id,""),android.util.Base64.NO_WRAP));}catch(Exception e){return new BitSet();}}
    private void recordVisit(Book b,int i){if(i<0||i>=b.paragraphs.size()||i>=1_000_000)return;if(!visitedBook.equals(b.id)){visitedBook=b.id;visitedCache=reached(b.id);}if(!visitedCache.get(i)){visitedCache.set(i);
            long day=java.time.LocalDate.now().toEpochDay();
            String key="activity:day:"+day%7,count="activity:new:"+day%7;
            int prior=prefs.getLong(key,-1)==day?prefs.getInt(count,0):0;
            prefs.edit().putLong(key,day).putInt(count,prior+1).putString("visited:"+b.id,android.util.Base64.encodeToString(visitedCache.toByteArray(),android.util.Base64.NO_WRAP)).apply();}}
    private void dataPicker(int req,boolean export,String mime,String name){Intent intent=new Intent(export?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT);intent.addCategory(Intent.CATEGORY_OPENABLE);intent.setType(mime);if(export)intent.putExtra(Intent.EXTRA_TITLE,name);try{startActivityForResult(intent,req);}catch(Exception e){toast("No file picker available");}}
    private String identity(JSONObject j){return personalIdentity(j.optString("source"),j.optString("target"),j.optString("word"));}
    private boolean portableKey(String k,Object v){if(k.startsWith("learned:"))return v instanceof Boolean;if(k.startsWith("page:")||k.startsWith("paragraph:"))return v instanceof Integer&&((Integer)v)>=0&&((Integer)v)<1_000_000;if(k.startsWith("boundary:"))return k.matches("boundary:(sample-thai|[0-9a-fA-F-]{36}):[A-Za-z0-9+/=]{44}")&&v instanceof String&&((String)v).length()<=12001;if(k.startsWith("book:folder:")||k.equals("library:folders")||k.startsWith("visited:"))return v instanceof String&&((String)v).length()<180_000;return false;}
    private JSONObject portableManifest(boolean dictionary)throws JSONException{JSONObject values=new JSONObject();for(Map.Entry<String,?> e:prefs.getAll().entrySet())if(portableKey(e.getKey(),e.getValue())&&(!dictionary||e.getKey().startsWith("learned:")))values.put(e.getKey(),e.getValue());return new JSONObject().put("format",dictionary?"lingua-dictionary":"lingua-backup").put("schema",1).put("vocab",new JSONArray(vocab.toString())).put("preferences",values);}
    private JSONObject readJsonFile(File f)throws Exception{try(InputStream in=new FileInputStream(f)){return new JSONObject(read(in,12_000_000));}}
    private void validatePortable(JSONObject m,boolean dictionary)throws Exception{if(m.optInt("schema")!=1||!m.optString("format").equals(dictionary?"lingua-dictionary":"lingua-backup"))throw new IOException("Unsupported SerenReader file");JSONArray words=m.getJSONArray("vocab");if(words.length()>50_000)throw new IOException("Too many vocabulary entries");for(int i=0;i<words.length();i++){JSONObject j=words.getJSONObject(i);for(String k:new String[]{"word","source","target","meaning"})if(!(j.opt(k) instanceof String)||j.optString(k).trim().isEmpty())throw new IOException("Invalid vocabulary entry");if(j.optString("word").length()>6000||j.toString().length()>100_000)throw new IOException("Vocabulary entry too large");}}
    private int mergePortable(JSONObject m,Set<String> addedBooks,boolean dictionary)throws Exception{JSONArray incoming=m.getJSONArray("vocab");HashSet<String> ids=new HashSet<>();for(int i=0;i<vocab.length();i++){JSONObject j=vocab.optJSONObject(i);if(j!=null)ids.add(identity(j));}int added=0;for(int i=0;i<incoming.length();i++){JSONObject j=incoming.getJSONObject(i);if(ids.add(identity(j))){vocab.put(j);added++;}}android.content.SharedPreferences.Editor ed=prefs.edit().putString("vocab",vocab.toString());JSONObject values=m.optJSONObject("preferences");if(values!=null){Iterator<String> keys=values.keys();while(keys.hasNext()){String k=keys.next();Object v=values.opt(k);if(!portableKey(k,v)||prefs.contains(k))continue;if(k.startsWith("learned:")){ed.putBoolean(k,(Boolean)v);continue;}if(dictionary)continue;if(k.equals("library:folders")){ed.putString(k,(String)v);continue;}String id=k.startsWith("boundary:")?k.substring("boundary:".length(),k.lastIndexOf(':')):k.substring(k.lastIndexOf(':')+1);if(!addedBooks.contains(id)&&!id.equals("sample-thai"))continue;if(v instanceof Integer)ed.putInt(k,(Integer)v);else if(v instanceof String)ed.putString(k,(String)v);}}ed.apply();visitedBook="";return added;}
    private void portableResult(int req,android.net.Uri uri){boolean dictionary=req==EXPORT_WORDS||req==IMPORT_WORDS,export=req==EXPORT_BACKUP||req==EXPORT_WORDS;JSONObject manifest=null;try{if(export)manifest=portableManifest(dictionary);}catch(Exception e){toast("Cannot prepare data");return;}final JSONObject snapshot=manifest;ProgressDialog progress=new ProgressDialog(this,R.style.LinguaDialogDark);progress.setMessage(export?"Exporting…":"Validating import…");progress.setCancelable(false);progress.show();io.execute(()->{File stage=null;try{if(export){try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){if(out==null)throw new IOException("Cannot open destination");byte[] bytes=snapshot.toString().getBytes(StandardCharsets.UTF_8);if(bytes.length>BackupArchive.SINGLE)throw new IOException("Dictionary exceeds export limit");if(dictionary)out.write(bytes);else BackupArchive.write(out,getFilesDir(),bytes);}runOnUiThread(()->{if(!isFinishing()&&!isDestroyed()){progress.dismiss();toast("Export saved");}});return;}JSONObject m;Map<String,File> entries=Collections.emptyMap();try(InputStream in=getContentResolver().openInputStream(uri)){if(in==null)throw new IOException("Cannot open selected file");if(dictionary)m=new JSONObject(read(in,12_000_000));else{stage=new File(getCacheDir(),"restore-"+UUID.randomUUID());if(!stage.mkdir())throw new IOException("Cannot stage restore");entries=BackupArchive.extract(in,stage);m=readJsonFile(entries.get("manifest.json"));}}validatePortable(m,dictionary);ArrayList<Book> imported=new ArrayList<>();HashSet<String> addedBooks=new HashSet<>();for(Map.Entry<String,File> e:entries.entrySet()){String name=e.getKey();if(!name.startsWith("books/"))continue;Book b=Book.read(readJsonFile(e.getValue()));if(!name.equals("books/"+b.id+".json")||b.paragraphs.isEmpty()||b.source.isEmpty()||b.target.isEmpty()||!b.cover.isEmpty()&&(!BackupArchive.allowed(b.cover)||!b.cover.startsWith("cover-")))throw new IOException("Invalid book data");int previous=-1;for(int n:b.chapterStarts){if(n<=previous||n>=b.paragraphs.size())throw new IOException("Invalid chapter positions");previous=n;}if(!new File(getFilesDir(),name).exists()){imported.add(b);addedBooks.add(b.id);}}for(Map.Entry<String,File> e:entries.entrySet()){String name=e.getKey();if(!name.equals("manifest.json")&&!name.startsWith("books/"))BackupArchive.copyNew(e.getValue(),new File(getFilesDir(),name));}for(Book b:imported)BackupArchive.copyNew(entries.get("books/"+b.id+".json"),new File(getFilesDir(),"books/"+b.id+".json"));final JSONObject data=m;runOnUiThread(()->{if(isFinishing()||isDestroyed())return;progress.dismiss();try{int n=mergePortable(data,addedBooks,dictionary);books.addAll(imported);if(current==null)selectCurrentBook();showWords();alert().setTitle("Import complete").setMessage(n+" new vocabulary entries and "+imported.size()+" new books. Existing entries were kept.").setPositiveButton("Done",null).show();}catch(Exception e){toast("Could not merge vocabulary; any copied books will appear after reopening");}});}catch(Exception e){runOnUiThread(()->{if(!isFinishing()&&!isDestroyed()){progress.dismiss();alert().setTitle("File operation failed").setMessage("Existing data was not overwritten. A partial export or some newly copied files may remain.\n"+e.getMessage()).setPositiveButton("Done",null).show();}});}finally{if(stage!=null){File[] files=stage.listFiles();if(files!=null)for(File f:files)f.delete();stage.delete();}}});}
    private void backupHelp(){
        ToolMenu menu=new ToolMenu("Import and backup");
        menu.group("Library");
        menu.item("archive","Create backup",true,()->backupAction(0));
        menu.item("folder-input","Restore or merge backup",true,()->backupAction(1));
        menu.group("Vocabulary");
        menu.item("download","Export vocabulary · JSON",true,()->backupAction(2));
        menu.item("file-up","Import vocabulary · JSON",true,()->backupAction(3));
        menu.show();
    }
    private void backupAction(int n){if(n==0)dataPicker(EXPORT_BACKUP,true,"application/zip","SerenReader-backup.zip");if(n==1)alert().setTitle("Merge backup?").setMessage("Existing books and words are kept. New books, vocabulary and prepared offline translations are added. Provider keys and appearance settings are not restored.").setNegativeButton("Cancel",null).setPositiveButton("Choose file",(a,b)->dataPicker(IMPORT_BACKUP,false,"*/*","" )).show();if(n==2)dataPicker(EXPORT_WORDS,true,"application/json","SerenReader-vocabulary.json");if(n==3)dataPicker(IMPORT_WORDS,false,"*/*","");}
    private Bitmap smallCover(String name,boolean large){try{String path=new File(getFilesDir(),name).getAbsolutePath();BitmapFactory.Options o=new BitmapFactory.Options();o.inJustDecodeBounds=true;BitmapFactory.decodeFile(path,o);o.inSampleSize=1;int max=LibraryShelf.coverPixels(large,d(240));
        while(Math.max(o.outWidth,o.outHeight)/o.inSampleSize>max*2&&o.inSampleSize<1024)o.inSampleSize*=2;
        o.inJustDecodeBounds=false;
        Bitmap image=BitmapFactory.decodeFile(path,o);
        return image==null?null:fitArt(image,max);}catch(Exception e){return null;}}

    // Thai pronunciation is always shown in the vocabulary library. The reader-only toggle affects the lookup panel.
    private volatile Map<String,List<ThaiReading.Reading>> thaiLexicon=Collections.emptyMap();
    private boolean thaiDictionaryBusy=false;
    private VocabularyAdapter visibleWordRows;private TextView visibleWordCount,thaiDictionaryStatus;
    private boolean isThai(String language){return "th".equals(locale(language).getLanguage());}
    private List<ThaiReading.Reading> thaiAlternatives(String word){List<ThaiReading.Reading> r=thaiLexicon.get(ThaiReading.key(word));return r==null?Collections.emptyList():r;}
    private ThaiReading.Reading thaiReference(String word){List<ThaiReading.Reading> r=thaiAlternatives(word);return r.size()==1?r.get(0):r.isEmpty()?ThaiReading.starter(word):null;}
    private ThaiReading.Reading userThaiReading(String word,JSONObject j){return j!=null&&word.equals(j.optString("thaiReadingWord"))?ThaiReading.manual(j.optString("thaiReading")):null;}
    private volatile EnglishReading english;
    private final ArrayList<Runnable> readingBindings=new ArrayList<>();

    private void refreshReadings(){
        if(isDestroyed()||isFinishing())return;
        for(Runnable update:new ArrayList<>(readingBindings))update.run();
        readingBindings.clear();
        if(screen==2&&visibleWordRows!=null)wordRows(visibleWordRows,visibleWordCount);
        if(screen==1)refreshLiveReader();
    }

    private void loadReadings(){
        loadThaiDictionary(false);
        dictionaryIo.execute(()->{
            try{
                english=new EnglishReading(getAssets().open("readings/en.gzip"));
                runOnUiThread(()->{if(!thaiDictionaryBusy)refreshReadings();});
            }catch(IOException ignored){ /* Device speech and spelling remain usable. */ }
        });
    }

    private Map<String,List<ThaiReading.Reading>> bundledThai()throws IOException{
        try(Reader reader=new InputStreamReader(new java.util.zip.GZIPInputStream(
                getAssets().open("readings/th.gzip")),StandardCharsets.UTF_8)){
            return ThaiReading.parse(reader);
        }
    }

    private String scriptHint(String word){
        // A transliteration is a spelling aid, not a verified pronunciation or a tone prediction.
        String latin;
        try{latin=com.anyascii.AnyAscii.transliterate(word).trim();}
        catch(RuntimeException ex){return "";}
        if(!latin.isEmpty()&&!latin.equals(word))return "≈ "+latin;
        return "";
    }

    private String thaiDisplay(String word,JSONObject entry){
        ThaiReading.Reading user=userThaiReading(word,entry);
        if(user!=null)return user.roman;
        List<ThaiReading.Reading> alternatives=thaiAlternatives(word);
        if(!alternatives.isEmpty())return ThaiReading.alternatives(alternatives);
        ThaiReading.Reading ref=ThaiReading.starter(word);
        if(ref!=null)return ref.roman;
        String assembled=ThaiReading.compound(word,thaiLexicon);
        return assembled.isEmpty()?scriptHint(word):"≈ "+assembled;
    }

    private String readingFor(String word,String language,JSONObject entry){
        if(ThaiReading.thai(word))return thaiDisplay(word,entry);
        if(entry!=null&&!entry.optString("pronunciation").isEmpty())return clip(entry.optString("pronunciation"),100);
        if(english!=null&&locale(language).getLanguage().equals("en")){
            String ipa=english.lookup(word);
            if(!ipa.isEmpty())return ipa;
        }
        if(word.codePoints().anyMatch(c->Character.isLetter(c)&&Character.UnicodeScript.of(c)!=Character.UnicodeScript.LATIN))
            return scriptHint(word);
        return "";
    }

    private void bindReading(TextView view,String word,String language,JSONObject entry){
        Runnable paint=()->{
            String hint=readingFor(word,language,entry);
            view.setText(hint.isEmpty()?word:thaiHeading(word,hint));
            view.setIncludeFontPadding(true);
        };
        paint.run();
        if((thaiDictionaryBusy||english==null)&&readingBindings.size()<100)
            readingBindings.add(()->{if(view.isAttachedToWindow())paint.run();});
    }

    private TextView thaiLabel(String value,int size,int color){
        TextView view=text(value,size,color,false);
        if(ThaiReading.thai(value)&&value.length()<=300){
            String example=DictionarySearch.exampleReading(value);
            if(!example.isEmpty()){view.setText(thaiHeading(value,example));view.setIncludeFontPadding(true);}
            else bindReading(view,value,"Thai",null);
        }
        return view;
    }

    private void lookupRow(LinearLayout col,String word,String meaning,Runnable action){
        LinearLayout row=horizontal();row.setMinimumHeight(d(48));
        row.setPadding(0,d(8),0,d(8));
        weight(row,thaiLabel(word,Design.BODY,ink));
        if(!meaning.isEmpty()){
            space(row,8);
            TextView translation=thaiLabel(meaning,Design.LABEL,muted);
            translation.setMaxWidth(d(128));row.addView(translation);
        }
        space(row,8);row.addView(new Glyph("next",muted),new LinearLayout.LayoutParams(d(16),d(16)));
        touch(row,Color.TRANSPARENT,Design.RADIUS,action);add(col,row);
    }

    private String toneCaption(String word,JSONObject entry){
        ThaiReading.Reading manual=userThaiReading(word,entry);
        if(manual!=null)return manual.tones+" · Your reading";
        List<ThaiReading.Reading> refs=thaiAlternatives(word);
        if(refs.size()>1)return "Multiple readings · listen for context";
        ThaiReading.Reading ref=thaiReference(word);
        if(ref==null)return "≈ Approximate spelling · listen to check";
        return ref.tones+(refs.isEmpty()?" · Starter":" · Wiktionary");
    }

    private void readingCaption(LinearLayout parent,String word,String lang,JSONObject entry){
        TextView caption=text("",Design.CAPTION,muted,false);
        Runnable render=()->{
            if(ThaiReading.thai(word))caption.setText(toneCaption(word,entry));
            else if(entry!=null&&!entry.optString("pronunciation").isEmpty())caption.setText(R.string.reading_user_note);
            else if(english!=null&&locale(lang).getLanguage().equals("en")&&!english.lookup(word).isEmpty())
                caption.setText(R.string.reading_english);
            else caption.setText(readingFor(word,lang,null).isEmpty()?R.string.reading_audio:R.string.reading_spell);
        };
        render.run();add(parent,caption);
        if((thaiDictionaryBusy||english==null)&&readingBindings.size()<100)
            readingBindings.add(()->{if(caption.isAttachedToWindow())render.run();});
    }
    private CharSequence thaiHeading(String word,String reading){String text=word+"  ("+LearnerReading.display(word,reading)+")";SpannableString span=new SpannableString(text);span.setSpan(new android.text.style.RelativeSizeSpan(.84f),word.length(),text.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);span.setSpan(new android.text.style.MetricAffectingSpan(){public void updateDrawState(TextPaint p){p.setTypeface(type().face("latin_sans",400));}public void updateMeasureState(TextPaint p){p.setTypeface(type().face("latin_sans",400));}},word.length(),text.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);span.setSpan(new android.text.style.ForegroundColorSpan(muted),word.length(),text.length(),Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);return span;}
    private String thaiSearch(JSONObject j){if(!isThai(j.optString("source")))return "";String w=j.optString("word");StringBuilder b=new StringBuilder(thaiDisplay(w,j));String readable=learnerSound(j);if(readable.isEmpty())readable=LearnerReading.display(w,b.toString());b.append(' ').append(readable).append(' ').append(LearnerReading.search(readable));for(ThaiReading.Reading r:thaiAlternatives(w))b.append(' ').append(r.roman).append(' ').append(r.manual).append(' ').append(r.tones);ThaiReading.Reading ref=thaiReference(w);if(ref!=null)b.append(' ').append(ref.manual);return b.toString();}
    private void addThaiDetail(LinearLayout col,String word,JSONObject j){ThaiReading.Reading user=userThaiReading(word,j);List<ThaiReading.Reading> alt=thaiAlternatives(word);ThaiReading.Reading ref=user!=null?user:thaiReference(word);if(ref!=null){String origin=user!=null?"User-entered":alt.size()==1?"Wiktionary":"Starter · unverified";add(col,text((screen==1?ref.roman+"  ·  ":"")+ref.tones+"  ·  "+origin,Design.CAPTION,muted,false));if(screen==1&&!ref.ipa.isEmpty())add(col,text("IPA: /"+ref.ipa+"/",Design.CAPTION,muted,false));}else if(alt.size()>1){int n=0;for(ThaiReading.Reading r:alt){if(n++>=4)break;add(col,text(r.roman+"  ·  "+r.tones,Design.LABEL,muted,false));}if(alt.size()>4)add(col,text("More readings in dictionary source",Design.CAPTION,muted,false));add(col,text("Ambiguous · choose a checked reading in the entry editor",Design.CAPTION,muted,false));}else{add(col,text("Approximate spelling · listen or add your own reading",Design.CAPTION,muted,false));}if(j!=null&&!j.optString("pronunciation").isEmpty()&&screen!=2)add(col,text("Pronunciation note (unverified): "+j.optString("pronunciation"),Design.CAPTION,muted,false));}
    private String thaiDictionaryLabel(){return thaiDictionaryBusy?"Loading…":thaiLexicon.isEmpty()?"Not downloaded":thaiLexicon.size()+" entries";}
    private File thaiDictionaryFile(){return new File(getFilesDir(),"thai-pronunciation-2022.tsv");}
    private void thaiDictionaryMenu(){String[] labels={thaiLexicon.isEmpty()?"Download pronunciation dictionary":"Refresh pronunciation dictionary","Dictionary source & credits","Data licence","Tone notation guide"};actionMenu("Thai pronunciation",new String[]{"download","book","file-text","audio"},labels,n->{if(n==0){confirmSheet("Download pronunciation dictionary?","Download the public Wiktionary-derived IPA dataset from GitHub (up to 12 MB). No book text, vocabulary or API key is sent. The dictionary is stored on your phone for offline lookup. An offline copy is included. Approximate spellings are marked ≈.","Download",()->loadThaiDictionary(true));}if(n==1)openUrl(ThaiReading.SOURCE);if(n==2)openUrl(ThaiReading.LICENSE);if(n==3)toneGuide();});}
    private void toneGuide(){
        LinearLayout form=studioForm();
        groupTitle(form,"Syllable tones");
        add(form,text("A mark above the vowel shows the tone of each syllable. Sentence melody can vary.",Design.BODY,ink,false));
        gap(form,12);
        String[] tones={"Mid","Low","Falling","High","Rising"};
        String[] marks={"ā","à","â","á","ǎ"};
        for(int n=0;n<tones.length;n++){
            LinearLayout row=horizontal();row.setMinimumHeight(d(Design.ROW));
            weight(row,text(tones[n],Design.BODY,ink,false));
            row.addView(text(marks[n],Design.WORD,accent,true));add(form,row);
            if(n<tones.length-1)divider(form);
        }
        gap(form,20);groupTitle(form,"Vowels and consonants");
        add(form,text("Doubled vowels are long. The symbols ɔ, ɛ, ə and ʉ distinguish vowel sounds.",Design.BODY,ink,false));
        gap(form,10);add(form,text("Say kh, ph, th and ch with a puff of air. Say j without it. The letter y is the y sound. An apostrophe marks a glottal stop.",Design.BODY,ink,false));
        formSheet("Tone notation",form,"Done",Dialog::dismiss);
    }
    private void loadThaiDictionary(boolean download){File file=thaiDictionaryFile();if(thaiDictionaryBusy)return;thaiDictionaryBusy=true;if(thaiDictionaryStatus!=null)thaiDictionaryStatus.setText(thaiDictionaryLabel());if(download)toast("Downloading Thai pronunciation dictionary…");io.execute(()->{File temp=new File(getFilesDir(),"thai-pronunciation.tmp");try{File input=file;if(download){java.net.HttpURLConnection c=(java.net.HttpURLConnection)new java.net.URL(ThaiReading.DOWNLOAD).openConnection();c.setConnectTimeout(15000);c.setReadTimeout(20000);try{if(c.getResponseCode()!=200)throw new IOException("Download unavailable");try(InputStream in=c.getInputStream();OutputStream out=new FileOutputStream(temp)){byte[] buf=new byte[8192];long total=0;int n;while((n=in.read(buf))!=-1){total+=n;if(total>12*1024*1024)throw new IOException("Dictionary exceeds size limit");out.write(buf,0,n);}}}finally{c.disconnect();}input=temp;}Map<String,List<ThaiReading.Reading>> parsed=bundledThai();
            if(input.isFile()){
                try(Reader r=new InputStreamReader(new FileInputStream(input),StandardCharsets.UTF_8)){
                    Map<String,List<ThaiReading.Reading>> additional=ThaiReading.parse(r);
                    if(additional.size()<100)throw new IOException("No usable dictionary data");
                    parsed.putAll(additional);
                }catch(IOException ex){if(download)throw ex;}
            }
            if(download){if(!temp.renameTo(file))throw new IOException("Could not save dictionary");}thaiLexicon=parsed;runOnUiThread(()->{thaiDictionaryBusy=false;if(isDestroyed()||isFinishing())return;if(thaiDictionaryStatus!=null)thaiDictionaryStatus.setText(thaiDictionaryLabel());refreshReadings();if(screen==2&&dictionaryTab==0&&download)showWords();if(download)toast("Thai dictionary ready: "+parsed.size()+" entries");});}catch(Exception e){temp.delete();runOnUiThread(()->{thaiDictionaryBusy=false;if(isDestroyed()||isFinishing())return;if(thaiDictionaryStatus!=null)thaiDictionaryStatus.setText(thaiDictionaryLabel());if(download)toast("Dictionary unavailable: "+e.getMessage());});}});}
    // Offline lexical packs: downloads and imports use a worker separate from the AI queue.
    private static final int DICT_IMPORT=91;
    private LocalDictionaries localDictionaries;
    private final ExecutorService dictionaryIo=Executors.newSingleThreadExecutor();
    private boolean dictionaryBusy=false;
    private void dictionaryManager(){
        ToolMenu menu=new ToolMenu("Download dictionaries");
        List<LocalDictionaries.Pack> catalogue=new ArrayList<>(Arrays.asList(LocalDictionaries.BUILTIN));
        catalogue.addAll(LocalDictionaries.Catalogue.packs.values());
        menu.group(study.label());
        boolean match=false;
        for(LocalDictionaries.Pack p:catalogue)if(p.source.equals(study.from)&&p.target.equals(study.to)){
            match=true;boolean installed=localDictionaries.installed(p);
            menu.item(installed?"book":"download",p.name+(installed?" · Installed":p==PaliDictionary.PACK?" · 22 MB":p==LocalDictionaries.SINHALA?" · 5.5 MB":p==LocalDictionaries.PARALLEL?" · 10 MB":""),true,()->dictionaryPackMenu(p));
        }
        if(!match)add(menu.rows,text("No download for this pair yet. Browse other languages or import a dictionary.",14,muted,false));
        menu.item("languages","Browse all languages",true,()->browsePacks(catalogue));
        menu.group("More sources");
        menu.item("file-up","Import a dictionary",true,this::customDictionary);
        menu.item("search","Find more dictionaries",true,()->actionMenu("Dictionary catalogues",new String[]{"book","book","book","search"},
            new String[]{"FreeDict · bilingual dictionaries","WikDict · multilingual dictionaries","Digital Pāḷi Dictionary","Longdo · online lookup"},
            x->openUrl(new String[]{"https://freedict.org/downloads/","https://www.wikdict.com/page/download","https://digitalpalidictionary.github.io/","https://dict.longdo.com/"}[x])));
        boolean first=true;
        for(LocalDictionaries.Pack p:localDictionaries.packs())if(localDictionaries.installed(p)&&
                (p.url.isEmpty()||!p.source.equals(study.from)||!p.target.equals(study.to))){
            if(first)menu.group("Also installed");
            first=false;menu.item("book",p.label(),true,()->dictionaryPackMenu(p));
        }
        menu.show();
    }
    private void browsePacks(List<LocalDictionaries.Pack> packs){
        Map<String,List<LocalDictionaries.Pack>> groups=new TreeMap<>();
        for(LocalDictionaries.Pack p:packs)groups.computeIfAbsent(StudyProfile.name(p.source),k->new ArrayList<>()).add(p);
        LinearLayout form=studioForm(),rows=vertical();
        EditText query=shelfSearch("Search languages","");
        add(form,clearableSearch(query));add(form,rows);
        Dialog[] sheet=new Dialog[1];
        java.util.function.Consumer<String> render=q->{
            rows.removeAllViews();
            for(String language:groups.keySet())if(language.toLowerCase(Locale.ROOT).contains(q.trim().toLowerCase(Locale.ROOT))){
                List<LocalDictionaries.Pack> entries=groups.get(language);
                groupRow(rows,language,entries.size()==1?StudyProfile.name(entries.get(0).target):entries.size()+" dictionaries",()->{
                    sheet[0].dismiss();ToolMenu choices=new ToolMenu(language);
                    entries.sort(Comparator.comparing(p->StudyProfile.name(p.target)));
                    for(LocalDictionaries.Pack p:entries){
                        boolean installed=localDictionaries.installed(p);
                        choices.item(installed?"book":"download",StudyProfile.name(p.target)+" · "+p.name+(installed?" · Installed":""),true,()->dictionaryPackMenu(p));
                    }
                    choices.show();
                });
            }
            if(rows.getChildCount()==0)add(rows,text("No matching language. Try importing a dictionary.",14,muted,false));
        };
        render.accept("");watchField(query,v->render.accept(v));
        sheet[0]=formSheet("Language to learn",form,"Done",Dialog::dismiss);
    }
    private void dictionaryPackMenu(LocalDictionaries.Pack p){
        if(p==PaliDictionary.PACK){
            ToolMenu info=new ToolMenu("Digital Pāḷi Dictionary");
            boolean ready=localDictionaries.installed(p);
            info.group("Bodhirasa Bhikkhu  ·  "+(ready?"Installed":"Optional"));
            add(info.rows,text("The main Pāli → English dictionary. Search offline in Roman, Sinhala, Thai or Devanagari script.",14,ink,false));
            gap(info.rows,10);
            if(!ready){
                add(info.rows,text("22 MB download  ·  98 MB installed",13,muted,false));
                gap(info.rows,14);
                add(info.rows,action("Download dictionary",true,()->{info.dialog.dismiss();runDictionaryInstall(p,null);}));
            }else if(study.id.equals("pi:en"))info.item("search","Look up a Pāli word",true,()->{dictionaryTab=0;lookupQuery="";showWords();});
            info.group("Source and licence");
            add(info.rows,text(p.credit,13,muted,false));
            info.item("book","Original release",true,()->openUrl(PaliDictionary.SITE));
            info.item("file-text","Read licence",true,()->openUrl(PaliDictionary.TERMS));
            if(ready){
                divider(info.rows);
                info.item("trash-2","Remove offline dictionary",true,()->confirmSheet("Remove dictionary?",
                    "Only the downloaded dictionary will be removed. Your words and lesson progress will stay here.","Remove",()->{
                        try{localDictionaries.remove(p);toast("Dictionary removed");}
                        catch(IOException e){toast("Could not remove this dictionary");}
                    }));
            }
            info.show();return;
        }
        boolean has=localDictionaries.installed(p);ArrayList<String> labels=new ArrayList<>();ArrayList<Runnable> commands=new ArrayList<>();if(!p.url.isEmpty()){labels.add(has?"Refresh pack":"Download pack");commands.add(()->alert().setTitle("Download dictionary?").setMessage(p.label()+"\n\n"+p.credit+"\n\nDownloads data to this device for offline use. Review the source terms before continuing.").setNeutralButton("Source terms",(a,b)->openUrl(p==LocalDictionaries.SINHALA?SinhalaData.PROJECT:p==LocalDictionaries.PARALLEL?SinhalaData.DATASET+"/blob/main/LICENSE":p.id.startsWith("wikdict-")?"https://creativecommons.org/licenses/by-sa/4.0/":p.id.startsWith("lex-")?"https://github.com/brianbv/lexitron-data/blob/main/LICENSE.txt":"https://en.wiktionary.org/wiki/Wiktionary:Copyrights")).setNegativeButton("Cancel",null).setPositiveButton("Download",(a,b)->runDictionaryInstall(p,null)).show());}labels.add("Source & licence");commands.add(()->{LinearLayout form=studioForm();TextView details=text(localDictionaries.credits(p),Design.BODY,ink,false);details.setTextIsSelectable(true);add(form,details);Dialog dlg=new Dialog(this);dlg.requestWindowFeature(Window.FEATURE_NO_TITLE);LinearLayout shell=vertical();shell.setBackground(sheetShape());LinearLayout head=horizontal();head.setPadding(d(16),d(8),d(8),0);weight(head,text("Source & licence",Design.SECTION,ink,true));head.addView(iconButton("close","Close",dlg::dismiss));add(shell,head);shell.addView(studioScroll(form),new LinearLayout.LayoutParams(-1,0,1));dlg.setContentView(shell);showSheet(dlg,getResources().getDisplayMetrics().heightPixels*75/100);});if(has){labels.add("Remove downloaded pack");commands.add(()->confirmSheet("Remove dictionary?","Saved vocabulary is retained.","Remove",()->{if(dictionaryBusy){toast("A dictionary operation is running");return;}try{localDictionaries.remove(p);toast("Dictionary removed");reloadSegmentationLexicon();}catch(Exception e){toast(e.getMessage());}}));}ToolMenu menu=new ToolMenu(p.name);
        if(p==LocalDictionaries.SINHALA||p==LocalDictionaries.PARALLEL){
            add(menu.rows,text(p==LocalDictionaries.SINHALA?
                "Look up over 72,000 Sinhala words and phrases offline. When the spelling differs, you may see a possible base form.":
                "Extra suggestions from paired Sinhala and English words. Some matches are approximate. Check them in context.",14,ink,false));
            gap(menu.rows,12);
        }
        int action=0;
        if(!p.url.isEmpty()){menu.item("download",labels.get(action),true,commands.get(action));action++;}
        menu.item("file-text",labels.get(action),true,commands.get(action));
        if(has){divider(menu.rows);menu.item("trash-2",labels.get(action+1),true,commands.get(action+1));}
        menu.show();}
    private void customDictionary(){if(dictionaryBusy){toast("A dictionary operation is running");return;}LinearLayout form=studioForm();EditText name=studioField(form,"Dictionary name","",false),source=studioField(form,"Source language (ISO code)",study.from,false),target=studioField(form,"Target language (ISO code)",study.to,false),credit=studioField(form,"Source / attribution / licence","",true);String[] formats={"TSV","CSV","TEI","JSONL","StarDict ZIP"};final String[] format={formats[0]};TextView type=link("Format · TSV",()->{});type.setOnClickListener(v->pickOption("Dictionary format",formats,x->{format[0]=x;type.setText("Format · "+x);}));add(form,type);add(form,text("UTF-8 TSV/CSV: word, meaning, optional part of speech, optional details. TEI: uncompressed XML or gzip. JSONL: Wiktionary senses with glosses (target must match the edition). StarDict ZIP: one .ifo/.idx/.dict or .dict.dz pack, single text field (m/h/g). Only import data you are permitted to use.",Design.CAPTION,muted,false));formSheet("Import dictionary",form,dlg->{String n=name.getText().toString().trim(),src=DictionaryFormats.language(source.getText().toString()),dst=DictionaryFormats.language(target.getText().toString()),c=credit.getText().toString().trim();if(n.isEmpty()||!src.matches("[a-z]{2,3}")||!dst.matches("[a-z]{2,3}")||c.isEmpty()){toast("Enter a name, ISO language codes and source/licence");return;}prefs.edit().putString("dict:pendingName",n).putString("dict:pendingSource",src).putString("dict:pendingTarget",dst).putString("dict:pendingCredit",c).putString("dict:pendingFormat",format[0]).apply();dlg.dismiss();Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).setType("*/*").addCategory(Intent.CATEGORY_OPENABLE);startActivityForResult(pick,DICT_IMPORT);});}
    private void importDictionaryResult(android.net.Uri uri){String name=prefs.getString("dict:pendingName",""),source=prefs.getString("dict:pendingSource",""),target=prefs.getString("dict:pendingTarget",""),credit=prefs.getString("dict:pendingCredit",""),format=prefs.getString("dict:pendingFormat","");if(name.isEmpty()||source.isEmpty()||target.isEmpty()||credit.isEmpty()){toast("Missing import details; reopen dictionary import");return;}LocalDictionaries.Pack p=new LocalDictionaries.Pack("custom-"+UUID.randomUUID(),name,source,target,format,"",credit);runDictionaryInstall(p,uri);}
    private void runDictionaryInstall(LocalDictionaries.Pack p,android.net.Uri uri){if(dictionaryBusy){toast("A dictionary operation is running");return;}dictionaryBusy=true;Dialog progress=new Dialog(this);progress.requestWindowFeature(Window.FEATURE_NO_TITLE);LinearLayout status=studioForm();add(status,text("Preparing dictionary",16,ink,false));add(status,text(p==PaliDictionary.PACK?"Downloading and checking Digital Pāḷi Dictionary…":"Downloading or importing and indexing entries…",13,muted,false));ProgressBar spinner=new ProgressBar(this,null,android.R.attr.progressBarStyleSmall);add(status,spinner);status.setBackground(sheetShape());progress.setContentView(status);progress.setCancelable(false);showSheet(progress,d(180));dictionaryIo.execute(()->{try{int count;if(uri==null)count=localDictionaries.installRemote(p);else try(InputStream in=getContentResolver().openInputStream(uri)){if(in==null)throw new IOException("Cannot open dictionary file");count=localDictionaries.install(p,in,p.credit,false);}final int n=count;runOnUiThread(()->{dictionaryBusy=false;if(isDestroyed()||isFinishing())return;progress.dismiss();toast("Dictionary ready · "+n+" records");reloadSegmentationLexicon();if(screen==2&&dictionaryTab==0)showWords();});}catch(Exception e){runOnUiThread(()->{dictionaryBusy=false;if(isDestroyed()||isFinishing())return;progress.dismiss();toast("Dictionary unavailable: "+e.getMessage());});}});}
}
