package org.lingua.reader;

import java.util.*;
import java.io.IOException;
import org.json.*;

public class ResearchBatchTest {
    static void reject(String data,JSONArray entries)throws Exception{
        try{ResearchBatch.review(data,entries);throw new AssertionError("Invalid result accepted");}
        catch(IOException expected){}
    }
    public static void main(String[] args)throws Exception{
        JSONObject word=new JSONObject().put("researchId",UUID.randomUUID().toString()).put("word","อ่าน")
            .put("source","th").put("target","en").put("meaning","read\nstudy")
            .put("notes","PRIVATE").put("context","BOOK อ่าน text");
        JSONArray entries=new JSONArray().put(word);
        String table=ResearchBatch.table(Collections.singletonList(word),false);
        assert !table.contains("PRIVATE")&&!table.contains("BOOK");
        assert ResearchBatch.table(Collections.singletonList(word),true).contains("BOOK");
        String[] lines=ResearchBatch.lines(table);
        assert lines.length==3;
        assert ResearchBatch.review(table,entries).skipped==2;
        String[] cells=lines[1].split("\t");
        assert cells.length==16;
        cells[5]="Verb";cells[6]="Interpret written words.";cells[9]="อ่าน";cells[10]="àan";
        cells[13]="การอ่าน (kaan-àan) reading";cells[15]="Ready";
        String ready=String.join("\t",cells);
        ResearchBatch.Result result=ResearchBatch.review("```tsv\n"+lines[0]+"\n"+lines[2]+"\n"+ready+"\n```",entries);
        assert result.skipped==1&&result.changes.size()==1;
        JSONObject proposed=result.changes.get(0).after;
        assert proposed.getString("notes").equals("PRIVATE")&&!word.has("classification");
        assert ResearchFile.detail(proposed,"read").getString("family").equals(cells[13]);
        assert ResearchFile.detail(proposed,"read").getString("exampleReading").equals("àan");
        assert proposed.getString("meaning").equals("read\nstudy");
        reject(ready+"\n"+ready,entries);
        reject(ready.replace("อ่าน","other"),entries);
        reject(ready+"\textra",entries);
        assert ResearchSheets.decode(new JSONArray().put(new JSONArray(Arrays.asList(lines[0].split("\t")))).put(new JSONArray(Arrays.asList(cells)))).equals(lines[0]+"\n"+ready);
        assert ResearchSheets.id("https://example.org/spreadsheets/d/aaaaaaaaaaaaaaaaaaaa").isEmpty();
        assert ResearchSheets.id("https://docs.google.com/spreadsheets/d/aaaaaaaaaaaaaaaaaaaa/edit#gid=11").equals("aaaaaaaaaaaaaaaaaaaa");
        word.put("context","changed");
        assert ResearchBatch.review(ready,entries).changes.isEmpty();
        word.put("word","=test");
        assert ResearchBatch.table(Collections.singletonList(word),false).contains("'=test");
        System.out.println("Batch and Sheets checks passed");
    }
}
