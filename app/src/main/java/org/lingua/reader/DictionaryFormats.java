package org.lingua.reader;

import java.io.*;
import java.text.Normalizer;
import java.util.*;
import javax.xml.parsers.SAXParserFactory;
import org.xml.sax.*;
import org.xml.sax.helpers.DefaultHandler;

/** Plain-text dictionary import, no network or Android dependencies. */
public final class DictionaryFormats {
    public interface Sink { void entry(String word,String meaning,String pos,String detail) throws Exception; }
    public static String language(String code){String c=code.trim().toLowerCase(Locale.ROOT);if(c.length()==3){for(String l:Locale.getISOLanguages())try{if(Locale.forLanguageTag(l).getISO3Language().equals(c))return l;}catch(MissingResourceException ignored){}}return c;}
    public static String key(String s){return Normalizer.normalize(s.trim(),Normalizer.Form.NFC).toLowerCase(Locale.ROOT);}
    static String clean(String s){return s==null?"":s.trim();}
    static String first(String... ss){for(String s:ss)if(s!=null&&!s.trim().isEmpty())return s.trim();return "";}
    static void emit(Sink sink,String w,String m,String p,String d)throws Exception{w=clean(w);m=clean(m);if(!w.isEmpty()&&!m.isEmpty()&&w.length()<=512&&m.length()<=24000)sink.entry(w,m,clean(p),clean(d));}
    public static void lexRecord(Map<String,String> f,boolean thai,Sink sink)throws Exception{
        String w=thai?first(f.get("tsearch"),f.get("tentry")):first(f.get("esearch"),f.get("eentry"));
        String m=thai?f.get("eentry"):f.get("tentry");
        StringBuilder d=new StringBuilder();for(String[] x:new String[][]{{"tdef","Thai definition"},{"tsample","Example"},{thai?"tsyn":"esyn","Synonyms"},{thai?"tant":"eant","Antonyms"},{"trelated","Related"},{"ethai","Thai equivalents"}}){String v=clean(f.get(x[0]));if(!v.isEmpty())d.append(x[1]).append(": ").append(v).append('\n');}
        emit(sink,w,m,f.get(thai?"tcat":"ecat"),d.toString());
    }
    public static void xml(InputStream in,String mode,Sink sink)throws Exception{
        SAXParserFactory factory=SAXParserFactory.newInstance();factory.setNamespaceAware(true);for(String f:new String[]{"http://xml.org/sax/features/external-general-entities","http://xml.org/sax/features/external-parameter-entities","http://apache.org/xml/features/nonvalidating/load-external-dtd"})try{factory.setFeature(f,false);}catch(javax.xml.parsers.ParserConfigurationException|SAXNotRecognizedException|SAXNotSupportedException ignored){}
        XMLReader reader=factory.newSAXParser().getXMLReader();reader.setEntityResolver((p,s)->{throw new SAXException("External XML entities are not permitted");});
        reader.setContentHandler(new DefaultHandler(){int depth=0,record=-1,field=-1,translation=-1;String tag="";StringBuilder text=new StringBuilder();Map<String,String> map=new HashMap<>();List<String> heads=new ArrayList<>(),defs=new ArrayList<>();boolean tei=mode.equals("TEI");
            String name(String local,String q){return (local.isEmpty()?q:local).toLowerCase(Locale.ROOT).replace("-","");}
            public void startElement(String uri,String l,String q,Attributes a)throws SAXException{depth++;if(depth>100)throw new SAXException("XML nesting limit");String n=name(l,q);if(record<0&&(tei?n.equals("entry"):n.equals("doc"))){record=depth;translation=-1;map.clear();heads.clear();defs.clear();}else if(tei&&record>=0&&n.equals("cit")&&translation<0&&Arrays.asList("trans","translation").contains(a.getValue("type")))translation=depth;else if(record>=0&&field<0&&(!tei&&depth==record+1||tei&&(Arrays.asList("orth","def","pos","pron").contains(n)||n.equals("quote")&&translation>=0))){field=depth;tag=n;text.setLength(0);}}
            public void characters(char[] ch,int start,int len)throws SAXException{if(field>=0){if(text.length()+len>100000)throw new SAXException("Field too long");text.append(ch,start,len);}}
            public void endElement(String uri,String l,String q)throws SAXException{try{if(field==depth){String s=text.toString().trim();if(tei){if(tag.equals("orth"))heads.add(s);else if(tag.equals("def")||tag.equals("quote"))defs.add(s);else map.put(tag,s);}else map.put(tag,s);field=-1;}if(translation==depth)translation=-1;if(record==depth){if(tei){String m=String.join("; ",new LinkedHashSet<>(defs));for(String h:new LinkedHashSet<>(heads))emit(sink,h,m,map.get("pos"),map.get("pron"));}else lexRecord(map,mode.equals("TH"),sink);record=-1;}}catch(Exception e){throw new SAXException(e);}depth--;}
        });reader.parse(new InputSource(in));
    }
    // RFC 4180-style quoted records, including multiline meanings; TSV uses literal tabs.
    public static void delimited(Reader source,char sep,Sink sink)throws Exception{
        PushbackReader in=new PushbackReader(new BufferedReader(source),1);ArrayList<String> row=new ArrayList<>();StringBuilder cell=new StringBuilder();boolean quoted=false,afterQuote=false,first=true;int ch;
        while((ch=in.read())!=-1){if(first){first=false;if(ch==0xfeff)continue;}if(quoted){if(ch=='"'){int n=in.read();if(n=='"')cell.append('"');else{quoted=false;afterQuote=true;if(n!=-1)in.unread(n);}}else cell.append((char)ch);}else if(ch=='"'&&cell.length()==0&&!afterQuote){quoted=true;}else if(ch==sep||ch=='\n'||ch=='\r'){row.add(cell.toString());cell.setLength(0);afterQuote=false;if(ch!=sep){if(ch=='\r'){int n=in.read();if(n!=-1&&n!='\n')in.unread(n);}row(sink,row);row.clear();}}else{if(afterQuote)throw new IOException("Unexpected text after quoted field");cell.append((char)ch);}if(cell.length()>100000||row.size()>20)throw new IOException("Dictionary record too large");}
        if(quoted)throw new IOException("Unclosed quoted field");if(cell.length()>0||!row.isEmpty()){row.add(cell.toString());row(sink,row);}
    }
    private static void row(Sink sink,List<String> a)throws Exception{if(a.size()<2)return;if(a.get(0).equalsIgnoreCase("word")&&a.get(1).equalsIgnoreCase("meaning"))return;emit(sink,a.get(0),a.get(1),a.size()>2?a.get(2):"",a.size()>3?a.get(3):"");}
}
