package org.lingua.reader;

import android.graphics.*;
import androidx.core.graphics.PathParser;
import java.util.Random;
import static java.lang.Math.*;
import static org.lingua.reader.StudySession.Style;

/** The approved 100-unit square. Paths, gradients and flight plans are reused across frames. */
final class TimerArt {
    private static final int[] LIGHT={0xffa4c4ef,0xffa4c4ef,0xffffdb8c,0xffc2bcff,0xffb1d2f0,0xffefbf88,0xffbad6f6};
    static int color(Style style){return LIGHT[style.ordinal()];}
    static int count(float p){return (int)ceil(max(0,p*12-1e-6));}
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final RectF box=new RectF();
    private final Path path=new Path();
    private static final Path STAR=shape("M0 -1 Q.25 -.25 1 0 Q.25 .25 0 1 Q-.25 .25 -1 0 Q-.25 -.25 0 -1Z");
    private static final Path LONG=shape("M0 -1.7 Q.12 -.25 .96 0 Q.13 .18 0 1.4 Q-.13 .18 -.85 0 Q-.16 -.25 0 -1.7Z");
    private static Path shape(String s){return PathParser.createPathFromPathData(s);}
    private static Shader glow(int[] colors,float... stops){
        return new RadialGradient(0,0,1,colors,stops,Shader.TileMode.CLAMP);
    }
    private static final Shader HORIZON=glow(new int[]{0x75a4c4ef,0x26a4c4ef,0x00a4c4ef},0,.55f,1);
    private static final Shader DUST=glow(new int[]{0xa6dddbff,0x6bc2bcff,0x007c75dd},0,.22f,1);
    private static final Shader CORE=glow(new int[]{0xf0fff7ef,0xb8e4dcff,0x4dc2bcff,0x1a8677e6,0x005261b3},0,.12f,.35f,.7f,1);
    private static final Shader SKY=glow(new int[]{0xd1eff5ff,0x85b1d2f0,0x29819fd2,0x006a91ce},0,.13f,.34f,1);
    private static final Shader BURST=glow(new int[]{0xd9f4f8ff,0x6bb1d2f0,0x1caacdfd,0x008aa8de},0,.18f,.5f,1);
    private static final Shader FIRE=glow(new int[]{0x38ffbf68,0x1bf5a447,0x00ef9547},0,.36f,1);
    private static final Shader EMBER=glow(new int[]{0xd4ffce84,0x63f0a75d,0x00f0a75d},0,.4f,1);
    private static final Shader SMOKE=glow(new int[]{0x70dfcbb5,0x40b5a89c,0x00a49a90},0,.45f,1);
    private static final Shader MOON=glow(new int[]{0x33bad6f6,0x21bad6f6,0x00bad6f6},0,.64f,1);
    private static final Shader SILVER=glow(new int[]{0xa8bad6f6,0x4fbad6f6,0x00bad6f6},.45f,.72f,1);
    private static final Shader LIFT=glow(new int[]{0x61bad6f6,0x29bad6f6,0x00bad6f6},.45f,.72f,1);
    private static float unit(double x){return (float)max(0,min(1,x));}
    private static float ease(double x){float v=unit(x);return v*v*(3-2*v);}
    private static float lerp(float a,float b,float t){return a+(b-a)*t;}
    private static float keys(float t,float[] times,float[] values){
        for(int i=1;i<times.length;i++)if(t<=times[i])
            return lerp(values[i-1],values[i],ease((t-times[i-1])/(times[i]-times[i-1])));
        return values[values.length-1];
    }
    private void ink(int color,float a,float width){
        paint.setStyle(width==0?Paint.Style.FILL:Paint.Style.STROKE);
        paint.setStrokeWidth(width);paint.setColor(color);paint.setAlpha(round(255*unit(a)));
    }
    private void dot(Canvas c,float x,float y,float r,int color,float a){
        if(a<=0)return;
        ink(color,a,0);c.drawCircle(x,y,r,paint);
    }
    private void haze(Canvas c,Shader shader,float x,float y,float rx,float ry,float a){
        if(a<=0)return;
        c.save();c.translate(x,y);c.scale(rx,ry);
        ink(Color.WHITE,a,0);paint.setShader(shader);c.drawCircle(0,0,1,paint);paint.setShader(null);c.restore();
    }
    private void line(Canvas c,float x,float y,float xx,float yy,float width,int color,float a){
        ink(color,a,width);c.drawLine(x,y,xx,yy,paint);
    }
    private void star(Canvas c,float x,float y,float r,int col,float a){
        c.save();c.translate(x,y);c.scale(r,r);ink(col,a,0);c.drawPath(STAR,paint);c.restore();
    }
    private void rect(Canvas c,float x,float y,float w,float h,int col){
        if(h<=0)return;
        ink(col,1,0);c.drawRect(x,y,x+w,y+h,paint);
    }
    private void fill(Canvas c,Path p,int color,float a){ink(color,a,0);c.drawPath(p,paint);}
    private void ring(Canvas c,float x,float y,float r,float w,int color,float a){
        ink(color,a,w);c.drawCircle(x,y,r,paint);
    }
    // Signed duration distinguishes a running countdown (+) from a stopwatch (-).
    // t is seconds since the single completion event, negative outside an ending.
    void draw(Canvas c,Style style,float p,long clock,float t,boolean cameo,long duration){
        paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeJoin(Paint.Join.ROUND);
        // The last drifting insect and live flame do not have fixed poses
        // when time runs out. Dissolve them into the first movement of the finale.
        boolean bridge=t>=0&&t<.18f&&(style==Style.FIREFLIES||style==Style.CANDLE);
        if(bridge){
            int alpha=round(255*ease(t/.18));
            c.saveLayerAlpha(-5,-5,105,105,255-alpha);
            scene(c,style,.0001f,clock,-1,cameo,0);
            c.restore();
            c.saveLayerAlpha(-5,-5,105,105,alpha);
        }
        scene(c,style,p,clock,t,cameo,duration);
        if(bridge)c.restore();
    }
    private void scene(Canvas c,Style style,float p,long clock,float t,boolean cameo,long duration){
        switch(style){
            case FIREFLIES:flies(c,p,clock,t,duration);break;
            case GALAXY:galaxy(c,p,t);break;
            case STARLIGHT:stars(c,p,clock,t,duration);break;
            case CANDLE:candle(c,p,clock,t);break;
            case MOON:moon(c,p,t,cameo);break;
            default:
                line(c,15,50,85,50,4,0xff485360,1);
                if(p>0)line(c,15,50,15+70*p,50,4,color(Style.LINE),unit(p*100));
                for(int i=0;i<5;i++)line(c,15+i*17.5f,63,15+i*17.5f,67,1.25f,color(Style.LINE),.65f);
                if(t>=0)breath(c,t);
        }
    }
    private static final float[] BT={0,.36f,.58f,1},BA={0,.95f,.73f,0},BX={.08f,1,.89f,.28f};
    private void breath(Canvas c,float t){
        float u=t/3.2f,k=ease(u/.36f),z=ease((u-.36f)/.64f);
        haze(c,HORIZON,50,50,43*(.15f+.85f*k+.2f*z),19*(.3f+.55f*k+.85f*z),.76f*k*(1-z));
        float a=keys(u,BT,BA),s=keys(u,BT,BX);
        c.save();c.scale(s,1,50,50);
        line(c,15,50,85,50,4,0xffa4c4ef,.95f*a);line(c,22,50,78,50,1.4f,0xffeaf6ff,.83f*a);c.restore();
    }
    private static final float[] RADII={35,33,39,32,35,30,37,33,39,31,35,29},
        ANGLES={0,.06f,-.08f,.12f,-.065f,.08f,-.14f,.11f,-.04f,.13f,-.11f,.02f},
        SIZES={4.8f,2.35f,3.5f,2.8f,4,2.2f,4.5f,2.7f,3.7f,2.5f,4.2f,2.4f},
        TW={0,.29f,.47f,.64f,.82f,1},TA={.72f,.48f,1,.78f,.56f,.72f},TS={.94f,.89f,1.18f,.98f,.92f,.94f},
        FT={0,.25f,.43f,.61f,1},FA={0,.85f,.54f,.95f,0},FS={.25f,1.08f,.76f,1.12f,.5f};
    private static final int[] STARS={0xffedf3ff,0xffbfdcff,0xfff8eee5,0xffc6d4ff},
        FIELD={49,48,29,29,69,34,40,66,62,69,15,47,84,52,50,17,53,84,22,75,77,19,11,23,87,76,17,91,83,12,34,13,67,13,34,89,68,92,10,64,90,35,59,29,38,43,63,50};
    private float segment(float p,int index,long duration){
        if(duration==0)return 1;
        return ease((p-index/12.)*abs(duration)/min(500.,abs(duration)/12.));
    }
    private void stars(Canvas c,float p,long clock,float t,long duration){
        if(t>=0){
            float marks=1-ease(t/.22)+ease((t-2.8)/.4);
            if(marks>0)for(int i=0;i<12;i++){
                double angle=i*PI/6+ANGLES[i];
                dot(c,50+RADII[i]*(float)sin(angle),50-RADII[i]*(float)cos(angle),.86f,0xff40536e,.6f*marks);
            }
            for(int i=0;i<FIELD.length/2;i++){
                int x=FIELD[2*i],y=FIELD[2*i+1];
                float u=(float)((t-.28-hypot(x-50,y-50)/70-(i%4)*.065)/(1.05+(i%5)*.11));
                if(u<=0||u>=1)continue;
                float r=(i==0?5.7f:i%5==0?3.8f:1.15f+(i*7%13)/7f)*keys(u,FT,FS),a=keys(u,FT,FA);
                haze(c,BURST,x,y,r*2.5f,r*2.5f,.9f*a);star(c,x,y,r,0xffeaf3ff,.85f*a);dot(c,x,y,r*.23f,0xfffff9ec,.95f*a);
            }
            return;
        }
        for(int i=0;i<12;i++){
            double angle=i*PI/6+ANGLES[i];
            float x=50+RADII[i]*(float)sin(angle),y=50-RADII[i]*(float)cos(angle);
            dot(c,x,y,.86f,0xff40536e,.6f);
            if(i>=count(p))continue;
            int period=2800+(i*17%21)*200;
            float u=(clock+i*810)%period/(float)period;
            float r=SIZES[i]*(clock<0?1:keys(u,TW,TS)),a=clock<0?1:keys(u,TW,TA);
            if(clock>=0){
                float glow=segment(p,i,duration);
                a*=glow;r*=.7f+.3f*glow;
            }
            haze(c,SKY,x,y,r*2.4f,r*2.4f,.78f*a);
            c.save();c.translate(x,y);c.scale(r,r);fill(c,LONG,STARS[i%4],a*.64f);c.restore();
            dot(c,x,y,r*.29f,0xfffaf8f1,.93f*a);
        }
    }
    private static final int[] TINT={0xffe5e5ff,0xffaabcf8,0xffd8bcff,0xfffff5dd};
    private static double rng(int n){double z=sin(n*127.1+311.7)*43758.5453;return z-floor(z);}
    // Generate the two irregular belts once, including the approved fixed star distribution.
    private static final class Grain {
        final float x,y,r,a,u;
        final int kind,tint;
        Grain(int j,int kind,int i,double u,double width,int seed,double r,double a){
            this.u=(float)u;this.r=(float)r;this.a=(float)a;this.kind=kind;
            double radius=3+39*u,theta=5.1*u+j*PI-.93,spread=(rng(seed)-.5)*width;
            x=(float)(50+radius*cos(theta)+spread*cos(theta+.95));
            y=(float)(50+.78*(radius*sin(theta)+spread*sin(theta+.95)));
            tint=TINT[(i+j)%4];
        }
    }
    private static final Grain[] BELT=new Grain[2*(27+40+38+56)];
    static {
        int k=0;
        for(int j=0;j<2;j++){
            for(int i=0;i<27;i++){
                double u=(i+.7)/27;
                BELT[k++]=new Grain(j,0,i,u,4+8*u,i*11+j*99,.32+.38*rng(i*13+j),.46);
            }
            for(int i=0;i<40;i++){
                double u=(i+.3)/40;
                BELT[k++]=new Grain(j,1,i,u,7+13*u,i*17+j*101,1.5+3.8*rng(i*19+j),.20+.14*rng(i*23+j));
            }
            for(int i=0;i<38;i++){
                double u=rng(i*29+j*411);
                BELT[k++]=new Grain(j,2,i,u,13+20*u,i*31+j*113,.22+.36*rng(i*37+j),.11+.20*rng(i*41+j));
            }
            for(int i=0;i<56;i++){
                double u=(i+.75)/56,r=rng(i*4+j*81);
                BELT[k++]=new Grain(j,i%9==0?4:3,i,u,6.2+13.5*u,i*4+2+j*81,(.44+r*.83)*(1.15-.25*u),.55+.45*r);
            }
        }
    }
    private static final float[] GT={0,.30f,.48f,.64f,1},GA={0,.92f,.78f,.9f,0},GS={.18f,1,.83f,1.06f,.25f},
        SPARK={0,.22f,.48f,.65f,1},GLINT={0,.65f,.28f,.50f,0};
    private void galaxy(Canvas c,float p,float t){
        float fade=1;
        if(t>=0){
            p=ease(t/.24)/12f;float a=ease(t/.845),b=ease((t-.845)/.455),s=1-.54f*a-.38f*b;
            fade=1-.35f*a-.65f*b;
            c.save();c.scale(s,s,50,50);c.rotate(18*a+17*b,50,50);
        }
        float edge=fade*ease(p*40);
        if(fade>0)for(Grain g:BELT){
            if(g.kind==0){dot(c,g.x,g.y,g.r,0xff3b435c,.46f*fade);continue;}
            if(p<=0||g.u>p+.025f)continue;
            // Let the leading edge travel through both belts, including faint dust.
            float v=edge*ease((p-g.u)*20+.5);
            if(g.kind==1)haze(c,DUST,g.x,g.y,g.r,g.r,g.a*v);
            else if(g.kind==2)dot(c,g.x,g.y,g.r,0xffc4c9ef,g.a*v);
            else{
                dot(c,g.x,g.y,g.r,g.tint,g.a*v);
                if(g.kind==4){
                    haze(c,DUST,g.x,g.y,3.25f,3.25f,.65f*v);star(c,g.x,g.y,1.65f,0xfff4edff,.68f*v);
                }
            }
        }
        if(p>0||t>=0){
            float r=9+5*(float)sqrt(p);
            haze(c,CORE,50,50,r,r,(.42f+p*.58f)*fade);dot(c,50,50,1.4f+1.2f*p,0xfffff2dc,.79f*unit(p*4)*fade);
        }
        if(t<0)return;
        c.restore();
        if(t>2.4f)for(Grain g:BELT)if(g.kind==0)
            dot(c,g.x,g.y,g.r,0xff3b435c,.46f*ease((t-2.4)/.4));
        for(int i=0;i<18;i++){
            float v=(t-(i%5)*.048f)/1.18f;
            if(v<0||v>1)continue;
            double u=(i+.8)/18,theta=5.15*u+(i%2)*PI-.9,r=7+31*u;
            float x=(float)(r*cos(theta)),y=(float)(r*sin(theta)*.84);
            float k=ease(v/.55),z=1-ease((v-.55)/.45);
            float xx=50+lerp(x,x*.52f-y*.23f,k)*z,yy=50+lerp(y,y*.52f+x*.23f,k)*z;
            float a=(.8f*ease(v/.15)+.1f*ease((v-.15)/.4))*z;
            dot(c,xx,yy,3.4f,0xffc2bcff,.11f*a);dot(c,xx,yy,i%4==0?1.55f:.85f,0xffe9e7ff,.8f*a);
        }
        float u=(t-1.05f)/1.64f,s=keys(u,GT,GS),a=keys(u,GT,GA);
        c.save();c.scale(s,s,50,50);c.rotate(-18+18*ease(u/.3)+4*ease((u-.3)/.18)-4*ease((u-.48)/.16),50,50);
        dot(c,50,50,14,0xffc2bcff,.06f*a);dot(c,50,50,9,0xffc2bcff,.1f*a);dot(c,50,50,5,0xffc2bcff,.14f*a);
        star(c,50,50,10,0xffc2bcff,.48f*a);star(c,50,50,5.6f,0xfff8f5ff,.9f*a);c.restore();
        float z=unit((t-1.34)/1.25);
        ring(c,50,50,2.5f+22.5f*z,.8f,0xffc2bcff,.32f*ease(z*4)*(1-ease((z-.25)/.75)));
        star(c,38,42,2.8f,0xffe9e7ff,.85f*keys((t-1.54f)/1.05f,SPARK,GLINT));
        star(c,63,57,2.2f,0xffc2bcff,.8f*keys((t-1.76f)/1.05f,SPARK,GLINT));
    }
    private static final int[] BODY={0xf5a735,0xffbf42,0xffd477,0x89ed49,0x62ea76,0xafffb4},
        HEART={0xffffebb1,0xffffe297,0xfffff0c2,0xffd4ff9e,0xffc4ffa1,0xffe8ff96},SWARM={1,2,3,0,5};
    private static final Shader[] LIGHTS=new Shader[12];
    static {
        for(int i=0;i<6;i++){
            int b=BODY[i];
            LIGHTS[i]=glow(new int[]{0xf0000000|b,0xde000000|b,0x6b000000|b,0x1d000000|b,b},0,.055f,.2f,.5f,1);
            LIGHTS[i+6]=glow(new int[]{0xf7000000|b,0xd4000000|b,0x5c000000|b,b},0,.13f,.36f,1);
        }
    }
    private static final Path WING=shape("M.11 -.18 C.74 -1.68 2.42 -2.73 2.91 -1.72 C3.54 -.56 1.54 -.28 .11 -.18Z");
    private void fly(Canvas c,int i,float a,float wing,boolean finale){
        int col=finale?SWARM[i%5]:(i*5+2)%6;
        float r=finale?13:11.5f;
        haze(c,LIGHTS[col+(finale?6:0)],0,0,r,r,a);
        c.save();c.scale(wing,1);
        for(int side=0;side<2;side++){
            fill(c,WING,0xfff9f4db,.5f*a);ink(0xfff9f4db,.8f*a,.29f);c.drawPath(WING,paint);c.scale(-1,1);
        }
        c.restore();ink(HEART[col],a,0);c.drawOval(-1.22f,-1.68f,1.22f,1.68f,paint);
    }
    private static final class Flight {
        final PathMeasure curve;
        final float delay,length;
        Flight(Random random,int i,int exit){
            double a=i*PI/6+(random.nextDouble()-.5)*.7,r=40+32*random.nextDouble();
            float x=i==0?0:(float)(cos(a)*r),y=i==0?-34:(float)(sin(a)*r);
            float mx=random.nextFloat()*30-15,my=random.nextFloat()*25-12;
            a=exit*PI/6+(random.nextDouble()-.5)*.88;r=92+random.nextFloat()*26;
            float dx=(float)cos(a),dy=(float)sin(a),ex=(float)r*dx,ey=(float)r*dy;
            float vx=dx*(10+random.nextFloat()*13),vy=dy*(10+random.nextFloat()*13),bend=random.nextFloat()*48-24;
            Path path=new Path();path.moveTo(x,y);
            path.cubicTo(.62f*x+random.nextFloat()*28-14,.62f*y+random.nextFloat()*28-14,mx-vx,my-vy,mx,my);
            path.cubicTo(mx+vx,my+vy,.61f*ex-dy*bend,.61f*ey+dx*bend,ex,ey);
            curve=new PathMeasure(path,false);
            delay=i==0?0:.04f+.79f*random.nextFloat();length=2.95f+1.5f*random.nextFloat();
        }
    }
    private Flight[] routes;
    private long seed;
    private final float[] point=new float[2];
    private void plan(long start){
        seed=start;Random random=new Random(seed);
        routes=new Flight[12];
        int[] exits=new int[12];
        for(int i=0;i<12;i++){int j=random.nextInt(i+1);exits[i]=exits[j];exits[j]=i;}
        for(int i=0;i<12;i++)routes[i]=new Flight(random,i,exits[i]);
    }
    private void flies(Canvas c,float p,long clock,float t,long duration){
        if(t>=0){
            long start=clock-round(t*1000);
            if(routes==null||abs(start-seed)>2)plan(start);
        }
        for(int i=0;i<12;i++){
            double angle=i*PI/6-PI/2;
            float x=(float)cos(angle),y=(float)sin(angle);
            dot(c,50+34*x,50+34*y,1.15f,0xff56604a,t<0?.55f:.55f*(1-ease(t/1.25)+ease((t-5.1)/.4)));
            if(t>=0){
                Flight f=routes[i];float u=(t-f.delay)/f.length;
                if(u<0||u>=1)continue;
                f.curve.getPosTan(u*f.curve.getLength(),point,null);
                c.save();c.translate(50+point[0],50+point[1]);c.rotate(i*30-14);
                fly(c,i,i==0?1:unit(u/.18),.865f-.335f*(float)cos(PI*clock/210),true);c.restore();
                continue;
            }
            float alpha=duration<0&&clock>=0?segment(p,i,duration):1,dx=0,dy=0;
            if(i>=count(p)){
                if(clock<0||duration<=0||p==0)continue;
                double age=(i/12.-p)*duration/min(duration/12.,1600+600*rng(i+100));
                if(age>=1)continue;
                float k=ease(age),bend=(float)(rng(i+60)-.5)*10*(float)sin(k*2*PI);
                double out=angle+(rng(i+90)-.5)*.65;
                dx=(float)cos(out)*30*k-bend;dy=(float)sin(out)*30*k+bend;
                alpha=1-ease((k-.28)/.72);
            }
            double phase=clock<0?0:2*PI*(clock/(6000+7000*rng(i+17))+rng(i+25));
            float depth=(float)(.72+.28*rng(30+i));
            c.save();c.translate(50+34*x+dx+(clock<0?0:2.7f*(float)sin(phase)),50+34*y+dy+(clock<0?0:2.3f*(float)cos(phase*1.12+i)));
            c.rotate((float)(360*rng(70+i)+6*sin(phase)));c.scale(depth,depth);
            fly(c,i,alpha,clock<0?1:.865f-.335f*(float)cos(PI*clock/(160+110*rng(47+i))),false);c.restore();
        }
        if(t>=0){
            float u=(t-.64f)/1.75f,a=(.8f*ease(u/.42)-.3f*ease((u-.42)/.18))*(1-ease((u-.6)/.4));
            dot(c,50,50,21,0xffffdb8c,.06f*a);dot(c,50,50,12,0xffffdb8c,.10f*a);dot(c,50,50,5,0xfffff0c2,.17f*a);
        }
    }
    private static final Path[] FLAME={
        shape("M -4 0 V -3 H -6 V -10 H -4 V -16 H -2 V -20 H 0 V -16 H 2 V -11 H 4 V -8 H 6 V -5 H 4 V -2 H 2 V 0 Z"),
        shape("M -2 -1 V -5 H -4 V -11 H -2 V -15 H 0 V -11 H 2 V -7 H 4 V -4 H 2 V -1 Z"),
        shape("M -1 -2 V -6 H -2 V -10 H 0 V -7 H 2 V -4 H 1 V -2 Z")};
    private static final Path[] LAST={
        shape("M -3 0 V -3 H -5 V -9 H -3 V -14 H -1 V -17 H 1 V -13 H 3 V -8 H 5 V -4 H 3 V 0 Z"),
        shape("M -2 -1 V -5 H -3 V -10 H -1 V -13 H 1 V -9 H 3 V -5 H 2 V -1 Z"),
        shape("M -1 -1 V -5 H -2 V -8 H 0 V -10 H 1 V -6 H 2 V -3 H 1 V -1 Z")};
    private static final Path[] BIKE={
        shape("M -18.4 8 H -5.6 M -12 1.6 V 14.4 M -16.5 3.5 L -7.5 12.5 M -16.5 12.5 L -7.5 3.5"),
        shape("M 4.6 8 H 17.4 M 11 1.6 V 14.4 M 6.5 3.5 L 15.5 12.5 M 6.5 12.5 L 15.5 3.5"),
        shape("M -12 8 L -6 -2 L 0 8 Z M -6 -2 L 7 -2 L 0 8 M 11 8 L 7 -3 L 6 -7 L 10 -7 M -8 -3 H -4"),
        shape("M -7 -3 C -9 -7 -7 -11 -4 -16 Q -1 -17 2 -14 L 4 -10 L 5 -8 L 9 -7 L 9 -5 L 4 -5 L 1 -9 L -2 -6 L -3 -2 Z"),
        shape("M -5 -18 Q -6 -22 -2 -23 Q 2 -24 3 -20 L 4 -18 L 2 -17 L 1 -15 L -3 -15 Z"),
        shape("M 10 -5 H 20 L 18 1 H 12 Z"),
        shape("M 12 -5 Q 11 -7 13 -10 L 13 -14 Q 11 -16 12 -19 Q 15 -22 19 -20 Q 22 -19 22 -17 Q 21 -15 18 -15 L 17 -10 L 19 -6 Z"),
        shape("M 16 -11 Q 19 -11 20 -8 L 19 -7 L 16 -9 Z")};
    private static final float[] CT={0,.18f,.34f,.50f,.72f,1},CA={1,.94f,.86f,.9f,.72f,0},
        CX={.88f,1.08f,.75f,1.05f,.65f,.2f},CY={1,.82f,1.14f,.78f,.7f,.08f},CR={0,-7,6,-4,0,0},
        ET={0,.25f,.45f,1},EA={.7f,1,.68f,0},ES={.85f,1.12f,1.18f,1.4f},
        PT={0,.12f,.35f,.67f,1},PA={0,.76f,.58f,.33f,0},PS={.26f,.47f,.88f,1.7f,2.9f},PY={0,-5,-14,-32,-53};
    private static final float[] FLICK={0,.21f,.47f,.72f,1},LEAN={0,1,-1,0,0},DROP={0,0,1,0,0},
        WIDTH={1,.91f,1.1f,.96f,1},HEIGHT={1,1.06f,.93f,1.03f,1},TILT={0,2,-3,1,0};
    private void candle(Canvas c,float p,long clock,float t){
        float h=p>0?max(2.5f,52*p):0,y=80-h;
        if(h>0)haze(c,FIRE,50,y-7,22,22,1);
        rect(c,25,80,50,3,0xff654232);rect(c,29,83,43,3,0xff654232);
        rect(c,25,80,50,2.5f,0xff8a5c45);rect(c,33,86,34,3,0xff472c25);rect(c,36,81.5f,29,2.5f,0xffc39a67);
        if(h>0){
            rect(c,37,y,20,2.5f,0xffcba474);rect(c,39,y+2.5f,22,h-2.5f,0xffcba474);
            rect(c,41,y+2.5f,4,h-2.5f,0xffdfb783);rect(c,45,y+2.5f,6,h-2.5f,0xffd6ac78);
            rect(c,57,y+2.5f,4,h-2.5f,0xffa98155);rect(c,38,y,18,2.5f,0xffedd1a1);
            rect(c,53,y+2.5f,7,min(2.5f,h-2.5f),0xffdfbd8c);
            rect(c,39,80-min(h,6),6,min(h,6),0xffdcb988);rect(c,57,80-min(h,9),5,min(h,9),0xffb68f60);
            if(h>5){
                rect(c,49,y+2.5f,3.5f,min(min(h-2.5f,(h-5)*2),10+h*.16f),0xffe5c896);
                rect(c,53,y+5,3,min(h-5,4+h*.22f),0xffba925e);
            }
            rect(c,49,y-4,2,5,0xff3a251d);
            c.save();c.translate(50,y-3);
            float f=clock<0?0:clock%820/820f;
            c.translate(keys(f,FLICK,LEAN),keys(f,FLICK,DROP));
            c.scale(keys(f,FLICK,WIDTH),keys(f,FLICK,HEIGHT));c.rotate(keys(f,FLICK,TILT));
            fill(c,FLAME[0],0xffb8492c,1);fill(c,FLAME[1],0xfff18a36,1);fill(c,FLAME[2],0xffffe29a,1);
            rect(c,-1,-5,2,3,0xfffff0bc);c.restore();
        }else{
            rect(c,37,78,25,3,0xffcba474);rect(c,41,76,15,2,0xffe6c18f);rect(c,49,73,2,5,0xff483128);
        }
        if(t<0)return;
        float r=35*keys(t/5.2f,ET,ES);
        haze(c,EMBER,50,72,r,r,keys(t/5.2f,ET,EA));
        if(t<1.12f){
            float f=t/1.12f,a=keys(f,CT,CA);
            c.save();c.translate(50,73);c.scale(keys(f,CT,CX),keys(f,CT,CY));c.rotate(keys(f,CT,CR));
            fill(c,LAST[0],0xffb8492c,a);fill(c,LAST[1],0xffef8c3d,a);fill(c,LAST[2],0xffffe0a0,a);
            c.restore();
        }
        for(int i=0;i<9;i++){
            float u=(t-1.02f-i*.17f)/(4.25f+i%3*.28f);
            if(u<0||u>=1)continue;
            float a=(float)sin(i*1.73)*3,b=(float)cos(i*1.31)*7,d=(float)sin(i*2.37)*15;
            float x=u<.35f?a*ease(u/.35):u<.67f?lerp(a,b,ease((u-.35)/.32)):lerp(b,d,ease((u-.67)/.33));
            float s=keys(u,PT,PS);
            haze(c,SMOKE,50+x,72+keys(u,PT,PY),(3.2f+i%3*.8f)*s,(5+i%4*.6f)*s,keys(u,PT,PA));
        }
    }
    private static final float[] MT={0,.4f,.66f,1},MA={.1f,.95f,.5f,0},MS={.7f,1.05f,1.14f,1.3f},
        RT={0,.3f,.55f,1},RA={0,.95f,.78f,0},RS={.98f,1,1.02f,1.06f},
        LT={0,.36f,.65f,1},LA={0,.8f,.44f,0};
    private static final int[] CROWN={30,19,77,22,17,52,83,64,60,11,38,87,76,83,13,33,91,42,20,76,50,92,83,12};
    private static final Path ARC=shape("M-20 72 C12 46 33 31 52 31 C81 29 102 48 120 66");
    private static final float[] KX={-6,1,2,-5,-6},KY={3,0,3,1,3},FX={0,2,0,-2,0},FY={10,8,6,8,10};
    private PathMeasure flight;
    private void bicycle(Canvas c,float t){
        if(t<1||t>4.7)return;
        if(flight==null)flight=new PathMeasure(ARC,false);
        flight.getPosTan((t-1)/3.7f*flight.getLength(),point,null);
        c.save();c.translate(point[0],point[1]);c.scale(.91f,.91f);c.rotate(-8);
        int dark=0xff0d1017;
        for(int j=0;j<2;j++){
            int x=j==0?-12:11;
            ring(c,x,8,6.5f,1.08f,dark,1);
            c.save();c.rotate(t*360/.65f,x,8);ink(dark,.76f,.43f);c.drawPath(BIKE[j],paint);c.restore();
        }
        ink(dark,1,1.4f);c.drawPath(BIKE[2],paint);ring(c,0,8,2.1f,.8f,dark,1);
        for(int j=0;j<2;j++){
            float cycle=(t/.7f*4+j*2)%4;
            int n=(int)cycle;float f=cycle-n;
            path.rewind();path.moveTo(-5,-3);path.lineTo(lerp(KX[n],KX[n+1],f),lerp(KY[n],KY[n+1],f));
            path.lineTo(lerp(FX[n],FX[n+1],f),lerp(FY[n],FY[n+1],f));
            ink(dark,1,2.5f);c.drawPath(path,paint);
        }
        for(int i=3;i<BIKE.length;i++)fill(c,BIKE[i],dark,1);
        c.restore();
    }
    private static final PorterDuffXfermode ADD=new PorterDuffXfermode(PorterDuff.Mode.ADD);
    private Bitmap lastMoon;
    private float lastPhase;
    private void disc(Canvas c,Bitmap image,float r,float a){
        if(image==null||a<=0)return;
        box.set(50-r,50-r,50+r,50+r);ink(Color.WHITE,a,0);c.drawBitmap(image,null,box,paint);
    }
    private void phase(Canvas c,float percent){
        int index=(int)percent;
        float weight=percent-index;
        Bitmap lo=TimerMoon.get(index),hi=weight>0?TimerMoon.get(index+1):null;
        if(lo!=null&&hi!=null){
            // Interpolate premultiplied light and opacity together. Normal source-over
            // blending would pulse the translucent dark side at every whole percent.
            c.saveLayer(14,14,86,86,null);
            disc(c,lo,35,1-weight);
            paint.setXfermode(ADD);disc(c,hi,35,weight);paint.setXfermode(null);
            c.restore();
        }else if(lo!=null||hi!=null)disc(c,lo!=null?lo:hi,35,1);
        else if(lastMoon!=null&&abs(lastPhase-percent)<3)disc(c,lastMoon,35,1);
        else{
            // On first use, show the correct phase while the worker prepares the terrain.
            dot(c,50,50,35,0xff354052,1);
            MoonSurface.miniature(c,paint,LunarPhase.waning(percent/100.),50,50,35);
        }
        if(lo!=null||hi!=null){
            lastMoon=lo==null||hi!=null&&weight>=.5f?hi:lo;
            lastPhase=percent;
        }
    }
    private void moon(Canvas c,float p,float t,boolean cameo){
        if(p>0)haze(c,MOON,50,50,48,48,.32f+.68f*p);
        if(t<0){phase(c,p*100);return;}
        float r=45*keys(t/3.7f,MT,MS);
        float light=keys(t/3.7f,MT,MA)*ease(t/.32);
        // At zero the last crescent has already receded. Keep the terrain
        // steady and let its glow fade into the halo behind it.
        haze(c,MOON,50,50,48,48,.32f*(1-ease(t/.95)));
        haze(c,cameo?LIFT:SILVER,50,50,r,r,light);
        phase(c,0);
        haze(c,SILVER,50,50,35,35,.16f*light);
        if(cameo){
            disc(c,TimerMoon.get(100),35,ease(t/1.368)*(1-ease((t-3.876)/1.824)));bicycle(c,t);
        }else{
            float a=keys(t/3.5f,RT,RA),s=keys(t/3.5f,RT,RS);
            ring(c,50,50,34.3f*s,1.4f,0xffdaeaff,.66f*a);ring(c,50,50,35.6f*s,3.6f,0xffb9d4fa,.20f*a);
            for(int i=0;i<12;i++){
                float v=keys((t-.85f-i*.095f)/2.3f,LT,LA);
                int x=CROWN[2*i],y=CROWN[2*i+1],size=i%3==0?6:4;
                haze(c,SILVER,x,y,size,size,.9f*v);star(c,x,y,i%3==0?3.7f:2,0xfff4f8ff,.95f*v);
            }
        }
    }
}
