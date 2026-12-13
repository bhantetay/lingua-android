package org.lingua.reader;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.zip.*;
public class DictionaryFormatsTest {
 static int checks=0;static void check(boolean v){checks++;if(!v)throw new AssertionError("check "+checks);}
 static InputStream input(String s){return new ByteArrayInputStream(s.getBytes(StandardCharsets.UTF_8));}
 static byte[] archive(boolean bad)throws Exception{ByteArrayOutputStream bytes=new ByteArrayOutputStream();try(ZipOutputStream zip=new ZipOutputStream(bytes)){zip.putNextEntry(new ZipEntry("demo/demo.ifo"));zip.write("StarDict's dict ifo file\nversion=2.4.2\nwordcount=2\nsametypesequence=m\n".getBytes(StandardCharsets.UTF_8));zip.closeEntry();zip.putNextEntry(new ZipEntry("demo/demo.idx"));DataOutputStream d=new DataOutputStream(zip);d.write("สติ".getBytes(StandardCharsets.UTF_8));d.writeByte(0);d.writeInt(bad?999:0);d.writeInt(11);d.write("hello".getBytes(StandardCharsets.UTF_8));d.writeByte(0);d.writeInt(11);d.writeInt(5);zip.closeEntry();zip.putNextEntry(new ZipEntry("demo/demo.dict"));zip.write("mindfulnessgreet".getBytes(StandardCharsets.UTF_8));zip.closeEntry();}return bytes.toByteArray();}
 public static void main(String[] a)throws Exception{List<String> rows=new ArrayList<>();DictionaryFormats.Sink sink=(w,m,p,d)->rows.add(w+"|"+m+"|"+p+"|"+d);
 DictionaryFormats.xml(input("<LEX><Doc><tsearch>สติ</tsearch><tentry>สติ1</tentry><eentry>mindfulness</eentry><tcat>N</tcat><tdef>ระลึก</tdef></Doc><Doc><tsearch>สติ</tsearch><eentry>awareness</eentry></Doc></LEX>"),"TH",sink);check(rows.size()==2);check(rows.get(0).startsWith("สติ|mindfulness|N|Thai definition:"));check(rows.get(1).startsWith("สติ|awareness|"));rows.clear();
 DictionaryFormats.xml(input("<LEX><Doc><esearch>read</esearch><eentry>read1</eentry><tentry>อ่าน</tentry><ecat>V</ecat></Doc></LEX>"),"EN",sink);check(rows.get(0).startsWith("read|อ่าน|V|"));rows.clear();
 DictionaryFormats.delimited(new StringReader("\ufeffword,meaning,pos\r\nhello,\"a greeting, spoken\",noun\r\nread,\"line one\nline two\",verb\n"),',',sink);check(rows.size()==2);check(rows.get(0).equals("hello|a greeting, spoken|noun|"));check(rows.get(1).contains("line one\nline two"));rows.clear();
 DictionaryFormats.delimited(new StringReader("สติ\tmindfulness\tnoun\n"),'\t',sink);check(rows.get(0).startsWith("สติ|mindfulness|noun"));rows.clear();
 DictionaryFormats.xml(input("<TEI xmlns='http://www.tei-c.org/ns/1.0'><text><body><entry><form><orth>salut</orth></form><sense><cit type='trans'><quote>hello</quote></cit><cit type='example'><quote>this is an example</quote></cit></sense></entry></body></text></TEI>"),"TEI",sink);check(rows.get(0).startsWith("salut|hello|"));check(!rows.get(0).contains("example"));check(DictionaryFormats.language("tha").equals("th"));rows.clear();
 check(DictionaryFormats.key("  CAFÉ ").equals(DictionaryFormats.key("cafe\u0301")));check(!DictionaryFormats.key("กา").equals(DictionaryFormats.key("ก้า")));
 boolean rejected=false;try{DictionaryFormats.delimited(new StringReader("x,\"unclosed"),',',sink);}catch(IOException e){rejected=true;}check(rejected);
 File dir=Files.createTempDirectory("star-test").toFile();try{StarDictionary.parse(new ByteArrayInputStream(archive(false)),dir,sink,x->x);check(rows.size()==2);check(rows.get(0).startsWith("สติ|mindfulness|"));check(rows.get(1).startsWith("hello|greet|"));rejected=false;try{StarDictionary.parse(new ByteArrayInputStream(archive(true)),dir,sink,x->x);}catch(IOException e){rejected=true;}check(rejected);check(dir.list().length==0);}finally{dir.delete();}
 System.out.println("Dictionary import checks passed: "+checks);}
}
