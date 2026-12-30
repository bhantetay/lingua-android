package org.lingua.reader;

import org.json.*;
import java.io.*;
import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/** Only the fields below can cross the research boundary. One row per distinct sense. */
final class ResearchFile {
    static final String[] SENSE={"definition","distinction","usage","example","exampleTranslation","exampleReading","family",
        "literalMeaning","antonyms","example2","reading2","translation2","source2","example3","reading3","translation3","source3","equivalence","breakdown","grammar","exampleSource","relatedEntries","usageDistinction","researchNotes"};
    static final String[] LABELS={"Definition","How it differs from similar words","Usage","Example in the original language","Example translation","Example pronunciation","Word family",
        "Literal meaning","Antonyms","Example 2","Example 2 reading","Example 2 translation","Example 2 source","Example 3","Example 3 reading","Example 3 translation","Example 3 source","Translation equivalence","How the words fit","Source grammar","Primary example source","Compare with","Distinction","Research notes"};
    static final String[] WORD={"pronunciation","classification","etymology","region","regionalUsage","centralThai","references","originSource"};
    static final String[] NAMES={"Pronunciation","Part of speech","Etymology","Region or dialect","Regional meaning or usage","Central Thai equivalent","References","Etymology source"};
    static final String[] COLUMNS={"entry","revision","word","source","target","context","sense","translation",
        "definition","distinction","usage","example","exampleTranslation","exampleReading","family","pronunciation","classification","etymology","region","regionalUsage","centralThai","references","originSource",
        "literalMeaning","antonyms","example2","reading2","translation2","source2","example3","reading3","translation3","source3","equivalence","breakdown","grammar","exampleSource","qualifier","relatedEntries","usageDistinction","researchNotes"};
    static final String[] TITLES={"Precise translation","Compare similar words","Thai regional usage","Etymology","Dictionary audit","Comprehensive research"};
    static final String[] GOALS={
        "Find the most precise translation for each sense in context. Explain why the nearest usual alternatives are less exact.",
        "Contrast confusing near-synonyms with minimal examples. Distinguish register, intention and collocations.",
        "Check regional usage, especially Isan and Northern Thai. Distinguish a dialect-specific sense from pronunciation or a shared word.",
        "Trace well-attested origins and changes of sense. Distinguish borrowing from resemblance. Check Pali and Sanskrit where relevant.",
        "Compare entries for real duplicates, misleading shared glosses, omissions and conflicts. Record distinctions without merging words.",
        "Research exact meanings, usage, example sentences with translations, near-synonyms, pronunciation and etymology. Check regional usage where relevant."
    };
    static String prompt(int index,String standard){
        return ResearchStandard.instructions(standard,GOALS[index])+FILE_FORMAT;
    }
    static final String FILE_FORMAT="\n\nReturn a downloadable file in the original format with exactly the supplied columns. Preserve entry, revision, word, source, target, context and sense. Fill all supported fields. Keep translation bare. Use the separate qualifier field without brackets. A blank preserves the existing qualifier. Use REMOVE to propose retiring one. Part of speech may differ by sense. Keep the headword reading consistent. Origins, regions and sources may differ by sense when supported. Only add a new numbered sense for a distinct attested meaning. For CSV use quoted UTF-8 fields. For JSON preserve the format and rows structure.";
    static JSONObject detail(JSONObject entry,String translation){
        JSONObject all=entry==null?null:entry.optJSONObject("senseDetails");
        JSONObject row=all==null?null:all.optJSONObject(translation);
        return row==null?new JSONObject():row;
    }
    static final String[] EVIDENCE={"etymology","region","regionalUsage","centralThai","references","originSource"};
    static String evidence(JSONObject entry,String sense,String field){
        return detail(entry,sense).optString(field,entry.optString(field));
    }
    static String role(JSONObject entry,String meaning){
        return detail(entry,meaning).optString("role",entry.optString("classification"));
    }
    static List<String> senses(JSONObject entry){
        List<String> values=PersonalLexicon.meanings(entry.optString("meaning"));
        String preferred=PersonalLexicon.spelling(entry.optString("preferredMeaning"));
        if(values.remove(preferred))values.add(0,preferred);
        return values;
    }
    static String description(JSONObject entry){
        List<String> lines=new ArrayList<>();
        for(String translation:senses(entry)){
            lines.add(translation);
            if(detail(entry,translation).has("role"))lines.add("Part of speech · "+role(entry,translation));
            if(detail(entry,translation).has("qualifier"))lines.add("Context · "+detail(entry,translation).optString("qualifier"));
            JSONObject row=detail(entry,translation);
            for(int i=2;i<WORD.length;i++)if(row.has(WORD[i]))lines.add(NAMES[i]+" · "+row.optString(WORD[i]));
            for(int i=0;i<SENSE.length;i++){
                String value=EntryText.researchValue(SENSE[i],row.optString(SENSE[i]));
                if(!value.isEmpty())lines.add(LABELS[i]+" · "+value);
            }
        }
        for(int i=0;i<WORD.length;i++)if(!entry.optString(WORD[i]).isEmpty())lines.add(NAMES[i]+" · "+entry.optString(WORD[i]));
        return String.join("\n",lines);
    }
    private static boolean optional(String key){return key.equals("qualifier")||key.equals("originSource")||Arrays.asList(SENSE).indexOf(key)>=5;}
    static String revision(JSONObject entry)throws Exception{
        JSONArray values=new JSONArray();
        for(String field:new String[]{"word","source","target","context","thaiReading","researchStatus"})values.put(entry.optString(field));
        for(String key:WORD){
            if(!optional(key))values.put(entry.optString(key));
            else if(!entry.optString(key).isEmpty())values.put(key+"="+entry.optString(key));
        }
        for(String text:senses(entry)){
            values.put(text);
            JSONObject sense=detail(entry,text);
            for(String key:EVIDENCE)if(sense.has(key))values.put(key+"="+sense.optString(key));
            if(detail(entry,text).has("qualifier"))values.put("qualifier="+detail(entry,text).optString("qualifier"));
            if(detail(entry,text).has("role"))values.put("role="+role(entry,text));
            for(String key:SENSE){
                String value=detail(entry,text).optString(key);
                if(optional(key)){if(!value.isEmpty())values.put(key+"="+value);}
                else values.put(value);
            }
        }
        byte[] bytes=MessageDigest.getInstance("SHA-256").digest(values.toString().getBytes(StandardCharsets.UTF_8));
        StringBuilder hex=new StringBuilder("r");
        for(byte b:bytes)hex.append(Integer.toHexString(256+(b&255)).substring(1));
        return hex.toString();
    }
    static String write(List<JSONObject> entries,boolean csv)throws Exception{
        JSONArray rows=new JSONArray();StringBuilder out=new StringBuilder();
        if(csv){out.append('\ufeff');line(out,COLUMNS);}
        int size=0,total=0;
        for(JSONObject e:entries){
            String rev=revision(e);int n=0;
            for(String translation:senses(e)){
                JSONObject row=new JSONObject().put("entry",e.getString("researchId")).put("revision",rev)
                    .put("sense","S"+(++n)).put("translation",translation);
                for(String key:new String[]{"word","source","target","context"})row.put(key,e.optString(key));
                for(String key:WORD)row.put(key,key.equals("classification")?role(e,translation):evidence(e,translation,key));
                for(String key:SENSE)row.put(key,detail(e,translation).optString(key));
                for(String field:READINGS)if(ReadingQuality.invalid(StudyProfile.code(e.optString("source")),e.optString("word"),row.optString(field)))row.put(field,"");
                row.put("qualifier",detail(e,translation).optString("qualifier"));
                if(++size>5000||n>100)throw new IOException("Too many senses. Filter the list first.");
                for(String key:COLUMNS){
                    String value=row.getString(key);
                    total+=value.length();
                    if(total>LIMIT||value.length()>(key.equals("context")?200000:8000))throw new IOException("Research fields too long.");
                }
                if(csv){
                    String[] fields=new String[COLUMNS.length];
                    for(int i=0;i<fields.length;i++)fields[i]=row.getString(COLUMNS[i]);
                    line(out,fields);
                }else rows.put(row);
                if(out.length()>LIMIT)throw new IOException("Choose fewer words.");
            }
        }
        String data=csv?out.toString():new JSONObject().put("format","lingua-research-1").put("rows",rows).toString();
        if(data.getBytes(StandardCharsets.UTF_8).length>LIMIT)throw new IOException("Choose fewer words.");
        return data;
    }
    static final int LIMIT=6_000_000;
    private static void line(StringBuilder out,String[] values){
        for(int i=0;i<values.length;i++){
            if(i>0)out.append(',');
            out.append(WordExport.cell(values[i]));
        }
        out.append("\r\n");
    }
    private static JSONArray csv(String text)throws Exception{
        JSONArray rows=new JSONArray();List<String> names=null,fields=new ArrayList<>();
        StringBuilder field=new StringBuilder();boolean quoted=false,closed=false;
        for(int i=0;i<=text.length();i++){
            char c=i==text.length()?'\n':text.charAt(i);
            if(quoted){
                if(c!='"')field.append(c);
                else if(i+1<text.length()&&text.charAt(i+1)=='"'){field.append('"');i++;}
                else{quoted=false;closed=true;}
            }else if(c==','||c=='\n'||c=='\r'){
                String value=field.toString();
                if(value.startsWith("'")&&WordExport.cell(value.substring(1)).startsWith("\"'"))value=value.substring(1);
                fields.add(value);field.setLength(0);closed=false;
                if(fields.size()>COLUMNS.length)throw new IOException("Unexpected columns.");
                if(c==',')continue;
                if(c=='\r'&&i+1<text.length()&&text.charAt(i+1)=='\n')i++;
                if(fields.size()==1&&value.isEmpty()){fields.clear();continue;}
                if(names==null){
                    if(new HashSet<>(fields).size()!=fields.size()||!Arrays.asList(COLUMNS).containsAll(fields))
                        throw new IOException("Use a SerenReader or Lingua research spreadsheet.");
                    for(String name:COLUMNS)if(!optional(name)&&!fields.contains(name))throw new IOException("Missing research column.");
                    names=new ArrayList<>(fields);
                }else{
                    if(fields.size()!=names.size()||rows.length()>=5000)throw new IOException("Invalid spreadsheet row.");
                    JSONObject row=new JSONObject();
                    for(int j=0;j<names.size();j++)row.put(names.get(j),fields.get(j));
                    rows.put(row);
                }
                fields.clear();
            }else if(closed)throw new IOException("Invalid quotes.");
            else if(c=='"'&&field.length()==0)quoted=true;
            else field.append(c);
        }
        if(quoted)throw new IOException("Unclosed quote.");
        return rows;
    }

