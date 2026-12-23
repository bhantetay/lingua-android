package org.lingua.reader;

/** A tiny local landscape for the reader. Keep the cover's layout as well as its colours. */
final class CoverPalette {
    static final int W=42,H=60;
    final int background,surface,text,translation,saved,learned,buttons,highlight,line,tint;
    final int[] page=new int[W*H],header=new int[W*8],swatches;
    final int level;
    final boolean night;
    final Art art;

    static final class Art {
        final int[] soft,haze;
        final int sky,middle,base,light,shadow;
        Art(int[] pixels){
            if(pixels.length!=W*H)throw new IllegalArgumentException();
            soft=blur(pixels,1);
            haze=blur(blur(soft,3),3);
            sky=region(soft,0,21);
            middle=region(soft,21,42);
            base=region(soft,42,H);
            int bright=soft[0],dark=bright;
            for(int c:soft){
                if(grey(c)>grey(bright))bright=c;
                if(grey(c)<grey(dark))dark=c;
            }
            light=bright;shadow=dark;
        }
        // Weight coloured pixels so the sky survives clouds and the ground survives shadows.
        private static int region(int[] image,int start,int end){
            long r=0,g=0,b=0,total=0;
            for(int i=start*W;i<end*W;i++){
                int c=image[i],w=6+range(c);
                w*=w;
                r+=red(c)*w;g+=green(c)*w;b+=blue(c)*w;total+=w;
            }
            return rgb((int)(r/total),(int)(g/total),(int)(b/total));
        }
        private static int[] blur(int[] in,int radius){
            int[] out=new int[in.length];
            for(int y=0;y<H;y++)for(int x=0;x<W;x++){
                int r=0,g=0,b=0,n=0;
                for(int j=Math.max(0,y-radius);j<=Math.min(H-1,y+radius);j++)
                    for(int i=Math.max(0,x-radius);i<=Math.min(W-1,x+radius);i++){
                        int c=in[j*W+i];r+=red(c);g+=green(c);b+=blue(c);n++;
                    }
                out[y*W+x]=rgb(r/n,g/n,b/n);
            }
            return out;
        }
    }

    CoverPalette(Art art,boolean night,int level){
        this.art=art;this.night=night;this.level=level;
        swatches=new int[]{art.sky,art.light,art.middle,art.base,art.shadow};
        int primary=range(art.sky)>12?art.sky:art.middle;
        int secondary=range(art.base)>12?art.base:art.middle;
        int strength=level==0?12:level==1?32:46;
        int top=wash(primary,strength),bottom=wash(art.base,strength);
        int centre=wash(art.middle,strength/2);
        surface=wash(primary,strength*2/3);background=centre;
        int extreme=night?0xff3e3e3e:0xffcfcfcf;
        for(int i=0;i<page.length;i++){
            double t=(i/W)/(H-1d);
            int skyToGround=t<.55?blend(top,centre,t/.55):blend(centre,bottom,(t-.55)/.45);
            int photo=level==2?art.soft[i]:art.haze[i];
            int scene=blend(skyToGround,photo,level==0?0:level==1?.072:.16);
            page[i]=bound(scene);
        }
        for(int i=0;i<header.length;i++){
            int y=i/W;
            int scene=art.haze[(y*2+2)*W+i%W];
            header[i]=bound(blend(top,scene,(level==0?.04:level==1?.16:.24)*(1-y/10d)));
        }
        highlight=wash(primary,60);
        tint=wash(primary,45);
        line=blend(surface,night?0xffffffff:0xff000000,.14);
        text=blend(night?0xfff6f5f2:0xff12151a,night?art.light:art.shadow,.13);
        buttons=foreground(primary,extreme,.92);
        saved=foreground(secondary,extreme,.78);
        learned=foreground(primary,extreme,.45);
        translation=foreground(art.middle,extreme,.24);
    }
    private int bound(int c){
        int edge=night?Math.max(red(c),Math.max(green(c),blue(c))):Math.min(red(c),Math.min(green(c),blue(c)));
        if(night&&edge>62)return blend(0xff000000,c,62d/edge);
        if(!night&&edge<207)return blend(0xffffffff,c,48d/(255-edge));
        return c;
    }
    private int wash(int c,int amount){
        double scale=amount/(double)Math.max(65,range(c));
        int mean=grey(c),value=night?19+amount/4:249-amount/4;
        return bound(rgb(value+(int)((red(c)-mean)*scale),value+(int)((green(c)-mean)*scale),value+(int)((blue(c)-mean)*scale)));
    }
    private int foreground(int c,int edge,double saturation){
        int mean=grey(c),value=night?178:80;
        double scale=95*saturation/Math.max(68,range(c));
        int result=rgb(value+(int)((red(c)-mean)*scale),value+(int)((green(c)-mean)*scale),value+(int)((blue(c)-mean)*scale));
        while(contrast(result,edge)<4.6)result=blend(result,night?0xffffffff:0xff000000,.09);
        return result;
    }
    int role(String role){
        switch(role){
            case "Background":return background;
            case "Translation":return translation;
            case "Saved words":return saved;
            case "Learned words":return learned;
            case "Buttons":return buttons;
            case "Highlighting":return highlight;
            default:return text;
        }
    }
    private static int red(int c){return c>>16&255;}
    private static int green(int c){return c>>8&255;}
    private static int blue(int c){return c&255;}
    private static int grey(int c){return (red(c)*3+green(c)*6+blue(c))/10;}
    private static int range(int c){return Math.max(red(c),Math.max(green(c),blue(c)))-Math.min(red(c),Math.min(green(c),blue(c)));}
    private static int clamp(int x){return Math.min(255,Math.max(0,x));}
    private static int rgb(int r,int g,int b){return 0xff000000|clamp(r)<<16|clamp(g)<<8|clamp(b);}
    private static int blend(int a,int b,double t){
        return rgb((int)Math.round(red(a)*(1-t)+red(b)*t),(int)Math.round(green(a)*(1-t)+green(b)*t),(int)Math.round(blue(a)*(1-t)+blue(b)*t));
    }
    private static double linear(int v){
        double x=(v&255)/255d;
        return x<=.04045?x/12.92:Math.pow((x+.055)/1.055,2.4);
    }
    private static double luminance(int c){return .2126*linear(c>>16)+.7152*linear(c>>8)+.0722*linear(c);}
    static double contrast(int a,int b){
        double x=luminance(a),y=luminance(b);
        return (Math.max(x,y)+.05)/(Math.min(x,y)+.05);
    }
}
