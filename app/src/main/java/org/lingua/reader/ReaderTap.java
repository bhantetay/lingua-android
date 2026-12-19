package org.lingua.reader;

/** A short, single-pointer tap. Once a drag starts, returning to the start cannot dismiss the panel. */
final class ReaderTap {
    private final int slop,timeout;
    private boolean tracking;
    private float x,y;
    private long start;

    ReaderTap(int slop,int timeout){this.slop=slop;this.timeout=timeout;}
    void begin(float x,float y,long time){
        tracking=true;this.x=x;this.y=y;start=time;
    }
    void move(float x,float y){
        if(Math.abs(this.x-x)>slop||Math.abs(this.y-y)>slop)cancel();
    }
    void cancel(){tracking=false;}
    boolean finish(float x,float y,long time){
        move(x,y);
        boolean tap=tracking&&time>=start&&time-start<timeout;
        cancel();
        return tap;
    }
}
