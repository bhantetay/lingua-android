package org.lingua.reader;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;

final class ReleaseNotes {
    static final String FILE="whats-new.txt";
    static List<String[]> read(InputStream source)throws IOException{
        List<String[]> items=new ArrayList<>();
        try(BufferedReader lines=new BufferedReader(new InputStreamReader(source,StandardCharsets.UTF_8))){
            for(int i=0;i<4;i++){
                String title=lines.readLine(),body=lines.readLine();
                if(title==null||body==null)break;
                if(!title.trim().isEmpty()&&!body.trim().isEmpty()&&title.length()<=60&&body.length()<=200)
                    items.add(new String[]{title.trim(),body.trim()});
            }
        }
        return items;
    }
    // Only called after the Android package signature and version have been checked.
    static List<String[]> downloaded(File file){
        try(ZipFile apk=new ZipFile(file)){
            ZipEntry e=apk.getEntry("assets/"+FILE);
            if(e!=null&&e.getSize()>0&&e.getSize()<=8192)return read(apk.getInputStream(e));
        }catch(IOException ignored){}
        return Collections.emptyList();
    }
}
