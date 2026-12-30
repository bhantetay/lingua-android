package org.lingua.reader;

import java.io.*;
import java.util.*;
import org.json.*;

/** Optional full-backup data. Never part of vocabulary exports or spreadsheet sync. */
final class ReadingBackup {
    private ReadingBackup(){}
    static final String MARKS="reading:marks";

    static JSONArray checkedMarks(JSONObject data)throws IOException,JSONException{
        if(!data.has("marks"))return new JSONArray();
        JSONArray marks=data.getJSONArray("marks");
        if(marks.length()>50000)throw new IOException("Too many bookmarks");
        for(int i=0;i<marks.length();i++){
            JSONObject item=marks.getJSONObject(i);
            for(String key:new String[]{"at","start","end","hash"})
                if(!(item.opt(key) instanceof Integer))throw new IOException("Invalid bookmark location");
            if(!(item.opt("book") instanceof String)||item.getString("book").length()>64||
                item.getInt("at")<0||item.getInt("start")<0||item.getInt("end")<item.getInt("start"))
                throw new IOException("Invalid bookmark");
        }
        return marks;
    }
    private static String position(JSONObject mark){
        return mark.optString("book")+":"+mark.optInt("at")+":"+mark.optInt("start")+":"+mark.optInt("end")+":"+mark.optInt("hash");
    }
    static int addMarks(JSONArray local,JSONArray incoming,Map<String,? extends List<String>> books)throws JSONException{
        Set<String> seen=new HashSet<>();
        for(int i=0;i<local.length();i++)if(local.optJSONObject(i)!=null)seen.add(position(local.getJSONObject(i)));
        int added=0;
        for(int i=0;i<incoming.length();i++){
            JSONObject mark=incoming.getJSONObject(i);
            String id=mark.getString("book");
            List<String> book=books.get(id);
            int at=mark.getInt("at"),start=mark.getInt("start"),end=mark.getInt("end");
            if(book==null||at<0||at>=book.size())continue;
            String text=book.get(at);
            if(start<0||start>end||end>text.length()||text.hashCode()!=mark.getInt("hash")||
                    !boundary(text,start)||!boundary(text,end)||!seen.add(position(mark)))continue;
            // Removal uses id alone. An imported id must never be able to delete a local mark.
            local.put(new JSONObject().put("id",UUID.randomUUID().toString()).put("book",id)
                .put("at",at).put("start",start).put("end",end).put("hash",text.hashCode()));
            added++;
        }
        return added;
    }
    private static boolean boundary(String text,int at){
        return at==0||at==text.length()||!(Character.isHighSurrogate(text.charAt(at-1))&&Character.isLowSurrogate(text.charAt(at)));
    }

    // Bind each album to the actual saved sense. No arbitrary preference keys or file paths.
    static Map<String,Integer> pictureKeys(JSONArray words){
        Map<String,Integer> keys=new HashMap<>();
        for(int i=0;i<words.length();i++){
            JSONObject entry=words.optJSONObject(i);
            if(entry==null||entry.optString("researchId").isEmpty())continue;
            for(String meaning:ResearchFile.senses(entry))
                keys.put(PictureAlbum.key(entry.optString("researchId"),entry.optString("word"),meaning),i);
        }
        return keys;
    }
    static Map<String,File> attach(JSONObject data,Map<String,?> settings,File directory)throws JSONException,IOException{
        Map<String,File> files=new LinkedHashMap<>();
        JSONArray albums=new JSONArray();
        for(String key:pictureKeys(data.getJSONArray("vocab")).keySet()){
            if(!settings.containsKey(key))continue;
            String main=(String)settings.get(key),saved=(String)settings.get(key+"album");
            PictureAlbum album=new PictureAlbum(main,saved==null?"":saved,"");
            JSONArray images=new JSONArray();
            for(String name:album.names){
                String path="visuals/"+name,meta=saved==null?key:name;
                if(!BackupArchive.visual(path)||files.put(path,new File(directory,name))!=null)
                    throw new IOException("Invalid picture reference");
                images.put(new JSONObject().put("name",name).put("credit",settings.get(meta+"credit")).put("source",settings.get(meta+"source")));
            }
            albums.put(new JSONObject().put("key",key).put("main",main).put("images",images));
        }
        if(albums.length()>0)data.put("albums",albums);
        return files;
    }

    static final class Album {
        final String key;
        final int entry;
        boolean copied;
        final Map<String,String> values=new HashMap<>();
        final Map<String,File> files=new LinkedHashMap<>();
        Album(String key,int entry){this.key=key;this.entry=entry;}
    }
    static List<Album> albums(JSONObject data,Map<String,File> entries)throws JSONException,IOException{
        List<Album> result=new ArrayList<>();
        Set<String> remaining=new HashSet<>();
        for(String path:entries.keySet())if(BackupArchive.visual(path))remaining.add(path);
        if(data.has("albums")){
            JSONArray albums=data.getJSONArray("albums");
            Map<String,Integer> keys=pictureKeys(data.getJSONArray("vocab"));
            for(int i=0;i<albums.length();i++){
                JSONObject album=albums.getJSONObject(i);
                String key=album.getString("key");
                Integer entry=keys.remove(key);
                if(entry==null)throw new IOException("Unknown dictionary meaning for picture");
                Album restore=new Album(key,entry);
                JSONArray images=album.getJSONArray("images");
                for(int j=0;j<images.length();j++){
                    JSONObject image=images.getJSONObject(j);
                    String name=image.getString("name"),path="visuals/"+name;
                    if(!remaining.remove(path)||entries.get(path).length()>6_000_000)
                        throw new IOException("Invalid or missing picture");
                    restore.files.put(name,entries.get(path));
                    for(String field:new String[]{"source","credit"}){
                        String value=image.optString(field);
                        if(value.length()>16384)throw new IOException("Picture credit too long");
                        restore.values.put(name+field,value);
                    }
                }
                String main=album.getString("main");
                if(!restore.files.containsKey(main))throw new IOException("Missing main picture");
                restore.values.put(key,main);
                restore.values.put(key+"album",String.join(",",restore.files.keySet()));
                result.add(restore);
            }
        }
        if(!remaining.isEmpty())throw new IOException("Unlinked pictures in backup");
        return result;
    }
}
