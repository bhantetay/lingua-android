package org.lingua.reader;

import android.graphics.*;
import java.util.Random;
import static java.lang.Math.*;

/** The bright edge is the projected terminator of a sphere. A little
 * earthshine keeps the dark hemisphere just perceptible at new moon. */
final class MoonSurface {
    private final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG|Paint.ANTI_ALIAS_FLAG);
    private final RectF oval=new RectF(-1,-1,1,1);
    private final Path lit=new Path();
    private final RectF cut=new RectF();
    private double last=-1;
    static Bitmap texture(){
        int n=144;
        int[] stone=new int[n*n];
        Random r=new Random(717);
        for(int y=0;y<n;y++)for(int x=0;x<n;x++){
            double u=(x+.5)*2/n-1,v=(y+.5)*2/n-1;
            double radius=hypot(u,v);
            double grain=CloudBank.fractal(x*.072,y*.072);
            double sea=CloudBank.fractal(x*.023,y*.023+.8);
            double shade=.985-.105*pow(radius,5)-.15*grain-.27*max(0,sea-.48)-r.nextFloat()*.052;
            stone[y*n+x]=Color.rgb((int)(246*shade),(int)(251*shade),(int)(255*shade));
        }
        Bitmap b=Bitmap.createBitmap(n,n,Bitmap.Config.ARGB_8888);
        b.setPixels(stone,0,n,0,0,n,n);
        Canvas c=new Canvas(b);
        Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        for(int j=0;j<330;j++){
            float x=r.nextFloat()*n,y=r.nextFloat()*n,s=.38f+3*(float)pow(r.nextFloat(),4);
            p.setColor(0x2affffff);c.drawCircle(x,y+.5f,s,p);
            p.setColor(0x2331415c);c.drawCircle(x,y,s,p);
        }
        b.prepareToDraw();return b;
    }
    void draw(Canvas c,Bitmap texture,LunarPhase phase,float x,float y,float radius,float alpha){
        if(alpha<.004f)return;
        if(phase.lit!=last){
            last=phase.lit;
            double q=1-2*phase.lit;
            float w=(float)abs(q);
            lit.reset();lit.moveTo(0,-1);lit.arcTo(oval,-90,180);
            cut.set(-w,-1,w,1);
            if(w<.0001)lit.lineTo(0,-1);else lit.arcTo(cut,90,q>0?-180:180);
            lit.close();
        }
        c.save();c.translate(x,y);c.scale(radius,radius);c.rotate(-12);
        if(phase.angle>PI)c.scale(-1,1);
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xff17243b);paint.setAlpha(round(239*alpha));c.drawCircle(0,0,1,paint);
        paint.setColor(0xffadc7e5);paint.setAlpha(round(65*alpha));paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(.039f);c.drawCircle(0,0,.98f,paint);
        if(phase.lit>.0001){
            c.clipPath(lit);
            paint.setStyle(Paint.Style.FILL);
            // The terminator reverses at full moon. The markings stay in place.
            if(phase.angle>PI)c.scale(-1,1);
            paint.setColor(0xffd4e2f8);
            paint.setAlpha(round(255*alpha));
            if(texture==null)c.drawCircle(0,0,1,paint);
            else c.drawBitmap(texture,null,oval,paint);
        }
        c.restore();
    }
}
