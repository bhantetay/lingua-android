package org.lingua.reader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Locale;

final class QuickLookup {
    private QuickLookup(){}
    static final String ROUTER="openrouter/free";
    // A mixed-script explanation already includes the surrounding prose.
    static boolean thaiOnly(String answer){
        boolean thai=false;
        for(int i=0;i<answer.length();){
            int cp=answer.codePointAt(i);
            i+=Character.charCount(cp);
            if(!Character.isLetter(cp))continue;
            if(Character.UnicodeScript.of(cp)!=Character.UnicodeScript.THAI)return false;
            thai=true;
        }
        return thai;
    }
    static String backup(String provider,String model){
        if(!PersonalLexicon.freeRoute(provider,model))return "";
        return ROUTER.equals(model)?"nvidia/nemotron-3.5-lightning:free":ROUTER;
    }
    static String window(String s,int start,int end,int radius){
        int lo=Math.max(0,start-radius),hi=Math.min(s.length(),end+radius);
        if(lo>0&&lo<s.length()&&Character.isLowSurrogate(s.charAt(lo)))lo--;
        if(hi<s.length()&&Character.isLowSurrogate(s.charAt(hi)))hi++;
        return s.substring(lo,hi).trim();
    }
    static String key(String source,String target,String word,String provider,String model,String prompt,String context,boolean wide){
        try{
            MessageDigest digest=MessageDigest.getInstance("SHA-256");
            for(String part:new String[]{PersonalLexicon.identity(source,target,word),provider,model,prompt,context,wide?"wide":"short"}){
                byte[] bytes=part.getBytes(StandardCharsets.UTF_8);
                digest.update((bytes.length+":").getBytes(StandardCharsets.UTF_8));digest.update(bytes);
            }
            StringBuilder id=new StringBuilder("lookup2:");
            for(byte b:digest.digest())id.append(Integer.toHexString(256+(b&255)).substring(1));
            return id.toString();
        }catch(Exception e){throw new IllegalStateException(e);}
    }
    static String clean(String raw){
        if(raw==null)return "";
        String s=raw.replace("**","").replace("##","").replace((char)96,' ').trim();
        String lower=s.toLowerCase(Locale.ROOT);
        if(lower.matches("(null|undefined|none|n/a|\\?|\\[\\]|\\{\\})[.!]?")||lower.contains("the json")
                ||lower.contains("[nearby]")||lower.contains("[current]")||lower.contains("<think>"))return "";
        return s;
    }
    static String instruction(String action,String original){
        switch(action){
            case "Translation":return "Give only the meaning here, one short translation, no label.";
            case "Explanation":return "Explain this usage to a beginner in two short sentences. Quote the relevant phrase and translate it. Maximum 45 words.";
            case "Definitions":return "Give up to three short dictionary definitions, best fit first. One per line. No numbering or commentary.";
            default:return original;
        }
    }
    static final class Retry extends IOException {
        Retry(){this("No complete answer. Try again or use the dictionary.");}
        Retry(String message){super(message);}
    }
    interface Attempt { String request(String model) throws Exception; }
    static String fetch(String provider,String model,Attempt attempt) throws Exception {
        String next=backup(provider,model);
        try{return attempt.request(model);}
        catch(Retry | java.net.SocketTimeoutException e){
            if(next.isEmpty()||Thread.currentThread().isInterrupted())throw e;
            return attempt.request(next);
        }
    }
}
