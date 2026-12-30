package org.lingua.reader;

import java.text.Normalizer;
import java.util.*;
import java.util.regex.*;

/** Conservative checks. A plausible reading is not necessarily a verified reading. */
final class ReadingQuality {
    private static final Pattern UNIT=Pattern.compile("[\\p{L}\\p{M}]+");
    private static final Pattern LETTER=Pattern.compile("[a-zA-Z\\u00c0-\\u024f\\u0250-\\u02af]");
    static final String RULES="Pronunciation integrity. Write each complete reading directly alongside its headword. Check every returned reading against that word and its example readings before delivery. Never split a string across entries. Keep citation markers, search references, row numbers, placeholders and isolated character fragments out of reading fields. Repeat the complete reading consistently for each sense. If unverifiable, report the gap instead of guessing.";
    private static final Pattern ARTIFACT=Pattern.compile("(?i)(?:turn[0-9]+(?:search|view|find|open|image|file)?[0-9]*|[\\uE200-\\uE202]|https?://)");
    static boolean invalid(String language,String word,String value){
        if(!language.equals("si")&&!language.equals("pi"))return invalid(word,value);
        String raw=value.trim();
        if(raw.isEmpty())return false;
        String clean=Normalizer.normalize(raw,Normalizer.Form.NFD);
        return !LETTER.matcher(clean).find()||ARTIFACT.matcher(clean).find()||raw.contains("://")||
            raw.matches("(?i)(?:turn|search|undefined|unknown|none|pending|tbd|n/a|null|unavailable|not available|not provided|placeholder|www\\..*)");
    }
    static boolean invalid(String word,String value){
        if(value.trim().isEmpty()||!ThaiReading.thai(word))return false;
        String clean=Normalizer.normalize(value.trim(),Normalizer.Form.NFD);
        if(!LETTER.matcher(clean).find()||clean.equalsIgnoreCase("N/A")||clean.equalsIgnoreCase("null"))return true;
        if(ARTIFACT.matcher(clean).find()||clean.matches("(?i)(turn|search|undefined|unknown|none|pending|tbd|n/a)"))return true;
        // Count base letters even when a fragment is wrapped in IPA slashes or tone marks.
        Matcher letters=LETTER.matcher(clean);
        if(!letters.find())return true;
        String first=letters.group();
        if(letters.find())return false;
        return !first.matches("(?i)[aeiouɔɛəɯʉ]")||!word.trim().matches("[เแโใไ]?อ[ะาิีุู]?");
    }
    static List<int[]> ranges(String text,String reading){
        List<int[]> hits=new ArrayList<>();
        if(reading.isEmpty()||reading.length()>300||reading.contains("/")||reading.startsWith("≈"))return hits;
        StringJoiner pattern=new StringJoiner("[\\s‐‑-]+");
        Matcher syllable=UNIT.matcher(reading);
        while(syllable.find()){
            String s=syllable.group();
            boolean glide=s.length()>1&&(s.endsWith("i")||s.endsWith("y"))&&"aáàâǎ".indexOf(s.charAt(s.length()-2))>=0;
            pattern.add(glide?Pattern.quote(s.substring(0,s.length()-1))+"[iy]":Pattern.quote(s));
        }
        if(pattern.length()==0)return hits;
        Matcher m=Pattern.compile("(?<![\\p{L}\\p{M}])"+pattern+"(?![\\p{L}\\p{M}])",Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE).matcher(text);
        while(m.find())hits.add(new int[]{m.start(),m.end()});
        return hits;
    }
    static final String[] TYPES={"Word","Compound","Expression","Idiom","Sentence"};
    static String type(String word,String stored){
        if(Arrays.asList(TYPES).contains(stored))return stored;
        String s=word.trim();
        if(s.endsWith(".")||s.endsWith("!")||s.endsWith("?")||s.endsWith("।"))return "Sentence";
        return s.matches("(?s).*\\s.*")?"Expression":"Word";
    }
}
