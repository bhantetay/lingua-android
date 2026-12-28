package org.lingua.reader;

import java.io.File;
import java.nio.file.Files;
import java.util.*;

public class BookRemovalTest {
    public static void main(String[] args)throws Exception{
        File root=Files.createTempDirectory("lingua-library").toFile(),folder=new File(root,"books");
        String id=UUID.randomUUID().toString(),other=UUID.randomUUID().toString();
        File first=new File(folder,id+".json"),second=new File(folder,other+".json");
        File original=new File(root,id+".json"),cover=new File(root,"cover-"+id+".jpg");
        try{
            assert folder.mkdir()&&first.createNewFile()&&second.createNewFile()&&original.createNewFile()&&cover.createNewFile();
            assert !BookRemoval.remove(root,"../"+id)&&!BookRemoval.remove(root,"sample-thai");
            assert BookRemoval.remove(root,id)&&!first.exists();
            assert !BookRemoval.remove(root,id)&&second.exists()&&original.exists();
            assert !BookRemoval.removeCover(root,cover.getName(),Collections.singleton(cover.getName()));
            assert !BookRemoval.removeCover(root,original.getName(),Collections.emptySet());
            assert cover.exists()&&original.exists();
            assert BookRemoval.removeCover(root,cover.getName(),Collections.emptySet());
        }finally{
            for(File file:new File[]{first,second,original,cover,folder,root})file.delete();
        }
    }
}
