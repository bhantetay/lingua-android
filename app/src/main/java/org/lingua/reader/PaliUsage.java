package org.lingua.reader;

import java.io.IOException;
import java.util.*;
import org.json.JSONObject;

/** A cited analysis of one occurrence, attached to one sense in the existing Usage cell. */
final class PaliUsage {
    static final String JSON="""
        Pāli card data for Standard and Deep
        Put practical prose in usage. On each meaning include this additional object when the first example supports a specific analysis. Replace all placeholders.
        "pali":{"lemma":"…","parse":"…","role":"…","layer":"canon","reference":"…","source":"https://…","compound":{"note":"…","source":"https://…"}}
        lemma is the dictionary form in Roman Pāli. parse is a short grammatical description in words, up to 120 characters. In role explain how this form works in that sentence. layer must be canon, commentary, subcommentary, later or modern. reference names the work and exact location in the edition. source is the same direct HTTPS passage link as example one. Give the other example locations in researchNotes if the links alone are ambiguous.
        Inside pali, optional root, compound, sandhi, alternative and commentary each take a separate object with note and source exactly like compound above. Include only the ones supported by direct HTTPS evidence. In commentary name the work and locator in the note. Do not put a reconstructed form in lemma. If the analysis is unresolved, explain the gap in researchNotes and omit the object. Omit any unsupported optional item entirely. Single-line strings only, no vertical bars. Keep usage and the whole analysis together under 4,000 characters.
        """;
    static final String FILE="""
        Keep practical usage prose. For a supported analysis append a line to the usage cell in this exact order, using the first example as evidence.
        Pāli · Roman dictionary form | short grammatical parse | function in this sentence | layer | work and passage locator | direct HTTPS passage URL
        Use canon, commentary, subcommentary, later or modern for layer. The parse must fit in 120 characters. Optionally add separately supported lines in the form Root · explanation | direct HTTPS source. Use Root, Compound, Sandhi, Alternative or Commentary once each as applicable. Name the commentary and locator in its explanation. Do not use vertical bars within values. Keep the entire cell within 4,000 characters. Leave uncertain details out. Preserve existing evidence.
        """;
    private static final String PREFIX="Pāli · ";
    enum Detail {
        ROOT("Root"),COMPOUND("Compound"),SANDHI("Sandhi"),ALTERNATIVE("Alternative"),COMMENTARY("Commentary");
        final String label;
        Detail(String label){this.label=label;}
        String key(){return name().toLowerCase(Locale.ROOT);}
    }
    static final class Note {
        final String text,source;
        Note(String text,String source){this.text=text;this.source=source;}
    }
    final Map<Detail,Note> details=new EnumMap<>(Detail.class);
    final String prose,record,lemma,parse,role,layer,reference,source;
    private static IOException invalid(){
        return new IOException("Check the Pāli lemma, parse, role, text layer, passage reference and HTTPS evidence. Each optional note needs its own source.");
    }
    private static String field(String s)throws IOException{
        String value=s.trim();
        if(value.isEmpty()||value.length()>1000||value.equals("-")||value.equals("…")||s.matches("(?s).*[|\\p{Cntrl}\\u2028\\u2029].*"))throw invalid();
        return value;
    }
    private static String get(JSONObject item,String key)throws IOException{
        if(item==null||!(item.opt(key) instanceof String))throw invalid();
        return field(item.optString(key));
    }
    private static String link(String value)throws IOException{
        if(ReviewFields.sourceHost(value).isEmpty())throw invalid();
        return value;
    }
    private PaliUsage(String raw,int start)throws IOException{
        if(raw.length()>4000)throw new IOException("Shorten Pāli usage and analysis to 4,000 characters in total.");
        prose=raw.substring(0,start).trim();
        record=raw.substring(start).trim();
        if(!record.startsWith(PREFIX))throw invalid();
        String[] lines=record.substring(PREFIX.length()).split("\\r?\\n",7);
        String[] fields=lines[0].split("[|]",7);
        if(fields.length!=6)throw invalid();
        lemma=field(fields[0]);parse=field(fields[1]);role=field(fields[2]);
        if(lemma.length()>120||parse.length()>120||!lemma.matches("[a-zA-ZāīūṅñṭḍṇḷṃṁĀĪŪṄÑṬḌṆḶṂṀ][a-zA-ZāīūṅñṭḍṇḷṃṁĀĪŪṄÑṬḌṆḶṂṀ\\p{M} ’'‐‑-]*"))throw invalid();
        layer=switch(fields[3].trim()){
            case "canon" -> "Canon";
            case "commentary" -> "Commentary";
            case "subcommentary" -> "Subcommentary";
            case "later" -> "Later text";
            case "modern" -> "Modern text";
            default -> throw invalid();
        };
        reference=field(fields[4]);source=link(field(fields[5]));
        for(int i=1;i<lines.length;i++){
            int at=lines[i].indexOf(" · ");
            if(at<0)throw invalid();
            Detail kind=null;
            for(Detail d:Detail.values())if(d.label.equals(lines[i].substring(0,at)))kind=d;
            if(kind==null||details.containsKey(kind))throw invalid();
            String[] pair=lines[i].substring(at+3).split("[|]",3);
            if(pair.length!=2)throw invalid();
            details.put(kind,new Note(field(pair[0]),link(field(pair[1]))));
        }
    }
    private static int start(String raw){
        if(raw.startsWith(PREFIX))return 0;
        int at=raw.indexOf("\n"+PREFIX);
        return at<0?-1:at+1;
    }
    static PaliUsage read(JSONObject entry,String raw){
        int at=start(raw);
        if(at<0||entry==null||!"pi".equals(StudyProfile.code(entry.optString("source"))))return null;
        try{return new PaliUsage(raw,at);}catch(IOException malformed){return null;}
    }
    static PaliUsage readRecord(String value){
        try{return validate(value);}catch(IOException malformed){return null;}
    }
    static PaliUsage validate(String value)throws IOException{
        int at=start(value);
        return at<0?null:new PaliUsage(value,at);
    }
    // Preserve the established reading during enrichment. Only fill gaps for
    // the same passage and parse. A replacement still goes through review.
    static String enrich(String prose,PaliUsage saved,PaliUsage addition){
        if(saved==null&&addition==null)return prose;
        StringBuilder result=new StringBuilder(prose);
        if(!prose.isEmpty())result.append('\n');
        result.append(saved==null?addition.record:saved.record);
        if(saved!=null&&addition!=null&&saved.source.equals(addition.source)&&saved.lemma.equals(addition.lemma)
                &&saved.parse.equals(addition.parse)&&saved.layer.equals(addition.layer)&&saved.reference.equals(addition.reference)){
            for(Map.Entry<Detail,Note> entry:addition.details.entrySet()){
                if(saved.details.containsKey(entry.getKey()))continue;
                Note note=entry.getValue();
                result.append('\n').append(entry.getKey().label).append(" · ").append(note.text).append(" | ").append(note.source);
            }
        }
        return result.toString();
    }
    static String attach(String usage,JSONObject item)throws IOException{
        if(usage.equals("-")||usage.isEmpty()||start(usage)>=0)throw invalid();
        StringBuilder line=new StringBuilder(usage).append('\n').append(PREFIX).append(get(item,"lemma"));
        for(String key:new String[]{"parse","role","layer","reference","source"})line.append(" | ").append(get(item,key));
        for(Detail d:Detail.values())if(!item.isNull(d.key())){
            JSONObject note=item.optJSONObject(d.key());
            line.append('\n').append(d.label).append(" · ").append(get(note,"note")).append(" | ").append(get(note,"source"));
        }
        String value=line.toString();
        validate(value);
        return value;
    }
}
