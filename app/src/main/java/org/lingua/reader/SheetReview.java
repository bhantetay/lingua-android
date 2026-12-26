package org.lingua.reader;

import org.json.*;
import java.util.*;

/** Display order follows linked words, independent of where new rows were appended. */
final class SheetReview {
    static final class Item {
        final JSONArray prior,next;
        String shared="";
        final List<Integer> fields=new ArrayList<>();
        Item(JSONArray prior,JSONArray next){this.prior=prior;this.next=next;}
    }
    final Map<String,List<Item>> words=new LinkedHashMap<>();
    int additions,changes,newWords;
    boolean approval;
    SheetReview(JSONArray oldRows,JSONArray incoming,JSONArray edits)throws JSONException{
        int last=DictionarySync.HEADER.length-1;
        Map<String,JSONArray> saved=new HashMap<>(),sheet=new HashMap<>();
        for(int i=1;i<oldRows.length();i++){
            JSONArray row=oldRows.getJSONArray(i);
            saved.put(row.getString(last),row);
        }
        GlossContrast contrasts=new GlossContrast();
        for(int i=1;i<incoming.length();i++){
            JSONArray row=incoming.getJSONArray(i);
            sheet.put(row.getString(last),row);
            contrasts.add("",row.optString(0),row.optString(2),row.optString(18));
        }
        Map<String,Item> items=new LinkedHashMap<>();
        for(int i=0;i<edits.length();i++){
            JSONArray edit=edits.getJSONArray(i);
            String key=edit.getString(0);
            int field=edit.getInt(3);
            Item item=items.get(key);
            if(item==null){
                item=new Item(saved.get(key),sheet.get(key));items.put(key,item);
                item.shared=contrasts.match("",item.next.optString(0),item.next.optString(2),item.next.optString(18));
                words.computeIfAbsent(item.next.getString(0),k->new ArrayList<>()).add(item);
                if(item.prior==null){additions++;if(key.endsWith("-1"))newWords++;}else changes++;
            }
            if(field>=0)item.fields.add(field);
            if(field<=0||field==2||field==17||field==18||edit.optString(2).trim().isEmpty())approval=true;
        }
    }
}
