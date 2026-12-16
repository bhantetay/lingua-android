package org.lingua.reader;
import java.time.*;
import java.io.*;
import java.util.*;
public class WordExportTest {
    public static void main(String[] args)throws Exception{
        long added=LocalDate.of(2026,12,16).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli();
        assert WordExport.matches(added,"2026-12-16","2026-12-16");
        assert WordExport.matches(added,"2026-12-15","2026-12-16");
        assert !WordExport.matches(added,"2026-12-17","");
        assert !WordExport.matches(added,"","2026-12-15");
        assert WordExport.matches(0,"?","")&&!WordExport.matches(added,"?","");
        assert WordExport.matches(0,"","")&&!WordExport.matches(0,"2026-12-16","2026-12-16");
        assert WordExport.day(0).isEmpty();
        for(String v:new String[]{"=1+2","  @test","\t+cmd","-10"})assert WordExport.cell(v).startsWith("\"'");
        StringWriter out=new StringWriter();
        String[] row=new String[WordExport.HEADERS.length];Arrays.fill(row,"");
        row[0]="เลือก";row[3]="choose, \"select\"\nopt";row[9]="=1";
        WordExport.csv(out,Collections.singletonList(row));
        assert out.toString().startsWith("\ufeff\"Word or phrase\"");
        assert out.toString().contains("\"เลือก\"");
        assert out.toString().contains("\"choose, \"\"select\"\"\nopt\"");
        assert out.toString().contains("\"'=1\"");
        System.out.println("Export dates, CSV quoting, Unicode and formula protection passed");
    }
}
