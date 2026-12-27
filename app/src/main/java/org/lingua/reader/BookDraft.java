package org.lingua.reader;

import java.text.BreakIterator;
import java.util.*;
import java.util.regex.Pattern;
import org.json.*;

/** One private work in progress. Content stays out of activity state and preferences. */
final class BookDraft {
    static final class ChapterDraft {
        String title="", original="", translation="", before="";
        void clean(String value){
            if(before.isEmpty())before=original;
            original=value;
        }
        void restore(){if(!before.isEmpty()){original=before;before="";}}
    }
    final String id;
    final String coverKey;
    String title="",author="",source="Thai",target="English",encoding="UTF-8",
        separator="End of sentence",regex="\\r?\\n",folder="",cover="",defaultSource="Thai";
    boolean fixedLanguage,options,paste,details;
    int active;
    final ArrayList<ChapterDraft> chapters=new ArrayList<>();
    BookDraft(){this(UUID.randomUUID().toString());}
    private BookDraft(String key){id=key;coverKey="jacket:draft:"+key;}

    static boolean hasText(String s){
        for(int i=0;i<s.length();i++)if(!Character.isWhitespace(s.charAt(i))&&!Character.isSpaceChar(s.charAt(i))
            &&s.charAt(i)!='\ufeff'&&s.charAt(i)!='\u200b')return true;
        return false;
    }
    int missing(){
        for(int i=0;i<chapters.size();i++)if(!hasText(chapters.get(i).original))return i;
        return -1;
    }
    int length(){
        int total=0;
        for(ChapterDraft c:chapters)total+=c.original.length()+c.translation.length();
        return total;
    }
    // A hint for the composer only. Respect Pāli in any script and prefer the
    // learner's chosen language when there is little or conflicting evidence.
    static String language(StudyProfile pair,String value){
        if(pair.from.equals("pi"))return pair.source;
        String sample=value.substring(0,Math.min(4096,value.length()));
        String guess=pair.suggested("",sample);
        int kana=0,korean=0,greek=0,thai=0,sinhala=0;
        for(int i=0;i<sample.length();i++){
            char c=sample.charAt(i);
            if(c>='\u3041'&&c<='\u30fa')kana++;
            if(c>='\uac00'&&c<='\ud7a3')korean++;
            if(c>='\u0370'&&c<='\u03ff')greek++;
            if(c>='\u0e01'&&c<='\u0e5b')thai++;
            if(c>='\u0d80'&&c<='\u0dff')sinhala++;
        }
        if(thai>=4||sinhala>=4)return guess;
        if(kana>=4)return "Japanese";
        if(korean>=4)return "Korean";
        if(greek>=5)return "Greek";
        if(sample.length()<16)return guess;
        Set<String> words=new HashSet<>(Arrays.asList(sample.toLowerCase(Locale.ROOT).split("[^\\p{L}]+")));
        int best=2;
        String selected=guess;
        for(String[] rule:CLUES){
            int matches=0;
            for(int i=1;i<rule.length;i++)if(words.contains(rule[i]))matches++;
            if(matches>best){best=matches;selected=rule[0];}
            else if(matches==best)selected=guess;
        }
        return selected;
    }
    private static final String[][] CLUES={
        {"English","the","is","with","this","that","and","was","of","to","it","for","you"},
        {"French","le","les","des","une","dans","pour","est","avec","qui","et","nous"},
        {"Spanish","el","los","las","una","es","para","con","por","que","del","en"},
        {"German","der","die","dem","das","ein","eine","und","ist","mit","auf","ich"}
    };
    static String suggestedTitle(String input){
        String prefix=input.substring(0,Math.min(input.length(),320)).trim();
        int end=prefix.indexOf('\n');
        String line=(end<0?prefix:prefix.substring(0,end)).replaceFirst("^#+\\s+","")
            .replace("**","").replaceAll("\\s+"," ").trim();
        if(!hasText(line))return "Untitled book";
        if(line.length()<=52)return line;
        BreakIterator chars=BreakIterator.getCharacterInstance(Locale.ROOT);
        chars.setText(line);
        int space=line.lastIndexOf(' ',51);
        return line.substring(0,space>=28?space:chars.preceding(52))+"…";
    }
    String displayTitle(){
        if(!title.trim().isEmpty())return title.trim();
        if(chapters.isEmpty())return "Untitled book";
        ChapterDraft first=chapters.get(0);
        return suggestedTitle(hasText(first.title)?first.title:first.original);
    }
    // Strip paired formatting and heading syntax only. Preserve list markers, tables,
    // script joiners, inline code, punctuation and paragraph boundaries.
    private static final Pattern HEADING=Pattern.compile("(?m)^ {0,3}#{1,6}[ \\t]+(?=\\S)");
    private static final Pattern STRONG=Pattern.compile("(?<!\\*)\\*\\*([^*\\r\\n]+)\\*\\*(?!\\*)");
    static String cleaned(String input){
        String s=HEADING.matcher(input.replace("\ufeff","")).replaceAll("");
        s=STRONG.matcher(s).replaceAll("$1");
        return s.replace("\r\n","\n").replace('\r','\n').replaceAll("\n{3,}","\n\n").trim();
    }
    static boolean sameContent(String input,String result){
        return hasText(result)&&cleaned(input).replaceAll("\\s+","").equals(cleaned(result).replaceAll("\\s+",""));
    }

