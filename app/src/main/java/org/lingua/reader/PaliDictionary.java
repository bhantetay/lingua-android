package org.lingua.reader;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.*;
import java.util.*;

/** Read-only index derived from DPD. Downloaded only after an explicit user action. */
final class PaliDictionary {
    static final String RELEASE="v0.4.20261124";
    static final String DOWNLOAD="https://github.com/bhantetay/lingua-android/releases/download/dpd-20261124-1/DPD-20261124.sqlite.gz";
    private static final String SHA256="sha256:51ec3abaa610f1c66238273af443a4dc10145f835f63e406fb62ad1f4c3ea114";
    static final String SITE="https://github.com/digitalpalidictionary/dpd-db/releases/tag/"+RELEASE;
    static final String TERMS="https://creativecommons.org/licenses/by-nc-sa/4.0/";
    static final LocalDictionaries.Pack PACK=new LocalDictionaries.Pack("dpd","Digital Pāḷi Dictionary","pi","en","DPD",DOWNLOAD,
        "Bodhirasa Bhikkhu · Digital Pāḷi Dictionary · "+RELEASE+"\n"+SITE+
        "\nLingua offline adaptation. Selected fields, indexed forms and normalised spellings. CC BY-NC-SA 4.0 · "+TERMS);

    private final File dbFile;
    PaliDictionary(File file){dbFile=file;}

    int install()throws Exception{
        File dir=dbFile.getParentFile();
        File raw=File.createTempFile("pali-",".gz",dir);
        try{
            String digest=OnlineBooks.downloadAsset(DOWNLOAD,"",raw,22231149L,n->{});
            if(!SHA256.equalsIgnoreCase(digest))throw new IOException("Dictionary checksum mismatch");
            File temp=File.createTempFile("pali-",".part",dir);
            try{
                try(InputStream in=LocalDictionaries.decoded(new FileInputStream(raw));OutputStream out=new FileOutputStream(temp)){
                    byte[] bytes=new byte[65536];
                    int n;
                    while((n=in.read(bytes))!=-1){
                        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
                        out.write(bytes,0,n);
                    }
                }
                int count;
                try(SQLiteDatabase db=openFile(temp);Cursor c=db.rawQuery("SELECT COUNT(*) FROM entries",null)){
                    if(!c.moveToFirst()||c.getInt(0)!=89860)throw new IOException("Incomplete dictionary");
                    count=c.getInt(0);
                }
                if(!temp.renameTo(dbFile))throw new IOException("Cannot save Pāli dictionary");
                return count;
            }finally{temp.delete();}
        }finally{raw.delete();}
    }
    private SQLiteDatabase openFile(File file){
        return SQLiteDatabase.openDatabase(file.getPath(),null,SQLiteDatabase.OPEN_READONLY|SQLiteDatabase.NO_LOCALIZED_COLLATORS);
    }

    static String key(String word){
        return DictionaryFormats.key(word).replace('ṁ','ṃ').replace("\u200d","").replace("\u200c","");
    }
    List<LocalDictionaries.Hit> lookup(String word)throws IOException{
        List<LocalDictionaries.Hit> hits=new ArrayList<>();
        try(SQLiteDatabase db=openFile(dbFile);Cursor forms=db.rawQuery("SELECT ids FROM forms WHERE k=?",new String[]{key(word)})){
            if(!forms.moveToFirst())return hits;
            Set<String> ids=new LinkedHashSet<>(Arrays.asList(forms.getString(0).split(",")));
            for(String id:ids){
                if(hits.size()>=60)break;
                try(Cursor c=db.rawQuery("SELECT head,meaning,pos,detail FROM entries WHERE id=?",new String[]{id})){
                    if(c.moveToFirst())hits.add(new LocalDictionaries.Hit(c.getString(0),c.getString(1),c.getString(2),c.getString(3)));
                }
            }
        }
        return hits;
    }

    List<String> suggest(String prefix){
        String k=key(prefix);
        List<String> words=new ArrayList<>();
        if(k.isEmpty())return words;
        try(SQLiteDatabase db=openFile(dbFile);Cursor rows=db.rawQuery("SELECT k FROM forms WHERE k>=? ORDER BY k LIMIT 6",new String[]{k})){
            while(rows.moveToNext()&&rows.getString(0).startsWith(k))words.add(rows.getString(0));
        }
        return words;
    }
}
