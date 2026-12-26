package org.lingua.reader;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

public class SinhalaDataTest {
    public static void main(String[] args)throws Exception{
        Set<String> words=new HashSet<>();
        DictionaryFormats.Sink sink=(w,m,p,d)->words.add(w+"="+m);
        SinhalaData.open(input("[{\"definitions\":[\"house\",\"home\"],\"word\":\"ගෙදර\"}]"),sink);
        assert words.size()==2&&words.contains("ගෙදර=home");
        SinhalaData.pairs(input("book\tපොත\nBOOKThe\tපොත\ninvalid\tword\n2\tඅත\nBOOK\tපොත\n"),sink);
        assert words.size()==3&&words.contains("පොත=book");
        File tmp=File.createTempFile("reject","txt");
        try{SinhalaData.verify(tmp,true);throw new AssertionError();}catch(IOException expected){}finally{tmp.delete();}
        for(int i=0;i<args.length;i++){
            words.clear();
            File file=new File(args[i]);
            SinhalaData.verify(file,i==1);
            try(InputStream in=new FileInputStream(file)){
                if(i==0)SinhalaData.open(in,sink);else SinhalaData.pairs(in,sink);
            }
            assert words.size()>100000&&words.contains("පොත=book");
            if(i==0)assert words.contains("මෙහෙවර=service");
            System.out.println(words.size()+" distinct translations, "+words.stream().map(w->w.split("=",2)[0]).distinct().count()+" headwords");
        }
    }
    static InputStream input(String s){return new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8));}
}
