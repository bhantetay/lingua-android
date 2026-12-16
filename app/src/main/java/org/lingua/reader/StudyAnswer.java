package org.lingua.reader;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Plain text is shared by the reader, copy and sense selection. Layout belongs to the view. */
final class StudyAnswer {
    private StudyAnswer(){}
    static boolean definitions(String action){
        return action.equals("Definitions")||action.equals("Definitions (en)");
    }
    static boolean applies(String provider,String action){
        return "Gemini".equals(provider)&&(definitions(action)||action.equals("Explanation")||action.equals("Explanation (en)"));
    }
    static String instruction(String action,String original){
        String format=definitions(action)
            ?"Return 1 to 3 distinct, established senses, most relevant to this passage first. One line per sense. "
             +"Each line must be a short equivalent, then a spaced em dash ( — ), then a beginner-friendly definition of at most 16 words. "
             +"Do not invent additional senses or repeat the same one."
            :"Return exactly three plain lines. Line 1: just the short meaning in this passage, up to 6 words. "
             +"Line 2: one beginner-friendly sentence explaining how the expression works here, up to 24 words. "
             +"Line 3: a short exact phrase containing the expression from the passage, then a spaced em dash ( — ), then its natural translation. "
             +"Omit line 3 if no phrase is available. Never invent a quotation.";
        return original+" "+format+" Use plain text with real line breaks. No headings, labels, introduction, bullets, numbering, asterisks, Markdown or closing remarks.";
    }

    private static final Pattern PREFIX=Pattern.compile("^(?:(?:#{1,6}|>|[-+•–*]|[0-9]{1,2}[.)])\\s+)+");
    private static final Pattern EMPHASIS=Pattern.compile("(?<![\\p{L}\\p{N}])_([^_\\n]+)_(?![\\p{L}\\p{N}])");
    private static final Pattern INTRO=Pattern.compile("(?i)(?:the (?:thai )?word .{1,100} can be defined as follows|in your provided context|definitions?|explanation|here are the definitions):?");
    static String clean(String raw){
        if(raw==null||raw.length()>16000)return "";
        List<String> lines=new ArrayList<>();
        for(String row:raw.replace('\r','\n').split("\\n")){
            String line=row.trim();
            if(line.startsWith("```")||line.matches("[-=_*]{3,}"))continue;
            line=PREFIX.matcher(line).replaceFirst("").replace("*","").replace("`","").replace("__","").trim();
            line=EMPHASIS.matcher(line).replaceAll("$1").trim();
            if(line.isEmpty()||INTRO.matcher(line).matches())continue;
            lines.add(line);
        }
        String value=String.join("\n",lines);
        return QuickLookup.clean(value).isEmpty()?"":value;
    }

    static String[] pair(String line){
        int split=line.indexOf(" — ");
        if(split<1||split+3>=line.length())return new String[]{line};
        return new String[]{line.substring(0,split).trim(),line.substring(split+3).trim()};
    }
}
