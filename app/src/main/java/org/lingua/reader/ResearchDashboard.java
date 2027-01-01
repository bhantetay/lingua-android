package org.lingua.reader;

import java.util.*;
import java.util.function.Function;
import org.json.*;

/** Summaries only. Partition once, then use exactly the same word and open-batch rules as the workspace. */
final class ResearchDashboard {
    static final class State {
        String history="[]",book="",sync="",schedule="";
        int decisions,deliveryErrors;
        Set<String> replies=new HashSet<>(),warnings=new HashSet<>();
    }
    static final class Card {
        final StudyProfile pair;
        final State state;
        int total,pending,waiting,ready,readyWords,errors;
        boolean unreadable;
        Card(StudyProfile pair,State state,JSONArray entries,Function<JSONObject,String> identity)throws InterruptedException{
            this.pair=pair;this.state=state;errors=state.deliveryErrors;
            try{
                ResearchIndex index=new ResearchIndex("",state.history,identity,pair,entries);
                total=index.total;
                pending=count(index,ResearchProgress.NEW)+count(index,ResearchProgress.PARTIAL);
                List<ResearchSessions.Batch> open=ResearchSessions.list(index.history,index.activeWords,index.receipts,state.book,state.replies::contains);
                ResearchSessions.Queue queue=new ResearchSessions.Queue(index,open);
                waiting=queue.waiting.size();ready=queue.replies.size();readyWords=queue.words();
                for(ResearchSessions.Batch b:open){
                    if(!b.ready&&state.book.equals(b.event.optString("workbook"))&&state.warnings.contains(b.event.optString("delivery")))errors++;
                }
            }catch(InterruptedException stop){throw stop;}
            catch(Exception malformed){unreadable=true;}
        }
        Card(Card old,State state){
            this.pair=old.pair;this.state=state;
            total=old.total;pending=old.pending;waiting=old.waiting;ready=old.ready;readyWords=old.readyWords;errors=old.errors;unreadable=old.unreadable;
        }
        private int count(ResearchIndex index,int status){return index.groups.getOrDefault(status,Collections.emptyList()).size();}
        boolean work(){return unreadable||pending+waiting+ready+errors+state.decisions>0;}
        String progress(){return progress(false);}
        String progress(boolean countBeside){
            if(unreadable)return "Check research history";
            List<String> parts=new ArrayList<>();
            if(!countBeside&&pending>0)parts.add(pending+" left");
            if(waiting>0)parts.add(waiting+" awaiting results");
            if(ready>0)parts.add(ResearchHome.replies(ready,readyWords)+" to review");
            if(errors>0)parts.add(errors+(errors==1?" delivery needs":" deliveries need")+" attention");
            if(state.decisions>0)parts.add(state.decisions+(state.decisions==1?" change":" changes")+" to review");
            if(parts.isEmpty())return countBeside?"":total==0?"No words yet":"All researched";
            return String.join(" · ",parts);
        }
    }
    // Owned by the serial status worker. Keep summaries only, never partition-local record indices.
    static final class Cache {
        private String vocabulary;
        private Set<String> roster;
        private List<Card> previous;
        List<Card> load(String snapshot,Set<String> saved,StudyProfile active,Function<StudyProfile,State> states,
                Function<JSONObject,String> identity)throws Exception{
            Set<String> ids=new HashSet<>(saved);ids.add(active.id);
            Map<String,State> fresh=new HashMap<>();
            if(snapshot.equals(vocabulary)&&ids.equals(roster)){
                List<Card> updated=new ArrayList<>();
                boolean changed=false;
                for(Card old:previous){
                    State now=states.apply(old.pair),was=old.state;
                    fresh.put(old.pair.id,now);
                    if(!now.history.equals(was.history)||!now.book.equals(was.book)||!now.replies.equals(was.replies)
                        ||!now.warnings.equals(was.warnings)||now.deliveryErrors!=was.deliveryErrors)break;
                    boolean same=now.decisions==was.decisions&&now.schedule.equals(was.schedule)&&now.sync.equals(was.sync);
                    updated.add(same?old:new Card(old,now));changed|=!same;
                }
                if(updated.size()==previous.size()){
                    if(changed)previous=updated;
                    return previous;
                }
            }
            List<Card> result=ResearchDashboard.load(snapshot,saved,active,
                pair->fresh.computeIfAbsent(pair.id,key->states.apply(pair)),identity);
            vocabulary=snapshot;roster=ids;previous=result;
            return result;
        }
    }
    static List<Card> load(String snapshot,Set<String> saved,StudyProfile active,Function<StudyProfile,State> states,
            Function<JSONObject,String> identity)throws Exception{
        Map<String,StudyProfile> profiles=new LinkedHashMap<>();
        profiles.put(active.id,active);
        for(String id:saved){
            String[] codes=id.split(":");
            if(codes.length==2&&!codes[0].isEmpty())profiles.putIfAbsent(id,new StudyProfile(codes[0],codes[1]));
        }
        JSONArray all=new JSONArray(snapshot);
        Map<String,JSONArray> partitions=new HashMap<>();
        for(int i=0;i<all.length();i++){
            JSONObject e=all.optJSONObject(i);if(e==null)continue;
            String from=e.optString("source"),to=e.optString("target");
            if(from.isEmpty()||to.isEmpty())continue;
            String id=StudyProfile.code(from)+":"+StudyProfile.code(to);
            profiles.computeIfAbsent(id,k->new StudyProfile(from,to));
            partitions.computeIfAbsent(id,k->new JSONArray()).put(e);
        }
        List<Card> cards=new ArrayList<>();
        for(StudyProfile p:profiles.values())cards.add(new Card(p,states.apply(p),partitions.getOrDefault(p.id,new JSONArray()),identity));
        cards.sort(Comparator.comparing((Card c)->c.pair.label(),String.CASE_INSENSITIVE_ORDER).thenComparing(c->c.pair.id));
        return cards;
    }
}
