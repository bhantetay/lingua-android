package org.lingua.reader;

import java.util.*;
import org.json.*;

/** Compare what a learner can see in the list. Never infer a distinction from spelling alone. */
final class GlossContrast {
    static final String RULES="""
        Final headword check for every research level. Imagine scrolling the personal dictionary with all notes closed. Group every sense across the entire reply, including new expressions, by the target headword, ignoring case, spacing and hyphenation. Include matching saved entries when Dictionary check is enabled, only after independent research. Compare actual use and test substitution in both directions. Prefer distinct natural headwords when accurate. Never force synonyms apart, distort the source image or narrow the meaning to one example.
        If different words share a translation but differ in use, put the shortest evidence-backed contrast directly in EACH meaning's qualifier field (plain text without brackets, ideally 2–4 words). A distinction buried in notes, the same generic qualifier twice or a part-of-speech label alone is insufficient. Read each pair of visible glosses side by side. Could a learner tell which one to use? Reject circular labels such as long-distance [distance or range]. Hold the surrounding meaning constant: find a comparable situation for both words and ask what changes when you swap them. Different example nouns alone prove no difference. Prefer precise distinct target headwords if they fit the full sense and all examples. Otherwise explain the real contrast in plain language beside the headword, such as what travels versus how far apart things are, ONLY when independently supported. Never use lists of topics or example nouns as the distinction. Distinguish a change in meaning from a customary pairing, and label tendencies as such. Name a shared use explicitly in usageDistinction when both are natural there. If genuine equivalents have no defensible contrast, say so in usageDistinction and leave the qualifier empty. Never invent a difference. Recheck the visible headwords and qualifiers together before delivery.
        """.trim();
    private final Map<String,Map<String,Set<String>>> groups=new HashMap<>();
    private static String key(String pair,String gloss){
        return pair+"\n"+PersonalLexicon.spelling(gloss).toLowerCase(Locale.ROOT).replaceAll("[\\s‐‑–-]+"," ").trim();
    }
    void add(String pair,String word,String gloss,String qualifier){
        if(gloss.trim().isEmpty()||word.isEmpty())return;
        groups.computeIfAbsent(key(pair,gloss),k->new LinkedHashMap<>())
            .computeIfAbsent(EntryText.qualifier(qualifier).toLowerCase(Locale.ROOT),k->new LinkedHashSet<>()).add(word);
    }
    String match(String pair,String word,String gloss,String qualifier){
        Map<String,Set<String>> group=groups.get(key(pair,gloss));
        if(group==null)return "";
        String q=EntryText.qualifier(qualifier).toLowerCase(Locale.ROOT);
        for(Map.Entry<String,Set<String>> other:group.entrySet()){
            if(!q.isEmpty()&&!other.getKey().isEmpty()&&!q.equals(other.getKey()))continue;
            for(String name:other.getValue())if(!name.equals(word))return name;
        }
        return "";
    }
    private static String pair(JSONObject e){
        return StudyProfile.code(e.optString("source"))+":"+StudyProfile.code(e.optString("target"));
    }
    static void compare(JSONArray entries,List<ResearchFile.Proposal> changes){
        if(changes.isEmpty())return;
        GlossContrast index=new GlossContrast();
        Map<Integer,JSONObject> replacements=new HashMap<>();
        for(ResearchFile.Proposal p:changes)replacements.put(p.index,p.after);
        for(int i=0;i<entries.length();i++)if(!replacements.containsKey(i))index.addEntry(entries.optJSONObject(i));
        for(JSONObject e:replacements.values())index.addEntry(e);
        for(ResearchFile.Proposal p:changes){
            JSONObject e=p.after;
            for(String m:ResearchFile.senses(e)){
                String other=index.match(pair(e),e.optString("word"),m,ResearchFile.detail(e,m).optString("qualifier"));
                if(!other.isEmpty())p.shared.put(m,other);
            }
        }
    }
    private void addEntry(JSONObject e){
        if(e==null)return;
        String profile=pair(e);
        for(String m:ResearchFile.senses(e))add(profile,e.optString("word"),m,ResearchFile.detail(e,m).optString("qualifier"));
    }
}
