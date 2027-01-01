package org.lingua.reader;

import java.util.*;
import java.util.function.Function;
import org.json.*;

/** One read-only snapshot shared by Saved, Research and the batch picker. */
final class ResearchIndex {
    final String snapshot,events;
    final JSONArray history;
    final Set<String> pending,active=new HashSet<>(),receipts=new HashSet<>();
    final Map<String,ResearchBatch.Pending> sensesByKey=new HashMap<>();
    final Map<String,ResearchProgress.Word> byKey=new HashMap<>();
    final Map<String,String> activeWords=new LinkedHashMap<>();
    final List<Map<Integer,List<String>>> byScope=new ArrayList<>();
    final Map<Integer,List<ResearchProgress.Word>> groups=new HashMap<>();
    final int total;
    final StudyProfile profile;

    boolean matches(String vocabulary,String history){
        return snapshot.equals(vocabulary)&&events.equals(history);
    }

    ResearchIndex(String snapshot,String events,Function<JSONObject,String> identity)throws Exception{
        this(snapshot,events,identity,null);
    }

    ResearchIndex(String snapshot,String events,Function<JSONObject,String> identity,StudyProfile profile)throws Exception{
        this(snapshot,events,identity,profile,new JSONArray(snapshot));
    }
    // Dashboard partitions have local indices and must never be used to edit the full vocabulary.
    ResearchIndex(String snapshot,String events,Function<JSONObject,String> identity,StudyProfile profile,JSONArray entries)throws Exception{
        this.profile=profile;
        this.snapshot=snapshot;this.events=events;

        history=new JSONArray(events);
        pending=ResearchProgress.pending(history);
        Map<String,ResearchProgress.Word> words=new LinkedHashMap<>();
        for(int k=0;k<4;k++)byScope.add(new LinkedHashMap<>());
        for(int i=0;i<entries.length();i++){
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            JSONObject entry=entries.optJSONObject(i);if(entry==null||(profile!=null&&!profile.includes(entry)))continue;
            JSONArray keys=entry.optJSONArray("receiptKeys");
            if(keys!=null)for(int j=0;j<keys.length();j++){
                String k=keys.optString(j);
                if(k.length()==21)receipts.add("L"+k.substring(1));
            }
            List<String> senses=ResearchFile.senses(entry);if(senses.isEmpty())senses.add("");
            ResearchProgress.Word word=words.computeIfAbsent(identity.apply(entry),unused->new ResearchProgress.Word());
            String rev=entry.has("researchId")&&!pending.isEmpty()?ResearchFile.revision(entry):null;
            for(int n=0;n<senses.size();n++){
                String meaning=senses.get(n),key=rev==null?"":ResearchBatch.key(entry,rev,n);
                boolean waiting=pending.contains(key),done=ResearchProgress.done(entry,meaning);
                word.add(i,done,waiting);
                if(waiting){
                    byKey.put(key,word);sensesByKey.put(key,new ResearchBatch.Pending(i,meaning));
                    active.add(key);activeWords.put(key,entry.optString("word"));
                }
                for(int k=0;k<4;k++)if(ResearchProgress.eligible(k,done,waiting)){
                    byScope.get(k).computeIfAbsent(i,x->new ArrayList<>()).add(meaning);
                }
            }
        }
        total=words.size();
        for(ResearchProgress.Word word:words.values())groups.computeIfAbsent(word.status(),k->new ArrayList<>()).add(word);
    }
}
