package org.lingua.reader;

/** Direction thresholds in pixels. Only expose complete controls, never chase a small reversal. */
final class SearchBarMotion {
    private final int hideAfter,showAfter;
    private int distance;
    private boolean shown=true;

    SearchBarMotion(int hideAfter,int showAfter){
        this.hideAfter=hideAfter;
        this.showAfter=showAfter;
    }
    boolean shown(){return shown;}
    void resetDistance(){distance=0;}
    boolean reveal(){
        resetDistance();
        boolean changed=!shown;
        shown=true;
        return changed;
    }
    boolean move(int dy,boolean nearTop,boolean focused){
        if(nearTop||focused)return reveal();
        if(dy==0)return false;
        if((dy>0)!=shown){
            resetDistance();
            return false;
        }
        distance+=dy;
        if(shown&&distance>=hideAfter){
            shown=false;
            resetDistance();
            return true;
        }
        return !shown&&distance<=-showAfter&&reveal();
    }
}
