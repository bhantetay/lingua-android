package org.lingua.reader;

import static java.lang.Math.*;

/** Local wall time in minutes, independent of the reader and app themes. */
final class ValleyLight {
    private static final double[] HOURS={0,4.6,5.5,6.1,7.1,9.5,12.7,15,16.75,17.55,18.12,18.75,19.55,21,24};
    // Sky, haze, sunlight, mountains, foliage, water and cloud tint from the Thai panorama.
    private static final int[][] COLORS={
        {0xff070f2b,0xff182f55,0xff517192,0xffdceffa,0xff152e52,0xff0b203b,0xff06152b,0xff020d1c,0xff2e5b76,0xff0c2840,0xff1e4860,0xff293c69},
        {0xff0c1132,0xff263461,0xff756988,0xffdee8ff,0xff283457,0xff162947,0xff0c182e,0xff061024,0xff426082,0xff102843,0xff285268,0xff493c67},
        {0xff32396f,0xffb780a0,0xfff4ae8a,0xffffd4a6,0xff725778,0xff433e65,0xff212946,0xff0c1a31,0xff996e83,0xff1c3e59,0xff456274,0xffb26689},
        {0xff9d81a5,0xffffad8c,0xffffdd97,0xfffff6bc,0xffd27967,0xff815676,0xff363957,0xff111f35,0xffb28b85,0xff1c4758,0xff62786c,0xffe88c80},
        {0xff76aaca,0xffffd4a5,0xffffedbd,0xfffff6c8,0xffb08b70,0xff596c78,0xff21465a,0xff0c2937,0xff87b0ad,0xff236471,0xff87a571,0xffffdca9},
        {0xff439ac2,0xffa9e0e4,0xfff9f1cf,0xfffffbd9,0xff7799a1,0xff497f8a,0xff1b5866,0xff092f3c,0xff7ac5cb,0xff256978,0xff98bf65,0xfffff3de},
        {0xff2a84c0,0xff84d2ee,0xfff9f4d9,0xfffffde8,0xff6896b0,0xff467b93,0xff20586c,0xff092d40,0xff67bbd0,0xff20607d,0xff9dbc61,0xfffff8ee},
        {0xff418cbd,0xffa4d1e2,0xfffff1c1,0xfffff9d5,0xff829c99,0xff4b7c84,0xff215865,0xff0b303d,0xff7ebcc5,0xff23646d,0xffb6c068,0xfffff7db},
        {0xff558aaf,0xffffc691,0xffffdf97,0xfffff3bc,0xffbe8975,0xff6d6976,0xff344c58,0xff102839,0xffbea388,0xff28566a,0xffd2aa5f,0xffffc597},
        {0xff746a9b,0xffff9975,0xffffd17a,0xfffff4bb,0xffc56557,0xff815269,0xff393855,0xff131f36,0xffc27c70,0xff254260,0xffd59953,0xffff995d},
        {0xff534777,0xffe96f70,0xffffb767,0xffffde94,0xffb45964,0xff63395a,0xff352d4b,0xff101832,0xff9c5369,0xff242c4d,0xffa06b54,0xfffb7164},
        {0xff242756,0xff905787,0xfff59077,0xfff5ced1,0xff704164,0xff3a3058,0xff192040,0xff090f24,0xff75466d,0xff172947,0xff495074,0xffa95384},
        {0xff10183d,0xff3a437b,0xff9d7798,0xffffebd4,0xff3a3864,0xff202e54,0xff101a36,0xff06112a,0xff495880,0xff142b4c,0xff314967,0xff614378},
        {0xff0b1231,0xff213a64,0xff597592,0xffffead5,0xff23375a,0xff102746,0xff081934,0xff041125,0xff315b81,0xff0d2a47,0xff234760,0xff333967},
        {0xff070f2b,0xff182f55,0xff517192,0xffdceffa,0xff152e52,0xff0b203b,0xff06152b,0xff020d1c,0xff2e5b76,0xff0c2840,0xff1e4860,0xff293c69}
    };
    final int minute,words,zen,mid,horizon,sun,far,ridge,forest,dark,water,deep,field,cloudTint,glint,green,beamColor;
    final double sx,sy,mx,my,lx,ly,night,warm,daylight,beam;

    ValleyLight(int minute,int count){
        this.minute=Math.floorMod(minute,1440);
        words=max(0,min(3000,count));
        double h=this.minute/60.0;
        int j=1;
        while(HOURS[j]<h)j++;
        double f=(h-HOURS[j-1])/(HOURS[j]-HOURS[j-1]);
        int[] p=new int[12];
        for(int i=0;i<p.length;i++)p[i]=mix(COLORS[j-1][i],COLORS[j][i],f);
        zen=p[0];mid=p[1];horizon=p[2];sun=p[3];far=p[4];ridge=p[5];forest=p[6];dark=p[7];
        water=p[8];deep=p[9];field=p[10];cloudTint=p[11];
        night=1-rise(4.95,6.18,h)*rise(19.7,18.22,h);
        warm=rise(5,6,h)*rise(9,6.2,h)+rise(14.7,17.6,h)*rise(19.4,18,h);
        daylight=rise(5.67,6.15,h)*rise(18.55,18.06,h);
        double u=(h-6)/12,v=((h+6)%24)/12;
        sx=520+u*616;sy=233-sin(u*PI)*165;
        mx=620+v*535;my=236-sin(v*PI)*158;
        boolean moon=night>.5;
        lx=moon?mx:sx;ly=moon?my:sy;
        beamColor=moon?0xffceeaff:sun;
        beam=moon?night*.77:daylight;
        glint=mix(field,sun,.54);
        green=mix(forest,field,.27+.08*rise(5.2,7.9,h)*rise(19.25,16.55,h));
    }
    // Keep a still-visible frame during an ordinary minute tick, even across midnight.
    // On entry or after a clock jump, only the current minute may be shown.
    boolean canShow(int now,boolean ticking){
        return minute==now||(ticking&&(minute+1)%1440==now);
    }
    static double clamp(double v){return max(0,min(1,v));}
    static double rise(double lo,double hi,double v){
        double t=clamp((v-lo)/(hi-lo));
        return t*t*(3-2*t);
    }
    double grow(int lo,int hi){return rise(lo,hi,words);}
    static int mix(int a,int b,double f){
        int k=(int)round(256*clamp(f)),j=256-k;
        return 0xff000000|((((a&0xff00ff)*j+(b&0xff00ff)*k+0x800080)>>>8)&0xff00ff)
            |((((a&0xff00)*j+(b&0xff00)*k+0x8000)>>>8)&0xff00);
    }
    static int alpha(int rgb,double opacity){return (rgb&0xffffff)|((int)round(255*clamp(opacity))<<24);}
}
