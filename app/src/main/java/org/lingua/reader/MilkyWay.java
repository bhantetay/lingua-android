package org.lingua.reader;

import java.util.Random;
import static java.lang.Math.*;

/** Offline exposure for the distant sky. All coordinates use the short side as one unit. */
final class MilkyWay {
    static final int WIDTH=768, HEIGHT=1536;
    private static final int HALF=WIDTH/2;
    private final Random random;
    private final float[] noise=new float[256*256];
    private final int[] pixels=new int[WIDTH*HEIGHT];
    private final float phase;

    MilkyWay(long seed){
        random=new Random(seed^0x6843ab5dL);
        for(int i=0;i<noise.length;i++)noise[i]=random.nextFloat()*2-1;
        phase=random.nextFloat()*6.28f;
    }
    private static float smooth(float t){return t*t*(3-2*t);}
    private static float mix(float a,float b,float f){return a+f*(b-a);}
    private static float unit(float t){return min(1,max(0,t));}
    private float grain(float x,float y){
        x+=8192;y+=8192;
        int a=(int)x,b=(int)y;
        float u=smooth(x-a),v=smooth(y-b);
        int i=(b&255)<<8,j=((b+1)&255)<<8;
        int p=a&255,q=(a+1)&255;
        return mix(mix(noise[i+p],noise[i+q],u),mix(noise[j+p],noise[j+q],u),v);
    }
    // Rotate between octaves to avoid a visible grid in the filaments.
    private float clouds(float x,float y,int octaves){
        float sum=0,weight=.57f;
        for(int n=0;n<octaves;n++){
            sum+=weight*grain(x,y);
            float u=1.61f*x-1.23f*y;
            y=1.23f*x+1.61f*y+3.8f;x=u+8.3f;weight*=.61f;
        }
        return sum;
    }
    private static float bell(float t){return (float)exp(-t*t);}
    private static int channel(float n){return max(0,min(255,(int)(n+.5f)));}
    private static int colour(float r,float g,float b){
        return 0xff000000|(channel(r)<<16)|(channel(g)<<8)|channel(b);
    }
    // The band is broken by an irregular dark rift, branching into fine dust
    // lanes. Sample extinction separately from the emitting gas and star field.
    private void develop(int i,float u,float v,float[] density){
        float along=.6f*u-.8f*v;
        float across=.8f*(u-.5f)+.6f*(v-1);
        float swell=clouds(along*2.6f,across*3.7f,4);
        float warp=clouds(along*6+12,across*9,5);
        float lane=across+.062f*(float)sin(4.3f*along+phase)+swell*.13f+warp*.044f;
        float broad=bell(lane*3.1f),spine=bell(lane*8);
        float outer=grain(u*3+19,v*3-8);
        float light=.55f+.28f*swell+.20f*outer;
        if(broad<.003f){
            density[i]=.012f;
            pixels[i]=colour(5+3*light,8+5*light,17+9*light);
            return;
        }
        float p=along+warp*.053f;
        float q=lane+.024f*clouds(p*14,across*13,4);
        float knots=clouds(7*p,10*q,6);
        float wisps=clouds(21*p,32*q+knots,5);
        float dust=clouds(12*p+7,22*q,5);
        float mass=unit(.55f+.55f*knots+.25f*wisps+.17f*swell);
        float core=bell((along+.48f)*1.55f);
        float embers=bell((along+.11f)*5.8f)+.57f*bell((along+.93f)*8);
        float gas=(broad*.31f+spine*(.35f+.5f*core))*mass;
        float branch=q+.05f*(float)sin(7*along+phase)+.036f*dust;
        float split=branch+.099f+.075f*(float)sin(5*along-.5f);
        float dark=bell(branch/(.031f+.018f*warp))*.93f+bell(split*58)*.6f;
        float extinction=unit(1-dark*unit(.81f+.54f*dust)-.78f*max(0,dust-.09f));
        float veil=gas*(.16f+.84f*extinction);
        float purple=unit(.37f+.39f*outer+.27f*knots+.53f*embers);
        float pearl=max(0,mass-.48f)*core*spine*extinction;
        density[i]=.012f+unit((gas*1.45f+pearl)*extinction);
        pixels[i]=colour(5+3*light+veil*(35+46*purple)+pearl*57,
            8+5*light+veil*(55-14*purple)+pearl*43,
            17+9*light+veil*(108-14*purple)+pearl*19);
    }
    private void expose(float x,float y,float flux,float size,float red,float green,float blue){
        int reach=(int)ceil(size*2.4);
        float scale=-1/(size*size);
        for(int j=max(0,(int)y-reach);j<=min(HEIGHT-1,(int)y+reach);j++){
            float dy=y-j;
            for(int i=max(0,(int)x-reach);i<=min(WIDTH-1,(int)x+reach);i++){
                float dx=x-i,d=(dx*dx+dy*dy)*scale;
                if(d< -5.6f)continue;
                float e=flux*(float)exp(d);
                int at=j*WIDTH+i,c=pixels[at];
                pixels[at]=colour(((c>>16)&255)+red*e,((c>>8)&255)+green*e,(c&255)+blue*e);
            }
        }
    }
    private void star(float x,float y,float flux,float size){
        // White, pale blue and occasional cooler-temperature gold stars.
        float tint=random.nextFloat(),r=tint<.17f?1:.66f+.32f*tint;
        float g=tint<.17f?.81f:.80f+.19f*tint,b=tint<.17f?.55f+.9f*tint:1;
        if(flux>127){
            expose(x,y,flux*.057f,size*3.7f,r,g,b);
            expose(x,y,flux*.22f,size*1.72f,r,g,b);
        }
        expose(x,y,flux,size,r,g,b);
    }
    int[] render(){
        float[] density=new float[HALF*WIDTH];
        for(int y=0;y<WIDTH;y++)for(int x=0;x<HALF;x++)
            develop(y*HALF+x,x/(float)HALF,y/(float)HALF,density);
        // Enlarge the diffuse light in place, then expose points at full resolution.
        for(int y=HEIGHT-1;y>=0;y--)for(int x=WIDTH-1;x>=0;x--){
            int i=(y>>1)*HALF+(x>>1),j=y>=HEIGHT-2?i:i+HALF;
            int dx=x>=WIDTH-2?0:x&1;
            int a=average(pixels[i],pixels[i+dx]);
            pixels[y*WIDTH+x]=(y&1)==0?a:average(a,average(pixels[j],pixels[j+dx]));
        }
        for(int n=0;n<135000;n++){
            float x=random.nextFloat()*WIDTH,y=random.nextFloat()*HEIGHT;
            float d=density[((int)y>>1)*HALF+((int)x>>1)];
            if(random.nextFloat()>d*.81f+.026f)continue;
            float f=random.nextFloat();f=f*f*f*f;
            star(x,y,12+66*f,.42f+.36f*f);
        }
        for(int i=0;i<32;i++){
            int at=0;
            for(int n=0;n<36;n++){
                at=random.nextInt(density.length);
                if(density[at]>.32f)break;
            }
            float cx=(at%HALF)*2,cy=(at/HALF)*2,spread=5+random.nextFloat()*27;
            for(int k=0;k<65;k++){
                float extent=spread*(.23f+random.nextFloat());
                float x=cx+extent*(float)random.nextGaussian(),y=cy+extent*(float)random.nextGaussian();
                star(x,y,12+random.nextFloat()*47,.48f+random.nextFloat()*.28f);
            }
        }
        for(int i=0;i<520;i++){
            float brightness=random.nextFloat();brightness*=brightness*brightness;
            star(random.nextFloat()*WIDTH,random.nextFloat()*HEIGHT,42+144*brightness,.62f+.48f*brightness);
        }
        return pixels;
    }
    // After the full-resolution bitmap has been copied, reuse the scratch
    // pixels for the book. Keep the filaments but roll off distant star cores
    // behind glyphs. The moving stars still use the actual line clearances.
    static void developPage(int[] sky){
        int out=0;
        for(int y=0;y<HEIGHT;y+=2)for(int x=0;x<WIDTH;x+=2){
            int i=y*WIDTH+x;
            int c=average(average(sky[i],sky[i+1]),average(sky[i+WIDTH],sky[i+WIDTH+1]));
            int r=c>>16&255,g=c>>8&255,b=c&255;
            float peak=max(max(r,g),b*.72f);
            if(peak>49){
                float excess=peak-49;
                float gain=(49+excess*21/(21+excess))/peak;
                c=colour(r*gain,g*gain,b*gain);
            }
            sky[out++]=c;
        }
    }
    private static int average(int a,int b){return (a&b)+(((a^b)&0xfefefefe)>>>1);}
}
