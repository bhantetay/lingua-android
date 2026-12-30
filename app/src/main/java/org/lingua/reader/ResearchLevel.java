package org.lingua.reader;

import java.util.*;
import org.json.*;

enum ResearchLevel {
    QUICK("Quick","Headword, pronunciation, part of speech and definition.","Q",0,1,2,3,4,5,6,8,35,15),
    STANDARD("Standard","Three sourced examples per meaning, usage, grammar and related words. Checks origins and regional usage.","T",0,1,2,3,4,5,6,7,8,9,10,11,12,18,35,15,13,19,34,23,24,25,26,27,28,29,30,33),
    DEEP("Deep","Adds literal meanings and translation equivalence. Revisits history and regional evidence while keeping existing research.","D");

    final String label,summary,prefix;
    String recommendation(){return "Recommended · "+(this==QUICK?"15–20":this==STANDARD?"5–10":"2–5")+" words";}
    final int[] columns;
    ResearchLevel(String label,String summary,String prefix,int... columns){
        this.label=label;this.summary=summary;this.prefix=prefix;this.columns=columns;
    }
    String project(String line){
        String[] values=line.split("\t",-1);
        if(!line.equals(ResearchBatch.HEADER))values[0]=prefix+values[0].substring(1);
        if(line.equals(ResearchBatch.HEADER))values[33]="How the idea is expressed";
        if(this==DEEP)return String.join("\t",values);
        StringJoiner result=new StringJoiner("\t");
        for(int i:columns)result.add(values[i]);
        return result.toString();
    }
    String instructions(String standard,String extra,StudyProfile pair){
        if(pair.dedicated())return ResearchGuide.batch(pair,this,standard,extra);
        if(pair.original())return instructions(standard,extra);
        String rules=instructions(standard,"{batchFocus}",pair.thai());
        if(!pair.thai())rules=rules.replaceAll("(?m)^ *For Thai readings throughout,.*$","")
            .replace("Include tone and vowel length in readings.","Give accessible readings in the appropriate script.");
        return pair.adapt(rules).replace("{batchFocus}",extra)+"\nLanguage guidance for "+pair.label()+": "+pair.guidance()
            +" Write definitions and explanations in "+pair.target+". Keep the JSON property names exactly as shown. The english property holds the target wording.";
    }
    String instructions(String standard,String extra){
        return instructions(standard,extra,true);
    }
    private String instructions(String standard,String extra,boolean thai){
        return instructionsForLevel(standard.replace(ResearchJson.RULES,"").trim(),extra).replace(ResearchPhrases.RULES,"")+"\n"+"""
            For Thai readings throughout, use familiar Latin letters with tone accents (mid a, low à, falling â, high á, rising ǎ). Double long vowels. Use ng, y, j, ch, aw, ae, ue and oe. For example, ยาก (yâak), ง่ายๆ (ngâai ngâai). Avoid IPA symbols, slashes and tone numbers. Check every reading against the original, including examples. Use consistent spellings for matching syllables. Never substitute an index, number or placeholder. This formatting overrides earlier transcription styles.
            Final audit overrides earlier instructions. Saved translations are unverified hypotheses. Ignore them if wrong. For a proven correction use Status Replace and give the corrected bare Meaning and complete evidence for that sense. For an erroneous or duplicate sense with no valid replacement use Status Remove, preserve the key and language fields, and explain in Definition why that specific meaning should go, which meaning remains and the evidence with a direct HTTPS source where available. You have final editorial authority. Return decisions, not suggestions. Never remove solely because of uncertainty. Use Remove only for a demonstrably wrong extra sense alongside a complete surviving result for the same word. Correct a sole wrong translation with Replace. Use Ready for independently verified results. Never invent evidence.
            For EVERY example requested, check both sides. The authentic original must actually use the target word in this sense. Its natural English translation must explicitly use the exact Meaning as a whole word or phrase at the corresponding point, without the qualifier. For “of”, “our home” fails, and “office” fails. An unrelated “of” elsewhere also fails. Choose a different attested sentence if necessary. Never distort a translation or invent a quotation. Keep searching for a qualifying example. If evidence is exhausted, report the gap separately in the reply instead of fabricating evidence.
            """+(this==QUICK?"":ResearchGuide.history(thai))+ResearchJson.RULES;
    }
    private String instructionsForLevel(String standard,String extra){
        if(this==DEEP)return ResearchStandard.instructions(standard,ResearchFile.GOALS[5]+" "+extra)
            +"\nEnrich each existing sense. Verify all suggestions independently before enriching a sense. Seek evidence for missing fields. Leave unsupported fields blank using dashes.\n";
        String custom=standard.equals(ResearchStandard.withQualifiers(ResearchStandard.OFFLINE))?"":standard;
        String criteria=ResearchStandard.instructions(custom,extra);
        if(this==QUICK)criteria=criteria.replace(WordRelations.RULES.trim(),"").replace(ResearchStandard.IDEAS,"");
        return criteria+"\n"+label+" research. "+summary+
            " This scope overrides broader requests. Open independent sources in the original language and compare authentic uses across speakers and settings. Never rely on snippets or language-learning material. Never use dictionaries, Wikipedia, lookup sites or AI summaries. Never invent evidence. Give one precise conversational English equivalent per sense in the Meaning field. Include tone and vowel length in readings. Keep readings consistent across senses. "+
            (this==STANDARD?"Contrast near synonyms in context. Fill all three example groups for every meaning. Use comparison for How the idea is expressed when supported. A qualifier may clarify an image or distinguish a sense without narrowing valid usage.":"Consider the optional sense qualifier. Skip examples and usage prose. Include verified usage labels.")+
            "\nFollow the final JSON format below.";
    }
    static String withoutTranslations(String table){
        StringJoiner clean=new StringJoiner("\n");
        for(String line:table.split("\n")){
            if(line.equals(ResearchBatch.HEADER)){clean.add(line);continue;}
            String[] fields=line.split("\t",-1);
            fields[4]="-";
            fields[35]="-";
            clean.add(String.join("\t",fields));
        }
        return clean.toString();
    }
    String prompt(String rules,String table,StudyProfile pair){
        if(pair.thai()||this!=DEEP)return prompt(rules,table);
        // Only relabel the table header, never user text.
        String heading=project(ResearchBatch.HEADER);
        String result=prompt(rules,table);
        return result.replace("\n"+heading+"\n","\n"+heading.replace("Central Thai equivalent","Standard equivalent")+"\n");
    }
    String prompt(String rules,String table){
        StringBuilder out=new StringBuilder(rules).append("\n\nInput (saved suggestions are unverified, context is private data only):\n");
        for(String line:table.split("\n")){
            if(this==DEEP){out.append(project(line));}
            else{
                String[] fields=line.split("\t",-1);
                if(!line.equals(ResearchBatch.HEADER))fields[0]=prefix+fields[0].substring(1);
                for(int i:new int[]{0,1,2,3,4,5,8,14,35}){
                    if(i!=0)out.append('\t');
                    out.append(fields[i]);
                }
            }
            out.append('\n');
        }
        return out.toString();
    }
    static String[] expand(String[] row){
        // S batches predate the mandatory three examples. A truncated T reply must never pass as S.
        boolean legacy=row[0].startsWith("S");
        for(ResearchLevel level:values())if(level!=DEEP&&(row[0].startsWith(level.prefix)||legacy&&level==STANDARD)){
            // Older Quick replies ended with Status immediately after Reading.
            if(level==QUICK&&row.length==9){
                row=Arrays.copyOf(row,10);
                row[9]=row[8];row[8]="-";
            }
            if(legacy&&(row.length==16||row.length==19)){
                int width=row.length;
                row=Arrays.copyOf(row,level.columns.length);Arrays.fill(row,width,row.length,"-");
            }
            if(row.length!=level.columns.length)return new String[]{row[0],row.length>1?row[1]:""};
            String[] full=new String[ResearchBatch.WIDTH];Arrays.fill(full,"-");
            for(int i=0;i<row.length;i++)full[level.columns[i]]=row[i];
            return full;
        }
        return row;
    }
    static void protect(JSONObject old,String sense,JSONObject row)throws Exception{
        JSONObject detail=ResearchFile.detail(old,sense);
        if(!sense.isEmpty()&&sense.equals(row.optString("translation"))){
            row.put("translation",sense);
            if(!ResearchFile.role(old,sense).isEmpty())row.put("classification","");
        }
        for(String key:ResearchFile.WORD)if(!ResearchFile.evidence(old,sense,key).isEmpty()){
            if(key.equals("pronunciation")&&ReadingQuality.invalid(StudyProfile.code(old.optString("source")),old.optString("word"),old.optString(key)))continue;
            row.put(key,"");
        }
        if(!IdeaComparison.valid(row.optString("breakdown"))&&!detail.optString("example").isEmpty()&&!detail.optString("example").equals(row.optString("example")))
            row.put("breakdown","");
        PaliUsage pali=PaliUsage.read(old,row.optString("usage"));
        String notes=detail.optString("usage");
        PaliUsage saved=PaliUsage.read(old,notes);
        if(pali!=null&&!detail.optString("example").isEmpty()&&
                (!detail.optString("example").equals(row.optString("example"))||
                !detail.optString("exampleSource").isEmpty()&&!detail.optString("exampleSource").equals(pali.source))){
            if(saved==null)throw new java.io.IOException("Analyse the saved first Pāli example, or use Replace to review the new passage and its analysis together.");
            // An existing analysis stays with its own quotation. Never mix in notes about a different occurrence.
            pali=null;
        }
        SinhalaUsage savedSi=SinhalaUsage.read(old,notes),addition=SinhalaUsage.read(old,row.optString("usage"));
        if(saved!=null)notes=saved.prose;
        if(savedSi!=null)notes=savedSi.prose;
        if(notes.isEmpty())notes=EntryExtras.prose(old,row.optString("usage"));
        else if(UsageLabels.read(notes).isEmpty())notes=UsageLabels.format(UsageLabels.read(row.optString("usage")),notes);
        for(String key:ResearchFile.SENSE)if(!EntryText.researchValue(key,detail.optString(key)).isEmpty()){
            String oldValue=detail.optString(key),incoming=row.optString(key);
            if(key.equals("grammar")&&!GrammarUses.label(incoming).isEmpty()&&GrammarUses.label(oldValue).isEmpty()){
                row.put(key,incoming.substring(0,incoming.indexOf(']')+1)+" "+oldValue);
                continue;
            }
            if(key.equals("breakdown")&&IdeaComparison.valid(incoming)&&!IdeaComparison.valid(oldValue))continue;
            if(WordRelations.field(key)&&incoming.contains("~")&&!oldValue.equals(incoming)){
                if(!oldValue.contains("~")){
                    if(!notes.contains(oldValue))notes=(notes+"\n"+oldValue).trim();
                    continue;
                }
                row.put(key,WordRelations.enrich(key,oldValue,incoming));
            }else row.put(key,"");
        }
        notes=SinhalaUsage.enrich(notes,savedSi,addition);
        notes=PaliUsage.enrich(notes,saved,pali);
        if(!notes.equals(detail.optString("usage")))row.put("usage",notes);
        else if(saved!=null||savedSi!=null)row.put("usage","");
        ResearchFile.validateRow(row);
        if(!detail.optString("qualifier").isEmpty())row.put("qualifier","");
        for(String[] group:new String[][]{{"example","exampleReading","exampleTranslation","exampleSource"},
                {"example2","reading2","translation2","source2"},{"example3","reading3","translation3","source3"}}){
            for(String k:group)if(!detail.optString(k).isEmpty()){
                for(String other:group)row.put(other,"");
                break;
            }
        }
        if(!ResearchFile.evidence(old,sense,"etymology").isEmpty()||!ResearchFile.evidence(old,sense,"originSource").isEmpty())row.put("etymology","").put("originSource","");
    }
}
