package org.lingua.reader;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteStatement;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.GZIPInputStream;

/** One immutable indexed database per pack, atomic replacement, read-only lookup. */
final class LocalDictionaries {
    static final String LEX_BASE="https://raw.githubusercontent.com/brianbv/lexitron-data/main/";
    static final String LEX_CREDIT="This product is created by the adaptation of LEXiTRON developed by NECTEC (http://www.nectec.or.th/).";
    static final String WIKI_CREDIT="Wiktionary contributors; data extracted by Wiktextract / Kaikki.org. CC BY-SA 4.0; https://en.wiktionary.org/wiki/Wiktionary:Copyrights";
    static final long MAX=192L*1024*1024;
    static final class Pack {final String id,name,source,target,format,url,credit;Pack(String id,String n,String s,String t,String f,String u,String c){this.id=id;name=n;source=s;target=t;format=f;url=u;credit=c;}String label(){return StudyProfile.name(source)+" → "+StudyProfile.name(target)+" · "+name;}}
    static final Pack SINHALA=new Pack("osdb-si-en","Open Sinhala Dictionary","si","en","OSDB",SinhalaData.OPEN,
        "Open Sinhala Database · Navinda Pramod Dissanayake. Direct download from the author. The OSDB project lists MIT. The separate data repository has no standalone licence. "+SinhalaData.PROJECT);
    static final Pack PARALLEL=new Pack("pairs-si-en","Sinhala word suggestions","si","en","PAIRS",SinhalaData.PAIRS,
        "Sinhala-English Parallel Word Dictionary Dataset · Kasun Wickramasinghe and Nisansa de Silva (2023). Filtered V2, reversed for Sinhala lookup. MIT · © 2023 kasunw22. "+SinhalaData.DATASET);
    static final Pack[] BUILTIN={SINHALA,PARALLEL,PaliDictionary.PACK,new Pack("lex-th-en","LEXiTRON · NECTEC","th","en","TH",LEX_BASE+"telex.utf-8",LEX_CREDIT),new Pack("lex-en-th","LEXiTRON · NECTEC","en","th","EN",LEX_BASE+"etlex.utf-8",LEX_CREDIT),new Pack("wiki-th-en","Wiktionary · Kaikki","th","en","JSONL","https://kaikki.org/dictionary/Thai/kaikki.org-dictionary-Thai.jsonl",WIKI_CREDIT)};
    // Snapshot of the recommended WikDict catalogue. Keep unavailable packs off the lookup path.
    static final class Catalogue {
        static final Map<String,Pack> packs=new LinkedHashMap<>();
        static {
            for(String pair:"bn:Bengali da:Danish fa:Persian gu:Gujarati he:Hebrew hi:Hindi id:Indonesian km:Khmer kn:Kannada lo:Lao ml:Malayalam mr:Marathi ms:Malay my:Burmese ne:Nepali pa:Punjabi pi:Pali sa:Sanskrit si:Sinhalese sw:Swahili ta:Tamil te:Telugu tl:Tagalog ur:Urdu vi:Vietnamese".split(" ")){
                String[] fields=pair.split(":");String code=fields[0],name=fields[1],id="wiki-"+code+"-en";
                packs.put(id,new Pack(id,"Wiktionary · Kaikki",code,"en","JSONL",
                    "https://kaikki.org/dictionary/"+name+"/kaikki.org-dictionary-"+name+".jsonl",WIKI_CREDIT));
            }
            String[] directions={
                "bul deu eng",
                "cat bul ces dan deu ell eng est fin fra gle ind ita jpn lat lit nld pol por rus spa swe tur",
                "ces bul cat dan deu ell eng est fin fra gle ind ita jpn lat lit nld nor pol por rus spa swe tur zho",
                "dan bul cat ces deu eng fin fra jpn nld pol rus spa swe tur",
                "deu bul cat ces dan ell eng est fin fra gle ind ita jpn kur lat lit mlg nld nor pol por rus spa swe tur zho",
                "ell bul cat ces dan deu eng est fin fra gle ind ita jpn lat lit nld nor pol por rus spa swe tur zho",
                "eng bul cat ces dan deu ell est fin fra gle ind ita jpn kur lat lit nld nor pol por rus spa swe tur zho",
                "est cat deu eng fin fra ita jpn rus spa",
                "fin bul cat ces dan deu ell eng est fra gle ind ita jpn lat lit nld nor pol por rus spa swe tur zho",
                "fra bul cat ces dan deu ell eng est fin gle ind ita jpn lat lit nld nor pol por rus spa swe tur zho",
                "ita bul cat ces dan deu ell eng est fin fra gle ind jpn lat lit nld nor pol por rus spa swe tur",
                "jpn bul cat ces deu eng est fin fra gle ind ita nld nor pol por rus spa swe zho",
                "kur deu eng fin fra ita nld pol por rus spa swe tur zho",
                "nld bul cat ces dan deu ell eng est fin fra gle ind ita jpn lat lit nor pol por rus spa swe tur zho",
                "nor bul cat ces dan deu ell eng est fin fra gle ind ita jpn lat nld pol por rus swe tur",
                "pol bul cat ces dan deu ell eng est fin fra gle ind ita jpn lat lit nld nor por rus spa swe tur zho",
                "por bul cat ces dan deu ell eng est fin fra gle ind ita jpn lat nld nor pol rus spa swe tur",
                "rus bul cat ces dan deu ell eng est fin fra ind ita jpn lat lit nld nor pol por spa swe tur zho",
                "spa bul cat ces dan deu ell eng est fin fra gle ind ita jpn lat lit nld nor pol por rus swe tur zho",
                "swe bul cat ces dan deu ell eng est fin fra gle ind ita jpn lat lit nld nor pol por rus spa tur zho",
                "tur bul cat ces dan deu ell eng est fin fra gle ind ita jpn kur lat lit nld nor pol por rus spa swe",
                "zho cat ces deu eng fin fra ita jpn kur mlg nld nor pol por rus spa swe",
            };
            Map<String,String> languages=new HashMap<>();
            for(String direction:directions){
                String[] codes=direction.split(" ");
                for(int i=1;i<codes.length;i++){
                    String pair=codes[0]+"-"+codes[i],id="wikdict-"+pair;
                    String url="https://download.wikdict.com/dictionaries/tei/recommended/"+pair+".tei";
                    packs.put(id,new Pack(id,"WikDict",languages.computeIfAbsent(codes[0],DictionaryFormats::language),languages.computeIfAbsent(codes[i],DictionaryFormats::language),"TEI",url,
                        "FreeDict + WikDict · Karl Bartel. Wiktionary contributors via DBnary. CC BY-SA 4.0. "+url));
                }
            }
        }
    }
    static final class Hit {final String word,meaning,pos,detail;Hit(String w,String m,String p,String d){word=w;meaning=m;pos=p;detail=d;}}
    final File dir;
    private final android.content.SharedPreferences settings;
    private final PaliDictionary pali;
    LocalDictionaries(Context c){settings=c.getSharedPreferences("lingua",Context.MODE_PRIVATE);dir=new File(c.getFilesDir(),"lexical-packs");pali=new PaliDictionary(file(PaliDictionary.PACK));}
    File file(Pack p){return new File(dir,p.id+".sqlite");}
    boolean installed(Pack p){return file(p).isFile();}
    List<Pack> packs(){List<Pack> r=new ArrayList<>(Arrays.asList(BUILTIN));String[] files=dir.list();
        if(files!=null)for(String file:files)if(file.endsWith(".sqlite")&&file.startsWith("wiki")){
            Pack pack=Catalogue.packs.get(file.substring(0,file.length()-7));if(pack!=null)r.add(pack);
        }
        File[] fs=dir.listFiles((d,n)->n.startsWith("custom-")&&n.endsWith(".sqlite"));if(fs!=null)for(File f:fs){try(SQLiteDatabase db=SQLiteDatabase.openDatabase(f.getPath(),null,SQLiteDatabase.OPEN_READONLY);Cursor c=db.rawQuery("SELECT id,name,src,dst,format,credit FROM metadata",null)){if(c.moveToFirst())r.add(new Pack(c.getString(0),c.getString(1),c.getString(2),c.getString(3),c.getString(4),"",c.getString(5)));}catch(Exception ignored){}}
        r.remove(PARALLEL);r.add(PARALLEL);
        return r;}
    List<Hit> lookup(Pack p,String word)throws Exception{
        if(!installed(p))return Collections.emptyList();
        if(p==PaliDictionary.PACK)return pali.lookup(word);
        String key=DictionaryFormats.key(word);
        List<String> keys=new ArrayList<>();
        keys.add(key);
        if(p.source.equals("si")&&p!=PARALLEL)keys.addAll(SinhalaForms.bases(key));
        List<Hit> hits=new ArrayList<>();
        try(SQLiteDatabase db=SQLiteDatabase.openDatabase(file(p).getPath(),null,SQLiteDatabase.OPEN_READONLY)){
            for(String candidate:keys){
                try(Cursor c=db.rawQuery("SELECT head,meaning,pos,detail FROM entries WHERE k=? ORDER BY rowid LIMIT 60",new String[]{candidate})){
                    while(c.moveToNext())hits.add(new Hit(c.getString(0),c.getString(1),c.getString(2),c.getString(3)));
                }
                if(!hits.isEmpty())break;
            }
        }
        return hits;
    }
    static String source(Pack p,Hit hit,String word){
        return p.source.equals("si")&&!DictionaryFormats.key(hit.word).equals(DictionaryFormats.key(word))
            ?p.label()+" · Possible base form "+hit.word:p.label();
    }
    List<String> suggest(Pack pack,String prefix){
        if(pack==PaliDictionary.PACK)return pali.suggest(prefix);
        String key=DictionaryFormats.key(prefix);
        ArrayList<String> words=new ArrayList<>();
        if(key.isEmpty())return words;
        // Seek into the existing (k,meaning,pos,detail) index and stop at the first mismatch.
        try(SQLiteDatabase db=SQLiteDatabase.openDatabase(file(pack).getPath(),null,SQLiteDatabase.OPEN_READONLY);
            Cursor c=db.rawQuery("SELECT k,head FROM entries WHERE k>=? ORDER BY k LIMIT 48",new String[]{key})){
            while(c.moveToNext()&&words.size()<6){
                if(!c.getString(0).startsWith(key))break;
                String head=c.getString(1);
                if(head!=null&&!head.isEmpty()&&!words.contains(head))words.add(head);
            }
        }
        return words;
    }
    Set<String> thaiHeadwords(){Set<String> heads=new HashSet<>();for(Pack p:packs()){if(!p.source.equals("th")||!installed(p))continue;try(SQLiteDatabase db=SQLiteDatabase.openDatabase(file(p).getPath(),null,SQLiteDatabase.OPEN_READONLY);Cursor c=db.rawQuery("SELECT DISTINCT k FROM entries WHERE length(k) BETWEEN 2 AND 24 LIMIT 200000",null)){while(c.moveToNext()){String w=c.getString(0);if(ThaiSegmentation.thaiWord(w))heads.add(w);if(heads.size()>=250000)return heads;}}catch(Exception ignored){}}return heads;}
    void remove(Pack p)throws IOException{if(installed(p)&&!file(p).delete())throw new IOException("Cannot remove pack");}
    static InputStream bounded(InputStream in){return new FilterInputStream(in){long n;void add(int x)throws IOException{if(x>0&&(n+=x)>MAX)throw new IOException("Dictionary exceeds 192 MB limit");}public int read()throws IOException{int x=super.read();if(x!=-1)add(1);return x;}public int read(byte[] b,int o,int l)throws IOException{int x=super.read(b,o,l);add(x);return x;}};}
    static InputStream decoded(InputStream in)throws IOException{PushbackInputStream p=new PushbackInputStream(bounded(in),2);int a=p.read(),b=p.read();if(b>=0)p.unread(b);if(a>=0)p.unread(a);return a==31&&b==139?bounded(new GZIPInputStream(p)):p;}
    static void download(String url,File dest)throws Exception{HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();c.setConnectTimeout(20000);c.setReadTimeout(40000);c.setInstanceFollowRedirects(false);try{if(c.getResponseCode()!=200)throw new IOException("Download HTTP "+c.getResponseCode());try(InputStream in=bounded(c.getInputStream());OutputStream out=new FileOutputStream(dest)){byte[] buf=new byte[32768];int n;while((n=in.read(buf))!=-1)out.write(buf,0,n);}}finally{c.disconnect();}}
    int installRemote(Pack p)throws Exception{if(!dir.exists()&&!dir.mkdirs())throw new IOException("Cannot create dictionary storage");if(p==PaliDictionary.PACK)return pali.install();File raw=File.createTempFile("dict-",".download",dir),license=null;try{String credit=p.credit;String url=p.url;
        if(p.id.startsWith("lex-")&&url.startsWith(LEX_BASE)){
            String base=SettingRules.mirror(settings.getString("settings:server","Auto"),settings.getString("settings:region","Other"))?
                "https://cdn.jsdelivr.net/gh/brianbv/lexitron-data@main/":LEX_BASE;
            url=base+url.substring(LEX_BASE.length());
            license=File.createTempFile("lic-",".txt",dir);download(base+"LICENSE.txt",license);String terms;try(InputStream in=new FileInputStream(license)){terms=new String(readSmall(in,64000),StandardCharsets.UTF_8);}if(!terms.contains("NECTEC")||!terms.contains("Disclaimer"))throw new IOException("Could not verify source licence");credit+="\n\n"+terms;}download(url,raw);
        if(p==SINHALA||p==PARALLEL)SinhalaData.verify(raw,p==PARALLEL);
        try(InputStream in=new FileInputStream(raw)){return install(p,in,credit,true);}}finally{raw.delete();if(license!=null)license.delete();}}
    static byte[] readSmall(InputStream in,int cap)throws IOException{ByteArrayOutputStream b=new ByteArrayOutputStream();byte[] a=new byte[4096];int n;while((n=in.read(a))!=-1){if(b.size()+n>cap)throw new IOException("File too large");b.write(a,0,n);}return b.toByteArray();}
    int install(Pack p,InputStream raw,String credit,boolean remote)throws Exception{if(!dir.exists()&&!dir.mkdirs())throw new IOException("Cannot create dictionary storage");File tmp=File.createTempFile("index-",".tmp",dir);int[] count={0};try{try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(tmp,null);InputStream in=decoded(raw)){db.execSQL("CREATE TABLE metadata(id TEXT,name TEXT,src TEXT,dst TEXT,format TEXT,credit TEXT)");db.execSQL("INSERT INTO metadata VALUES(?,?,?,?,?,?)",new Object[]{p.id,p.name,p.source,p.target,p.format,credit});db.execSQL("CREATE TABLE entries(k TEXT NOT NULL,head TEXT NOT NULL,meaning TEXT NOT NULL,pos TEXT,detail TEXT, UNIQUE(k,meaning,pos,detail))");db.beginTransaction();try(SQLiteStatement st=db.compileStatement("INSERT OR IGNORE INTO entries VALUES(?,?,?,?,?)")){DictionaryFormats.Sink sink=(w,m,pos,d)->{if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();if(++count[0]>1000000)throw new IOException("Too many entries");st.bindString(1,DictionaryFormats.key(w));st.bindString(2,w);st.bindString(3,m);st.bindString(4,pos);st.bindString(5,d.length()>24000?d.substring(0,24000):d);if(st.executeInsert()==-1)count[0]--;};switch(p.format){
        case "OSDB":SinhalaData.open(in,sink);break;
        case "PAIRS":SinhalaData.pairs(in,sink);break;
        case "TH":case "EN":case "TEI":DictionaryFormats.xml(in,p.format,sink);break;case "JSONL":jsonl(in,p,sink);break;case "StarDict ZIP":StarDictionary.parse(in,dir,sink,x->org.jsoup.Jsoup.parse(x).text());break;case "CSV":case "TSV":DictionaryFormats.delimited(new InputStreamReader(in,StandardCharsets.UTF_8),p.format.equals("CSV")?',':'\t',sink);break;default:throw new IOException("Unsupported dictionary format");}if(count[0]<(remote?100:1))throw new IOException("No usable dictionary entries");db.setTransactionSuccessful();}finally{db.endTransaction();}}if(!tmp.renameTo(file(p)))throw new IOException("Cannot install dictionary index");return count[0];}finally{tmp.delete();}}
    static void jsonl(InputStream in,Pack p,DictionaryFormats.Sink sink)throws Exception{try(BufferedReader r=new BufferedReader(new InputStreamReader(in,StandardCharsets.UTF_8))){String line;while((line=r.readLine())!=null){if(line.trim().isEmpty())continue;if(line.length()>2000000)throw new IOException("JSON entry too large");JSONObject j=new JSONObject(line);String lang=j.optString("lang_code");if(!lang.isEmpty()&&!DictionaryFormats.language(lang).equals(p.source))continue;JSONArray senses=j.optJSONArray("senses");if(senses==null)continue;for(int i=0;i<senses.length();i++){JSONObject s=senses.optJSONObject(i);if(s==null)continue;JSONArray g=s.optJSONArray("glosses");if(g==null)continue;StringBuilder gloss=new StringBuilder();for(int k=0;k<g.length();k++){if(k>0)gloss.append("; ");gloss.append(g.optString(k));}StringBuilder detail=new StringBuilder();JSONArray tags=s.optJSONArray("tags");if(tags!=null&&tags.length()>0){detail.append("Usage: ");for(int k=0;k<tags.length();k++){if(k>0)detail.append(", ");detail.append(tags.optString(k));}}JSONArray sounds=j.optJSONArray("sounds");if(sounds!=null){LinkedHashSet<String> ipa=new LinkedHashSet<>();for(int k=0;k<sounds.length();k++){JSONObject sound=sounds.optJSONObject(k);if(sound!=null&&!sound.optString("ipa").isEmpty())ipa.add(sound.optString("ipa"));}if(!ipa.isEmpty())detail.append("\nSource IPA: ").append(String.join("; ",ipa));}DictionaryFormats.emit(sink,j.optString("word"),gloss.toString(),j.optString("pos"),detail.toString());}}}}
    String credits(Pack p){if(p==PaliDictionary.PACK)return p.credit;if(installed(p))try(SQLiteDatabase db=SQLiteDatabase.openDatabase(file(p).getPath(),null,SQLiteDatabase.OPEN_READONLY);Cursor c=db.rawQuery("SELECT credit FROM metadata",null)){if(c.moveToFirst())return c.getString(0);}catch(Exception ignored){}return p.credit;}
}
