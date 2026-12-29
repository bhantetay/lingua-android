package org.lingua.reader;

import android.graphics.*;
import java.util.Random;
import static java.lang.Math.*;

/** Painted once on a worker. The sky, shore, reflections and two trees have
 * independent depths. The waterline is shared by the skyline and the light. */
final class MoonGarden {
    static final float SHORE=.61f;
    // Neighbouring sprites share one texture. Leave a sampling gutter between
    // tiles so bilinear filtering never pulls in the next image.
    final Bitmap atlas=bitmap(1900,1152);
    final Rect distance,windows,cloud,ridge,waves,halo,star;
    final Cut west,east,foreground;
    final Rect[] silver=new Rect[2];
    final MoonSurface surface;
    // Crop transparent space on the worker. Preserve each sprite's original
    // anchors while reducing the number of blended pixels on every frame.
    static final class Cut {
        final Rect src;
        final float x,y,w,h;
        Cut(Bitmap b,Rect full){
            int width=b.getWidth(),height=b.getHeight();
            int[] line=new int[width];
            int left=width,top=height,right=0,bottom=0;
            for(int j=0;j<height;j++){
                b.getPixels(line,0,width,0,j,width,1);
                for(int i=0;i<width;i++)if(line[i]!=0){
                    left=min(left,i);right=max(right,i+1);top=min(top,j);bottom=max(bottom,j+1);
                }
            }
            src=new Rect(full.left+left,full.top+top,full.left+right,full.top+bottom);
            x=(float)left/width;y=(float)top/height;w=(float)(right-left)/width;h=(float)(bottom-top)/height;
        }
    }
    private Cut trim(Bitmap b,int x,int y){
        Rect rect=new Rect(x,y,x+b.getWidth(),y+b.getHeight());
        Cut cut=new Cut(b,rect);
        pack(b,x,y);return cut;
    }
    private Rect pack(Bitmap b,int x,int y){
        Rect rect=new Rect(x,y,x+b.getWidth(),y+b.getHeight());
        new Canvas(atlas).drawBitmap(b,null,rect,null);
        b.recycle();
        return rect;
    }
    private Rect repeat(Bitmap b,int x,int y){
        // Filter across the join instead of sampling a transparent atlas gutter.
        int w=b.getWidth(),h=b.getHeight();
        int[] edge=new int[h];
        b.getPixels(edge,0,1,w-1,0,1,h);atlas.setPixels(edge,0,1,x-1,y,1,h);
        b.getPixels(edge,0,1,0,0,1,h);atlas.setPixels(edge,0,1,x+w,y,1,h);
        return pack(b,x,y);
    }
    private final Random r=new Random(66013);
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private Canvas c,reflectionCanvas;
    private float range(float low,float high){return low+(high-low)*r.nextFloat();}
    private void glow(float x,float y,float radius,int color){
        p.setColor(Color.WHITE);
        p.setShader(new RadialGradient(x,y,radius,color,color&0xffffff,Shader.TileMode.CLAMP));
        c.drawCircle(x,y,radius,p);p.setShader(null);
    }
    private void start(Bitmap b,float w,float h){
        c=new Canvas(b);c.scale(b.getWidth()/w,b.getHeight()/h);
    }
    private static Bitmap bitmap(int w,int h){return Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);}
    MoonGarden(android.content.res.AssetManager assets){
        surface=new MoonSurface(assets);
        cloud=repeat(CloudBank.paint(),2,965);
        Bitmap base=bitmap(640,960);
        start(base,400,640);
        // A cool, hazy horizon with warmer indigo in the reflected sky.
        p.setShader(new LinearGradient(0,0,0,640,new int[]{0xff101527,0xff243657,0xff4e6481,
            0xff7c8fa4,0xff43597a,0xff233450,0xff101725},new float[]{0,.26f,.49f,SHORE,SHORE+.002f,.77f,1},Shader.TileMode.CLAMP));
        c.drawRect(0,0,400,640,p);p.setShader(null);
        for(int i=0;i<490;i++){
            float x=range(0,400),y=range(0,305),s=range(.18f,.83f);
            if(i%17==0)glow(x,y,3,0x4bb6d3ef);
            p.setColor(0xffdeecff);p.setAlpha(round(range(50,220)*(1-y/340)));
            c.drawCircle(x,y,s,p);
        }
        float shore=SHORE*640;
        c.save();c.clipRect(0,0,400,shore);
        for(int i=0;i<2;i++)ridge(i,shore);
        c.restore();
        // Split the closest treetops from the distant peaks. The fog moves
        // through the valley, disappearing behind this irregular silhouette.
        Bitmap trees=bitmap(640,192);
        start(trees,400,128);c.translate(0,100-shore);
        c.save();c.clipRect(0,0,400,shore);ridge(2,shore);c.restore();
        start(base,400,640);
        for(int i=0;i<3300;i++){
            float y=range(shore,640),x=range(-10,400),size=range(1,19);
            p.setColor(i%3==0?0x27b7cce1:0x25101c2b);p.setStrokeWidth(range(.25f,1.08f));
            c.drawLine(x,y,x+size,y,p);
        }
        reflectionCanvas=c;
        start(trees,400,128);c.translate(0,100-shore);
        bank(false,shore+4,178,0xff182339);
        bank(true,shore+14,89,0xff111a2b);
        reflectionCanvas=null;
        distance=pack(base,2,2);
        ridge=pack(trees,1164,938);
        // Keep warm lights separate so they can dim without flattening the hills.
        Bitmap lights=bitmap(144,192);
        start(lights,90,128);c.translate(-71,54-shore);
        cabin(116,shore+2);
        // Reflections seen through the near trees.
        for(int i=0;i<107;i++){
            float dy=range(4,68),x=range(104,132)+dy*.13f*range(-1,1);
            p.setColor(0xffffbf7a);p.setAlpha(round(range(62,220)*(1-dy/70)));
            p.setStrokeWidth(range(.4f,1.3f));c.drawLine(x,shore+dy,x+range(1,6),shore+dy,p);
        }
        windows=pack(lights,1550,2);
        Bitmap near=bitmap(640,480);start(near,400,320);c.translate(0,-320);
        for(int side=0;side<2;side++){
            c.save();
            if(side==1){c.translate(400,0);c.scale(-1,1);}
            int count=side==0?190:250;
            for(int i=0;i<count;i++){
                float x=range(-12,count),y=640-(count-x)*.48f+range(-5,8);
                pine(x,y+14,range(16,36)+powf(1-max(0,x)/count,3)*range(12,125),0xff0d1523);
            }
            c.restore();
        }
        foreground=trim(near,1164,454);
        west=trim(branches(false),646,2);east=trim(branches(true),1098,2);
        for(int frame=0;frame<silver.length;frame++){
            Bitmap b=bitmap(256,384);start(b,200,300);
            for(int i=0;i<970;i++){
                float y=range(0,300),t=y/300;
                float x=100+range(-1,1)*range(3,32+64*t);
                float half=range(.6f,5+10*t);
                int opacity=round(range(46,245)*(1-t)*max(0,1-abs(x-100)/(38+65*t)));
                p.setColor(0xffd5e9ff);p.setAlpha(opacity);
                c.drawOval(x-half,y,x+half,y+range(.55f,1.2f)+t,p);
            }
            silver[frame]=pack(b,646+frame*260,454);
        }
        waves=repeat(water(),645,844);
        halo=pack(bloom(false),1698,2);
        star=pack(bloom(true),1550,200);
        c=null;
        atlas.prepareToDraw();
    }
    private Bitmap water(){
        Bitmap b=bitmap(512,290);start(b,512,290);
        for(int i=0;i<2050;i++){
            float x=range(0,512),v=range(0,1),y=v*290;
            float half=range(.7f,5+14*v),h=range(.35f,.85f)+.7f*v;
            p.setColor(i%3==0?0xff0c192c:0xffaac5e2);
            p.setAlpha((int)round(range(50,184)*sin(PI*pow(v,.68))));
            c.drawOval(x-half,y,x+half,y+h,p);
            if(x<half)c.drawOval(x-half+512,y,x+half+512,y+h,p);
            if(x+half>512)c.drawOval(x-half-512,y,x+half-512,y+h,p);
        }
        return b;
    }
    private Bitmap bloom(boolean pin){
        int n=pin?32:192;
        Bitmap b=bitmap(n,n);start(b,2,2);p.setColor(Color.WHITE);
        int[] colours=pin?new int[]{0xffffffff,0xffe0edff,0x4688bcfc,0x006899e1}:
            new int[]{0xffe3eeff,0x97baceff,0x507da3e0,0x006383bd};
        p.setShader(new RadialGradient(1,1,1,colours,new float[]{0,.18f,.46f,1},Shader.TileMode.CLAMP));
        c.drawRect(0,0,2,2,p);p.setShader(null);
        return b;
    }
    private static float powf(float x,float p){return (float)pow(x,p);}
    private void ridge(int i,float water){
        Path path=new Path(); // The trees along this ridge reuse the separate brush path.
        int[] stone={0xff465675,0xff344763,0xff263750};
        float[] y=new float[401];
        for(int x=0;x<401;x++){
            double u=x*.0025;
            y[x]=water-64+20*i+(float)(21*sin(5*u+2*i)+10*sin(13*u+i)+6*cos(22*u+2*i));
        }
        for(int stride=64;stride>=2;stride/=2){
            float a=stride*.18f;
            for(int x=0;x<400;x+=stride){
                float v=range(-a,a);
                for(int j=0;j<stride&&x+j<=400;j++)y[x+j]+=v*(1-abs(2f*j/stride-1));
            }
        }
        path.reset();path.moveTo(0,water);
        for(int x=0;x<=400;x++){
            path.lineTo(x,y[x]);
            if(i>0&&r.nextFloat()<.65f)pine(x,y[x]+1,range(1,3+i*3),stone[i]);
        }
        path.lineTo(400,water);path.close();
        p.setColor(stone[i]);c.drawPath(path,p);
        p.setShader(new LinearGradient(0,water-58+10*i,0,water,0x008ca0bc,0x81869db9,Shader.TileMode.CLAMP));
        c.drawPath(path,p);p.setShader(null);
    }
    private void pine(float x,float y,float h,int color){
        path.reset();path.moveTo(x,y-h);
        for(int side=-1;side<=1;side+=2){
            for(int i=1;i<=8;i++){
                int n=side==-1?i:9-i;
                float half=h*(.014f+.019f*n),b=y-h+h*n/8;
                path.lineTo(x+side*half*range(.84f,1.34f),b);
                path.lineTo(x+side*half*.43f,b-.04f*h);
            }
            if(side<0)path.lineTo(x,y);
        }
        p.setColor(color);path.close();c.drawPath(path,p);
    }
    private void bank(boolean mirror,float y,int end,int color){
        c.save();if(mirror){c.translate(400,0);c.scale(-1,1);}
        for(int i=0;i<end*2;i++){
            float x=range(0,end),h=(1-x/end)*range(15,76);
            pine(x,y-2,h+3,color);
            p.setAlpha(74);p.setStrokeWidth(range(.7f,2));
            for(int n=0;n<9;n++){
                float offset=1.5f*(float)sin(x*3+n*7);
                float u=mirror?400-x-offset:x+offset;
                reflectionCanvas.drawLine(u,y+h*n*.10f,u,y+h*(n+.82f)*.10f,p);
            }
        }
        p.setColor(color);c.drawOval(-end,y-10,end,y,p);c.restore();
    }
    private void cabin(float x,float y){
        c.save();c.translate(x,y);
        glow(0,-10,42,0x7effae54);
        p.setColor(0xff302735);c.drawRect(-17,-16,16,0,p);
        p.setColor(0xff272330);c.drawRect(8,-26,12,-12,p);
        path.reset();path.moveTo(-23,-12);path.lineTo(-12,-26);path.lineTo(10,-26);
        path.lineTo(21,-12);path.close();p.setColor(0xff131a2b);c.drawPath(path,p);
        p.setColor(0xff665153);p.setStrokeWidth(1);c.drawLine(-18,-12,14,-12,p);
        for(int i=-1;i<=1;i++){
            glow(10*i,-7,10,0x9eff9137);
            p.setColor(i==0?0xffffdb8e:0xffffac56);
            c.drawRect(10*i-2.5f,-10,10*i-.4f,-4,p);c.drawRect(10*i+.4f,-10,10*i+2.5f,-4,p);
        }
        glow(0,-6,23,0x3fff994a);c.restore();
    }
    private Bitmap branches(boolean right){
        Bitmap b=bitmap(448,448);
        start(b,260,260);
        if(right){c.translate(260,0);c.scale(-1,1);}
        twig(-6,8,right?.63f:.45f,range(74,84),5);
        twig(-4,112,-.14f,37,3);
        return b;
    }
    private void twig(float x,float y,float angle,float length,int n){
        float dx=length*(float)cos(angle),dy=length*(float)sin(angle);
        float w=.25f+.16f*n*n;
        p.setColor(n<2?0xf008101e:0xff080f1a);
        path.reset();path.moveTo(x,y-w);
        path.quadTo(x+dx*.5f,y+dy*.65f-w,x+dx,y+dy-w*.42f);
        path.lineTo(x+dx,y+dy+w*.42f);
        path.quadTo(x+dx*.5f,y+dy*.65f+w,x,y+w);
        path.close();c.drawPath(path,p);
        if(n>0){
            twig(x+dx,y+dy,angle+range(-.48f,.33f),length*range(.64f,.8f),n-1);
            twig(x+dx*.62f,y+dy*.70f,angle+(r.nextBoolean()?1:-1)*range(.42f,1.05f),length*.62f,n-1);
        }
        if(n<=2){
            for(int i=0;i<5;i++){
                float u=range(.17f,1),a=angle+(i%2==0?1:-1)*range(.49f,1.64f);
                float h=range(6,16);
                c.save();c.translate(x+u*dx,y+u*dy);c.rotate((float)toDegrees(a));
                path.reset();path.moveTo(0,0);path.quadTo(h*.55f,-h*.35f,h,-1);
                path.quadTo(h*.6f,h*.31f,0,0);p.setColor(r.nextBoolean()?0xe0091523:0xf30a111d);
                c.drawPath(path,p);c.restore();
            }
        }
    }
}
