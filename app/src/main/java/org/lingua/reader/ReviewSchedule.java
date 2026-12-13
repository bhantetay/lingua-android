package org.lingua.reader;

/** Local, deterministic interval scheduler. No network or Android dependency. */
final class ReviewSchedule {
    static final long DAY=86_400_000L, MINUTE=60_000L;
    static final int AGAIN=0,HARD=1,GOOD=2,EASY=3;
    static final class State {
        final int interval, reviews, lapses; final long due;
        State(int interval,int reviews,int lapses,long due){this.interval=Math.max(0,Math.min(3650,interval));this.reviews=Math.max(0,reviews);this.lapses=Math.max(0,lapses);this.due=Math.max(0,due);}
    }
    static State rate(State s,int grade,long now){
        if(grade<0||grade>3||now<0)throw new IllegalArgumentException("Invalid review");
        int days;long wait;
        switch(grade){
            case AGAIN: days=0;wait=10*MINUTE;break;
            case HARD: days=Math.max(1,(int)Math.ceil(s.interval*1.2));wait=Math.min(days,3650)*DAY;break;
            case GOOD: days=s.interval==0?1:s.interval==1?3:Math.max(s.interval+1,(int)Math.round(s.interval*2.0));wait=Math.min(days,3650)*DAY;break;
            default: days=s.interval==0?4:Math.max(s.interval+2,(int)Math.ceil(s.interval*2.8));wait=Math.min(days,3650)*DAY;
        }
        return new State(days,s.reviews==Integer.MAX_VALUE?s.reviews:s.reviews+1,grade==AGAIN&&s.lapses<Integer.MAX_VALUE?s.lapses+1:s.lapses,now>Long.MAX_VALUE-wait?Long.MAX_VALUE:now+wait);
    }
    static boolean due(State s,long now){return s.due<=now;}
    static String stage(State s){return s.reviews==0?"New":s.interval>=21?"Established":s.interval==0?"Learning":"Review";}
}
