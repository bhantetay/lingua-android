package org.lingua.reader;

import android.graphics.Bitmap;
import static java.lang.Math.*;

/** A seamless ribbon of wind-sheared vapour. Hash lattice coordinates
 * rather than keeping a noise volume in memory. */
final class CloudBank {
    private static double point(int x,int y){
        int h=(x*0x1b873593)^(y*0x85ebca6b);
        h=(h^(h>>>16))*0x7feb352d;
        return ((h^(h>>>15))&0x7fffffff)/2147483648.0;
    }
    private static double curve(double t){return t*t*(3-2*t);}
    private static double mix(double a,double b,double t){return a+(b-a)*t;}
    private static double noise(double u,double v){
        int x=(int)floor(u),y=(int)floor(v);
        double a=curve(u-x),b=curve(v-y);
        return mix(mix(point(x,y),point(x+1,y),a),mix(point(x,y+1),point(x+1,y+1),a),b);
    }
    static double fractal(double x,double y){
        return .49*noise(x,y)+.27*noise(x*2,y*2)+.14*noise(x*4,y*4)+.07*noise(x*8,y*8)+.03*noise(x*16,y*16);
    }
    static Bitmap paint(){
        int w=512,h=144;
        int[] pixels=new int[w*h];
        for(int x=0;x<w;x++){
            double u=x/(double)w;
            double wind=.31*sin(2*PI*u)+.23*cos(6*PI*u);
            for(int y=0;y<h;y++){
                double v=y/(double)h;
                double a=v*6+wind;
                double n=mix(fractal(6*u,a),fractal(6*u-6,a),curve(u));
                double density=max(0,min(1,(n-.35)*2.25))*pow(sin(PI*v),1.55);
                int grey=(int)(57+144*n);
                pixels[y*w+x]=(int)(density*220)<<24|grey<<16|(grey+12)<<8|(grey+31);
            }
        }
        Bitmap result=Bitmap.createBitmap(pixels,w,h,Bitmap.Config.ARGB_8888);
        result.prepareToDraw();return result;
    }
}
