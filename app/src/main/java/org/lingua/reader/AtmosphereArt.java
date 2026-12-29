package org.lingua.reader;

import android.graphics.*;
import java.util.Random;

/** Small, still illustrations for the chooser. Only the shelf preview needs a clock. */
final class AtmosphereArt {
    private final Bitmap image=Bitmap.createBitmap(186,108,Bitmap.Config.ARGB_8888);
    private final Canvas c=new Canvas(image);
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Random random=new Random(208);
    static Bitmap draw(String scene){
        AtmosphereArt art=new AtmosphereArt();
        art.c.scale(3,3);
        switch(scene){
            case "FIREFLIES":art.grove();break;
            case "GALAXY":art.stars(true);break;
            case "STARLIGHT":art.stars(false);break;
            case "OLD_LIBRARY":art.books();break;
            case "MOONLIGHT":art.lake();break;
            default:art.sky(0xff313945,0xff8893a3);art.hills(0xff56606e,0xff394352,0xff202733);
        }
        return art.image;
    }
    private void lake(){
        sky(0xff0d1427,0xff819bbf);
        halo(42,11,19,0xac809fe0);
        new MoonSurface().draw(c,null,LunarPhase.at(System.currentTimeMillis()),42,11,6.8f,1);
        Path bank=new Path();
        bank.moveTo(0,10);bank.quadTo(24,24,32,21);bank.quadTo(56,19,62,14);
        bank.lineTo(62,24);bank.lineTo(0,24);bank.close();
        p.setColor(0xff172740);c.drawPath(bank,p);
        p.setColor(0xff243754);c.drawRect(0,24,62,36,p);
        halo(42,23,10,0x858aa8dc);
        p.setStrokeWidth(.52f);
        for(int i=0;i<20;i++){
            float y=24+i*.62f,x=40+random.nextFloat()*4,w=1+random.nextFloat()*4;
            p.setColor(i%3==0?0xffd3e8ff:0x998eadd8);c.drawLine(x-w,y,x+w,y,p);
        }
        for(int i=0;i<12;i++){
            float x=i*2.4f;
            p.setColor(0xff091325);p.setStrokeWidth(2.1f);
            c.drawLine(x,24,x,9+x*.5f+random.nextFloat()*5,p);
        }
        halo(19,22,6,0xcafb9648);
        p.setColor(0xffffdb96);c.drawRect(17,21,18.5f,23,p);c.drawRect(19,21,20.5f,23,p);
    }
    private void sky(int a,int b){
        p.setShader(new LinearGradient(0,0,0,36,a,b,Shader.TileMode.CLAMP));
        c.drawRect(0,0,62,36,p);p.setShader(null);
    }
    private void hills(int far,int middle,int near){
        Path path=new Path();
        path.moveTo(0,16);path.quadTo(17,21,31,15);path.quadTo(49,7,62,13);
        path.lineTo(62,36);path.lineTo(0,36);path.close();p.setColor(far);c.drawPath(path,p);
        path.reset();path.moveTo(0,13);path.cubicTo(26,16,42,34,62,21);
        path.lineTo(62,36);path.lineTo(0,36);path.close();p.setColor(middle);c.drawPath(path,p);
        path.reset();path.moveTo(0,26);path.cubicTo(18,33,41,21,62,18);
        path.lineTo(62,36);path.lineTo(0,36);path.close();p.setColor(near);c.drawPath(path,p);
    }
    private void halo(float x,float y,float r,int color){
        p.setShader(new RadialGradient(x,y,r,color,color&0xffffff,Shader.TileMode.CLAMP));
        c.drawCircle(x,y,r,p);p.setShader(null);
    }
    private void spark(float x,float y,float size,int tint){
        halo(x,y,6*size,tint&0x88ffffff);
        p.setColor(tint);c.drawCircle(x,y,size,p);
    }
    private void grove(){
        sky(0xff0e1920,0xff436452);hills(0xff25433d,0xff183130,0xff0e201f);
        p.setColor(0xff0c1818);p.setStrokeWidth(.58f);
        for(int i=0;i<82;i++){
            float x=random.nextFloat()*64;
            c.drawLine(x,36,x+random.nextFloat()*6-4,24+random.nextFloat()*12,p);
        }
        spark(12,16,.64f,0xffffdb86);spark(22,21,1.08f,0xffedff8f);
        spark(32,8,.7f,0xffe9ffae);spark(40,15,1.32f,0xffffe29a);
        spark(52,24,.82f,0xffcefa92);spark(48,6,.38f,0xfffbfac5);
    }
    private void stars(boolean galaxy){
        sky(galaxy?0xff090f21:0xff0a1320,galaxy?0xff1c1837:0xff283449);
        if(galaxy){
            halo(31,18,29,0x685c559a);
            for(int i=0;i<150;i++){
                float x=random.nextFloat()*64;
                float y=(float)(36-.62*x+2*Math.sin(x*.2)+random.nextGaussian()*4);
                halo(x,y,2+random.nextFloat()*6,i%3==0?0x36669cec:0x2aab7dc8);
            }
            for(int i=0;i<80;i++){
                float x=random.nextFloat()*64;
                halo(x,38-.62f*x+2*(float)Math.sin(x*.2),1+random.nextFloat()*3,0x750f142a);
            }
        }
        for(int i=0;i<(galaxy?245:62);i++){
            p.setColor(i%4==0?0x85fff6dd:0xb1c4dcff);
            c.drawCircle(random.nextFloat()*62,random.nextFloat()*36,random.nextFloat()*.34f+.08f,p);
        }
        if(galaxy){spark(20,19,.55f,0xfff4edff);spark(46,10,.8f,0xffdfedff);}
        else{
            for(int i=0;i<4;i++){
                float x=11+13*i,y=i==0?18:i==1?10:i==2?25:13;
                float size=i==1?1.24f:.77f;
                spark(x,y,size,0xffeff6ff);
                p.setColor(0xafeaf3ff);p.setStrokeWidth(.46f);
                c.drawLine(x,y-3*size,x,y+3*size,p);c.drawLine(x-2*size,y,x+2*size,y,p);
            }
        }
    }
    private void books(){
        sky(0xff1e1013,0xff3d211d);
        int[] leather={0xff8b4832,0xff4b4340,0xff725338,0xff39413c,0xff763926};
        for(int shelf=0;shelf<2;shelf++){
            int y=15+shelf*17;
            for(float x=1;x<62;){
                float w=1.7f+random.nextFloat()*2.5f,h=8+random.nextFloat()*7;
                p.setColor(leather[random.nextInt(leather.length)]);
                c.drawRect(x,y-h,x+w,y,p);p.setColor(0x73fac389);
                c.drawRect(x,y-h+2,x+w,y-h+2.5f,p);x+=w+.68f;
            }
            p.setColor(0xffaa6d44);c.drawRect(0,y,62,y+1,p);
        }
        halo(40,20,22,0xdfffab40);
        p.setColor(0xff412016);c.drawRect(39,18,41,33,p);c.drawOval(34,31,46,35,p);
        Path shade=new Path();shade.moveTo(35,10);shade.lineTo(45,10);
        shade.lineTo(49,21);shade.lineTo(31,21);shade.close();
        p.setColor(0xffffb54a);c.drawPath(shade,p);
        halo(40,20,12,0xffffce5c);p.setColor(0xffffefae);c.drawOval(31,19,49,22,p);
    }
}
