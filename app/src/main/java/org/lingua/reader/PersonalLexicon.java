package org.lingua.reader;

import java.text.Normalizer;
import java.util.*;

/** Case-preserving headword identity and non-destructive preferred-sense operations. */
final class PersonalLexicon {
    static String spelling(String s){return Normalizer.normalize(s.trim(),Normalizer.Form.NFC);}
    static String languageKey(String tag){Locale l=Locale.forLanguageTag(tag);String lang=l.getLanguage();if(lang.isEmpty())return tag;String country=l.getCountry();if(l.getScript().isEmpty()&&((lang.equals("th")&&country.equals("TH"))||(lang.equals("si")&&country.equals("LK"))))return lang;return l.toLanguageTag();}
    static String identity(String source,String target,String word){return languageKey(source)+"\u0000"+languageKey(target)+"\u0000"+spelling(word);}
    static List<String> meanings(String text){LinkedHashSet<String> values=new LinkedHashSet<>();for(String line:text.split("\\R")){String s=spelling(line);if(!s.isEmpty())values.add(s);}return new ArrayList<>(values);}
    static String preferred(String text,String preference){List<String> lines=meanings(text);String p=spelling(preference);return lines.contains(p)?p:lines.isEmpty()?"":lines.get(0);}
    static String promote(String text,String preference){List<String> lines=meanings(text);String p=spelling(preference);if(p.isEmpty())throw new IllegalArgumentException("Meaning is required");lines.remove(p);lines.add(0,p);return String.join("\n",lines);}
    static String replace(String text,String prior,String next){List<String> lines=meanings(text);lines.remove(spelling(prior));return promote(String.join("\n",lines),next);}
    static boolean validMeaning(String s){return s!=null&&!s.trim().isEmpty()&&s.trim().length()<=180&&!s.matches("(?s).*\\R.*")&&!s.contains("http://")&&!s.contains("https://");}
    static boolean freeRoute(String provider,String model){return "OpenRouter".equals(provider)&&("openrouter/free".equals(model)||model.matches("[A-Za-z0-9_.-]+/[A-Za-z0-9_.-]+:free"));}
}
