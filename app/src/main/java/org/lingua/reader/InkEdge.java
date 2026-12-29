package org.lingua.reader;

import static java.lang.Math.*;

/** Top of the actual strokes, in dp relative to the start of a shaped line.
 * Keep no words or pixels. A landing needs support and space on either side. */
final class InkEdge {
    final float step;
    private final float[] roof;
    private final int[] seats;
    private int count;

    InkEdge(int[] pixels,int width,int height,float step){
        this.step=step;
        roof=new float[width];
        seats=new int[width];
        int reach=max(1,round(1.8f/step));
        for(int x=0;x<width;x++){
            int y=0;
            while(y<height&&(pixels[x+y*width]>>>24)<64)y++;
            roof[x]=y==height?Float.POSITIVE_INFINITY:y*step;
        }
        for(int x=0;x<width;x++){
            if(roof[x]==Float.POSITIVE_INFINITY)continue;
            float top=roof[x];
            for(int i=max(0,x-reach);i<=min(width-1,x+reach);i++)top=min(top,roof[i]);
            if(roof[x]==top)seats[count++]=x;
        }
    }
    float height(float x){
        int col=clipColumn(x);
        float y=roof[col];
        int n=max(1,round(1.8f/step));
        for(int i=max(0,col-n);i<=min(roof.length-1,col+n);i++)y=min(y,roof[i]);
        return y;
    }
    private int clipColumn(float x){return min(roof.length-1,max(0,(int)(x/step)));}
    float seat(float x,float left,float right){
        int col=clipColumn(x),best=-1,distance=Integer.MAX_VALUE;
        for(int i=0;i<count;i++){
            int c=seats[i];
            float dx=(c+.5f)*step;
            if(dx<left||dx>=right)continue;
            if(abs(col-c)<distance){distance=abs(col-c);best=c;}
            if(c>=col)break;
        }
        return best<0?Float.NaN:(best+.5f)*step;
    }
}