    BookDraft snapshot(){
        BookDraft d=new BookDraft(id);
        d.title=title;d.author=author;d.source=source;d.target=target;d.encoding=encoding;d.separator=separator;
        d.regex=regex;d.folder=folder;d.cover=cover;d.defaultSource=defaultSource;d.fixedLanguage=fixedLanguage;
        d.active=active;d.options=options;d.paste=paste;d.details=details;
        for(ChapterDraft c:chapters){
            ChapterDraft other=new ChapterDraft();
            other.title=c.title;other.original=c.original;other.translation=c.translation;other.before=c.before;
            d.chapters.add(other);
        }
        return d;
    }
    JSONObject json()throws JSONException{
        JSONArray parts=new JSONArray();
        for(ChapterDraft c:chapters)parts.put(new JSONObject().put("title",c.title).put("text",c.original)
            .put("translation",c.translation).put("before",c.before));
        return new JSONObject().put("id",id).put("title",title).put("author",author).put("source",source)
            .put("target",target).put("encoding",encoding).put("separator",separator).put("regex",regex)
            .put("folder",folder).put("cover",cover).put("defaultSource",defaultSource).put("fixed",fixedLanguage)
            .put("active",active).put("options",options).put("paste",paste).put("details",details).put("parts",parts);
    }
    static BookDraft read(JSONObject j)throws JSONException{
        BookDraft d=new BookDraft(UUID.fromString(j.getString("id")).toString());
        d.title=j.getString("title");d.author=j.getString("author");d.source=j.getString("source");
        d.target=j.getString("target");d.encoding=j.getString("encoding");d.separator=j.getString("separator");
        d.regex=j.getString("regex");d.folder=j.getString("folder");d.cover=j.getString("cover");
        if(!d.cover.matches("cover-[a-fA-F0-9-]{36}\\.jpg"))d.cover="";
        d.defaultSource=j.getString("defaultSource");d.fixedLanguage=j.optBoolean("fixed");
        d.options=j.optBoolean("options");d.paste=j.optBoolean("paste");d.details=j.optBoolean("details");
        JSONArray a=j.getJSONArray("parts");
        if(a.length()==0||a.length()>600)throw new JSONException("Invalid chapter count");
        for(int i=0;i<a.length();i++){
            JSONObject part=a.getJSONObject(i);
            ChapterDraft c=new ChapterDraft();
            c.title=part.getString("title");c.original=part.getString("text");
            c.translation=part.getString("translation");c.before=part.getString("before");d.chapters.add(c);
        }
        d.active=Math.max(0,Math.min(a.length()-1,j.optInt("active")));
        return d;
    }
}
