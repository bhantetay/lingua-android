package org.lingua.reader;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.zip.*;

/** Imports StarDict 32-bit offsets, single text field (m/h/g), ZIP transport. */
final class StarDictionary {
    static final long LIMIT=192L*1024*1024;
    static void copy(InputStream in,File file,long cap)throws IOException{try(OutputStream out=new FileOutputStream(file)){byte[] buf=new byte[32768];long total=0;int n;while((n=in.read(buf))!=-1){if((total+=n)>cap)throw new IOException("StarDict file too large");out.write(buf,0,n);}}}
    static void parse(InputStream input,File work,DictionaryFormats.Sink sink,java.util.function.Function<String,String> markup)throws Exception{
        File ifo=null,idx=null,dict=null,expanded=null;String stem=null;boolean dz=false;try{
            try(ZipInputStream zip=new ZipInputStream(input)){ZipEntry e;int files=0;while((e=zip.getNextEntry())!=null){if(++files>200)throw new IOException("Too many ZIP entries");if(e.isDirectory())continue;String name=e.getName();String ext=name.endsWith(".dict.dz")?".dict.dz":name.endsWith(".dict")?".dict":name.endsWith(".idx")?".idx":name.endsWith(".ifo")?".ifo":"";if(ext.isEmpty()){if(e.getSize()>LIMIT)throw new IOException("Archive entry too large"); // bound even unknown entries
                    byte[] skip=new byte[8192];long count=0;int n;while((n=zip.read(skip))!=-1)if((count+=n)>LIMIT)throw new IOException("Archive entry too large");continue;}
                String current=name.substring(0,name.length()-ext.length());if(stem==null)stem=current;else if(!stem.equals(current))throw new IOException("ZIP must contain exactly one StarDict pack");if(ext.equals(".ifo")){if(ifo!=null)throw new IOException("Duplicate .ifo");ifo=File.createTempFile("star-",".ifo",work);copy(zip,ifo,65536);}else if(ext.equals(".idx")){if(idx!=null)throw new IOException("Duplicate .idx");idx=File.createTempFile("star-",".idx",work);copy(zip,idx,32L*1024*1024);}else{if(dict!=null)throw new IOException("Duplicate dictionary data");dict=File.createTempFile("star-",".dict",work);copy(zip,dict,LIMIT);dz=ext.equals(".dict.dz");}}}
            if(ifo==null||idx==null||dict==null)throw new IOException("ZIP requires .ifo, .idx and .dict or .dict.dz");Properties props=new Properties();try(BufferedReader r=new BufferedReader(new InputStreamReader(new FileInputStream(ifo),StandardCharsets.UTF_8))){String line;while((line=r.readLine())!=null){int p=line.indexOf('=');if(p>0)props.setProperty(line.substring(0,p),line.substring(p+1));}}
            String type=props.getProperty("sametypesequence","");if(!Arrays.asList("m","h","g").contains(type))throw new IOException("Only single-field plain text, HTML or Pango StarDict packs are supported");if(!props.getProperty("idxoffsetbits","32").equals("32"))throw new IOException("64-bit StarDict offsets not supported");if(dz){expanded=File.createTempFile("star-",".raw",work);try(InputStream in=new GZIPInputStream(new FileInputStream(dict))){copy(in,expanded,LIMIT);}}
            int count=0;try(DataInputStream index=new DataInputStream(new BufferedInputStream(new FileInputStream(idx)));RandomAccessFile data=new RandomAccessFile(dz?expanded:dict,"r")){while(true){ByteArrayOutputStream word=new ByteArrayOutputStream();int ch=index.read();if(ch==-1)break;while(ch!=0){if(ch<0||word.size()>4096)throw new IOException("Invalid StarDict index");word.write(ch);ch=index.read();}long offset=Integer.toUnsignedLong(index.readInt()),size=Integer.toUnsignedLong(index.readInt());if(size>100000||offset>data.length()||size>data.length()-offset)throw new IOException("Invalid StarDict record offset or length");byte[] bytes=new byte[(int)size];data.seek(offset);data.readFully(bytes);String def=new String(bytes,StandardCharsets.UTF_8).replace("\u0000","");if(!type.equals("m"))def=markup.apply(def);DictionaryFormats.emit(sink,new String(word.toByteArray(),StandardCharsets.UTF_8),def,"","");if(++count>1000000)throw new IOException("Too many entries");}}
            if(props.containsKey("wordcount")&&Integer.parseInt(props.getProperty("wordcount"))!=count)throw new IOException("StarDict word count mismatch");
        }finally{for(File f:new File[]{ifo,idx,dict,expanded})if(f!=null)f.delete();}
    }
}
