package org.lingua.reader;

import android.graphics.*;
import androidx.core.graphics.PathParser;
import static java.lang.Math.*;
import static org.lingua.reader.ValleyLight.*;

/**
 * The Thai illustration in 1800 × 610 design coordinates. Expensive drawing is
 * confined to a worker. Only the bitmap layers outlive the drawing pass.
 */
final class ThaiPanorama {
    static final int W=1800,H=610, LAKE=371;
    final ValleyLight light;
    final Bitmap sky,clouds,land,lake,bank;
    final int width;
    private final int zen,mid,horizon,sun,far,ridge,forest,dark,water,deep,field,glint,green;
    private final double night,warm;
    private final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private Canvas c;
    private int seed;
    private final float scale;
    private double opacity=1;

    ThaiPanorama(ValleyLight l,int width){
        light=l;this.width=width;scale=(float)width/W;
        zen=l.zen;mid=l.mid;horizon=l.horizon;sun=l.sun;far=l.far;ridge=l.ridge;forest=l.forest;
        dark=l.dark;water=l.water;deep=l.deep;field=l.field;glint=l.glint;green=l.green;
        night=l.night;warm=l.warm;
        brush.setStrokeJoin(Paint.Join.ROUND);
        brush.setStrokeCap(Paint.Cap.ROUND);
        sky=start(W,LAKE+2);
        sky();
        clouds=start(W+220,290);
        clouds();
        land=start(W,LAKE+2);
        mountains();
        lake=start(W,H-LAKE);
        c.translate(0,-LAKE);
        lake();
        bank=start(W,H);
        foreground();
        c=null;
        brush.setShader(null);
        for(Bitmap image:new Bitmap[]{sky,clouds,land,lake,bank})image.prepareToDraw();
    }

