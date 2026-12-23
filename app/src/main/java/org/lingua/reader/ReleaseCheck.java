package org.lingua.reader;

final class ReleaseCheck {
    static final long LIMIT=128L*1024*1024, PERIOD=12*60*60_000L;
    static long code(String tag){
        if(!tag.matches("build-[1-9][0-9]{0,8}-[1-9][0-9]*"))throw new IllegalArgumentException("Unexpected release version");
        return 100+Long.parseLong(tag.split("-")[1]);
    }
    static long waitTime(long now,long last){
        return last<=0||now<last?0:Math.max(0,PERIOD-(now-last));
    }
}
