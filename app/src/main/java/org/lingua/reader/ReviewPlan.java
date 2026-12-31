package org.lingua.reader;

import java.util.*;
import org.json.*;
import org.lingua.reader.ReviewQueue.Change;
import static org.lingua.reader.ReviewQueue.*;

/** A presentation of the retained queue. Only ReviewQueue decides which versions travel together. */
final class ReviewPlan {
    enum Filter { ALL, NEW, EDITS, REMOVALS, CHOSEN }
    static final int PAGE=15;
    final List<Change> rows=new ArrayList<>();
    final Map<Change,ReviewQueue> families=new IdentityHashMap<>();
    final Set<Change> linked=new HashSet<>(),splits=new HashSet<>();
    final JSONObject draft;
    final int words;
    int added,edits,removals,safeRemovals;
    int phone,sheets,removeHere,removeThere,skipped,later,chosen,selected;

    ReviewPlan(ReviewQueue queue,JSONObject draft){
        this.draft=draft;
        words=queue.words.size();
        Map<String,ReviewQueue> groups=new LinkedHashMap<>();
        Map<String,List<Change>> cards=new LinkedHashMap<>();
        for(Change c:queue.changes){
            ReviewQueue group=groups.computeIfAbsent(c.group(),key->new ReviewQueue());
            group.add(c);families.put(c,group);
            cards.computeIfAbsent(cardKey(c),key->new ArrayList<>()).add(c);
            if(c.removal){removals++;if(c.fromSheet()&&!c.conflict)safeRemovals++;}
            else if(c.added())added++;
            else edits++;
        }
        for(List<Change> card:cards.values())rows.addAll(card);
        for(ReviewQueue group:groups.values()){
            // Non-removals in one family share the same linkage rule. Phone removals
            // have a separate rule and must never propagate into ordinary edits.
            Boolean shared=null;
            for(Change c:group.changes){
                if(!c.removal&&shared==null)shared=group.linked(c);
                if(c.removal?group.linked(c):shared)linked.add(c);
                if(group.splits(c))splits.add(c);
            }
        }
        count();
    }
    static String cardKey(Change c){
        // A split can share a family ID without sharing the displayed headword.
        return c.group()+(c.removal?"/r/":"/e/")+c.word();
    }
    static JSONArray surviving(Change c){return c.fromSheet()?c.phone:c.sheet;}
    static String head(Change c){return c.word().isEmpty()?c.phone.optString(0):c.word();}
    static String gloss(Change c){
        JSONArray row=surviving(c);
        String value=EntryText.gloss(row.optString(2),row.optString(18));
        return value.isEmpty()?c.phone.optString(2):value;
    }
    boolean canKeep(Change c){return c.removal||!linked.contains(c)||families.get(c).onlyExisting(c);}
    boolean canEdit(Change c){return !c.removal&&!c.added()&&!linked.contains(c)&&!splits.contains(c);}
    boolean selected(Change c){return USE.equals(c.choice(draft));}
    boolean allSelected(){return selected==edits+added;}
    String label(Change c){
        switch(c.choice(draft)){
            case USE:return c.removal?c.useLabel():c.added()?"Add":"Use Sheets";
            case KEEP:return c.removal?c.keepLabel():"Keep mine";
            case EDIT:return "Edited";
            case SKIP:return "Skipped";
            case LATER:return "Later";
            default:return "";
        }
    }
    List<Change> filtered(Filter filter){
        if(filter==Filter.ALL)return rows;
        List<Change> out=new ArrayList<>();
        for(Change c:rows){
            boolean include=switch(filter){
                case CHOSEN -> !c.choice(draft).isEmpty();
                case REMOVALS -> c.removal;
                case NEW -> !c.removal&&c.added();
                case EDITS -> !c.removal&&!c.added();
                case ALL -> true;
            };
            if(include)out.add(c);
        }
        return out;
    }
    void choose(Change c,String choice,JSONObject values){
        families.get(c).choose(c,draft,choice,values);
        count();
    }
    void selectEdits(){
        // As in the original review, this includes all additions, including dependent senses.
        String choice=allSelected()?"":USE;
        for(Change c:rows)if(!c.removal)c.decide(draft,choice,null);
        count();
    }
    void selectRemovals(){
        for(Change c:rows)if(c.fromSheet()&&!c.conflict&&c.choice(draft).isEmpty())c.decide(draft,USE,null);
        count();
    }
    private void count(){
        phone=sheets=removeHere=removeThere=skipped=later=chosen=selected=0;
        for(Change c:rows){
            switch(c.choice(draft)){
                case USE:
                    if(!c.removal)selected++;
                    if(c.fromSheet())removeHere++;else phone++;
                    if(splits.contains(c))sheets++;
                    break;
                case KEEP:
                    if(c.removal&&!c.fromSheet())removeThere++;else sheets++;
                    break;
                case EDIT:
                    JSONObject values=draft.optJSONObject(c.version).optJSONObject("edits");
                    boolean here=false,there=false;
                    for(int j=0;j<c.fields.length();j++){
                        int k=c.fields.optInt(j);
                        String value=values.optString(""+k,c.sheet.optString(k));
                        here|=!value.equals(c.phone.optString(k));there|=!value.equals(c.sheet.optString(k));
                    }
                    if(here)phone++;
                    if(there)sheets++;
                    break;
                case SKIP:skipped++;break;
                case LATER:later++;break;
                default:continue;
            }
            chosen++;
        }
    }
}
