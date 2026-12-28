package org.lingua.reader;

import java.io.File;
import java.util.Set;

/** Delete only Lingua's private book file. Never follow an import URI or a path from the title. */
final class BookRemoval {
    private BookRemoval(){}
    static boolean remove(File root,String id){
        if(id==null||!id.matches("[0-9a-fA-F-]{36}"))return false;
        File file=new File(new File(root,"books"),id+".json");
        return file.isFile()&&file.delete();
    }
    static boolean removeCover(File root,String name,Set<String> retained){
        if(!name.matches("cover-[0-9a-fA-F-]{36}[.]jpg")||retained.contains(name))return false;
        return new File(root,name).delete();
    }
}
