package org.lingua.reader;

import java.io.*;
import java.time.*;
import java.util.List;

final class WordExport {
    static final String[] HEADERS={"Word or phrase","Pronunciation","Part of speech","Preferred meaning",
        "All meanings","Source language","Target language","Original context","Book","Notes","Date added",
        "Learned","Review stage","Dictionary form","Source credit","Thai reading correction","Sense qualifiers (in meaning order)"};
    static String day(long added){
        return added<=0?"":Instant.ofEpochMilli(added).atZone(ZoneId.systemDefault()).toLocalDate().toString();
    }
    static boolean matches(long added,String start,String end){
        if(start.equals("?"))return added<=0;
        if(start.isEmpty()&&end.isEmpty())return true;
        String date=day(added);
        return !date.isEmpty()&&date.compareTo(start)>=0&&(end.isEmpty()||date.compareTo(end)<=0);
    }
    // A quoted CSV field can still be interpreted as a spreadsheet formula.
    static String cell(String value){
        int i=0;
        while(i<value.length()&&(Character.isWhitespace(value.charAt(i))||Character.isSpaceChar(value.charAt(i))||value.charAt(i)=='\ufeff'))i++;
        boolean formula=i<value.length()&&"=+-@".indexOf(value.charAt(i))>=0;
        return "\""+(formula?"'":"")+value.replace("\"","\"\"")+"\"";
    }
    static void csv(Writer out,List<String[]> entries)throws IOException{
        out.write('\ufeff');
        row(out,HEADERS);
        for(String[] fields:entries)row(out,fields);
        out.flush();
    }
    private static void row(Writer out,String[] fields)throws IOException{
        for(int i=0;i<fields.length;i++){
            if(i!=0)out.write(',');
            out.write(cell(fields[i]));
        }
        out.write("\r\n");
    }
}
