package org.lingua.reader;

import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** The main image remains stable while browsing or adding alternatives. */
final class PictureAlbum {
    static String key(String id,String word,String meaning){
        if(id.isEmpty())return "";
        try{
            byte[] digest=MessageDigest.getInstance("SHA-256").digest((id+"\n"+word+"\n"+meaning).getBytes(StandardCharsets.UTF_8));
            StringBuilder out=new StringBuilder();
            for(byte b:digest)out.append(Integer.toHexString(256+(b&255)).substring(1));
            return out.toString();
        }catch(Exception impossible){throw new AssertionError(impossible);}
    }
    final List<String> names=new ArrayList<>();
    final String main;
    int index;
    PictureAlbum(String main,String saved,String preview){
        this.main=main;
        if(!saved.isEmpty())Collections.addAll(names,saved.split(","));
        if(!main.isEmpty()&&!names.contains(main))names.add(0,main);
        index=Math.max(0,names.indexOf(names.contains(preview)?preview:main));
    }
    String current(){return names.get(index);}
    void turn(int direction){index=Math.floorMod(index+direction,names.size());}
    String remainingMain(){return names.contains(main)?main:names.isEmpty()?"":names.get(0);}
}
