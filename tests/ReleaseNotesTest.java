package org.lingua.reader;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;

public class ReleaseNotesTest {
    public static void main(String[] args)throws Exception {
        File source=new File("app/src/main/assets/"+ReleaseNotes.FILE);
        List<String[]> current=ReleaseNotes.read(new FileInputStream(source));
        assert !current.isEmpty()&&current.size()<=4;
        String title="Pāḷi and Sinhala";
        File tmp=File.createTempFile("notes",".zip");
        try{
            try(ZipOutputStream out=new ZipOutputStream(new FileOutputStream(tmp))){
                out.putNextEntry(new ZipEntry("assets/"+ReleaseNotes.FILE));
                out.write((title+"\nTest release\nUnpaired").getBytes(StandardCharsets.UTF_8));
            }
            List<String[]> items=ReleaseNotes.downloaded(tmp);
            assert items.size()==1&&items.get(0)[0].equals(title);
            assert ReleaseNotes.downloaded(source).isEmpty();
        }finally{tmp.delete();}
        System.out.println("Release note display limits and APK extraction passed");
    }
}
