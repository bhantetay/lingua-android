package org.lingua.reader;
import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
final class OnlineBooks {
    static final String RELEASE="https://github.com/bhantetay/lingua-android/releases/latest";
    static byte[] get(String url,String token,String accept,int limit)throws Exception {
        URL u=new URL(url);if(!"https".equals(u.getProtocol()))throw new IOException("Only HTTPS downloads allowed");
        for(int i=0;i<5;i++){HttpURLConnection c=(HttpURLConnection)u.openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(40000);c.setRequestProperty("User-Agent","Lingua-Android");c.setRequestProperty("Accept",accept);if(!token.isEmpty()&&u.getHost().equals("api.github.com"))c.setRequestProperty("Authorization","Bearer "+token);
            try{int s=c.getResponseCode();if(s>=300&&s<400){String next=c.getHeaderField("Location");if(next==null)throw new IOException("Invalid redirect");u=new URL(u,next);if(!"https".equals(u.getProtocol()))throw new IOException("Insecure redirect blocked");continue;}if(s!=200)throw new IOException("Server returned HTTP "+s);try(InputStream in=c.getInputStream()){return BookFormats.bytes(in,limit);}}finally{c.disconnect();}}
        throw new IOException("Too many redirects");
    }
    static JSONObject json(String url,String token)throws Exception{return new JSONObject(new String(get(url,token,"application/json",4_000_000),StandardCharsets.UTF_8));}
    static JSONObject catalogue(String lang,String query)throws Exception {String u="https://gutendex.com/books/?copyright=false";if(!lang.isEmpty())u+="&languages="+URLEncoder.encode(lang,"UTF-8");if(!query.isEmpty())u+="&search="+URLEncoder.encode(query,"UTF-8");return json(u,"");}
    static JSONObject release(String token)throws Exception {return json("https://api.github.com/repos/bhantetay/lingua-android/releases/latest",token);}
    static String epubUrl(JSONObject book){JSONObject f=book.optJSONObject("formats");if(f==null)return "";String u=f.optString("application/epub+zip");if(u.isEmpty()){Iterator<String> keys=f.keys();while(keys.hasNext()){String k=keys.next();if(k.startsWith("application/epub+zip")){u=f.optString(k);break;}}}return u.replaceFirst("^http://www\\.gutenberg\\.org/","https://www.gutenberg.org/");}
    /** Stream release assets to disk, restricting token forwarding to GitHub API. */
    static String downloadAsset(String url,String token,File dest,long expected,java.util.function.LongConsumer progress)throws Exception{
        URL u=new URL(url);java.security.MessageDigest sha=java.security.MessageDigest.getInstance("SHA-256");
        for(int i=0;i<5;i++){if(!"https".equals(u.getProtocol()))throw new IOException("Insecure redirect blocked");HttpURLConnection c=(HttpURLConnection)u.openConnection();c.setInstanceFollowRedirects(false);c.setConnectTimeout(15000);c.setReadTimeout(40000);c.setRequestProperty("User-Agent","Lingua-Android");c.setRequestProperty("Accept","application/octet-stream");if(!token.isEmpty()&&u.getHost().equals("api.github.com"))c.setRequestProperty("Authorization","Bearer "+token);
            try{int status=c.getResponseCode();if(status>=300&&status<400){String next=c.getHeaderField("Location");if(next==null)throw new IOException("Invalid redirect");u=new URL(u,next);continue;}if(status!=200)throw new IOException("Server returned HTTP "+status);long count=0;try(InputStream in=c.getInputStream();OutputStream out=new FileOutputStream(dest)){byte[] buf=new byte[32768];int n;long reported=0;while((n=in.read(buf))!=-1){count+=n;if(Thread.currentThread().isInterrupted()||count>expected||count>ReleaseCheck.LIMIT)throw new IOException("Download interrupted or oversized");out.write(buf,0,n);sha.update(buf,0,n);if(count-reported>=262144){progress.accept(count);reported=count;}}}if(count!=expected)throw new IOException("Incomplete download");progress.accept(count);StringBuilder hash=new StringBuilder();for(byte b:sha.digest())hash.append(String.format(Locale.ROOT,"%02x",b&255));return "sha256:"+hash;}finally{c.disconnect();}}
        throw new IOException("Too many redirects");
    }
}
