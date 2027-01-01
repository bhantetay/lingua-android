package org.lingua.reader;

import java.io.IOException;
import java.util.*;
import java.util.function.Function;
import org.json.*;

/** One review over a snapshot of the current workbook. Keep delivery ownership even
 * when two meanings in the same proposal came from different scheduled runs. */
final class ResearchReplies {
    static final class Source {
        final String event,raw;
        final Map<Integer,List<String>> rows=new HashMap<>();
        int outstanding;
        Source(JSONObject event,String raw){this.event=event.toString();this.raw=raw;}
        void matched(int index,String key){rows.computeIfAbsent(index,k->new ArrayList<>()).add(key);}
    }
    final StudyProfile pair;
    final String workbook;
    private final Map<String,Source> sources=new LinkedHashMap<>();
    int count(){return sources.size();}
    ResearchReplies(StudyProfile pair,String workbook,List<ResearchSessions.Batch> batches,Function<String,String> read){
        this.pair=pair;this.workbook=workbook;
        for(ResearchSessions.Batch batch:batches){
            JSONObject e=batch.event;
            if(!batch.ready||!workbook.equals(e.optString("workbook")))continue;
            String id=e.optString("delivery");
            sources.put(id,new Source(e,read.apply(id)));
        }
    }

    // Revalidate just the deliveries on screen. Other arrivals can safely stay queued.
    boolean current(StudyProfile profile,String book,JSONArray history,Function<String,String> read){
        if(!pair.id.equals(profile.id)||!workbook.equals(book)||book.isEmpty()||sources.isEmpty())return false;
        Set<String> found=new HashSet<>();
        for(int i=0;i<history.length();i++){
            JSONObject event=history.optJSONObject(i);if(event==null)continue;
            String id=event.optString("delivery");
            Source source=sources.get(id);
            if(source!=null&&(!found.add(id)||!source.event.equals(event.toString())||
                    source.raw==null||!source.raw.equals(read.apply(id))))return false;
        }
        return found.size()==sources.size();
    }

    ResearchBatch.Result review(JSONArray entries)throws Exception{
        List<String> lines=new ArrayList<>();
        List<JSONObject> extras=new ArrayList<>();
        List<Source> owners=new ArrayList<>();
        List<ResearchBatch.Issue> problems=new ArrayList<>();
        int size=0;
        for(Source source:sources.values()){
            if(Thread.currentThread().isInterrupted())throw new InterruptedException();
            JSONObject event=new JSONObject(source.event);
            try{
                if(source.raw==null||source.raw.length()>ResearchFile.LIMIT-size)
                    throw new IOException("This reply needs a separate review in Recent batches.");
                List<JSONObject> notes=new ArrayList<>();
                List<String> part=ResearchJson.lines(source.raw,entries,notes);
                if(part.size()>5000-lines.size())throw new IOException("Review this large reply in Recent batches.");
                Set<String> allowed=new HashSet<>();
                JSONArray keys=event.getJSONArray("keys");
                for(int i=0;i<keys.length();i++)allowed.add(keys.getString(i));
                for(int i=0;i<part.size();i++){
                    String[] fields=part.get(i).split("\t",5);
                    String key=fields[0];
                    boolean related=notes.get(i).optBoolean("reciprocal")&&event.optBoolean("compare");
                    if(!pair.matches(fields[2],fields[3])||(!related&&(key.length()!=21||
                        !key.startsWith(event.optString("level"))||!allowed.contains("L"+key.substring(1)))))
                        throw new IOException("The dictionary or key does not match. Check this reply in Recent batches.");
                }
                size+=source.raw.length();
                source.outstanding=part.size();
                lines.addAll(part);extras.addAll(notes);owners.addAll(Collections.nCopies(part.size(),source));
            }catch(Exception invalid){
                source.outstanding=1;
                problems.add(new ResearchBatch.Issue(new JSONObject().put("word","Reply "+(problems.size()+1)),
                    invalid instanceof IOException?invalid.getMessage():"Could not read this reply. Check Recent batches.",Collections.emptyList()));
            }
        }
        ResearchBatch.Result result=ResearchBatch.reviewRows(entries,lines,extras,owners,new HashMap<>());
        result.issues.addAll(problems);result.replies=this;
        return result;
    }

    static void recordImport(JSONArray history,int count,boolean partial)throws JSONException{
        if(history.length()>=100){
            // The summary is optional. Never evict a pending reply or archived prompt to fit it.
            int discard=-1;
            for(int i=0;i<history.length();i++){
                JSONObject event=history.optJSONObject(i);
                if(event!=null&&!event.has("promptKey")&&!event.has("keys")){discard=i;break;}
            }
            if(discard<0)return;
            history.remove(discard);
        }
        history.put(new JSONObject().put("action","Imported from Google Sheets").put("count",count)
            .put("when",System.currentTimeMillis()).put("partial",partial));
    }

    // Work on a private history copy. Only the caller may publish it with the saved dictionary.
    Set<String> apply(JSONArray history,ResearchBatch.Result result,Set<Integer> selected)throws JSONException{
        Set<Integer> accepted=new HashSet<>(selected);
        accepted.addAll(result.unchanged);
        Set<String> complete=new HashSet<>();
        for(int i=0;i<history.length();i++){
            JSONObject event=history.optJSONObject(i);if(event==null)continue;
            String id=event.optString("delivery");
            Source source=sources.get(id);if(source==null)continue;
            int left=source.outstanding;
            JSONObject applied=event.optJSONObject("applied");
            if(applied==null)applied=new JSONObject();
            for(Map.Entry<Integer,List<String>> part:source.rows.entrySet()){
                if(!accepted.contains(part.getKey()))continue;
                left-=part.getValue().size();
                for(String key:part.getValue())applied.put("L"+key.substring(1),true);
            }
            if(left==0){
                event.put("imported",true).put("closed",true);event.remove("reviewOpen");
                complete.add(id);
            }else if(applied.length()>0){
                // A phrase or related proposal may still be waiting after all base keys were accepted.
                event.put("applied",applied).put("reviewOpen",true);
            }
        }
        return complete;
    }
}
