package org.lingua.reader;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.json.*;

public class ReadingBackupTest {
    interface Check {void run()throws Exception;}
    static void reject(Check check)throws Exception{
        try{check.run();throw new AssertionError("Expected invalid backup");}
        catch(IOException|JSONException expected){}
    }
    static JSONObject mark(String text,int start,int end)throws Exception{
        return new JSONObject().put("book","a").put("id","local").put("hash",text.hashCode())
            .put("at",0).put("start",start).put("end",end);
    }
    public static void main(String[] args)throws Exception{
        String text="🌙 อ่าน පොත";
        Map<String,List<String>> books=Map.of("a",List.of(text));
        JSONArray local=new JSONArray().put(mark(text,0,0));
        JSONArray in=new JSONArray().put(mark(text,0,0)).put(mark(text,3,7)).put(mark(text,0,1))
            .put(mark("changed",0,3)).put(mark(text,0,50)).put(mark(text,0,2).put("book","b"));
        JSONObject data=new JSONObject(new JSONObject().put("marks",in).toString());
        assert ReadingBackup.checkedMarks(new JSONObject()).length()==0;
        assert ReadingBackup.addMarks(local,ReadingBackup.checkedMarks(data),books)==1;
        assert ReadingBackup.addMarks(local,in,books)==0;
        assert local.length()==2&&!local.getJSONObject(1).getString("id").equals("local");
        assert ReadingBackup.addMarks(new JSONArray(),in,books)==2;
        reject(()->ReadingBackup.checkedMarks(new JSONObject().put("marks",new JSONArray().put(mark(text,-1,4)))));
        reject(()->ReadingBackup.checkedMarks(new JSONObject().put("marks",new JSONArray().put(mark(text,0,4).put("at",1L<<40)))));
        JSONObject word=new JSONObject().put("researchId","test").put("word","อ่าน").put("meaning","read");
        data.put("vocab",new JSONArray().put(word));
        String key=PictureAlbum.key("test","อ่าน","read"),first=UUID.randomUUID()+".jpg",main=UUID.randomUUID()+".jpg";
        File root=Files.createTempDirectory("pictures").toFile();
        try{
            Files.write(new File(root,main).toPath(),new byte[]{1});
            Files.write(new File(root,first).toPath(),new byte[]{2});
            Files.write(new File(root,"unrelated.jpg").toPath(),new byte[]{3});
            Map<String,String> settings=Map.of(key,main,key+"album",first+","+main,first+"credit","credit",main+"source","https://example.org/", "unrelated","unrelated.jpg");
            Map<String,File> photos=ReadingBackup.attach(data,settings,root);
            assert photos.size()==2&&!data.toString().contains("unrelated");
            ByteArrayOutputStream out=new ByteArrayOutputStream();
            BackupArchive.write(out,root,data.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8),photos);
            Map<String,File> files=BackupArchive.extract(new ByteArrayInputStream(out.toByteArray()),root);
            assert files.size()==3;
            JSONObject restored=new JSONObject(Files.readString(files.get("manifest.json").toPath()));
            ReadingBackup.Album album=ReadingBackup.albums(restored,files).get(0);
            assert album.values.get(key).equals(main)&&album.values.get(key+"album").equals(first+","+main);
            assert album.values.get(first+"credit").equals("credit")&&album.values.get(main+"source").equals("https://example.org/");
            assert ReadingBackup.albums(new JSONObject(),Map.of()).isEmpty();
            reject(()->ReadingBackup.albums(new JSONObject(),files));
            reject(()->ReadingBackup.albums(restored,Map.of()));
            JSONObject item=restored.getJSONArray("albums").getJSONObject(0);
            item.put("key","settings:usage");
            reject(()->ReadingBackup.albums(restored,files));
            item.put("key",key).put("main","../main.jpg");
            reject(()->ReadingBackup.albums(restored,files));
            reject(()->ReadingBackup.attach(data,Map.of(key,"../"+first),root));
            JSONObject old=new JSONObject().put("vocab",data.getJSONArray("vocab"));
            Map<String,File> legacy=ReadingBackup.attach(old,Map.of(key,main,key+"credit","old credit"),root);
            assert ReadingBackup.albums(old,legacy).get(0).values.get(main+"credit").equals("old credit");
            word.put("meaning","other");
            reject(()->ReadingBackup.albums(data,photos));
        }finally{
            for(File file:root.listFiles())file.delete();
            root.delete();
        }
        System.out.println("Reading backup marks, changed passages, picture references, credits and ZIP round trip passed");
    }
}
