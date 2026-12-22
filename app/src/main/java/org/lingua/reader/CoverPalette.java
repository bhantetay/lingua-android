package org.lingua.reader;

/** Derives a restrained pair of hues, then rebuilds their tones for the reading surface. */
final class CoverPalette {
    final int background,surface,text,translation,saved,learned,buttons,highlight,line,tint;
    private static final int BINS=24;
    private static final int NEUTRAL=360;

    // Store only the two hues. A new day or night palette needs no further image work.
    static int sample(int[] pixels){
        double[] weight=new double[BINS];
        int count=0;
        for(int c:pixels){
            if((c>>>24)<180)continue;
            count++;
            int r=c>>16&255,g=c>>8&255,b=c&255;
            int max=Math.max(r,Math.max(g,b)),min=Math.min(r,Math.min(g,b)),delta=max-min;
            if(delta<20||max<48||min>223||c==0xff22262d)continue;
            double h=max==r?(g-b)/(double)delta:max==g?2+(b-r)/(double)delta:4+(r-g)/(double)delta;
            int slot=(int)Math.round((6+h)*BINS/6)%BINS;
            double mass=Math.min(1,delta/105d);
            weight[slot]+=mass*.6;
            weight[(slot+1)%BINS]+=mass*.2;
            weight[(slot+BINS-1)%BINS]+=mass*.2;
        }
        int main=0,alt=-1;
        for(int i=1;i<BINS;i++)if(weight[i]>weight[main])main=i;
        if(weight[main]<=count*.008)return NEUTRAL*1000+NEUTRAL;
        for(int i=0;i<BINS;i++){
            int distance=Math.abs(i-main);
            if(Math.min(distance,BINS-distance)<4||weight[i]<weight[main]*.22)continue;
            if(alt<0||weight[i]>weight[alt])alt=i;
        }
        return main*15000+(alt<0?(main*15+35)%360:alt*15);
    }

    CoverPalette(int seed,boolean night){
        int hue=seed/1000,secondary=seed%1000;
        int ink=night?0xffffffff:0xff000000;
        background=tone(hue,night?.24:.32,night?.093:.957);
        surface=tone(hue,night?.20:.24,night?.132:.982);
        highlight=tone(hue,.35,night?.205:.866);
        tint=tone(hue,.24,night?.215:.895);
        line=tone(hue,.13,night?.246:.835);
        text=ensure(tone(hue,.14,night?.929:.141),ink,8);
        translation=ensure(tone(hue,.16,night?.747:.341),ink,4.6);
        buttons=ensure(tone(hue,.63,night?.79:.346),ink,4.6);
        saved=ensure(tone(secondary,.72,night?.743:.318),ink,4.6);
        learned=ensure(tone(hue,.38,night?.743:.337),ink,4.6);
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
    private int ensure(int c,int toward,double ratio){
        for(int i=0;i<24;i++){
            if(contrast(c,background)>=ratio&&contrast(c,surface)>=ratio&&contrast(c,highlight)>=ratio)return c;
            c=mix(c,toward);
        }
        return toward;
    }
    private static int mix(int a,int b){
        int c=0xff000000;
        for(int i=0;i<=16;i+=8)c|=((9*((a>>i)&255)+((b>>i)&255)+5)/10)<<i;
        return c;
    }
    private static int tone(int h,double s,double l){
        if(h==NEUTRAL){h=215;s*=.14;}
        double a=s*Math.min(l,1-l);
        int c=0xff000000;
        for(int i=0;i<3;i++){
            double k=(h/30d+i*8)%12;
            c|=(int)Math.round(255*(l-a*Math.max(-1,Math.min(1,Math.min(k-3,9-k)))))<<(16-8*i);
        }
        return c;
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