    static class Proposal {
        final int index;
        final JSONObject before,after;
        final Map<String,String> shared=new LinkedHashMap<>();
        final Map<String,String> removals;
        Proposal(int index,JSONObject before,JSONObject after){this(index,before,after,Collections.emptyMap());}
        Proposal(int index,JSONObject before,JSONObject after,Map<String,String> removals){
            this.index=index;this.before=before;this.after=after;this.removals=removals;
        }
        String removedGloss(String meaning){
            return EntryText.gloss(meaning,detail(before,meaning).optString("qualifier"));
        }
    }
    static List<Proposal> parse(String text,JSONArray vocab)throws Exception{
        ResearchBatch.Result result=review(text,vocab);
        if(!result.issues.isEmpty())throw new IOException(result.issues.get(0).reason);
        return result.changes;
    }
    static ResearchBatch.Result review(String text,JSONArray vocab)throws Exception{
        ResearchBatch.Result result=new ResearchBatch.Result();
        Set<String> blocked=new HashSet<>();
        Set<String> identities=new HashSet<>();
        if(text.length()>LIMIT)throw new IOException("File too large.");
        if(text.startsWith("\ufeff"))text=text.substring(1);
        JSONArray rows;
        if(text.trim().startsWith("{")){
            int depth=0;boolean quoted=false;
            for(int i=0;i<text.length();i++){
                char c=text.charAt(i);
                if(quoted&&c=='\\'){i++;continue;}
                if(c=='"')quoted=!quoted;
                if(quoted)continue;
                if(c=='['||c=='{')depth++;
                if(c==']'||c=='}')depth--;
                if(depth<0||depth>4||c=='/'||c=='#'||c==39)throw new IOException("Invalid research file.");
            }
            if(depth!=0||quoted)throw new IOException("Incomplete research file.");
            JSONObject root=new JSONObject(text);
            if(!"lingua-research-1".equals(root.optString("format")))throw new IOException("Unknown file.");
            rows=root.getJSONArray("rows");
        }else rows=csv(text);
        if(rows.length()==0||rows.length()>5000)throw new IOException("Check the row count.");
        Map<String,Integer> ids=new HashMap<>();
        for(int i=0;i<vocab.length();i++){
            JSONObject e=vocab.optJSONObject(i);if(e==null)continue;
            identities.add(identity(e.optString("source"),e.optString("target"),e.optString("word")));
            String id=e.optString("researchId");
            if(!id.isEmpty())ids.put(id,ids.containsKey(id)?-1:i);
        }
        Map<String,Map<Integer,JSONObject>> grouped=new LinkedHashMap<>();
        for(int i=0;i<rows.length();i++){
            JSONObject row=rows.getJSONObject(i);
            validateRow(row);
            String id=row.getString("entry"),number=row.getString("sense");
            if(id.equals("NEW")&&row.getString("revision").isEmpty()&&number.equals("S1")){
                String word=PersonalLexicon.spelling(row.getString("word"));
                String source=row.getString("source"),target=row.getString("target");
                String identity=identity(source,target,word);
                if(word.isEmpty()||word.length()>300||source.trim().isEmpty()||target.trim().isEmpty()
                        ||row.getString("translation").trim().isEmpty()||!identities.add(identity)){
                    result.issues.add(new ResearchBatch.Issue(row,"Check the headword, language pair and meaning. New words must be distinct.",Collections.emptyList()));
                    continue;
                }
                JSONObject fresh=new JSONObject().put("word",word).put("source",source).put("target",target)
                    .put("researchId",UUID.randomUUID().toString()).put("meaning","").put("context",row.getString("context"));
                row.put("word",word).put("revision",revision(fresh));
                result.compare(vocab.length()+i,fresh,Collections.singletonMap(1,row));
                continue;
            }
            int index=ids.getOrDefault(id,-1);
            if(index<0||!number.matches("S([1-9][0-9]?|100)")){
                if(blocked.add(id))result.issues.add(new ResearchBatch.Issue(index<0?row:vocab.getJSONObject(index),
                    "The saved entry or meaning could not be matched. Export this word again.",Collections.emptyList()));
                continue;
            }
            Map<Integer,JSONObject> group=grouped.computeIfAbsent(id,k->new TreeMap<>());
            if(group.put(Integer.parseInt(number.substring(1)),row)!=null&&blocked.add(id))
                result.issues.add(new ResearchBatch.Issue(vocab.getJSONObject(index),"Repeated meaning. Keep one row per meaning.",Collections.emptyList()));
        }
        for(String id:grouped.keySet())if(!blocked.contains(id)){
            int index=ids.get(id);
            result.compare(index,vocab.getJSONObject(index),grouped.get(id));
        }
        GlossContrast.compare(vocab,result.changes);
        return result;
    }
    private static String identity(String source,String target,String word){
        String from=TranslationPolicy.locale(source).toLanguageTag(),to=TranslationPolicy.locale(target).toLanguageTag();
        return PersonalLexicon.identity(from.equals("und")?source:from,to.equals("und")?target:to,word);
    }
    private static final String[] READINGS={"pronunciation","exampleReading","reading2","reading3"};
    static void validateRow(JSONObject row)throws Exception{
        for(String key:COLUMNS){
            if(optional(key)&&!row.has(key))row.put(key,"");
            Object value=row.opt(key);
            if(!(value instanceof String)||((String)value).length()>(key.equals("context")?200000:8000))throw new IOException("Invalid field.");
        }
        String language=StudyProfile.code(row.optString("source"));
        for(String key:READINGS)
            if(ReadingQuality.invalid(language,row.optString("word"),row.optString(key)))throw new IOException("Use a pronunciation written in letters for "+key+".");
        if(ResearchEvidence.supported(language))for(String key:new String[]{"family","distinction","antonyms"}){
            String raw=row.optString(key);
            if(raw.contains("~"))for(WordRelations relation:WordRelations.parse(key,raw))
                if(ReadingQuality.invalid(language,relation.word,relation.reading))throw new IOException("Check the reading for "+relation.word+".");
        }
        row.put("literalMeaning",EntryText.literal(row.optString("literalMeaning")));
    }
    static Proposal proposal(int index,JSONObject old,Map<Integer,JSONObject> group)throws Exception{
        String rev=revision(old);
        JSONObject next=new JSONObject(old.toString()),details=new JSONObject();
        List<String> meanings=senses(old);Map<String,String> updates=new HashMap<>();
        // Stage by sense number. A returned headword may still belong to another
        // slot until that slot is renamed or removed in the same reply.
        List<JSONObject> staged=new ArrayList<>();
        List<String> roles=new ArrayList<>();
        for(String sense:meanings){
            staged.add(new JSONObject(detail(old,sense).toString()));
            roles.add(role(old,sense));
        }
        Set<Integer> removed=new HashSet<>();
        Map<String,String> reasons=new LinkedHashMap<>();
        for(Map.Entry<Integer,JSONObject> pair:group.entrySet()){
            JSONObject row=pair.getValue();int slot=pair.getKey()-1;
            if(slot>meanings.size()||!rev.equals(row.getString("revision")))throw new IOException("Entry changed. Export again.");
            for(String k:new String[]{"word","source","target"})if(!row.getString(k).equals(old.optString(k)))throw new IOException("Headword mismatch.");
            if(row.optBoolean("removeSense")){
                if(slot>=meanings.size())throw new IOException("Unknown sense.");
                String reason=row.getString("definition"),extra=row.optString("researchNotes").trim();
                if(!extra.isEmpty()&&!extra.equals(reason))reason+="\n"+extra;
                reasons.put(meanings.get(slot),reason);
                removed.add(slot);
                continue;
            }
            String prior=slot==meanings.size()?"":meanings.get(slot);
            JSONObject sense=new JSONObject(detail(old,prior).toString());
            for(String k:WORD){
                String value=row.getString(k).trim();
                if(!value.isEmpty()&&Arrays.asList(EVIDENCE).contains(k)){
                    if(meanings.size()>1||group.size()>1||slot>0){
                        if(!value.equals(evidence(old,prior,k)))sense.put(k,value);
                        continue;
                    }
                    sense.remove(k);
                }
                if(value.isEmpty())continue;
                if(k.equals("classification")){
                    if(slot==0)next.put(k,value);
                    continue;
                }
                if(updates.containsKey(k)&&!value.equals(updates.get(k)))throw new IOException("Different values for "+NAMES[Arrays.asList(WORD).indexOf(k)].toLowerCase(Locale.ROOT)+".");
                updates.put(k,value);next.put(k,value);
            }
            boolean add=slot==meanings.size();
            String translation=PersonalLexicon.spelling(row.getString("translation"));
            if(translation.isEmpty())translation=prior;
            if(translation.isEmpty()||translation.matches("(?s).*\\R.*"))throw new IOException("Check duplicate meanings.");
            String part=row.getString("classification").trim();
            if(add)roles.add(part);else if(!part.isEmpty())roles.set(slot,part);
            for(String k:SENSE){
                String value=EntryText.researchValue(k,row.optString(k)).trim();
                if(!value.isEmpty())sense.put(k,value);
            }
            String function=GrammarUses.function(old,prior);
            if(!function.isEmpty()&&translation.equals(prior)&&GrammarUses.label(sense.optString("grammar")).isEmpty()&&!"Replace".equalsIgnoreCase(row.optString("status")))
                sense.put("grammar","[Function: "+function+"] "+sense.optString("grammar"));
            String scope=row.optString("qualifier").trim();
            if(scope.equals("REMOVE"))sense.remove("qualifier");
            else if(!scope.isEmpty()&&!scope.equals("-")&&!scope.equals(sense.optString("qualifier"))){
                scope=EntryText.qualifier(scope);
                if(scope.isEmpty()||scope.length()>100||scope.contains("[")||scope.contains("]"))
                    throw new IOException("Use one short sense qualifier.");
                sense.put("qualifier",scope);
            }
            if(add){meanings.add(translation);staged.add(sense);}
            else{meanings.set(slot,translation);staged.set(slot,sense);}
        }
        Set<Integer> completed=new HashSet<>();
        if(!removed.isEmpty()&&removed.size()==group.size())throw new IOException("Removal needs a verified remaining meaning.");
        List<String> remaining=new ArrayList<>();
        List<Integer> order=new ArrayList<>();
        for(int i=0;i<meanings.size();i++)if(!removed.contains(i))order.add(i);
        // Only reorder a complete word. Unsubmitted senses keep their positions.
        if(group.size()==meanings.size()&&group.get(1).has("replyOrder"))
            order.sort(Comparator.comparingInt(i->group.get(i+1).optInt("replyOrder")));
        for(int i:order){
            String meaning=meanings.get(i);
            if(details.has(meaning))throw new IOException("Check duplicate meanings.");
            remaining.add(meaning);
            if(group.containsKey(i+1))completed.add(remaining.size());
            String role=roles.get(i);
            JSONObject detail=staged.get(i);
            details.put(meaning,detail);
            if(!role.isEmpty()&&!role.equals(next.optString("classification")))detail.put("role",role);
            else detail.remove("role");
        }
        next.put("senseDetails",details).put("meaning",String.join("\n",remaining)).put("preferredMeaning",remaining.get(0));
        if(revision(next).equals(rev))return null;
        ResearchEvidence.proposal(old,next,senses(old),order);
        ResearchProgress.complete(old,next,completed);
        return new Proposal(index,old,next,reasons);
    }
    static String overlaps(JSONArray entries){
        Map<String,Set<String>> groups=new LinkedHashMap<>();
        for(int i=0;i<entries.length();i++){
            JSONObject e=entries.optJSONObject(i);if(e==null)continue;
            for(String sense:senses(e)){
                String key=PersonalLexicon.identity(e.optString("source"),e.optString("target"),sense.toLowerCase(Locale.ROOT));
                groups.computeIfAbsent(key,k->new LinkedHashSet<>()).add(PersonalLexicon.spelling(e.optString("word")));
            }
        }
        StringBuilder report=new StringBuilder();
        for(Map.Entry<String,Set<String>> group:groups.entrySet())if(group.getValue().size()>1){
            String key=group.getKey();
            report.append(key.substring(key.lastIndexOf(0)+1)).append("  ·  ").append(String.join(", ",group.getValue())).append("\n\n");
            if(report.length()>12000){report.append("More matches omitted.");break;}
        }
        return report.length()==0?"No shared translations found.":"These words share a translation. This can be correct. Compare their usage before editing.\n\n"+report;
    }
}
