package org.lingua.reader;

import android.graphics.*;
import static org.lingua.reader.StudySession.Style;

/** Local 48 by 40 drawing space. Does not sample or animate the background. */
final class TimerArt {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path=new Path();
    private static final int[] X={4,7,11,14,18,22,26,30,34,38,42,45},Y={25,20,15,18,24,28,24,15,10,14,20,24};
    private static final int[] LIGHT={0,0xffa4c4ef,0xffffdb8c,0xffc2bcff,0xffb1d2f0,0xffefbf88,0xffbad6f6};
    private static final int[] TRACK={0,0xff363a40,0xff34413b,0xff343953,0xff333e49,0xff493932,0xff303f52};
    static int color(Style style){return LIGHT[style.ordinal()];}
    static float part(float p,int count,int i){return Math.max(0,Math.min(1,p*count-i));}
    private void ink(int color,float width){
        paint.setStyle(width==0?Paint.Style.FILL:Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeWidth(width);paint.setColor(color);
    }
    private void line(Canvas c,float x,float y,float end,float bottom,float width,int color){
        ink(color,width);c.drawLine(x,y,end,bottom,paint);
    }
    private void dot(Canvas c,float x,float y,float r,int color,float value){
        if(value<=0)return;
        ink(color,0);paint.setAlpha(Math.round(255*value));c.drawCircle(x,y,r,paint);
    }
    void draw(Canvas c,Style style,Style atmosphere,float p){
        Style kind=style==Style.MATCH?atmosphere:style;
        Style palette=kind==Style.HOURGLASS||kind==Style.LINE?atmosphere:kind;
        int a=color(palette),b=TRACK[palette.ordinal()];
        switch(kind){
            case LINE:
                line(c,4,20,44,20,3.8f,b);
                if(p>0)line(c,4,20,4+p*40,20,3.8f,a);
                for(int i=4;i<=44;i+=10)line(c,i,26,i,29,1,a&0xbfffffff);
                break;
            case FIREFLIES:
                for(int i=0;i<12;i++){
                    float x=5+i%6*7.6f,y=13+i/6*13,v=part(p,12,i);
                    dot(c,x,y,4.1f,a,v*.13f);dot(c,x,y,2.15f,b,1);dot(c,x,y,2.15f,a,v);
                }
                break;
            case GALAXY:
                for(int i=0;i<11;i++){
                    float v=part(p,11,i);
                    line(c,X[i],Y[i],X[i+1],Y[i+1],1.3f,b);
                    if(v>0)line(c,X[i],Y[i],X[i]+v*(X[i+1]-X[i]),Y[i]+v*(Y[i+1]-Y[i]),1.4f,a);
                }
                for(int i=0;i<12;i++){dot(c,X[i],Y[i],1.4f,b,1);dot(c,X[i],Y[i],1.5f,a,part(p,12,i));}
                break;
            case STARLIGHT:
                ink(b,1.2f);c.drawCircle(24,20,13,paint);
                ink(a,1.8f);if(p>0)c.drawArc(11,7,37,33,-90,p*360,false,paint);
                for(int i=0;i<12;i++){
                    double theta=i*Math.PI/6;
                    float x=24+17*(float)Math.sin(theta),y=20-17*(float)Math.cos(theta),r=i%3==0?1.8f:1.2f;
                    dot(c,x,y,r,b,1);dot(c,x,y,r,a,part(p,12,i));
                }
                break;
            case CANDLE:
                ink(b,1.2f);c.drawRoundRect(17,8,30,32,1.5f,1.5f,paint);
                for(int i=8;i<=32;i+=6)line(c,33,i,36,i,.85f,a&0xccffffff);
                if(p>0){
                    float y=32-24*p;
                    ink(a,0);c.drawRoundRect(17,y,30,32,1,1,paint);line(c,23.5f,y,23.5f,y-2,1,a);
                    path.rewind();path.moveTo(23.5f,y-7);path.quadTo(29,y-1,23.5f,y-2);
                    path.quadTo(19,y-1,23.5f,y-7);ink(0xffffdb91,0);c.drawPath(path,paint);
                }
                line(c,14,33,33,33,1,a&0xa6ffffff);break;
            case MOON:
                dot(c,24,20,15,b,1);
                if(p>0){
                    // The terminator is a half ellipse. Its signed area adds (p - 1/2) discs.
                    float r=15*Math.abs(2*p-1);
                    path.rewind();path.moveTo(24,5);path.arcTo(9,5,39,35,-90,-180,false);
                    if(r==0)path.lineTo(24,5);
                    else path.arcTo(24-r,5,24+r,35,90,p>.5f?-180:180,false);
                    path.close();ink(a,0);c.drawPath(path,paint);
                }
                ink(a&0x99ffffff,.75f);c.drawCircle(24,20,15,paint);break;
            case HOURGLASS:
                path.rewind();path.moveTo(15,5);path.lineTo(33,5);path.lineTo(25,19);
                path.lineTo(33,35);path.lineTo(15,35);path.lineTo(23,19);path.close();
                ink(a,1.5f);c.drawPath(path,paint);
                float fill=(float)Math.sqrt(p);
                path.rewind();path.moveTo(24-7*fill,19-13*fill);path.lineTo(24+7*fill,19-13*fill);
                path.lineTo(24,19);path.close();path.moveTo(17,34);path.lineTo(31,34);
                path.lineTo(24,34-13*(1-p));path.close();ink(a,0);c.drawPath(path,paint);break;
            default:throw new IllegalArgumentException("Expected a resolved atmosphere");
        }
    }
}
