package org.lingua.reader;

import java.io.IOException;
import org.json.JSONObject;

/** Optional, sourced, per-sense disclosure. The existing Usage cell survives file and Sheets round trips. */
final class SinhalaUsage {
    static final String JSON="""
        On a Standard or Deep Sinhala meaning, keep normal usage prose and add the optional object "sinhala":{"variety":"spoken","note":"…","source":"https://…","counterpart":"…","reading":"…","contrast":"…","counterpartSource":"https://…"}.
        Use exactly spoken, written or both for the evidenced tendency of this sense. Give a practical note on setting and a direct link supporting the classification. For both, require evidence for both varieties and omit the last four fields. For spoken give a verified written counterpart if useful, for written a conversational one. Give those four fields together, including Sinhala script, Latin reading, limits on substitution and an independent direct citation. No vertical bars inside values. Omit uncertain comparisons or the whole object when unsupported.
        """;
    static final String FILE="For supported Sinhala distinctions only, append to the usage cell on its own line: Sinhala · spoken | setting | HTTPS source. Use spoken, written or both. For spoken or written only, optionally append four more fields separated by | for the other variety: Sinhala form | Latin reading | contrast | direct HTTPS source. Omit unsupported fields as a group.";
    private static final String PREFIX="Sinhala · ";
    final String label,note,source,other,form,reading,contrast,link,prose,record;
    private SinhalaUsage(String raw,int start)throws IOException{
        prose=raw.substring(0,start).trim();
        record=raw.substring(start).trim();
        if(!record.startsWith(PREFIX)||record.matches("(?s).*[\\p{Cntrl}\\u2028\\u2029].*"))throw invalid();
        String[] fields=record.substring(PREFIX.length()).split("[|]",8);
        if(fields.length!=3&&fields.length!=7)throw invalid();
        for(int i=0;i<fields.length;i++){
            fields[i]=fields[i].trim();
            if(fields[i].isEmpty()||fields[i].equals("-")||fields[i].length()>1000||fields[i].contains("\n"))throw invalid();
        }
        label=switch(fields[0]){
            case "spoken" -> "Usually spoken";
            case "written" -> "Usually written";
            case "both" -> "Spoken and written";
            default -> throw invalid();
        };
        note=fields[1];source=fields[2];
        if(ReviewFields.sourceHost(source).isEmpty())throw invalid();
        if(fields.length==7){
            other=fields[0].equals("spoken")?"In writing":"In conversation";
            form=fields[3];reading=fields[4];contrast=fields[5];link=fields[6];
            if(fields[0].equals("both")||!form.matches(".*[අ-ෆ].*")||ReadingQuality.invalid("si",form,reading)||
                    ReviewFields.sourceHost(link).isEmpty())throw invalid();
        }else other=form=reading=contrast=link="";
    }
    private static IOException invalid(){
        return new IOException("Check the Sinhala variety, note and direct HTTPS evidence. Include all counterpart fields together or omit them.");
    }
    static SinhalaUsage read(JSONObject entry,String usage){
        if(entry==null||!usage.contains(PREFIX)||!"si".equals(StudyProfile.code(entry.optString("source"))))return null;
        int start=usage.lastIndexOf(PREFIX);
        if(start>0&&usage.charAt(start-1)!='\n')return null;
        try{return new SinhalaUsage(usage,start);}catch(IOException malformed){return null;}
    }
    static void validate(String usage)throws IOException{
        int at=usage.startsWith(PREFIX)?0:usage.indexOf("\n"+PREFIX)+1;
        if(at==0&&!usage.startsWith(PREFIX))return;
        if(usage.length()>4000)throw invalid();
        new SinhalaUsage(usage,at);
    }
    static String enrich(String prose,SinhalaUsage saved,SinhalaUsage incoming)throws IOException{
        if(saved==null&&incoming==null)return prose;
        String record=saved==null?incoming.record:saved.record;
        if(saved!=null&&incoming!=null&&saved.form.isEmpty()&&!incoming.form.isEmpty()&&saved.label.equals(incoming.label))
            record+=" | "+incoming.form+" | "+incoming.reading+" | "+incoming.contrast+" | "+incoming.link;
        String result=prose.isEmpty()?record:prose+"\n"+record;
        validate(result);
        return result;
    }
    static String attach(String usage,JSONObject item)throws IOException{
        if(item==null||usage.contains(PREFIX)||usage.equals("-"))throw invalid();
        if(item.isNull("variety")||item.isNull("note")||item.isNull("source"))throw invalid();
        StringBuilder result=new StringBuilder(PREFIX);
        for(String key:new String[]{"variety","note","source","counterpart","reading","contrast","counterpartSource"}){
            if(item.isNull(key))continue;
            if(!(item.opt(key) instanceof String)||item.optString(key).length()>1000||item.optString(key).contains("|"))throw invalid();
            if(!key.equals("variety"))result.append(" | ");
            result.append(item.optString(key).trim());
        }
        String line=result.toString();
        if(line.matches("(?s).*[\\p{Cntrl}\\u2028\\u2029].*")||usage.length()+line.length()>=4000)throw invalid();
        return usage+"\n"+new SinhalaUsage(line,0).record;
    }
}
