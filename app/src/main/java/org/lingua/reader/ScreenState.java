package org.lingua.reader;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;

/** Session only. No view, query text or dictionary object outlives its screen here. */
final class ScreenState {
    private final LinkedHashMap<String,Integer> offsets=new LinkedHashMap<>(32,.75f,true);
    void remember(String page,int y){
        if(y<=0)offsets.remove(page);
        else offsets.put(page,y);
        if(offsets.size()>32)offsets.remove(offsets.keySet().iterator().next());
    }
    int offset(String page){return offsets.getOrDefault(page,0);}

    // Export scopes contain unique vocabulary indices. Filter and research order can differ.
    static boolean subset(int count,int total){return count>0&&count<total;}
    static boolean offerFiltered(List<Integer> filtered,List<Integer> marked,int total){
        return subset(filtered.size(),total)&&(filtered.size()!=marked.size()
            ||!new HashSet<>(marked).containsAll(filtered));
    }
}
