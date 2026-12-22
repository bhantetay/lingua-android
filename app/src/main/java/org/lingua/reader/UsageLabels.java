package org.lingua.reader;

import java.util.*;

/** A controlled prefix on the existing per-sense Usage notes field. */
enum UsageLabels {
    FORMAL("Formal","Used in polite, carefully worded speech or writing.","M8 3h8l-2 4 2 11-4 3-4-3 2-11Z M10 7h4 M3 6l4 6 M21 6l-4 6"),
    SPOKEN("Conversational","Common in everyday conversation. It may sound informal in writing.","M4 4h16v13h-9l-6 4v-4H4Z M8 10h1 M12 10h1 M16 10h1"),
    RELIGIOUS("Religious","Used in a religious setting or when discussing religious ideas and practices.","M12 20Q3 20 2 10Q8 10 12 20Q16 10 22 10Q21 20 12 20 M8 12Q8 8 12 3Q16 8 16 12"),
    MONASTIC("Monastic speech","Used by or when speaking with members of a monastic community. Check who is speaking.","M3 12h18Q20 20 12 20T3 12 M5 9Q12 2 19 9Z M12 5V3"),
    ROYAL("Royal","Used for royalty or in royal settings.","M3 6l5 5 4-8 4 8 5-5-2 11H5Z M6 21h12"),
    OFFICIAL("Official","Used in administrative, legal or institutional communication.","M2 8l10-5 10 5Z M6 11v6 M12 11v6 M18 11v6 M3 21h18"),
    LITERARY("Literary","Associated with literary or poetic writing.","M4 21L18 7 M7 18Q5 6 17 3Q24 4 18 13H13L15 15Q12 18 7 18"),
    SLANG("Slang","Informal language associated with particular social groups. Use with familiar speakers.","M14 2L4 14h7l-1 8 10-12h-7Z"),
    OFFENSIVE("Offensive","Can insult or demean people. Take particular care when addressing someone.","M7 21v-4C0 14 2 3 12 3S24 14 17 17v4Z M10 21v-3 M14 21v-3 M7 11h2v2H7Z M15 11h2v2h-2Z"),
    VULGAR("Vulgar","Crude language that can cause offence in polite company.","M12 3L2 21h20Z M12 10v4 M12 17v.3"),
    SEXUAL("Sexual","Refers to sexual activity or has a sexual sense in this use.","M1 9l2-2v10 M7 9a3 2.5 0 1 0 6 0a3 2.5 0 1 0-6 0 M7 14.5a3 2.5 0 1 0 6 0a3 2.5 0 1 0-6 0 M16 12h6 M19 9v6"),
    REGIONAL("Regional","Characteristic of a particular region or dialect.","M12 22Q4 13 4 10A8 8 0 1 1 20 10Q20 13 12 22 M9 10a3 3 0 1 0 6 0a3 3 0 1 0-6 0"),
    CHILD("Child language","Used by young children or when speaking to them.","M3 12a9 9 0 1 0 18 0a9 9 0 1 0-18 0 M12 3q-4 5 1 4 M8 11h.5 M16 11h.5 M9 15q3 3 6 0"),
    ARCHAIC("Archaic","An older expression rarely used in current everyday language.","M5 3h14 M5 21h14 M7 3v4l10 10v4 M17 3v4L7 17v4"),
    TECHNICAL("Technical","Has a specific meaning in a specialist field.","M9 3h6 M10 3v6L3 20h18L14 9V3 M8 14h8"),
    FIGURATIVE("Figurative","Uses an image or comparison to convey this meaning.","M10 3Q10 11 2 12Q10 13 10 21Q11 13 18 12Q11 11 10 3Z M19 2v6 M16 5h6");

    static final String RULES="For each sense independently, prefix usage (Usage notes) with up to two verified labels in square brackets, e.g. [Formal] [Religious] followed by a short usage explanation. Allowed labels only: Formal, Conversational, Religious, Monastic speech, Royal, Official, Literary, Slang, Offensive, Vulgar, Sexual, Regional, Child language, Archaic, Technical, Figurative. Keep labels in English. Leave neutral or uncertain senses unlabelled. Require evidence that the sense itself has this use. Never infer it from the website, the example topic or another sense. Distinguish religious vocabulary from language specific to speaking to or as monastics. Preserve accurate notes. Quick may return labels alone.";
    final String label,help,path;
    UsageLabels(String label,String help,String path){this.label=label;this.help=help;this.path=path;}
    static String strip(String notes,Set<UsageLabels> labels){
        String rest=notes.trim();
        while(rest.startsWith("[")){
            int end=rest.indexOf(']');
            if(end<1)break;
            UsageLabels found=null;
            for(UsageLabels kind:values())if(kind.label.equalsIgnoreCase(rest.substring(1,end))){found=kind;break;}
            if(found==null)break;
            if(labels!=null)labels.add(found);
            rest=rest.substring(end+1).trim();
        }
        return rest;
    }
    static Set<UsageLabels> read(String notes){
        Set<UsageLabels> result=new LinkedHashSet<>();strip(notes,result);return result;
    }
    static String format(Set<UsageLabels> labels,String notes){
        StringBuilder b=new StringBuilder();
        for(UsageLabels kind:labels)b.append('[').append(kind.label).append("] ");
        return b.append(notes.trim()).toString().trim();
    }
}