    private Bitmap start(int w,int h){
        Bitmap b=Bitmap.createBitmap(round(w*scale),round(h*scale),Bitmap.Config.ARGB_8888);
        c=new Canvas(b);c.scale(scale,scale);return b;
    }
    private double rand(){seed=seed*1664525+1013904223;return (seed&0xffffffffL)/4294967296.0;}
    private double range(double lo,double hi){return lo+(hi-lo)*rand();}
    private double grow(int a,int b){return light.grow(a,b);}
    private void place(double x,double y,double sx,double sy){
        c.save();c.translate((float)x,(float)y);c.scale((float)sx,(float)sy);
    }
    private void place(double x,double y,double size){place(x,y,size,size);}
    private Paint pen(int color){
        brush.setShader(null);brush.setColor(color);
        if(opacity<1)brush.setAlpha((int)round(Color.alpha(color)*opacity));
        brush.setStyle(Paint.Style.FILL);return brush;
    }
    private Paint grad(double y,double bottom,int a,int b){
        pen(Color.WHITE).setShader(new LinearGradient(0,(float)y,0,(float)bottom,a,b,Shader.TileMode.CLAMP));return brush;
    }
    private void rect(double x,double y,double w,double h,int color){
        c.drawRect((float)x,(float)y,(float)(x+w),(float)(y+h),pen(color));
    }
    private void oval(double x,double y,double rx,double ry,int color){
        c.drawOval((float)(x-rx),(float)(y-ry),(float)(x+rx),(float)(y+ry),pen(color));
    }
    private void line(double x,double y,double u,double v,int color,double w){
        pen(color).setStrokeWidth((float)w);
        c.drawLine((float)x,(float)y,(float)u,(float)v,brush);
    }
    private static Path shape(double... xy){
        Path p=new Path();p.moveTo((float)xy[0],(float)xy[1]);
        for(int i=2;i<xy.length;i+=2)p.lineTo((float)xy[i],(float)xy[i+1]);
        p.close();return p;
    }
    private static Path path(String data){return PathParser.createPathFromPathData(data);}
    private void fill(String p,int color){fill(path(p),color);}
    private void fill(Path p,int color){c.drawPath(p,pen(color));}
    private void stroke(String p,int color,double width){stroke(path(p),color,width);}
    private void stroke(Path p,int color,double width){
        pen(color).setStyle(Paint.Style.STROKE);brush.setStrokeWidth((float)width);c.drawPath(p,brush);
    }
    private void glow(double x,double y,double rx,double ry,int color,double a){
        if(a<.002)return;
        place(x,y,rx,ry);
        pen(Color.WHITE).setShader(new RadialGradient(0,0,1,new int[]{alpha(color,a),alpha(color,a*.63),
            alpha(color,a*.2),alpha(color,0)},new float[]{0,.27f,.6f,1},Shader.TileMode.CLAMP));
        c.drawRect(-1,-1,1,1,brush);c.restore();
    }
    private void sky(){
        pen(Color.WHITE).setShader(new LinearGradient(0,0,0,342,new int[]{zen,mid,horizon,horizon},
            new float[]{0,.54f,.91f,1},Shader.TileMode.CLAMP));
        c.drawRect(0,0,W,LAKE+2,brush);
        double x=light.sx,y=light.sy;
        glow(x,y-29,660,414,sun,warm*.42+light.daylight*.14);
        if(night>0){
            glow(976,108,620,280,0xff60619d,.26*night);seed=525;
            for(int i=0;i<660;i++){
                double u=rand()*W,v=rand()*307,r=.25+pow(rand(),4)*1.6,q=rand()*2*PI;
                oval(u,v,r,r,alpha(0xffe3f5ff,night*(.42+.31*sin(q))));
                if(r>1.6)glow(u,v,r*5,r*5,0xffb3dbff,.23*night);
            }
            x=light.mx;y=light.my;opacity=night;
            glow(x,y,230,207,0xff95c8ff,.35);glow(x,y,83,83,0xffc0e8ff,.56);
            c.drawCircle((float)x,(float)y,40,grad(y-40,y+40,0xfffff9dd,0xffc2e2ef));
            for(int[] m:new int[][]{{5,13,14},{-20,-7,11},{13,-18,7},{-12,-17,8},{25,10,4},{19,22,5}})
                oval(x+m[0],y+m[1],m[2],m[2],0x1e7592ac);
            opacity=1;
        }
        if(light.daylight>0){
            x=light.sx;y=light.sy;opacity=light.daylight;
            glow(x,y,350,263,0xffffcc61,.32+warm*.17);glow(x,y,103,103,0xfffff4b2,.76);
            double r=39+60*warm;
            c.drawCircle((float)x,(float)y,(float)r,grad(y-r,y+r,0xffffffea,mix(sun,0xfffffcca,.5)));
            glow(x,y,210,114,sun,.31);opacity=1;
        }
    }
    private void clouds(){
        seed=329;
        for(double[] puff:new double[][]{{-20,104,417,79,.7},{97,118,516,47,.59},{239,139,474,25,.42},
                {1504,91,554,85,.69},{1324,128,440,49,.7},{1370,154,284,30,.7},{565,80,191,22,.5},
                {62,180,462,43,.64},{803,220,354,23,.65},{1226,233,468,43,.57},{772,144,173,14,.37},{1784,44,273,38,.54}}){
            double x=puff[0],y=puff[1],w=puff[2],h=puff[3],a=puff[4]*(1-night*.71);
            Path p=new Path();p.moveTo((float)x,(float)y);int n=(int)ceil(w/18);
            for(int i=0;i<=n;i++){
                double t=(double)i/n,r=range(7,24),e=sin(t*PI);
                double yy=y-h*pow(e,.68)*(.72+.25*cos(t*16)+.08*sin(t*40)+range(-.09,.09));
                p.quadTo((float)(x+w*t-r),(float)(yy-range(0,h*.23)*e),(float)(x+w*t),(float)yy);
            }
            int tint=light.cloudTint;
            pen(Color.WHITE).setShader(new LinearGradient(0,(float)(y-h),0,(float)(y+1),new int[]{
                alpha(mix(sun,tint,.33),a),alpha(tint,a*.93),alpha(mix(zen,tint,.49),a*.09)},
                new float[]{0,.5f,1},Shader.TileMode.CLAMP));
            c.drawPath(p,brush);
        }
        for(int i=0;i<98;i++){
            double x=rand()*2034,y=range(58,262),w=range(28,210),h=range(1,5);
            fill(shape(x,y,x+w*.57,y-h,x+w,y-h*.7,x+w*.74,y),alpha(mix(sun,light.cloudTint,rand()),range(.13,.38)*(1-night*.87)));
        }
    }
    private static final int[][] CONTOURS={
        {0,130,230,142,320,126,438,207,539,192,641,204,782,142,831,182,872,168,978,228,1010,204,1062,222,1138,278,1202,236,1250,256,1400,137,1480,123,1673,187,1800,102},
        {0,70,132,106,219,68,291,137,403,156,460,231,670,204,759,244,830,215,867,222,933,281,1060,297,1119,310,1308,184,1372,164,1508,196,1590,126,1655,107,1737,76,1800,112},
        {0,156,164,139,257,167,319,181,399,128,439,114,469,154,483,191,515,180,553,226,683,263,758,278,832,304,966,329,1127,345,1310,281,1416,229,1500,174,1550,87,1618,71,1655,129,1699,144,1746,208,1800,163},
        {0,154,85,180,142,169,251,213,337,232,435,247,504,260,637,280,741,317,903,345,1080,365,1172,336,1240,312,1287,280,1372,269,1410,265,1493,288,1570,231,1641,210,1800,199},
        {0,214,136,218,245,242,406,272,558,288,682,316,791,342,838,369,952,388,1180,377,1224,362,1293,358,1350,332,1450,324,1512,306,1601,303,1720,198,1800,164}
    };
    private void split(double[] heights,int a,int b,double y,double z,double amplitude){
        if(b-a<=3){
            for(int x=a;x<b;x++)heights[x]=y+(z-y)*(x-a)/(b-a);
            return;
        }
        int mid=(a+b)/2;
        double m=y+(z-y)*(mid-a)/(b-a)+range(-1,1)*amplitude;
        split(heights,a,mid,y,m,amplitude*.66);split(heights,mid,b,m,z,amplitude*.66);
    }
    private void mountains(){
        seed=823975;
        double[][] heights=new double[5][W+1];double[] rough={.81,.85,.88,.48,.47};
        for(int i=0;i<5;i++){
            int[] p=CONTOURS[i];
            for(int j=0;j<p.length-2;j+=2)
                split(heights[i],p[j],p[j+2],p[j+1],p[j+3],min(22,(p[j+2]-p[j])*.16)*rough[i]);
            heights[i][W]=p[p.length-1];
        }
        mountain(0,heights[0],mix(far,horizon,.45),mix(far,horizon,.77));mist(291,145,.15);
        mountain(1,heights[1],mix(far,horizon,.12),mix(far,horizon,.38));
        glow(light.lx,light.ly+38,395,185,sun,light.beam*(.15+warm*.24));
        mountain(2,heights[2],mix(ridge,far,.32),mix(far,horizon,.35));mist(299,121,.27-.15*night);
        temple();
        mountain(3,heights[3],mix(forest,ridge,.57),mix(ridge,far,.3));mist(351,68,.22-.16*night);
        mountain(4,heights[4],forest,mix(ridge,forest,.58));
        glow(light.lx,338,376,150,horizon,(.32+.19*warm)*(1-.85*night));
        village();
    }
    private void mountain(int i,double[] h,int a,int b){
        seed=893+i;
        Path p=new Path();p.moveTo(0,395);
        for(double x=0;x<W;x+=range(.7,1.5)*(3+i*.9)){
            double r=range(.22,.84)*(1.75+i*1.1),y=h[(int)x]+range(-.32,.45)*r;
            p.lineTo((float)x,(float)y);p.quadTo((float)(x+r*.5),(float)(y-r*1.7),(float)(x+r),(float)y);
            if(i>1)p.lineTo((float)(x+r),(float)(y-range(1,3+i*2)*grow(6,1600)));
        }
        p.lineTo(W,(float)h[W]);p.lineTo(W,395);p.close();
        c.drawPath(p,grad(new int[]{130,100,90,198,230}[i],381,a,b));
        if(i>2)return;
        c.save();c.clipPath(p);
        for(int j=0;j<64;j++){
            int x=(int)(rand()*W),dir=x<W*.56?-1:1;
            double n=range(10,96),dy=range(35,241),y=h[x]-3;
            Path facet=new Path();facet.moveTo(x,(float)y);
            for(int k=1;k<=8;k++)facet.lineTo((float)(x+dir*(k*n/8+range(-6,6))),(float)(y+k*dy/8));
            facet.lineTo((float)(x+dir*range(19,104)),(float)y-8);
            double v=rand();
            fill(facet,v>.46?alpha(0xffffefdc,(v-.46)*.124*(1-.53*night)):alpha(0xff0d1838,.061*(1-v)));
        }
        c.restore();
    }
    private void mist(int y,int h,double a){
        int mist=mix(horizon,0xffd3e3ff,.18);
        pen(Color.WHITE).setShader(new LinearGradient(0,y-h,0,y+h*.42f,
            new int[]{alpha(mist,0),alpha(mist,a),alpha(mist,0)},new float[]{0,.8f,1},Shader.TileMode.CLAMP));
        c.drawRect(0,y-h,W,y+h*.42f,brush);
    }
    private void temple(){
        opacity=.57+.43*grow(10,120);
        stupa(1385,278,115);pavilion(1324,284,.83);stupa(1354,275,51);
        double base=opacity;
        opacity=base*grow(250,740);pavilion(1436,286,.65);stupa(1466,281,76);
        opacity=base*grow(520,1570);stupa(1280,300,62);pavilion(1266,306,.5);stupa(1494,283,58);
        opacity=1;glow(1384,236,40,58,0xffffb350,.34*night+.1*warm);
        glow(1324,266,39,16,0xffffaf56,.47*night);
    }
    private int gold(){return mix(mix(0xffce8644,sun,.35),far,.16+night*.37);}
    private void stupa(int x,int y,double height){
        place(x,y,height/120);
        Path p=path("M-27 0v-6h5v-6h4v-5h3v-6h-5v-4Q-10-30-9-42L-6-48V-52H-9V-55H-5L-4-61H-7L-7-64Q-1-68 0-120Q1-68 7-64L7-61H4L5-55H9V-52H6V-48L9-42Q10-30 20-27V-23H15V-17H18V-12H22V-6H27V0Z");
        int base=mix(ridge,forest,.68),cap=gold();
        fill(p,base);c.save();c.clipPath(p);
        fill("M0-120Q-9-32 1 0H-29V-124Z",cap);
        for(int yy=-7;yy>-79;yy-=5)rect(-26,yy,52,1.6,alpha(cap,.85));
        c.restore();line(0,-80,0,-120,cap,1.4);
        for(int i=0;i<3;i++)oval(0,-98-i*6,4-i,.85,cap);
        oval(0,-120,1.6,1.6,cap);c.restore();
    }
    private void pavilion(int x,int y,double s){
        place(x,y,s);
        int base=mix(ridge,forest,.68),cap=mix(gold(),sun,.36);
        rect(-41,-21,80,21,base);
        for(int i=0;i<2;i++){
            fill("M-52-31Q-46-20-32-33L-8-60L19-60L45-29Q49-25 54-32L49-19L-49-19Z",base);
            stroke("M-52-31Q-46-20-31-34L-8-60L19-60L45-29Q49-25 54-32M-8-60Q6-24 21-25L22-35",cap,2.1);
            stroke("M-8-60L-11-70M19-60L21-67",base,2);
            for(int j=0;j<7;j++)rect(-36+j*11,-16,3.25,14,alpha(cap,.6));
            c.translate(3,-21);c.scale(.64f,.64f);
        }
        c.restore();
    }
    private void village(){
        seed=482;double stage=grow(930,2500);
        for(int i=0;i<24;i++){
            double x=range(1245,1717),y=range(343,369),s=range(.26,.66),u=.85*i/24;
            opacity=rise(u,u+.15,stage);
            int roof=mix(ridge,field,.18+rand()*.38);
            if(opacity==0)break;
            place(x,y,s);rect(-23,-23,50,25,mix(ridge,glint,.31));
            fill("M-35-23L-14-41H19L34-23Z",roof);fill("M-29-23L-14-41L-4-23Z",forest);
            rect(-10,-16,6,13,forest);rect(11,-16,9,9,forest);
            rect(10,-15,7,8,alpha(0xffffcf7a,.96*night+.36*warm));c.restore();
            glow(x+9,y-6,14,10,0xffffb455,night*.6);
        }
        opacity=1;
    }
    private void lake(){
        // Mirror the sky, clouds and ridgelines together under the lake glaze.
        Canvas target=c;
        Bitmap reflection=start(W,LAKE);
        bitmap(sky,0,0,W,LAKE+2);bitmap(clouds,-110,0,W+220,290);bitmap(land,0,0,W,LAKE+2);
        c=target;place(0,LAKE,1,-.76);
        bitmap(reflection,0,-LAKE,W,LAKE);c.restore();reflection.recycle();
        pen(Color.WHITE).setShader(new LinearGradient(0,LAKE,0,H,
            new int[]{alpha(water,.38),alpha(water,.62),alpha(deep,.95)},new float[]{0,.34f,1},Shader.TileMode.CLAMP));
        c.drawRect(0,LAKE,W,H,brush);
        glow(light.lx,LAKE+63,450,270,light.beamColor,light.beam*(.2+.19*warm));seed=348;
        int haze=mix(far,horizon,.46);
        for(int i=0;i<430;i++){
            double t=rand(),x=rand()*W,y=LAKE+t*(H-LAKE);
            oval(x,y,range(1,24)*(t+.44),range(.15,.7)+t*.15,alpha(rand()>.47?deep:haze,range(.035,.2)));
        }
        for(int k=0;k<3;k++){
            int dx=k*82,dy=10*k,shore=mix(forest,water,.38-.11*k);
            fill(shape(1800,367+dy,1238+dx,371+dy,1198+dx,374+dy,1340+dx,377+dy,1420+dx,383+dy,1800,391+dy),shore);
            for(int i=0;i<37;i++){
                double x=range(1278+dx,W),h=range(1,13+18*k)*(x-1258-dx)/500;
                oval(x,370+dy-h*.33,h+4,h,shore);
            }
        }
        seed=719;
        double lights=grow(1420,3000)*night;
        if(lights>0)for(int i=0;i<43;i++){
            double x=range(1264,1740),h=range(0,46);
            rect(x,371+range(-1,5),2.8,1.6,alpha(0xffffe2a6,lights));oval(x,382,1,h,alpha(0xfffcc184,lights*.21));
        }
    }
    private void bitmap(Bitmap b,float x,float y,float w,float h){
        c.drawBitmap(b,null,new RectF(x,y,x+w,y+h),pen(Color.WHITE));
    }
    private void foreground(){
        Canvas target=c;Bitmap front=start(W,H);
        woods();terraces();nearBank();huts();lotus();framing();
        c=target;
        for(int y=444;y<561;y+=4){
            c.save();c.clipRect(0,y,884,y+4);
            c.translate((float)(sin(y*.73)*4),835);c.scale(1,-.79f);
            opacity=.34*rise(561,464,y);bitmap(front,0,0,W,H);c.restore();
        }
        opacity=1;bitmap(front,0,0,W,H);front.recycle();
    }
    private void woods(){
        seed=314;
        for(int k=0;k<2;k++){
            for(int i=0;i<32;i++){
                double x=k==0?range(0,673):range(1484,1820),y=k==0?352-.151*(670-x):398-.24*(x-1484);
                double s=range(.12,.64)*(.22+.65*grow(4,50+i*5)+.26*grow(920,3000));
                tree(x,y,s,mix(forest,ridge,range(.08,.56)),i,green);
            }
        }
        for(int i=0;i<21;i++)palm(range(1480,1812),398,.15+rand()*.32*grow(22,340+i*21),mix(forest,ridge,.17),i);
        for(int i=0;i<12;i++)palm(range(36,520),316,.28+rand()*.38*grow(40,90+i*88),mix(forest,ridge,.42),i);
    }
    private void tree(double x,double y,double s,int color,int k,int hi){
        int saved=seed;seed=3432+38*(k%6);
        place(x,y,s);fill("M-4 0L-2-23-20-54 0-32 15-55 4-25 4 0Z",color);
        for(int i=0;i<30;i++){
            double a=rand()*2*PI,r=range(2,33),u=r*cos(a),v=-59+r*sin(a)*.74,l=range(9,19);
            oval(u,v,l,l,color);
            for(int j=0;j<4;j++){
                double b=rand()*2*PI,z=range(1,4);
                oval(u+cos(b)*l,v+sin(b)*l,z,z,j==0&&v< -60?mix(color,hi,.18):color);
            }
        }
        c.restore();seed=saved;
    }
    private void palm(double x,double y,double s,int color,int k){
        int saved=seed;seed=789+(k%6)*38;
        place(x,y,s);
        fill("M-5 1Q-14-48 2-101L6-101Q-7-41 5 1Z",color);
        if(s>1){
            stroke("M4 0Q-7-40 5-94",green,.67);
            for(int i=0;i<22;i++){double t=i*.04,u=-4-17*t+21*t*t;line(u,-4*i,u+3,-4*i+1,alpha(green,.46),.6);}
        }
        for(int j=0;j<13;j++){
            double a=j*2.4,dx=cos(a)*range(23,57),dy=sin(a)*range(14,28)+10,up=range(11,23),bow=range(-9,9);
            Path p=new Path(),vein=new Path();vein.moveTo(4,-99);
            for(int i=1;i<=42;i++){
                double t=i/42.0,v=t-.035;
                float u=(float)(4+dx*t+bow*4*t*(1-t)),z=(float)(-99+dy*t-up*4*t*(1-t));
                float px=(float)(4+dx*v+bow*4*v*(1-v)),py=(float)(-99+dy*v-up*4*v*(1-v));
                vein.lineTo(u,z);
                float l=(float)(pow(sin(t*PI),.55)*range(6,15)),m=dx>0?l:-l;
                p.moveTo(px,py);p.quadTo(u+m*.72f,z+l*.31f,u+m*(float)range(.25,.73),z+l);
                p.quadTo(u+m*.56f,z+l*.43f,u,z);
                if(i%2==1){p.moveTo(px,py);p.lineTo(u+m*.42f,z-l*.47f);p.lineTo(u,z);}
            }
            fill(p,color);stroke(vein,rand()>.64&&s>1?mix(color,green,.59):color,.68);
        }
        oval(4,-98,5,5,color);c.restore();seed=saved;
    }
    private void banana(double x,double y,double s,int color,int k,int hi){
        int saved=seed;seed=37+831*k;
        place(x,y,s);
        for(int i=0;i<10;i++){
            double theta=(i-4.5)*.28+range(-.1,.1),len=range(61,126),middle=range(.18,.39);
            Path p=new Path(),vein=new Path(),half=new Path();vein.moveTo(0,0);
            for(int j=0;j<=68;j++){
                double a=j<=34?j/34.0:(68-j)/34.0,t=middle+(1-middle)*a;
                double width=(j<=34?1:-1)*pow(sin(a*PI),.59)*len*.093*(rand()<.087?.27:1);
                float u=(float)(len*sin(theta)*t),v=(float)(-len*cos(theta)*t+t*t*t*17);
                float bx=u+(float)(cos(theta)*width),by=v+(float)(sin(theta)*width);
                if(j==0){p.moveTo(u,v);half.moveTo(u,v);}
                if(j<=34)vein.lineTo(u,v);
                p.lineTo(bx,by);half.lineTo(j<=34?bx:u,j<=34?by:v);
            }
            fill(p,mix(color,hi,.14*(i%4)));fill(half,alpha(hi,.23));stroke(vein,hi,.58);
        }
        c.restore();seed=saved;
    }
    private void terraces(){
        String[] curves={
            "M-4 267C240 257 339 303 520 308S639 341 837 357Q902 363 838 367L-4 386Z",
            "M-4 293C304 297 387 333 596 332S592 367 884 375Q970 380 861 385L-4 410Z",
            "M-4 310C175 312 453 354 594 350S615 376 792 390Q904 398 791 403L-4 419Z",
            "M-4 334C247 317 585 382 680 386S727 400 808 413Q830 417 760 421L-4 433Z",
            "M-4 382Q413 359 738 424Q786 430 624 439L-4 455Z"
        };
        double[] sunlit={.58,.93,.62,1,.63};seed=110;
        for(int i=0;i<curves.length;i++){
            int col=mix(forest,field,(.19+.79*grow(1,156))*sunlit[i]*(1-night*.59));
            Path p=path(curves[i]);c.save();c.translate(0,9);fill(p,mix(forest,dark,.28));c.restore();
            fill(p,col);stroke(p,mix(col,glint,.22),1.6);
            c.save();c.clipPath(p);
            for(int j=0;j<73;j++){
                double x=range(373,884),y=range(299+23*i,357+17*i);
                line(x,y,x+range(5,43),y+range(0,5),alpha(j%2==1?dark:sun,.131),.9);
            }
            c.restore();
        }
        tree(714,380,.35+grow(0,146)*.33,green,1,field);tree(691,382,.28+grow(10,115)*.2,forest,3,green);
        palm(628,359,.53+grow(25,258)*.26,forest,2);tree(661,380,.37,forest,4,green);
        if(light.words>610){
            opacity=grow(610,855);place(810,375,.31);
            rect(-26,-25,49,23,forest);fill("M-35-21L-6-44H10L40-21Z",mix(field,far,.58));
            rect(-11,-16,9,15,dark);rect(10,-14,8,9,alpha(0xffffbe68,night+.2*warm));c.restore();opacity=1;
        }
    }

