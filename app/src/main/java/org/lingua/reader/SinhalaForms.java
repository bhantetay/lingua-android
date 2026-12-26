package org.lingua.reader;

import java.util.*;

final class SinhalaForms {
    // Only look up whole single words. Never change the selection or saved spelling.
    static List<String> bases(String key){
        List<String> result=new ArrayList<>();
        if(key.length()>80||key.length()<3)return result;
        for(int i=0;i<key.length();i++){
            char c=key.charAt(i);
            if((c<'\u0d80'||c>'\u0dff')&&c!='\u200d')return result;
        }
        for(String ending:new String[]{"කට","කින්","ක්","ට","වලින්","වලට","වල","ගෙන්","ගේ"}){
            if(!key.endsWith(ending))continue;
            String base=key.substring(0,key.length()-ending.length());
            if(base.length()>=2&&!base.endsWith("්")&&!base.endsWith("\u200d"))result.add(base);
        }
        return result;
    }
}
