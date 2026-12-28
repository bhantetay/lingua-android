package org.lingua.reader;

import java.util.*;
import java.util.regex.*;

/** Text ranges stay in the original UTF-16 coordinates used by Android spans. */
final class EntryText {
    private EntryText(){}
    // A label or punctuation left by a prompt template is not a gloss.
    // Inspect a folded copy only. Preserve script, accents and internal joiners.
    static String literal(String raw){
        if(raw==null)return "";
        int start=0,end=raw.length();
        while(start<end&&padding(raw.charAt(start)))start++;
        while(end>start&&padding(raw.charAt(end-1)))end--;
        String value=raw.substring(start,end);
        if(value.isEmpty())return "";
        String token=value.toLowerCase(Locale.ROOT).replaceAll("[\\s\\p{Z}\\p{Cf}\\p{P}\\p{S}]","");
        switch(token){
            case "":case "lit":case "literalmeaning":case "null":case "na":case "notapplicable":
            case "notavailable":case "noliteralmeaning":case "unknown":case "none":case "undefined":
            case "notprovided":case "notestablished":case "optionalestablishedcompositionalmeaning":return "";
        }
        if(!value.codePoints().anyMatch(Character::isLetterOrDigit))return "";
        Matcher wrapped=WRAPPED_LITERAL.matcher(value);
        if(wrapped.matches()){
            String body=wrapped.group(1).trim();
            if(body.length()>1&&((body.startsWith("“")&&body.endsWith("”"))||(body.startsWith("\"")&&body.endsWith("\""))))
                body=body.substring(1,body.length()-1).trim();
            if(body.length()<value.length()&&!WRAPPED_LITERAL.matcher(body).matches())return literal(body);
        }
        return value;
    }
    private static boolean padding(char c){
        return Character.isWhitespace(c)||Character.isSpaceChar(c)||Character.getType(c)==Character.FORMAT;
    }
    private static final Pattern WRAPPED_LITERAL=Pattern.compile("(?is)^\\[?\\s*(?:lit\\.|literal meaning\\s*:)\\s*(.*?)\\]?$");
    static String researchValue(String key,String value){
        return "literalMeaning".equals(key)?literal(value):value;
    }
    static String qualifier(String value){
        String q=value.trim().replaceAll("\\s+"," ");
        if(q.startsWith("[")&&q.endsWith("]"))q=q.substring(1,q.length()-1).trim();
        return q.equals("-")?"":q;
    }
    static String suffix(String value){
        String q=qualifier(value);
        return q.isEmpty()?"":"  ["+q+"]";
    }
    static String gloss(String meaning,String qualifier){
        return meaning.isEmpty()?meaning:meaning+suffix(qualifier);
    }
    static String marker(String part){
        switch(part.toLowerCase(Locale.ROOT).replace(".","").trim()){
            case "noun":case "n":return "(n.)";
            case "verb":case "v":return "(v.)";
            case "adjective":case "adj":return "(adj.)";
            case "adverb":case "adv":return "(adv.)";
            case "pronoun":case "pron":return "(pron.)";
            case "preposition":case "prep":return "(prep.)";
            case "conjunction":case "conj":return "(conj.)";
            case "particle":case "part":return "(part.)";
            case "classifier":return "(clf.)";
            case "numeral":return "(num.)";
            case "determiner":return "(det.)";
            case "interjection":return "(interj.)";
            case "proper noun":return "(prop. n.)";
            case "phrase":return "(phr.)";
            case "":case "unclassified":return "";
            default:return "("+part.toLowerCase(Locale.ROOT)+")";
        }
    }
    private static Set<String> forms(String phrase,String part){
        Set<String> forms=new LinkedHashSet<>();
        forms.add(phrase);
        String[] words=phrase.toLowerCase(Locale.ROOT).split(" ",2);
        String base=words[0],tail=words.length==1?"":" "+words[1];
        if(!base.matches("[a-z]{2,40}"))return forms;
        boolean verb=marker(part).equals("(v.)");
        if(!verb&&!marker(part).equals("(n.)"))return forms;
        boolean y=base.matches(".*[^aeiou]y");
        String stem=base.substring(0,base.length()-1);
        if(verb&&base.equals("be")){
            for(String s:new String[]{"am","is","are","was","were","been","being"})forms.add(s+tail);
            return forms;
        }
        forms.add((y?stem+"ies":base+(base.matches(".*(s|ch|sh|x|z|o)$")?"es":"s"))+tail);
        if(!verb)return forms;
        String past=y?stem+"ied":base+(base.endsWith("e")?"d":"ed");
        String progressive=base.endsWith("e")&&!base.endsWith("ee")?stem+"ing":base+"ing";
        switch(base){
            case "let":past="let";progressive="letting";break;
            case "go":past="went";forms.add("gone"+tail);break;
            case "do":past="did";forms.add("done"+tail);break;
            case "have":past="had";forms.add("has"+tail);break;
            case "take":past="took";forms.add("taken"+tail);break;
            case "make":past="made";break;
            case "get":past="got";progressive="getting";break;
            case "regret":past="regretted";progressive="regretting";break;
            case "see":past="saw";forms.add("seen"+tail);break;
            case "read":past="read";break;
        }
        forms.add(past+tail);forms.add(progressive+tail);return forms;
    }
    static List<int[]> ranges(String text,String phrase,String part){
        List<int[]> result=new ArrayList<>();
        phrase=phrase.trim();
        if(phrase.isEmpty()||phrase.length()>250||text.isEmpty())return result;
        boolean thai=phrase.matches("(?s).*[ก-๛].*");
        if(thai){
            // Thai has no mandatory spaces between words. Do not break a combining cluster.
            for(int at=text.indexOf(phrase);at>=0;at=text.indexOf(phrase,at+phrase.length())){
                int end=at+phrase.length();
                if(end<text.length()&&Character.getType(text.codePointAt(end))==Character.NON_SPACING_MARK)continue;
                result.add(new int[]{at,end});
            }
        }else{
            String edge="[\\p{L}\\p{M}\\p{N}]";
            for(String form:forms(phrase,part)){
                if(!text.toLowerCase(Locale.ROOT).contains(form.toLowerCase(Locale.ROOT)))continue;
                Matcher m=Pattern.compile("(?<!"+edge+")"+Pattern.quote(form)+"(?!"+edge+")",Pattern.CASE_INSENSITIVE|Pattern.UNICODE_CASE).matcher(text);
                while(m.find())result.add(new int[]{m.start(),m.end()});
            }
        }
        return result;
    }
}
