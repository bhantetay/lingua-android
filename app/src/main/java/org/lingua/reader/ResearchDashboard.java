package org.lingua.reader;

import java.util.*;
import java.util.function.Function;
import org.json.*;

/** Summaries only. Partition once, then use exactly the same word and open-batch rules as the workspace. */
final class ResearchDashboard {
    static final int EXPANDED=3;
    static final class State {
        String history="[]",book="",sync="",schedule="";
        int decisions,deliveryErrors;
        Set<String> replies=new HashSet<>(),warnings=new HashSet<>();
    }
    static final class Card {
        final StudyProfile pair;
        final State state;
        int total,pending,waiting,ready,errors;
        boolean unreadable;
        Card(StudyProfile pair,State state,JSONArray entries,Function<JSONObject,String> identity)throws InterruptedException{
            this.pair=pair;this.state=state;errors=state.deliveryErrors;
            try{
                ResearchIndex index=new ResearchIndex("",state.history,identity,pair,entries);
                total=index.total;
                pending=count(index,ResearchProgress.NEW)+count(index,ResearchProgress.PARTIAL);
                waiting=count(index,ResearchProgress.WAITING);
                for(ResearchSessions.Batch b:ResearchSessions.list(index.history,index.activeWords,index.receipts,state.book,state.replies::contains)){
                    if(b.ready)ready++;
                    else if(state.book.equals(b.event.optString("workbook"))&&state.warnings.contains(b.event.optString("delivery")))errors++;
                }
            }catch(InterruptedException stop){throw stop;}
            catch(Exception malformed){unreadable=true;}
        }
        private int count(ResearchIndex index,int status){return index.groups.getOrDefault(status,Collections.emptyList()).size();}
        boolean work(){return unreadable||pending+waiting+ready+errors+state.decisions>0;}
        String progress(){return progress(false);}
        String progress(boolean countBeside){
            if(unreadable)return "Check research history";
            List<String> parts=new ArrayList<>();
            if(!countBeside&&pending>0)parts.add(pending+" left");
            if(waiting>0)parts.add(waiting+" awaiting results");
            if(ready>0)parts.add(ready+(ready==1?" reply":" replies")+" to review");
            if(errors>0)parts.add(errors+(errors==1?" delivery needs":" deliveries need")+" attention");
            if(state.decisions>0)parts.add(state.decisions+(state.decisions==1?" change":" changes")+" to review");
            if(parts.isEmpty())return countBeside?"":total==0?"No words yet":"All researched";
            return String.join(" · ",parts);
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
        cards.sort(Comparator.comparing((Card c)->!c.work()).thenComparing(c->c.pair.label(),String.CASE_INSENSITIVE_ORDER).thenComparing(c->c.pair.id));
        return cards;
    }
}