    private void lamp(double x,double y,double r){
        double p=clamp(night+warm*.45);
        glow(x,y,r*3.5,r*3.5,0xffff7a23,p*.33);glow(x,y,r*1.2,r*1.2,0xffffaf48,p*.71);
        oval(x,y,r*.21,r*.29,alpha(0xfffff49e,p));
    }
    private void homestead(){
        int wood=mix(0xff904532,dark,.22+.61*night),old=mix(wood,dark,.45),shade=mix(wood,dark,.73),
            tile=mix(0xffb04f31,dark,.26+.55*night),edge=mix(glint,wood,.23+.47*night),
            post=mix(0xfff4a959,wood,.29+night*.56),lit=mix(0xff190f22,0xffffae50,.05+night+.58*warm);
        for(int x=-132;x<99;x+=25){
            rect(x,-70,7,71,shade);rect(x+6,-70,1.5,69,wood);line(x+4,-18,x+27,-60,shade,3);
        }
        rect(-134,-68,240,10,shade);rect(-133,-115,93,52,old);rect(-47,-117,113,55,wood);
        for(int i=-129;i<=59;i+=7){rect(i,-113,1.3,45,alpha(dark,.51));rect(i+2,-110,1,45,alpha(post,.38));}
        for(int[] window:new int[][]{{-116,-99,17,23},{-81,-99,17,23},{-28,-101,21,26},{14,-103,26,40}}){
            int x=window[0],y=window[1],w=window[2],h=window[3];
            rect(x-2,y-2,w+4,h+5,shade);rect(x,y,w,h,lit);rect(x+w*.46,y,2,h,shade);
            rect(x,y+h*.31,w,1.7,old);rect(x-4,y+h,w+7,2,edge);
            glow(x+w/2.,y+h/2.,1.8*w,h,0xffff9236,clamp(warm*.49+night)*.58);
        }
        fill("M-157-112Q-124-123-94-177L16-177 71-111Z",mix(tile,dark,.37));
        for(int j=0;j<23;j++)stroke("M"+(-93+j*5)+"-176q-25 47-59 63",alpha(edge,.19),1.2);
        for(int y=0;y<7;y++)line(-91-y*7,-174+y*9,20,-174+y*9,alpha(shade,.52),1.6);
        stroke("M-104-190Q-102-177-92-176L14-176",edge,4);
        stroke("M-164-122Q-164-110-149-110H-44",post,3.2);
        fill("M-50-110Q-18-132 10-179Q45-126 79-110Z",shade);
        fill("M-38-113Q-4-147 10-170Q28-136 65-113Z",old);
        for(int y=0;y<6;y++)line(8-y*6,-159+y*7,13+y*6,-159+y*7,alpha(post,.42),1.7);
        rect(-1,-140,22,22,shade);
        for(int i=0;i<5;i++)rect(0,-137+4*i,19,1,alpha(edge,.85));
        for(int sign=-1;sign<=1;sign+=2){
            place(10,0,sign,1);
            String roof="M-10-197Q-7-185 8-167Q46-120 66-116Q78-114 75-130";
            fill(roof+"Q86-102 59-107Q36-111 0-166Z",tile);
            stroke(roof,glint,2.9);stroke("M0-167Q51-90 78-109",edge,3);stroke("M-8-202Q-9-187 11-165",edge,3);c.restore();
        }
        rect(-63,-112,142,6,shade);rect(-59,-111,139,2,edge);
        for(int x=66;x<=134;x+=34){rect(x,-96,5,96,shade);rect(x+4,-90,1,81,edge);}
        fill("M48-111L110-111Q131-95 158-93L59-93Z",tile);
        stroke("M48-111L110-111Q131-95 158-93L59-93",edge,2.6);
        rect(61,-93,87,4,shade);rect(-147,-63,294,8,old);rect(-146,-64,294,2,post);
        for(int a:new int[]{-147,45}){
            int b=a<0?14:145;line(a,-82,b,-82,shade,4);line(a,-83,b,-83,edge,1.65);
            for(int i=a;i<=b;i+=7)rect(i,-82,2.4,18,shade);
        }
        for(int x:new int[]{-132,-46,55}){rect(x,-110,5,50,shade);rect(x+5,-109,1.5,47,edge);}
        for(int x:new int[]{76,124})lamp(x,-81,9);
        fill("M14-63H45L96 0H55Z",wood);
        for(int i=0;i<11;i++){
            double x=14+i*3.7,y=-61+i*5.6;rect(x,y,35+i*.74,4,shade);rect(x,y,35+i*.74,1.2,edge);
        }
        for(int x:new int[]{13,46}){line(x,-84,x+45,-21,old,4);line(x,-85,x+45,-22,edge,1.55);rect(x+43,-22,4,22,shade);}
    }
    private void pier(){
        double amount=grow(228,421);
        if(amount==0)return;
        double end=594+amount*241,drop=53+amount*13;
        int wood=mix(field,dark,.59),cap=mix(glint,forest,.23+night*.37);
        opacity=rise(0,.32,amount);
        for(int x=602;x<end;x+=67){
            double y=431+(x-594)*.2;rect(x,y-7,6,35,dark);rect(x+1,y+17,3,26,alpha(dark,.6));
        }
        Path outline=shape(490,421,564,421,end,427+drop,end-115,427+drop);
        place(0,7,1);fill(outline,dark);c.restore();
        fill(outline,wood);c.save();c.clipPath(outline);
        for(int i=0;i<20;i++){double y=422+i*4.2;line(454,y,911,y,dark,1.4);line(460,y+1,904,y+1,cap,.6);}
        c.restore();
        rect(end-115,427+drop,115,6,dark);
        for(int i=0;i<2;i++){
            double x=end-115+i*109,y=410+drop;
            rect(x,y,6,50,dark);rect(x,y,4,3,cap);
            if(i==1&&amount>.85){
                opacity=rise(.85,1,amount);
                rect(x,y-25,4,32,dark);rect(x-4,y-24,12,13,cap);rect(x-3,y-23,10,12,alpha(0xffffda70,night+warm*.63));
                fill(shape(x-7,y-24,x+2,y-30,x+12,y-24),dark);lamp(x+2,y-18,17);
            }
        }
        opacity=1;
    }
    private void nearBank(){
        seed=461;double a=grow(22,205);
        Path bank=path("M0 380Q225 342 517 400L661 436 614 449Q518 448 408 485L274 529 0 561Z");
        place(0,10,1);fill(bank,dark);c.restore();c.drawPath(bank,grad(380,500,green,forest));
        fill("M0 443Q348 428 438 415Q466 412 521 425L516 431Q459 423 410 430Q336 447 0 474Z",
            alpha(mix(field,dark,.29),grow(202,368)));
        for(int i=0;i<28;i++){double x=range(0,280);tree(x,426-x/7,range(.26,.97),mix(forest,dark,.31),i,green);}
        for(double[] p:new double[][]{{276,385,1.61,2},{233,360,1.32,1},{575,412,.84,4},{614,431,.67,5}})
            tree(p[0],p[1],p[2]*(.21+.79*a),mix(forest,dark,.42),(int)p[3],green);
        place(282,390,-1,1);palm(0,0,.65+1.67*a,mix(dark,forest,.38),4);c.restore();
        opacity=grow(78,202);
        if(opacity>0){
            oval(431,411,177,18,alpha(dark,.46));place(418,427,1.02);homestead();c.restore();
        }
        opacity=1;pier();seed=825;
        for(int i=0;i<40;i++){
            double x=range(5,633),y=454+abs(x-570)*.04+range(-15,0);
            if(x<=340||x>=616)tree(x,y,range(.11,.39),mix(forest,dark,range(.13,.72)),i,green);
        }
        banana(305,436,.51+.21*a,mix(dark,forest,.17),3,green);
        if(a>.1)banana(636,425,.43*a,dark,0,green);
        for(int i=0;i<41;i++){
            double x=range(60,380);oval(x,565-x*.2+range(-15,16),range(4,28),range(1,6),mix(forest,dark,.55));
        }
    }

