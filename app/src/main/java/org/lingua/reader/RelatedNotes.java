package org.lingua.reader;

import java.util.*;
import java.util.regex.*;
import java.net.URI;

/** Presentation only. Keep prose separate from typed relations and never import a guessed gloss. */
final class RelatedNotes {
    private static final Pattern SOURCE=Pattern.compile("https://[^\\s<>]+");
    private static final Pattern TERM=Pattern.compile("^([ก-๎]+)(?=\\s|\\(|$)\\s*(?:\\(([^()]{1,96})\\))?\\s*(.*)$",Pattern.DOTALL);
    final Set<String> sources=new LinkedHashSet<>();
    final List<String[]> rows=new ArrayList<>();
    RelatedNotes(String raw){
        Matcher urls=SOURCE.matcher(raw);
        StringBuffer clean=new StringBuffer();
        while(urls.find()){
            String url=urls.group().replaceFirst("[.,;]+$","");
            try{
                URI uri=URI.create(url);
                if(uri.getHost()==null||uri.getUserInfo()!=null)continue;
                sources.add(url);
                urls.appendReplacement(clean," ");
            }catch(IllegalArgumentException ignored){}
        }
        urls.appendTail(clean);
        for(String part:clean.toString().split(";\\s+|\\r?\\n|\\|\\|",48)){
            String s=part.trim();
            if(s.isEmpty())continue;
            Matcher m=TERM.matcher(s);
            if(!m.matches()){
                rows.add(new String[]{"","",s.replace("~"," · ")});
                continue;
            }
            String[] info=m.group(2)==null?new String[]{""}:m.group(2).split(",\\s*",2);
            String body=m.group(3).trim();
            if(info.length>1)body=info[1]+(body.isEmpty()?"":" · "+body);
            rows.add(new String[]{m.group(1),info[0],body});
        }
    }
}
