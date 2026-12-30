package org.lingua.reader;

import java.util.Random;
import static java.lang.Math.*;

/** The light field shared by the room and the particles passing through it.
 * One unit is the whole window. The lamps rest on the two shelf edges. */
final class Lamplight {
    final int width,height;
    private final int scale;
    Lamplight(boolean wide){
        scale=wide?2:1;
        width=wide?800:540;height=900/scale;
    }

    static float soft(float x){
        float s=max(0,1-x*x);
        return s*s*s;
    }
    static float light(float u,float v){
        float near=soft((u-.90f)*1.52f)*soft((v-.37f)*2.15f);
        float far=soft((u-.16f)*1.66f)*soft((v-.78f)*2.54f);
        // Diffuse amber bounced from wood and paper between the lamps.
        return near+.76f*far+.38f*soft((u-.52f)*1.1f)*soft((v-.57f)*1.34f);
    }

    // Smooth, independent draughts. The wick moves more quickly than the pool on the shelf.
    static float heat(double seconds,boolean far){
        double t=far?seconds*.83+17:seconds;
        double flutter=t*4.8+1.75*sin(t*.81)+.6*sin(t*1.67);
        return (float)(.38*sin(t*1.12)+.24*sin(t*2.13+1.2)+.23*sin(flutter)+.15*sin(7.17*t+.7*sin(t)));
    }
    static float lean(double seconds,boolean far){
        double t=far?seconds*.91+29:seconds;
        return (float)(.55*sin(t*1.32)+.30*sin(t*2.42+.7)+.15*sin(5.73*t+.8*sin(t)));
    }
    // Soft-focus leather and worn gilt at the back of the room. Render the
    // lettering bands and raised cords before defocusing the entire shelf.
    private void shelf(float[] values,Random random,int base,int extent,int breadth){
        int x=-breadth;
        while(x<width){
            int w=round(breadth*(.45f+random.nextFloat()*.86f));
            int h=round(extent*(.66f+.34f*random.nextFloat()));
            float lean=random.nextInt(5)==0?random.nextFloat()*.25f:random.nextFloat()*.024f;
            float binding=random.nextFloat()*.72f+.28f;
            int label=h/5+random.nextInt(h/5),band=h/7;
            for(int j=0;j<h;j++){
                int y=base-h+j;
                if(y<0||y>=height)continue;
                int left=x+round(lean*(h-j));
                float gold=j%band<2||abs(j-label)<2||abs(j-label-16)<2?1.6f:0;
                if(j>label&&j<label+16)gold-=.26f;
                if(j<4)gold=1.8f;
                for(int i=0;i<w;i++){
                    if(left+i<0||left+i>=width)continue;
                    float t=(float)i/w;
                    float arch=soft((t-.64f)*1.61f);
                    values[y*width+left+i]=binding*(arch*(1+gold)+.42f*soft((t-.85f)*12)-.44f);
                }
            }
            x+=w+random.nextInt(5);
        }
        for(int j=0;j<24&&base+j<height;j++){
            float value=j<4?1.6f:j<16?-.58f:0;
            for(int i=0;i<width;i++)values[(base+j)*width+i]=value;
        }
    }
    private static void blur(float[] src,float[] dst,int rows,int cols,int radius){
        // Transpose on the way out, so the vertical pass uses the same loop.
        for(int y=0;y<rows;y++){
            float sum=0;
            int start=y*cols;
            for(int x=-radius;x<cols;x++){
                if(x+radius<cols)sum+=src[start+x+radius];
                if(x>radius)sum-=src[start+x-radius-1];
                if(x>=0)dst[x*rows+y]=sum/(radius*2+1);
            }
        }
    }

    int[] render(){
        Random random=new Random(0x5aadeL);
        float[] books=new float[width*height],temp=new float[books.length];
        shelf(books,random,410/scale,322/scale,47/scale);
        shelf(books,random,765/scale,335/scale,56/scale);
        shelf(books,random,1095/scale,308/scale,57/scale);
        for(int i=0;i<2;i++){
            blur(books,temp,height,width,4/scale);
            blur(temp,books,width,height,4/scale);
        }
        int[] pixels=new int[books.length];
        for(int y=0;y<height;y++){
            float v=(float)y/height;
            for(int x=0;x<width;x++){
                int i=y*width+x;
                float u=(float)x/width;

                float bounce=soft((u-.18f)*1.32f)*soft((v-.77f)*2.7f);
                int row=max(0,min(height-1,round(y+(u-.5f)*27)));
                // Retain the upper shelf even in low morning light. Let the
                // lamplit ends carry a little more detail than the centre.
                float stacks=books[row*width+x]*(.81f+.31f*light(u,v));
                // Fine, stationary tooth keeps the dark falloff from banding.
                float grain=(random.nextFloat()+random.nextFloat()-1)*(3.8f);
                float reflected=42*stacks+9*bounce+grain;
                int r=round(29+reflected);
                int g=round(22+.58f*reflected);
                int b=round(23+.30f*reflected+3*soft(u*1.7f));
                pixels[i]=0xff000000|(max(9,min(75,r))<<16)|(max(9,min(47,g))<<8)|max(12,min(37,b));
            }
        }
        return pixels;
    }
}
