package org.lingua.reader;

import java.util.*;

final class Practice {
    static int streak(long today,long last,int count){
        if(count<=0||today<last||today-last>1)return 1;
        return today==last?count:count+1;
    }
    static int columns(int width,int size){
        int target=size==0?100:size==1?158:216;
        return Math.max(1,Math.min(6,(width+16)/target));
    }
    static String gap(String line,String word,boolean joined){
        if(word.isEmpty()||line.length()>600||word.length()>90||line.contains("____"))return "";
        int i=line.indexOf(word),end=i+word.length();
        if(i<0||word.equals(line)||line.indexOf(word,end)>=0)return "";
        if(i>0&&!joined&&Character.isLetterOrDigit(line.codePointBefore(i)))return "";
        if(end<line.length()){
            int next=line.codePointAt(end),type=Character.getType(next);
            if(!joined&&Character.isLetterOrDigit(next)||type==Character.NON_SPACING_MARK||
                type==Character.COMBINING_SPACING_MARK||next==0x200d)return "";
        }
        return line.substring(0,i)+"____"+line.substring(end);
    }
    static final class Item {
        final String word,meaning,line,translation,reading,question;
        Item(String w,String m,String l,String t,String r,boolean joined){
            word=w;meaning=m;line=l;translation=t;reading=r;question=gap(l,w,joined);
        }
    }
    static List<Item> distinct(List<Item> pool,int limit){
        List<Item> result=new ArrayList<>();
        Set<String> words=new HashSet<>(),meanings=new HashSet<>();
        for(Item i:pool){
            String w=i.word.trim().toLowerCase(Locale.ROOT),m=i.meaning.trim().toLowerCase(Locale.ROOT);
            if(w.isEmpty()||m.isEmpty()||words.contains(w)||meanings.contains(m))continue;
            words.add(w);meanings.add(m);result.add(i);
            if(result.size()==limit)break;
        }
        return result;
    }
}