    private void huts(){
        double v=grow(1215,2460);
        for(int r=0;r<3;r++){
            double q=rise(r*.275,r*.275+.45,v);
            if(q<=0)break;
            opacity=q;place(1624-r*92,428+r*6,q);
            for(int j=-32;j<=33;j+=16)rect(j,-21,3,24,dark);
            rect(-44,-20,88,5,forest);rect(-23,-45,54,24,mix(field,forest,.31));
            for(int j=-18;j<28;j+=17){
                rect(j,-37,9,13,dark);rect(j,-37,9,13,alpha(0xffffb656,night+.28*warm));lamp(j+4,-29,10);
            }
            fill("M-49-37Q-12-47 0-70Q12-47 49-37Z",mix(dark,ridge,.5));
            stroke("M-49-37Q-12-47 0-70Q12-47 49-37",mix(far,field,.66),2);
            rect(-45,-41,4,34,dark);rect(42,-41,4,34,dark);
            line(-57,-15,88,-15,dark,3);oval(0,4,53,3,alpha(forest,.28));c.restore();
        }
        opacity=1;
    }
    private void lotus(){
        double v=grow(1950,3000);
        if(v<.001)return;
        seed=801;
        for(int i=0;i<51;i++){
            double x=i%3==0?range(340,623):range(1260,1570),y=range(566,619),w=range(16,54),s=rise(.7*i/51,.7*i/51+.29,v);
            int pad=mix(forest,green,rand());boolean bloom=rand()>.85;
            if(s<=0)continue;
            place(x,y,s);oval(0,5,w+6,w*.225,alpha(dark,.44));oval(0,0,w,w*.21,pad);
            fill(shape(w*.44,-w*.2,1,0,w*.65,-w*.2),dark);
            if(bloom){
                double stem=w*.7;line(0,0,5,-stem,pad,2);int petals=mix(0xffdc6870,dark,.21+.58*night);
                place(5,-stem,w/28);
                for(int j=-3;j<=3;j++){
                    c.save();c.rotate(j*23);fill("M0 1Q-8-6 0-18Q9-5 0 1Z",mix(petals,sun,.19+.08*(3-abs(j))));c.restore();
                }
                oval(0,-3,4.5,2.5,glint);c.restore();
            }
            c.restore();
        }
    }
    private void framing(){
        seed=229;
        int base=mix(dark,0xff020c16,.35),lit=mix(green,dark,.56);
        double growth=grow(5,250);
        Path grass=new Path();
        for(int k=0;k<2;k++){
            place(k*W,0,k==1?-1:1,1);
            fill(k==1?"M0 418Q139 448 173 481L93 517Q214 554 383 584L437 610H0Z":"M0 444Q160 468 196 523T474 610H0Z",base);
            for(int j=0;j<22;j++){
                double x=range(0,220);tree(x,475+x*.57,range(.18,.78),mix(base,forest,rand()*.64),j,lit);
            }
            for(int j=0;j<4;j++){double x=range(0,208);banana(x,482+x*.5,range(.36,1.25)*(.46+.54*growth),base,j,green);}
            for(int j=0;j<4;j++){double x=range(0,395);banana(x,561+x*.21,range(.61,1.7)*(.61+.39*growth),base,j,lit);}
            grass.rewind();
            for(int j=0;j<113;j++){
                float x=(float)range(2,524),h=(float)((1-x/664)*range(45,145)),dx=(float)range(-36,66);
                grass.moveTo(x,627);grass.quadTo(x+dx*.12f,627-h*.86f,x+dx,627-h);grass.quadTo(x+dx*.35f,627-h*.86f,x+7,627);
            }
            fill(grass,base);
            if(k==0){
                palm(101,467,1.57+growth*2,base,5);palm(24,485,1.06+growth*1.24,dark,3);
                banana(124,487,1.46,base,0,lit);
            }else palm(46,460,1.04+1.54*growth,base,1);
            c.restore();
        }
    }
}
