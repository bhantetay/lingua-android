package org.lingua.reader;

/** Positions refer to displayed headwords, never storage or individual senses. */
final class EntryNavigation {
    private EntryNavigation(){}
    static int target(int position,int direction,int size){
        int next=position+direction;
        return position<0||position>=size||next<0||next>=size?-1:next;
    }
    static boolean horizontal(float dx,float dy,int slop){
        return Math.abs(dx)>slop&&Math.abs(dx)>1.65f*Math.abs(dy);
    }
    static int turn(float dx,float dy,float width,float density){
        if(!horizontal(dx,dy,0)||Math.abs(dx)<Math.min(96*density,Math.max(48*density,width*.19f)))return 0;
        return dx<0?1:-1;
    }
}
