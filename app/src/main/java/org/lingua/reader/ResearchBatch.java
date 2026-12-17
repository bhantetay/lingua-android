package org.lingua.reader;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.*;
import org.json.*;

/** One pasteable line per sense. Keys identify a specific revision without exposing local IDs. */
final class ResearchBatch {
    static final String LEGACY_HEADER="Key\tWord\tFrom\tTo\tMeaning\tPart of speech\tDefinition\tUsage\tReading\tExample\tExample reading\tExample translation\tSource\tWord family\tContext\tStatus";
    static final String HEADER=LEGACY_HEADER+"\tEtymology\tLiteral meaning\tSynonym distinctions\tAntonyms\tRegion or dialect\tRegional usage\tCentral Thai equivalent\tExample 2\tExample 2 reading\tExample 2 translation\tExample 2 source\tExample 3\tExample 3 reading\tExample 3 translation\tExample 3 source\tEtymology source\tTranslation equivalence\tHow the words fit\tSource grammar";
    static final int WIDTH=HEADER.split("\t").length;
    static final String[] EXTRA={"etymology","literalMeaning","distinction","antonyms","region","regionalUsage","centralThai","example2","reading2","translation2","source2","example3","reading3","translation3","source3","originSource","equivalence","breakdown","grammar"};
    static final String[] FIELDS={"translation","classification","definition","usage","pronunciation","example",
        "exampleReading","exampleTranslation","references","family"};
    static final int SHARE_LIMIT=180000;
    private static String key(JSONObject e,String revision,int slot)throws Exception{
        String seed=e.getString("researchId")+":"+revision+":"+slot;
        byte[] hash=MessageDigest.getInstance("SHA-256").digest(seed.getBytes(StandardCharsets.UTF_8));
        StringBuilder out=new StringBuilder("L");
        for(int i=0;i<10;i++)out.append(Integer.toHexString(256+(hash[i]&255)).substring(1));
        return out.toString();
    }
    private static String safe(String raw){
        String s=raw.replaceAll("[\\p{Cntrl}\\u2028\\u2029]+"," ").trim();
        if(s.isEmpty())return "-";
        return WordExport.cell(s).startsWith("\"'")||s.startsWith("\"")?"'"+s:s;
    }
    static String table(List<JSONObject> selected,boolean context)throws Exception{
        StringBuilder out=new StringBuilder(HEADER);
        for(JSONObject e:selected){
            String revision=ResearchFile.revision(e);
            int slot=0;
            List<String> senses=ResearchFile.senses(e);
            if(senses.isEmpty())senses.add("");
            for(String meaning:senses){
                String[] row=new String[WIDTH];
                Arrays.fill(row,"-");
                row[0]=key(e,revision,slot++);
                row[1]=safe(e.getString("word"));
                row[2]=safe(e.getString("source"));
                row[3]=safe(e.getString("target"));
                row[4]=safe(meaning);
                row[5]=safe(e.optString("classification"));
                row[8]=safe(e.optString("pronunciation"));
                if(context)row[14]=safe(VocabularyDetails.excerpt(e.optString("context"),e.getString("word"),e.optInt("contextOffset",-1)));
                row[15]="Pending";
                out.append('\n').append(String.join("\t",row));
                if(out.length()>SHARE_LIMIT)throw new IOException("Choose fewer words for this batch.");
            }
        }
        return out.toString();
    }
    static boolean isTable(String input){
        return input.startsWith(LEGACY_HEADER) && (input.startsWith(HEADER+"\n") ||
            input.startsWith(HEADER+"\r\n") || input.startsWith(LEGACY_HEADER+"\n") ||
            input.startsWith(LEGACY_HEADER+"\r\n"));
    }
    static String[] lines(String input)throws IOException{
        if(input.length()>ResearchFile.LIMIT)throw new IOException("Choose a smaller batch.");
        String s=input.trim().replace("\r\n","\n");
        if(s.startsWith("```")&&s.endsWith("```")&&s.contains("\n"))s=s.substring(s.indexOf('\n')+1,s.length()-3).trim();
        String[] lines=s.split("\n",5002);
        if(lines.length>5001)throw new IOException("Choose fewer rows.");
        return lines;
    }
    static final class Result {
        final List<ResearchFile.Proposal> changes;
        final int skipped;
        Result(List<ResearchFile.Proposal> changes,int skipped){this.changes=changes;this.skipped=skipped;}
    }
    static Result review(String input,JSONArray entries)throws Exception{
        Map<String,JSONObject> matching=new HashMap<>();
        Set<String> ids=new HashSet<>();
        for(int i=0;i<entries.length();i++){
            JSONObject e=entries.optJSONObject(i);
            if(e==null||e.optString("researchId").isEmpty())continue;
            if(!ids.add(e.getString("researchId")))throw new IOException("Duplicate local IDs. Prepare another batch.");
            String rev=ResearchFile.revision(e);
            int count=Math.max(1,ResearchFile.senses(e).size());
            for(int n=0;n<count;n++){
                JSONObject row=new JSONObject();
                for(String k:ResearchFile.COLUMNS)row.put(k,"");
                for(String k:new String[]{"word","source","target","context"})row.put(k,e.optString(k));
                matching.put(key(e,rev,n),row.put("entry",e.getString("researchId")).put("revision",rev).put("sense","S"+(n+1)));
            }
        }
        int skipped=0;
        JSONArray rows=new JSONArray();
        Set<String> seen=new HashSet<>();
        for(String line:lines(input)){
            if(line.equals(HEADER)||line.equals(LEGACY_HEADER)||line.trim().isEmpty())continue;
            String[] v=line.split("\t",WIDTH+1);
            if(v.length!=16&&v.length!=WIDTH)throw new IOException("Copy all "+WIDTH+" columns, including the final dashes.");
            if(!"Ready".equalsIgnoreCase(v[15].trim())){skipped++;continue;}
            JSONObject row=matching.get(v[0]);
            if(row==null){skipped++;continue;}
            if(!seen.add(v[0]))throw new IOException("Repeated result. Keep only one ready row per key.");
            int column=1;
            for(String k:new String[]{"word","source","target"})
                if(!safe(row.getString(k)).equals(v[column++]))throw new IOException("Word or language changed.");
            for(String k:FIELDS){
                String value=v[column++].trim();
                if(!"-".equals(value))row.put(v.length==WIDTH&&k.equals("references")?"exampleSource":k,value);
            }
            if(v.length==WIDTH){
                for(int j=0;j<EXTRA.length;j++){
                    String value=v[16+j].trim();
                    if(!"-".equals(value))row.put(EXTRA[j],value);
                }
                for(String required:new String[]{"classification","definition","pronunciation","example","exampleReading","exampleTranslation","exampleSource"})
                    if(row.getString(required).isEmpty())throw new IOException("Ready rows need grammar, reading, definition and a sourced example.");
                for(String suffix:new String[]{"2","3"}){
                    int present=0;
                    for(String prefix:new String[]{"example","reading","translation","source"})
                        if(!row.getString(prefix+suffix).isEmpty())present++;
                    if(present!=0&&present!=4)throw new IOException("Example "+suffix+" needs all four fields or four dashes.");
                }
                if(row.getString("etymology").isEmpty()!=row.getString("originSource").isEmpty())
                    throw new IOException("Include both etymology and its source, or leave both as dashes.");
                for(String k:new String[]{"exampleSource","source2","source3","originSource"}){
                    String url=row.getString(k);
                    if(!url.isEmpty()&&!url.matches("https?://[^\\s/]+.*"))throw new IOException("Use direct example and origin links.");
                }
            }
            if(row.getString("translation").isEmpty())throw new IOException("A ready row needs a meaning.");
            rows.put(row);
        }
        if(rows.length()==0)return new Result(Collections.emptyList(),skipped);
        String data=new JSONObject().put("format","lingua-research-1").put("rows",rows).toString();
        return new Result(ResearchFile.parse(data,entries),skipped);
    }
}
