package org.lingua.reader;

import android.content.Context;
import android.graphics.*;
import android.media.ExifInterface;
import android.net.Uri;
import org.json.*;
import java.io.*;
import java.net.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Local images are independent of dictionary text, research revisions and exports. */
final class PictureStore {
    static final class Photo {
        final String title,source,credit,thumbnail;
        Photo(String title,String source,String credit,String thumbnail){
            this.title=title;this.source=source;this.credit=credit;this.thumbnail=thumbnail;
        }
    }
    static String key(String id,String word,String meaning){
        if(id.isEmpty())return "";
        try{
            byte[] digest=MessageDigest.getInstance("SHA-256").digest((id+"\n"+word+"\n"+meaning).getBytes(StandardCharsets.UTF_8));
            StringBuilder out=new StringBuilder();
            for(byte b:digest)out.append(Integer.toHexString(256+(b&255)).substring(1));
            return out.toString();
        }catch(Exception impossible){throw new AssertionError(impossible);}
    }
    static File file(Context c,String name)throws IOException{
        if(!name.matches("[a-f0-9-]{36}\\.jpg"))throw new IOException();
        return new File(c.getDir("visuals",0),name);
    }
    static String save(Context c,Bitmap image)throws IOException{
        String name=UUID.randomUUID()+".jpg";
        File dest=file(c,name);
        try(OutputStream out=new FileOutputStream(dest)){
            if(!image.compress(Bitmap.CompressFormat.JPEG,90,out))throw new IOException();
        }catch(IOException ex){dest.delete();throw ex;}
        return name;
    }
    static byte[] read(InputStream input,int limit)throws IOException{
        if(input==null)throw new IOException();
        try(InputStream in=input;ByteArrayOutputStream out=new ByteArrayOutputStream()){
            byte[] buffer=new byte[16384];int size;
            while((size=in.read(buffer))!=-1){
                if(Thread.currentThread().isInterrupted()||out.size()+size>limit)throw new IOException();
                out.write(buffer,0,size);
            }
            return out.toByteArray();
        }
    }
    static Bitmap fromUri(Context context,Uri uri)throws IOException{
        byte[] data=read(context.getContentResolver().openInputStream(uri),16000000);
        if(android.os.Build.VERSION.SDK_INT>=28){
            try{
                return ImageDecoder.decodeBitmap(ImageDecoder.createSource(java.nio.ByteBuffer.wrap(data)),(decoder,info,source)->{
                    int side=Math.max(info.getSize().getWidth(),info.getSize().getHeight());
                    if(side<=0||side>24000)throw new IllegalArgumentException();
                    decoder.setTargetSampleSize((side+1199)/1200);
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                });
            }catch(IOException|IllegalArgumentException unsupported){/* Try the legacy decoder below. */}
        }
        return decode(data,1200);
    }
    static Bitmap decode(byte[] bytes,int max)throws IOException{
        BitmapFactory.Options opt=new BitmapFactory.Options();opt.inJustDecodeBounds=true;
        BitmapFactory.decodeByteArray(bytes,0,bytes.length,opt);
        if(opt.outWidth<=0||opt.outHeight<=0||Math.max(opt.outWidth,opt.outHeight)>24000)throw new IOException();
        opt.inSampleSize=1;
        while(Math.max(opt.outWidth,opt.outHeight)/opt.inSampleSize>max)opt.inSampleSize*=2;
        opt.inJustDecodeBounds=false;
        Bitmap image=BitmapFactory.decodeByteArray(bytes,0,bytes.length,opt);
        if(image==null)throw new IOException();
        int orientation=1;
        try{orientation=new ExifInterface(new ByteArrayInputStream(bytes)).getAttributeInt(ExifInterface.TAG_ORIENTATION,1);}
        catch(IOException ignored){}
        Matrix m=new Matrix();
        if(orientation==6||orientation==7)m.setRotate(90);
        if(orientation==3||orientation==4)m.setRotate(180);
        if(orientation==5||orientation==8)m.setRotate(270);
        if(orientation==2||orientation==4||orientation==5||orientation==7)m.postScale(-1,1);
        return m.isIdentity()?image:Bitmap.createBitmap(image,0,0,image.getWidth(),image.getHeight(),m,true);
    }
    static Bitmap local(Context c,String name)throws IOException{return local(c,name,1200);}
    static Bitmap local(Context c,String name,int max)throws IOException{
        return decode(read(new FileInputStream(file(c,name)),6000000),max);
    }
    private static byte[] fetch(String address,String host,int limit)throws IOException{
        return fetch(address,host,limit,true);
    }
    private static byte[] fetch(String address,String host,int limit,boolean retry)throws IOException{
        URL url=new URL(address);
        if(!"https".equals(url.getProtocol())||!host.equals(url.getHost())||url.getUserInfo()!=null||url.getPort()!=-1)throw new IOException();
        HttpURLConnection h=(HttpURLConnection)url.openConnection();
        h.setRequestProperty("User-Agent","LinguaReader/0.1 (https://github.com/bhantetay/lingua-android)");
        h.setInstanceFollowRedirects(false);h.setConnectTimeout(9000);h.setReadTimeout(12000);
        try{
            int status=h.getResponseCode();
            if(retry&&(status==502||status==503||status==504)&&h.getHeaderField("Retry-After")==null){
                h.disconnect();
                try{Thread.sleep(1200);}catch(InterruptedException e){Thread.currentThread().interrupt();throw new InterruptedIOException();}
                return fetch(address,host,limit,false);
            }
            if(status!=200)throw new IOException();
            return read(h.getInputStream(),limit);
        }finally{h.disconnect();}
    }
    static Bitmap web(String address)throws IOException{
        if(!ImageSearch.image(address))throw new IOException();
        if(address.startsWith("data:"))return decode(android.util.Base64.decode(address.substring(address.indexOf(',')+1),android.util.Base64.DEFAULT),1200);
        URL url=new URL(address);
        for(InetAddress ip:InetAddress.getAllByName(url.getHost())){
            if(ip.isLoopbackAddress()||ip.isAnyLocalAddress()||ip.isSiteLocalAddress()||ip.isLinkLocalAddress()||
                ip.isMulticastAddress()||(ip instanceof Inet6Address&&(ip.getAddress()[0]&254)==252))throw new IOException();
        }
        return decode(fetch(address,url.getHost(),16000000,false),1200);
    }
    static Bitmap thumbnail(Photo p)throws IOException{
        return decode(fetch(p.thumbnail,p.thumbnail.startsWith("https://thumb.wikimedia.org/")?"thumb.wikimedia.org":"upload.wikimedia.org",3000000),1024);
    }
    private static JSONObject query(String path)throws Exception{
        return new JSONObject(new String(fetch("https://commons.wikimedia.org"+path,"commons.wikimedia.org",1500000),StandardCharsets.UTF_8));
    }
    private static String meta(JSONObject fields,String key){
        JSONObject field=fields.optJSONObject(key);
        return field==null?"":org.jsoup.Jsoup.parse(field.optString("value")).text();
    }
    static List<Photo> search(String words)throws Exception{
        JSONArray pages=query("/w/rest.php/v1/search/page?q="+Uri.encode("File:"+words)+"&limit=36").getJSONArray("pages");
        StringJoiner ids=new StringJoiner("|");
        for(int i=0;i<pages.length();i++){
            JSONObject page=pages.getJSONObject(i);
            if(page.optString("title").toLowerCase(Locale.ROOT).matches("file:.*\\.(jpg|jpeg|png|webp)"))ids.add(""+page.getLong("id"));
        }
        List<Photo> hits=new ArrayList<>();
        if(ids.length()==0)return hits;
        JSONObject details=query("/w/api.php?action=query&format=json&prop=imageinfo&iiprop=url%7Cextmetadata&iiurlwidth=640&iiextmetadatafilter=Artist%7CLicenseShortName&pageids="+Uri.encode(ids.toString())).getJSONObject("query").getJSONObject("pages");
        for(String id:ids.toString().split("\\|")){
            JSONObject page=details.optJSONObject(id);
            if(page==null||page.optJSONArray("imageinfo")==null)continue;
            JSONObject info=page.getJSONArray("imageinfo").optJSONObject(0);
            if(info==null||info.optJSONObject("extmetadata")==null)continue;
            JSONObject fields=info.getJSONObject("extmetadata");
            String license=meta(fields,"LicenseShortName"),artist=meta(fields,"Artist");
            String thumb=info.optString("thumburl"),source=info.optString("descriptionurl");
            if(!(thumb.startsWith("https://upload.wikimedia.org/")||thumb.startsWith("https://thumb.wikimedia.org/"))||!source.startsWith("https://commons.wikimedia.org/")||license.isEmpty())continue;
            hits.add(new Photo(page.optString("title").replaceFirst("^File:",""),source,
                (artist.isEmpty()?"":artist+" · ")+license,thumb));
            if(hits.size()==12)break;
        }
        return hits;
    }
}
