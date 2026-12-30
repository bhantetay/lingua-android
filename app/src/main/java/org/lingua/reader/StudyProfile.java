package org.lingua.reader;

import java.util.*;
import org.json.*;

/** A view of the shared vocabulary. Never renumber its entries or change their spelling. */
final class StudyProfile {
    final String source,target,from,to,id;
    private static final Map<String,String> codes=new LinkedHashMap<>();
    static final StudyProfile THAI=new StudyProfile("Thai","English");
    static String code(String language){
        String name=language.trim().replace('_','-');
        synchronized(StudyProfile.class){
            if(codes.containsKey(name))return codes.get(name);
            String tag=PersonalLexicon.languageKey(TranslationPolicy.locale(name).toLanguageTag());
            if("und".equals(tag))tag=name;
            if(codes.size()<256)codes.put(name,tag);
            return tag;
        }
    }
    static String name(String code){
        if(code.equals("pi"))return "Pāli";
        Locale l=Locale.forLanguageTag(code);
        String name=l.getDisplayLanguage(Locale.ENGLISH);
        return code.contains("-")||name.isEmpty()||!code.equals(code(name))?code:name;
    }
    StudyProfile(String source,String target){
        from=code(source);to=code(target);id=from+":"+to;
        this.source=name(from);this.target=name(to);
    }
    boolean pali(){return from.equals("pi");}
    boolean dedicated(){return sinhala()||pali();}
    boolean sinhala(){return from.equals("si");}
    boolean thai(){return from.equals("th");}
    boolean original(){return id.equals("th:en");}
    boolean matches(String source,String target){return from.equals(code(source))&&to.equals(code(target));}
    boolean includes(JSONObject entry){return entry!=null&&matches(entry.optString("source"),entry.optString("target"));}
    JSONArray entries(JSONArray all){
        JSONArray result=new JSONArray();
        for(int i=0;i<all.length();i++)if(includes(all.optJSONObject(i)))result.put(all.optJSONObject(i));
        return result;
    }
    String lookupPrompt(){
        return thai()?GeminiStudy.PROMPT:GeminiStudy.LEGACY_PROMPT+
            " Also give partOfSpeech in English for this use and a short learner pronunciation for the expression only. Leave uncertain fields empty. "+
            "Give the translation, explanation, equivalents and definitions in "+target+". "+
            (pali()?PaliResearch.LOOKUP:from.equals("si")?"Use consistent Latin readings with vowel length. Distinguish spoken and literary usage for this sense. Mention an attested conversational or written counterpart in the explanation only when supported. Keep the observed form distinct from its citation form. ":guidance())+
            " Keep all requested fields.";
    }
    String label(){return source+" → "+target;}
    String key(String name){return original()?name:"study:"+id+":"+name;}
    String suggested(String metadata,String sample){
        if(!metadata.trim().isEmpty()&&!metadata.equalsIgnoreCase("und"))return name(code(metadata));
        int thai=0,sinhala=0;
        for(int i=0;i<Math.min(sample.length(),4096);i++){
            char c=sample.charAt(i);
            if(c>=0x0e01&&c<=0x0e5b)thai++;
            if(c>=0x0d80&&c<=0x0dff)sinhala++;
        }
        // Script is not a language. An explicit Pāli choice works in several scripts.
        if(!from.equals("pi")){
            if(thai>=4&&thai>sinhala)return "Thai";
            if(sinhala>=4&&sinhala>thai)return "Sinhala";
        }
        return source;
    }
    String guidance(){
        switch(from){
            case "th":return "Mark Thai tones and vowel length. Distinguish classifiers, particles, regional usage and register.";
            case "si":return "Distinguish spoken and literary Sinhala, register, case, verb forms and honorifics. Give accessible Latin readings with vowel length and retroflex distinctions. Preserve the original Sinhala spelling and distinguish the attested form from its citation form. For nouns explain number, definiteness, postpositions and case where relevant. For verbs identify the stem, tense, polarity, modality and person marking where supported. Preserve the register of authentic examples. Explain a common conversational counterpart to a literary form or vice versa only when independently attested. Distinguish spelling from colloquial pronunciation and use one consistent reading convention for headwords and examples. Verify Pāli and Sanskrit origins separately.";
            case "pi":return "Preserve Pāli diacritics in Roman readings, including long vowels, retroflexes and niggahīta. Give the lemma, root when supported, case, gender, number or verb analysis and compound or sandhi breakdown as applicable. Cite attested passages with text and passage references. Distinguish canonical from commentarial usage.";
            case "ja":return "Give contextual kana and learner romanization. Distinguish kanji readings, particles, inflection and politeness.";
            case "es":return "Check gender, number, verb conjugation, stressed syllable, regional differences and register.";
            case "en":return "Distinguish register, stress, inflections, phrasal verbs and regional usage.";
            default:return "First establish which variety of "+source+" the sources actually use. Identify the writing system, word boundaries, citation form and pronunciation convention. Test which features distinguish meanings in this language, such as length, pitch, stress or vowel patterns. Check inflection, agreement, particles, classifiers, social register and regional variation only where relevant. Show the attested construction and explain what must be expressed differently in "+target+". Never impose another language’s grammatical categories.";
        }
    }
    String editorial(String stored){
        return dedicated()?ResearchGuide.editorial(this,stored):ResearchStandard.withQualifiers(stored);
    }
    String standard(){
        if(!thai())return ResearchGuide.standard(this);
        return original()?ResearchStandard.OFFLINE:adapt(ResearchStandard.OFFLINE);
    }
    String[] wordLabels(){
        if(thai())return ResearchFile.NAMES;
        String[] labels=ResearchFile.NAMES.clone();
        labels[5]="Standard equivalent";
        return labels;
    }
    String goal(int n){
        if(pali()&&n==2)return "Compare textual layers, editions, commentary and genuinely regional evidence for this sense. Give exact locators.";
        if(pali()&&n==3)return "Check derivation and history separately. Distinguish cognates from borrowing and traditional explanations from historical evidence.";
        return n==2&&!thai()?"Check attested regional or historical varieties and distinguish them from shared usage.":ResearchFile.GOALS[n];
    }
    String focus(int n){return pali()&&n==2?"Texts and transmission":n==2&&!thai()?"Regional usage":ResearchFile.TITLES[n];}
    String filePrompt(int n,String standard){
        if(dedicated())return editorial(standard)+"\n"+goal(n)+"\n"+(pali()?PaliUsage.FILE:SinhalaUsage.FILE)+
            "\nUse the existing centralThai column for an evidenced standard equivalent. Keep separate evidence for each meaning. For comparisons join three parts with ~. For each relation join its six parts with ~ and separate records with ||. No spreadsheet access or writes."+ResearchFile.FILE_FORMAT;
        return adapt(ResearchFile.prompt(n,standard).replace(ResearchFile.GOALS[n],goal(n)));
    }
    String adapt(String rules){
        if(original())return rules;
        rules=rules.replace(ResearchStandard.IMAGE_EXAMPLE,"");
        if(!thai())rules=rules.replace("tone-marked reading","learner reading");
        if(!thai())rules=rules.replace(TranslationFidelity.THAI,"");
        if(!thai())rules=rules.replace("For Thai include nominalisations, genuine modifier patterns, relevant classifiers and attested aspect constructions where useful. ","")
            .replace("Use familiar tone-marked romanisation for Thai. ","")
            .replace("centralThai","standardEquivalent");
        return rules.replace(label(),"{direction}").replace("Apply Thai-specific rules only to Thai, adapting grammar and readings for other languages.","")
            .replace("Central Thai","standard variety").replace("Thai","{source}").replace("English","{target}")
            .replace("{source}",source).replace("{target}",target).replace("{direction}",label())
            .replace("\"from\":\"th\",\"to\":\"en\"","\"from\":\""+from+"\",\"to\":\""+to+"\"");
    }
}
