package org.lingua.reader;

import java.io.IOException;
import java.util.*;
import org.json.*;

/** Allocate review-only records. Nothing here mutates the saved dictionary. */
final class ResearchPhrases {
    // Prefer the longest complete saved expression at a word boundary. Retain shorter
    // dictionary segmentation everywhere else, including on either side of a match.
    static List<int[]> merge(String text,List<Integer> bounds,List<int[]> normal,Set<String> known){
        int max=0;
        for(String w:known)max=Math.max(max,w.length());
        if(max==0)return normal;
        List<int[]> out=new ArrayList<>();
        int cursor=0;
        for(int i=0;i+1<bounds.size();){
            int a=bounds.get(i),end=i+1;
            for(int j=i+2;j<bounds.size()&&bounds.get(j)-a<=max;j++)
                if(known.contains(text.substring(a,bounds.get(j))))end=j;
            while(cursor<normal.size()&&normal.get(cursor)[1]<=a)cursor++;
            if(end==i+1&&cursor<normal.size()&&normal.get(cursor)[0]==a){
                int z=normal.get(cursor)[1];
                while(end+1<bounds.size()&&bounds.get(end)<z)end++;
            }
            out.add(new int[]{a,bounds.get(end)});i=end;
        }
        return out;
    }
    static final String RULES="""
        Independent dictionary entries for SerenReader JSON batches
        First identify the smallest established unit carrying each meaning. Test the base alone and with different partners using independent authentic sources. Keep genuine independent senses together. A change in English phrasing alone is insufficient. Do not transfer a whole expression's meaning to a component. Distinguish a productive construction from a fixed expression. For every independently established compound, expression or idiom found in this research, supply a complete separate word, even when mentioned under family or usage. Do not recursively expand, collect arbitrary combinations or add every synonym. Link close contrasts and explain them in usageDistinction, including readings and translations. Never guess.
        In the words array include the usual base result. For each NEW expression add another word object with word set to its full original spelling, from and to unchanged, phraseOf equal to the exact supplied base spelling, entryType exactly Compound, Expression or Idiom, and meanings. Reuse one supplied base key throughout that expression. First status Ready, then Add for further distinct senses. Include all ordinary fields for this level, plus three different authentic sourced examples per meaning even in Quick. Each original must contain the whole expression and each translation its gloss. Use a single object per spelling. If it already exists, link or correct the existing entry instead. Remove a misassigned extra sense only with a verified remaining meaning.
        Only if the supplied entry itself is a fragment with one incorrect meaning and no valid standalone sense, replace that entry with the full form. Use the same phrase object but add expandBase:true, first status Replace, and researchNotes explaining why with a direct HTTPS source. This consumes the supplied key instead of a base result. Never expand a valid standalone word. These exceptions override any earlier restrictions on adding expressions in chat batches. Preserve the regular file format for non-chat exports.
        """.trim();
    static boolean type(String t){return "Compound".equals(t)||"Expression".equals(t)||"Idiom".equals(t);}
    final Map<String,Integer> assigned=new HashMap<>();
    final Set<String> existing=new HashSet<>();
    final Map<Integer,JSONObject> originals=new HashMap<>();
    final Map<Integer,String> bases=new HashMap<>();
    final int size;
    ResearchPhrases(JSONArray entries)throws Exception{
        size=entries.length();
        for(int i=0;i<size;i++){
            JSONObject e=entries.optJSONObject(i);
            if(e!=null)existing.add(identity(e.optString("source"),e.optString("target"),e.optString("word")));
        }
    }
    private String identity(String from,String to,String word){
        return PersonalLexicon.identity(StudyProfile.code(from),StudyProfile.code(to),word);
    }
    int bind(JSONArray entries,int parent,String[] v,JSONObject notes)throws Exception{
        JSONObject base=originals.containsKey(parent)?originals.get(parent):entries.getJSONObject(parent);
        String from=base.optString("source"),to=base.optString("target"),root=base.getString("word");
        String word=PersonalLexicon.spelling(v[1]),type=notes.optString("entryType");
        boolean expand=notes.optBoolean("expandBase");
        if(!type(type)||word.startsWith("=")||!root.equals(notes.optString("phraseOf"))||word.length()>300||word.equals(root)||
            root.isEmpty()||!word.contains(root)||!new StudyProfile(from,to).matches(v[2],v[3])||
            !Arrays.asList("Ready","Add","Replace").contains(v[15]))throw new IOException("Check expression, language and original word.");
        String id=identity(from,to,word);
        if(existing.contains(id))throw new IOException("Already saved. Use the existing entry for this expression.");
        Integer prior=assigned.get(id);
        if(prior!=null){
            if(!bases.get(prior).equals(v[0])||expand!=originals.containsKey(prior)||!type.equals(entries.getJSONObject(prior).optString("entryType")))
                throw new IOException("Group all meanings of this expression under one word.");
            return prior;
        }
        if(assigned.size()>=500)throw new IOException("Split this research into smaller batches.");
        JSONObject item;
        int index;
        if(expand){
            if(originals.containsKey(parent)||ResearchFile.senses(base).size()!=1||!"Replace".equals(v[15])||
                !notes.optString("researchNotes").contains("https://")||!base.optString("thaiReading").isEmpty())
                throw new IOException("Expansion needs one unambiguous original sense, no manual tone override and sourced evidence.");
            originals.put(parent,base);
            item=new JSONObject(base.toString());index=parent;
            for(String key:ResearchFile.WORD)item.remove(key);
            item.remove("senseDetails");item.remove("lemma");item.remove("contextOffset");
        }else{
            item=new JSONObject().put("source",from).put("target",to).put("meaning","").put("context","")
                .put("researchId",UUID.randomUUID().toString()).put("phraseOf",root);
            index=entries.length();
        }
        item.put("word",word).put("entryType",type);
        entries.put(index,item);assigned.put(id,index);bases.put(index,v[0]);
        return index;
    }
}
