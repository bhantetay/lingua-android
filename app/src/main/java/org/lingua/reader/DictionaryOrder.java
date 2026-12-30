package org.lingua.reader;

import java.util.*;

/** The order includes tucked-away dictionaries, even when a profile is temporarily unavailable. */
final class DictionaryOrder {
    static final String ORDER="research:pairOrder",HIDDEN="research:hiddenPairs";
    private final List<String> order=new ArrayList<>();
    private final Set<String> hidden;
    DictionaryOrder(String saved,Set<String> hidden){
        this.hidden=new HashSet<>(hidden);
        for(String id:saved.split("\n"))if(!id.isEmpty()&&!order.contains(id))order.add(id);
    }
    String saved(){return String.join("\n",order);}
    Set<String> hidden(){return new HashSet<>(hidden);}
    boolean hidden(String id){return hidden.contains(id);}
    void hide(String id,boolean hide){if(hide)hidden.add(id);else hidden.remove(id);}
    // First visit and new profiles use alphabetical order. Never sort by research or sync activity.
    boolean reconcile(List<String> available){
        int visible=0;
        for(String id:available)if(order.contains(id)&&!hidden.contains(id))visible++;
        boolean changed=false;
        for(String id:available)if(!order.contains(id)){
            order.add(id);changed=true;
            if(visible>=3)hidden.add(id);else visible++;
        }
        return changed;
    }
    int position(String id){return order.indexOf(id);}
    void move(String id,String target){
        int from=position(id),to=position(target);
        if(from<0||to<0||from==to||hidden(id)||hidden(target))return;
        order.remove(from);order.add(to,id);
    }
}
