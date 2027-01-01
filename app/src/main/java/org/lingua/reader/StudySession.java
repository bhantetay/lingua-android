package org.lingua.reader;

import java.util.Locale;

/** A snapshot plus one elapsedRealtime anchor. No ticking counter or civil clock. */
final class StudySession {
    enum State { READY, RUNNING, PAUSED, STOPPED, FINISHED }
    enum Display { GRAPHIC, BOTH, NUMBERS, HIDDEN }
    enum Style { MATCH, LINE, FIREFLIES, GALAXY, STARLIGHT, CANDLE, MOON, HOURGLASS }
    boolean enabled,stopwatch;
    Display display=Display.GRAPHIC;
    Style style=Style.MATCH;
    private long duration=25*60000L,bank,anchor;
    private State state=State.READY;

    long duration(){return duration;}
    boolean visible(){return enabled&&display!=Display.HIDDEN;}
    long elapsed(long now){
        long delta=state==State.RUNNING?Math.max(0,now-anchor):0;
        long sum=bank+Math.min(Long.MAX_VALUE-bank,delta);
        return stopwatch?sum:Math.min(duration,sum);
    }
    State status(long now){
        return !stopwatch&&elapsed(now)>=duration?State.FINISHED:state;
    }
    long time(long now){return stopwatch?elapsed(now):duration-elapsed(now);}
    double fraction(long now){return Math.min(1,time(now)/(double)duration);}
    void reset(){bank=anchor=0;state=State.READY;}
    void configure(boolean watch,long millis){
        if(millis<1000||millis>86400000L)throw new IllegalArgumentException("Duration outside 1 second to 24 hours");
        stopwatch=watch;duration=millis;reset();
    }
    void toggle(long now){
        if(!enabled)return;
        State s=status(now);
        if(s==State.RUNNING){bank=elapsed(now);state=State.PAUSED;}
        else{
            if(s!=State.PAUSED)bank=0;
            anchor=now;state=State.RUNNING;
        }
    }
    void stop(long now){
        bank=elapsed(now);state=State.STOPPED;
    }
    void enable(boolean on,long now){
        if(!on&&status(now)==State.RUNNING)toggle(now);
        enabled=on;
    }
    long nextTick(long now){
        long part=time(now)%1000;
        return stopwatch?1000-part:part==0?1000:part;
    }
    String clock(long now){return format(time(now),!stopwatch);}
    static String format(long ms,boolean roundUp){
        long seconds=ms/1000+(roundUp&&ms%1000!=0?1:0);
        return seconds<3600?String.format(Locale.ROOT,"%02d:%02d",seconds/60,seconds%60):
            String.format(Locale.ROOT,"%d:%02d:%02d",seconds/3600,seconds/60%60,seconds%60);
    }
    String save(int boot){
        return boot+"|"+enabled+"|"+stopwatch+"|"+display+"|"+style+"|"+duration+"|"+bank+"|"+anchor+"|"+state;
    }
    static StudySession restore(String saved,int boot,long now){
        StudySession s=new StudySession();
        if(saved.isEmpty())return s;
        try{
            String[] a=saved.split("\\|");
            s.configure(Boolean.parseBoolean(a[2]),Long.parseLong(a[5]));
            s.enabled=Boolean.parseBoolean(a[1]);s.display=Display.valueOf(a[3]);s.style=Style.valueOf(a[4]);
            s.bank=Long.parseLong(a[6]);s.anchor=Long.parseLong(a[7]);s.state=State.valueOf(a[8]);
            if(s.bank<0||s.anchor<0)return new StudySession();
            // A reboot invalidates elapsedRealtime. Retain the last saved time without guessing.
            if(s.state==State.RUNNING&&(now<s.anchor||Integer.parseInt(a[0])!=boot))s.state=State.PAUSED;
            return s;
        }catch(IllegalArgumentException|IndexOutOfBoundsException bad){return new StudySession();}
    }
}
