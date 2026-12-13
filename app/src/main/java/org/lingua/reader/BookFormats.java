package org.lingua.reader;

import android.content.Context;
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader;
import com.tom_roush.pdfbox.pdmodel.PDDocument;
import com.tom_roush.pdfbox.text.PDFTextStripper;
import org.jsoup.Jsoup;
import org.jsoup.nodes.*;
import org.jsoup.parser.Parser;
import java.io.*;
import java.net.URI;
import java.nio.charset.Charset;
import java.util.*;
import java.util.zip.*;

final class BookFormats {
    static final int MAX_FILE=40_000_000, MAX_TEXT=1_000_000;
    static final class Chapter { final String title,text; Chapter(String t,String s){title=t;text=s;} }
    static final class Result {
        String title="",author="",language=""; byte[] cover;
        final ArrayList<Chapter> chapters=new ArrayList<>(); int chars=0;
        void add(String title,String text)throws IOException {
            text=text.trim();if(text.isEmpty())return;
            chars+=text.length();if(chars>MAX_TEXT||chapters.size()>=600)throw new IOException("Book exceeds 1 million characters or 600 chapters; import a smaller volume.");
            chapters.add(new Chapter(title,text));
        }
    }
    static byte[] bytes(InputStream in,int max)throws IOException {
        if(in==null)throw new IOException("Cannot open file");ByteArrayOutputStream out=new ByteArrayOutputStream();byte[] b=new byte[8192];int n;while((n=in.read(b))!=-1){if(out.size()+n>max)throw new IOException("File exceeds import limit");out.write(b,0,n);}return out.toByteArray();
    }
    static Result parse(Context ctx,InputStream in,String name,String mime,String encoding)throws Exception {
        String n=name.toLowerCase(Locale.ROOT), m=mime==null?"":mime;byte[] data=bytes(in,MAX_FILE);Result r;
        if(n.endsWith(".epub")||m.equals("application/epub+zip"))r=epub(data);
        else if(n.endsWith(".pdf")||m.equals("application/pdf"))r=pdf(ctx,data);
        else if(n.endsWith(".fb2.zip")) {Map<String,byte[]> z=unzip(data);byte[] fb=null;for(String k:z.keySet())if(k.toLowerCase(Locale.ROOT).endsWith(".fb2")){fb=z.get(k);break;}if(fb==null)throw new IOException("No FB2 in archive");r=fb2(fb);}
        else if(n.endsWith(".fb2")||m.equals("application/x-fictionbook+xml"))r=fb2(data);
        else if(n.endsWith(".txt")||m.startsWith("text/plain")){r=new Result();r.add("Chapter 1",new String(data,Charset.forName(encoding)).replace("\uFEFF",""));}
        else throw new IOException("Choose TXT, EPUB, PDF or FB2 (including FB2.ZIP)");
        if(r.chapters.isEmpty())throw new IOException("No readable text found. Scans, DRM and image-only books are not supported.");
        if(r.title.isEmpty())r.title=name.replaceFirst("(?i)\\.(fb2\\.zip|epub|pdf|fb2|txt)$","");return r;
    }
    private static Map<String,byte[]> unzip(byte[] data)throws IOException {
        Map<String,byte[]> files=new LinkedHashMap<>();int total=0;try(ZipInputStream z=new ZipInputStream(new ByteArrayInputStream(data))){ZipEntry e;int count=0;while((e=z.getNextEntry())!=null){if(++count>5000)throw new IOException("Too many archive entries");if(e.isDirectory())continue;String key=e.getName();if(key.startsWith("/")||key.contains("../")||key.contains("\\"))throw new IOException("Unsafe archive path");byte[] b=bytes(z,12_000_000);total+=b.length;if(total>80_000_000)throw new IOException("Expanded book exceeds 80 MB");files.put(key,b);}}return files;
    }
    private static Document xml(byte[] b)throws IOException {if(b==null)throw new IOException("Missing book metadata");return Jsoup.parse(new ByteArrayInputStream(b),null,"",Parser.xmlParser());}
    private static String local(Element e){String n=e.tagName();return n.substring(n.lastIndexOf(':')+1);}
    private static List<Element> all(Element e,String name){List<Element> out=new ArrayList<>();for(Element x:e.getAllElements())if(local(x).equalsIgnoreCase(name))out.add(x);return out;}
    private static Element first(Element e,String name){List<Element> a=all(e,name);return a.isEmpty()?null:a.get(0);}
    private static String val(Element e,String name){Element x=first(e,name);return x==null?"":x.text();}
    private static String resolve(String base,String href)throws Exception {URI u=new URI("https","book.invalid","/"+base,null).resolve(href.replace(" ","%20")).normalize();if(!"book.invalid".equals(u.getHost()))throw new IOException("External book resource not supported");return u.getPath().substring(1);}
    private static Result epub(byte[] data)throws Exception {
        Map<String,byte[]> f=unzip(data);Document container=xml(f.get("META-INF/container.xml"));Element root=first(container,"rootfile");if(root==null)throw new IOException("EPUB has no rootfile");String opf=root.attr("full-path");Document p=xml(f.get(opf));Result r=new Result();Element metadata=first(p,"metadata");if(metadata!=null){r.title=val(metadata,"title");r.author=val(metadata,"creator");r.language=val(metadata,"language");}
        Map<String,Element> items=new HashMap<>();for(Element e:all(p,"item"))items.put(e.attr("id"),e);String coverId="";for(Element e:all(p,"meta"))if(e.attr("name").equals("cover"))coverId=e.attr("content");
        for(Element e:items.values())if(e.attr("properties").contains("cover-image")||(!coverId.isEmpty()&&coverId.equals(e.attr("id")))){r.cover=f.get(resolve(opf,e.attr("href")));break;}
        for(Element ref:all(p,"itemref")){if(ref.attr("linear").equals("no"))continue;Element item=items.get(ref.attr("idref"));if(item==null)continue;byte[] b=f.get(resolve(opf,item.attr("href")));if(b==null)continue;Document h=Jsoup.parse(new ByteArrayInputStream(b),null,"");h.select("script,style,nav,svg,head").remove();Element body=h.body();if(body==null)continue;Element heading=body.selectFirst("h1,h2,h3");String title=heading==null?"Chapter "+(r.chapters.size()+1):heading.text();StringBuilder text=new StringBuilder();for(Element e:body.select("p,h1,h2,h3,h4,li,blockquote,pre,div")){if(!e.select("p,h1,h2,h3,h4,li,blockquote,pre,div").stream().anyMatch(x->x!=e)){String s=e.text();if(!s.isEmpty())text.append(s).append('\n');}}r.add(title,text.length()==0?body.text():text.toString());}return r;
    }
    private static Result fb2(byte[] data)throws Exception {
        Document doc=xml(data);Result r=new Result();Element info=first(doc,"title-info");if(info!=null){r.title=val(info,"book-title");r.language=val(info,"lang");ArrayList<String> names=new ArrayList<>();for(Element a:all(info,"author")){String n=(val(a,"first-name")+" "+val(a,"middle-name")+" "+val(a,"last-name")).trim().replaceAll(" +"," ");if(!n.isEmpty())names.add(n);}r.author=String.join(", ",names);Element cp=first(info,"coverpage");if(cp!=null){Element im=first(cp,"image");if(im!=null){String id=im.attr("l:href");if(id.isEmpty())id=im.attr("xlink:href");if(id.startsWith("#"))for(Element bin:all(doc,"binary"))if(bin.id().equals(id.substring(1)))try{r.cover=android.util.Base64.decode(bin.text(),android.util.Base64.DEFAULT);}catch(Exception ignored){}}}}
        for(Element body:all(doc,"body")){if(body.attr("name").equals("notes"))continue;fbSections(body,r);}return r;
    }
    private static void fbSections(Element e,Result r)throws IOException {String title="Chapter "+(r.chapters.size()+1);StringBuilder b=new StringBuilder();for(Element child:e.children()){String k=local(child);if(k.equals("title")){title=child.text();}else if(k.equals("section")){if(b.length()>0){r.add(title,b.toString());b.setLength(0);}fbSections(child,r);}else if(Arrays.asList("p","subtitle","poem","cite","epigraph").contains(k))b.append(child.text()).append('\n');}if(b.length()>0)r.add(title,b.toString());}
    private static Result pdf(Context ctx,byte[] data)throws Exception {PDFBoxResourceLoader.init(ctx);Result r=new Result();try(PDDocument doc=PDDocument.load(data)){if(doc.isEncrypted()&&!doc.getCurrentAccessPermission().canExtractContent())throw new IOException("PDF text extraction is restricted");if(doc.getNumberOfPages()>600)throw new IOException("PDF exceeds 600 pages");r.title=Optional.ofNullable(doc.getDocumentInformation().getTitle()).orElse("");r.author=Optional.ofNullable(doc.getDocumentInformation().getAuthor()).orElse("");PDFTextStripper s=new PDFTextStripper();s.setSortByPosition(true);for(int p=1;p<=doc.getNumberOfPages();p++){s.setStartPage(p);s.setEndPage(p);r.add("Page "+p,s.getText(doc));}}return r;}
}
