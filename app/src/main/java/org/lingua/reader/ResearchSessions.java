package org.lingua.reader;

import java.util.*;
import java.util.function.Predicate;
import org.json.*;

/** Derive resumable work from the existing history. A copy is not proof ChatGPT has started. */
final class ResearchSessions {
    static final class Batch {
        final JSONObject event;
        final List<String> keys,headwords;
        final String preview,level;
        final boolean ready,inbox;
        final int words;
        Batch(JSONObject event,List<String> keys,Map<String,String> names,boolean ready){
            this.event=event;this.keys=keys;this.ready=ready;
            inbox="Google Sheets".equals(event.optString("action"));
            String title="";
            for(ResearchLevel option:ResearchLevel.values())
                if(option.prefix.equals(event.optString("level")))title=option.label;
            level=title;
            Set<String> distinct=new LinkedHashSet<>();
            for(String key:keys)if(names.containsKey(key))distinct.add(names.get(key));
            headwords=new ArrayList<>(distinct);
            words=distinct.isEmpty()?event.optInt("words",keys.size()):distinct.size();
            StringJoiner sample=new StringJoiner("  ·  ");
            int n=0;
            for(String word:distinct){
                if(n++==3)break;
                sample.add(word);
            }
            preview=sample.toString()+(distinct.size()>3?"  …":"");
        }
        boolean matches(ResearchBatch.Result result){
            for(List<String> returned:result.retryKeys.values())for(String value:returned)
                if(value.length()==21&&keys.contains("L"+value.substring(1)))return true;
            return false;
        }
    }
    /** Both screens count the same open deliveries, independently of the number of meanings. */
    static final class Queue {
        final List<Batch> replies=new ArrayList<>();
        final Set<ResearchProgress.Word> ready=new HashSet<>(),waiting=new HashSet<>();
        Batch next;
        boolean stale;
        Queue(ResearchIndex index,List<Batch> open){
            Set<String> ids=new HashSet<>(),answered=new HashSet<>();
            for(Batch batch:open)if(batch.ready&&ids.add(batch.event.optString("delivery"))){
                replies.add(batch);
                if(batch.keys.isEmpty())stale=true;
                answered.addAll(batch.keys);
                for(String key:batch.keys)ready.add(index.byKey.get(key));
            }
            for(Batch batch:open)if(!batch.ready)for(String key:batch.keys)if(!answered.contains(key)){
                if(next==null)next=batch;
                if(!ready.contains(index.byKey.get(key)))waiting.add(index.byKey.get(key));
            }
        }
        int words(){return stale?0:ready.size();}
        Map<Integer,Set<String>> readyMeanings(ResearchIndex index){
            Map<Integer,Set<String>> result=new HashMap<>();
            for(Batch b:replies)for(String key:b.keys){
                ResearchBatch.Pending sense=index.sensesByKey.get(key);
                result.computeIfAbsent(sense.index,i->new HashSet<>()).add(sense.meaning);
            }
            return result;
        }
    }
    static boolean available(JSONObject event,String workbook,Predicate<String> cached){
        String batch=event.optString("delivery");
        return !batch.isEmpty()&&!workbook.isEmpty()&&workbook.equals(event.optString("workbook"))
            &&event.optBoolean("received")&&!event.optBoolean("closed")&&!event.optBoolean("imported")&&cached.test(batch);
    }
    static List<Batch> list(JSONArray history,Map<String,String> names,Set<String> receipts,String workbook,Predicate<String> cached){
        List<Batch> ready=new ArrayList<>(),waiting=new ArrayList<>();
        for(int i=history.length()-1;i>=0;i--){
            JSONObject event=history.optJSONObject(i);
            if(event==null||event.optBoolean("closed")||event.optBoolean("imported"))continue;
            List<String> keys=ResearchInbox.active(event,names.keySet());
            boolean received=available(event,workbook,cached);
            if(keys.isEmpty()&&(!received||"Imported".equals(ResearchInbox.state(event,names.keySet(),receipts))))continue;
            (received?ready:waiting).add(new Batch(event,keys,names,received));
        }
        ready.addAll(waiting);
        return ready;
    }
}
