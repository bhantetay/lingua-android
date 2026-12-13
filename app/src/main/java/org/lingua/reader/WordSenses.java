package org.lingua.reader;

import java.util.*;

/** Structured lexical senses and non-destructive vocabulary selection. */
final class WordSenses {
    private WordSenses() {}
    static final class Sense {
        final String source, meaning, pos, detail;
        Sense(String source,String meaning,String pos,String detail){this.source=source==null?"":source.trim();this.meaning=meaning==null?"":meaning.trim();this.pos=pos==null?"":pos.trim();this.detail=detail==null?"":detail.trim();}
        String key(){return source.length()+":"+source+meaning.length()+":"+meaning+pos.length()+":"+pos+detail.length()+":"+detail;}
    }
    static List<Sense> unique(List<Sense> input){LinkedHashMap<String,Sense> seen=new LinkedHashMap<>();for(Sense s:input)if(!s.meaning.isEmpty())seen.putIfAbsent(s.key(),s);return new ArrayList<>(seen.values());}
    static List<Sense> lines(String source,String value){List<Sense> r=new ArrayList<>();for(String s:value.split("\\r?\\n"))if(!s.trim().isEmpty())r.add(new Sense(source,s,"",""));return unique(r);}
    static final class Selection {final String meanings,sources,pos;Selection(String m,String s,String p){meanings=m;sources=s;pos=p;}}
    static Selection choose(List<Sense> input,Set<String> keys){LinkedHashSet<String> meanings=new LinkedHashSet<>(),sources=new LinkedHashSet<>(),pos=new LinkedHashSet<>();boolean unknown=false;for(Sense s:input)if(keys.contains(s.key())&&!s.meaning.isEmpty()){meanings.add(s.meaning);if(!s.source.isEmpty())sources.add(s.source);if(!s.pos.isEmpty())pos.add(s.pos);else unknown=true;}return new Selection(String.join("\n",meanings),String.join("; ",sources),!unknown&&pos.size()==1?pos.iterator().next():"");}
    static String merge(String old,String added){LinkedHashSet<String> r=new LinkedHashSet<>();for(String text:new String[]{old,added})for(String line:text.split("\\r?\\n"))if(!line.trim().isEmpty())r.add(line.trim());return String.join("\n",r);}
    static String mergeSources(String old,String added){LinkedHashSet<String> r=new LinkedHashSet<>();for(String text:new String[]{old,added})for(String line:text.split("; "))if(!line.trim().isEmpty())r.add(line.trim());return String.join("; ",r);}
}
