package org.lingua.reader;

import java.io.UnsupportedEncodingException;
import java.net.URLEncoder;

/** Only the chosen search terms leave Lingua. */
final class ImageSearch {
    static String google(String query) {
        String words=query.trim();
        if(words.isEmpty()||words.length()>180)throw new IllegalArgumentException();
        try{
            return "https://www.google.com/search?udm=2&q="+URLEncoder.encode(words,"UTF-8");
        }catch(UnsupportedEncodingException impossible){throw new AssertionError(impossible);}
    }
    static boolean page(String value){
        if(value==null)return false;
        try{
            java.net.URI uri=java.net.URI.create(value);
            return "https".equals(uri.getScheme())&&"www.google.com".equals(uri.getHost())&&uri.getPort()==-1
                &&uri.getUserInfo()==null&&("/search".equals(uri.getPath())||"/imgres".equals(uri.getPath()));
        }catch(IllegalArgumentException invalid){return false;}
    }
    static boolean navigation(String value){
        if(page(value))return true;
        try{
            java.net.URI uri=java.net.URI.create(value);
            if(!"https".equals(uri.getScheme())||uri.getUserInfo()!=null||uri.getPort()!=-1)return false;
            String host=uri.getHost(),path=uri.getPath();
            return ("www.google.com".equals(host)&&(path.startsWith("/httpservice/")||path.startsWith("/sorry/")||
                path.equals("/httpservice")||path.equals("/webhp")))||
                "consent.google.com".equals(host)||"sorry.google.com".equals(host);
        }catch(IllegalArgumentException invalid){return false;}
    }
    static boolean image(String value){
        if(value.startsWith("data:image/"))return value.length()<=3000000&&value.substring(0,Math.min(40,value.length())).matches("data:image/(png|jpeg|webp|gif|avif);base64,.+");
        if(value.length()>8192)return false;
        try{
            java.net.URI uri=java.net.URI.create(value);
            String host=uri.getHost();
            return "https".equals(uri.getScheme())&&host!=null&&host.matches("[a-zA-Z0-9.-]+[.][a-zA-Z]{2,}")
                &&!host.endsWith(".local")&&uri.getUserInfo()==null&&uri.getPort()==-1;
        }catch(IllegalArgumentException invalid){return false;}
    }
}
