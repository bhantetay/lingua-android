package org.lingua.reader;

import java.io.IOException;
import java.util.List;
import org.json.*;

/** Check the resulting sense, including values retained during enrichment or partial sync. */
final class ResearchEvidence {
    private ResearchEvidence(){}
    static boolean supported(String language){return "si".equals(language)||"pi".equals(language);}

    static void checkForm(String language,String word,String text)throws IOException{
        if(word.isEmpty()||text.isEmpty())return;
        if(language.equals("pi")&&word.matches("[ก-๛\\s]+")){
            if(EntryText.ranges(text,word,"").isEmpty())throw new IOException("Include the full Pāli form in the example.");
        }else if(supported(language)){
            for(int[] hit:EntryText.ranges(text,word,"")){
                if(hit[0]>0&&joiner(text.charAt(hit[0]-1)))continue;
                if(hit[1]<text.length()&&joiner(text.charAt(hit[1])))continue;
                return;
            }
            throw new IOException("Use a complete "+StudyProfile.name(language)+" headword in the example. Check word boundaries.");
        }
    }
    private static boolean joiner(char c){return c=='\u200d'||c=='\u200c';}

    static void region(String region,String usage,String equivalent)throws IOException{
        if(region.isEmpty()&&usage.isEmpty()&&equivalent.isEmpty())return;
        int at=EntryExtras.trailingSource(usage.trim());
        if(at<=0||usage.trim().substring(0,at).trim().isEmpty())
            throw new IOException("Explain regional usage and end it with a direct HTTPS source, or omit all regional fields.");
    }

    static void passage(String language,String oldUsage,String usage,String oldText,String text,String oldLink,String link)throws IOException{
        if(oldUsage.equals(usage)&&oldText.equals(text)&&oldLink.equals(link))return;
        if(language.equals("si")){
            if(!oldUsage.equals(usage))SinhalaUsage.validate(usage);
            return;
        }
        PaliUsage analysis=PaliUsage.validate(usage);
        if(analysis==null)return;
        if(text.trim().isEmpty()||!analysis.source.equals(link))
            throw new IOException("The Pāli analysis must cite the first example. Review the passage and its source together.");
        if(!text.equals(oldText)){
            PaliUsage old=PaliUsage.readRecord(oldUsage);
            if(old!=null&&old.record.equals(analysis.record))
                throw new IOException("The first Pāli example changed. Check and update its analysis with the new passage.");
        }
    }

    static void proposal(JSONObject old,JSONObject next,List<String> previous,List<Integer> order)throws IOException{
        String language=StudyProfile.code(old.optString("source"));
        if(!supported(language))return;
        List<String> meanings=PersonalLexicon.meanings(next.optString("meaning"));
        for(int i=0;i<order.size();i++){
            int index=order.get(i);
            String prior=index<previous.size()?previous.get(index):"",meaning=meanings.get(i);
            JSONObject before=ResearchFile.detail(old,prior),after=ResearchFile.detail(next,meaning);
            passage(language,before.optString("usage"),after.optString("usage"),before.optString("example"),
                after.optString("example"),before.optString("exampleSource"),after.optString("exampleSource"));
            for(String[] fields:ReviewFields.EXAMPLES){
                String text=after.optString(fields[0]);
                if(!text.equals(before.optString(fields[0])))checkForm(language,next.optString("word"),text);
            }
            for(String field:new String[]{"region","regionalUsage","centralThai"}){
                String value=ResearchFile.evidence(next,meaning,field);
                if(!value.equals(prior.isEmpty()?"":ResearchFile.evidence(old,prior,field))){
                    region(ResearchFile.evidence(next,meaning,"region"),ResearchFile.evidence(next,meaning,"regionalUsage"),
                        ResearchFile.evidence(next,meaning,"centralThai"));
                    break;
                }
            }
        }
    }

    static void sheet(String language,JSONArray before,JSONArray row)throws IOException{
        if(!supported(language))return;
        passage(language,before.optString(3),row.optString(3),before.optString(6),row.optString(6),before.optString(9),row.optString(9));
        for(int c:new int[]{6,23,27})if(!row.optString(c).equals(before.optString(c))||!row.optString(0).equals(before.optString(0)))
            checkForm(language,row.optString(0),row.optString(c));
        for(int c:new int[]{15,19,20})if(!row.optString(c).equals(before.optString(c))){
            region(row.optString(15),row.optString(19),row.optString(20));break;
        }
    }
}
