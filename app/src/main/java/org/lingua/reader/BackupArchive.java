package org.lingua.reader;
import java.io.*;
import java.util.*;
import java.util.zip.*;

/** Portable local backups. Never accept arbitrary paths or unbounded ZIP entries. */
final class BackupArchive {
    static final long TOTAL=64L*1024*1024, SINGLE=12_000_000; static final int COUNT=10000;
    static boolean allowed(String s){return s.equals("manifest.json")||s.matches("books/[0-9a-fA-F-]{36}\\.json")||s.matches("offline-translations/[A-Za-z0-9_-]{20,128}\\.txt")||s.matches("(?:cover|reader)-[0-9a-fA-F-]{36}\\.(?:jpg|ttf|otf)");}
    static void transfer(InputStream in,OutputStream out,long[] total)throws IOException{byte[] buf=new byte[16384];long size=0;int n;while((n=in.read(buf))!=-1){size+=n;total[0]+=n;if(size>SINGLE||total[0]>TOTAL)throw new IOException("Backup exceeds size limit");out.write(buf,0,n);}}
    static boolean visual(String path){
        return path.matches("visuals/[0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12}\\.jpg");
    }
    static void write(OutputStream output,File root,byte[] manifest)throws IOException{
        write(output,root,manifest,Collections.emptyMap());
    }
    static void write(OutputStream output,File root,byte[] manifest,Map<String,File> visuals)throws IOException{
        try(ZipOutputStream zip=new ZipOutputStream(output)){long[] total={0};int count=1;zip.putNextEntry(new ZipEntry("manifest.json"));transfer(new ByteArrayInputStream(manifest),zip,total);zip.closeEntry();
            ArrayList<File> files=new ArrayList<>();File[] top=root.listFiles();if(top!=null)for(File f:top){if(f.isFile())files.add(f);else if(f.getName().equals("books")||f.getName().equals("offline-translations")){File[] children=f.listFiles();if(children!=null)Collections.addAll(files,children);}}
            for(File f:files){String name=root.toURI().relativize(f.toURI()).getPath();if(!f.isFile()||!allowed(name)||name.equals("manifest.json"))continue;if(++count>COUNT)throw new IOException("Too many backup entries");zip.putNextEntry(new ZipEntry(name));try(InputStream in=new FileInputStream(f)){transfer(in,zip,total);}zip.closeEntry();}
            // Only explicitly selected attachments. Never enumerate the private photo directory.
            for(Map.Entry<String,File> item:visuals.entrySet()){
                File file=item.getValue();
                if(!visual(item.getKey())||!item.getKey().equals("visuals/"+file.getName())||
                        !file.isFile()||file.length()>6_000_000||++count>COUNT)throw new IOException("Invalid dictionary picture");
                zip.putNextEntry(new ZipEntry(item.getKey()));
                try(InputStream in=new FileInputStream(file)){transfer(in,zip,total);}
                zip.closeEntry();
            }
        }
    }
    static Map<String,File> extract(InputStream input,File stage)throws IOException{
        LinkedHashMap<String,File> files=new LinkedHashMap<>();long[] total={0};try(ZipInputStream zip=new ZipInputStream(input)){ZipEntry e;while((e=zip.getNextEntry())!=null){String name=e.getName();if(e.isDirectory()||(!allowed(name)&&!visual(name))||files.containsKey(name)||files.size()>=COUNT)throw new IOException("Invalid backup entry");File f=new File(stage,"entry-"+files.size());try(OutputStream out=new FileOutputStream(f)){transfer(zip,out,total);}files.put(name,f);zip.closeEntry();}}
        if(!files.containsKey("manifest.json"))throw new IOException("Missing backup manifest");return files;
    }
    static void copyNew(File source,File dest)throws IOException{if(dest.exists())return;File parent=dest.getParentFile();if(!parent.isDirectory()&&!parent.mkdirs())throw new IOException("Cannot create data folder");File temp=File.createTempFile("restore-",".tmp",parent);try{try(InputStream in=new FileInputStream(source);OutputStream out=new FileOutputStream(temp)){transfer(in,out,new long[]{0});}if(!dest.exists()&&!temp.renameTo(dest))throw new IOException("Cannot restore file");}finally{temp.delete();}}
}
