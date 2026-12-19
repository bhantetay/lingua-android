package org.lingua.reader;

import java.util.*;

/** The main image remains stable while browsing or adding alternatives. */
final class PictureAlbum {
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
