package org.lingua.reader;

import java.util.*;

/** Counts are local to the current filter. A repeated review counts once per day. */
final class StudyPlan {
    static final int REVIEW_LIMIT=20;
    private final int batchSize;
    StudyPlan(){this(REVIEW_LIMIT);}
    StudyPlan(int size){batchSize=limit(size);}
    static int limit(int value){return value>=1&&value<=100?value:REVIEW_LIMIT;}
    int due,reviewed,remaining;
    void add(ReviewSchedule.State state,long last,long midnight,long now){
        boolean today=last>=midnight&&last<=now&&state.reviews>0;
        if(today)reviewed++;
        if(ReviewSchedule.due(state,now)){
            due++;
            if(!today)remaining++;
        }
    }
    int goal(){return Math.min(batchSize,reviewed+remaining);}
    int next(){return Math.min(batchSize,due);}

    /** A second pass is ungraded, including a replay of a scheduled session. */
    static final class Results {
        final BitSet missed=new BitSet();
        void mark(int index,boolean again){missed.set(index,again);}
        <T> ArrayList<T> retry(List<T> items){
            ArrayList<T> subset=new ArrayList<>();
            for(int i=missed.nextSetBit(0);i>=0&&i<items.size();i=missed.nextSetBit(i+1))subset.add(items.get(i));
            return subset;
        }
    }
    static int swipe(float dx,float dy,float threshold){
        return Math.abs(dx)>=threshold&&Math.abs(dx)>2*Math.abs(dy)?dx<0?1:-1:0;
    }
}
