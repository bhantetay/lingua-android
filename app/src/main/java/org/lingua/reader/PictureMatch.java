package org.lingua.reader;

/** Prefer the selected thumbnail whenever the viewer cannot be verified. */
final class PictureMatch {
    static boolean viewerControl(boolean afterPreview,float fromRight,float y,float density){
        return afterPreview&&fromRight<=104*density&&y<=56*density;
    }
    static boolean matches(int[] small,int[] big){
        if(small.length!=big.length||small.length==0)return false;
        long error=0;int outliers=0;
        for(int i=0;i<small.length;i++){
            int distance=0;
            for(int c=0;c<24;c+=8)distance+=Math.abs((small[i]>>c&255)-(big[i]>>c&255));
            error+=distance;
            if(distance>100)outliers++;
        }
        return error<=small.length*36L&&outliers*12<=small.length;
    }
}
