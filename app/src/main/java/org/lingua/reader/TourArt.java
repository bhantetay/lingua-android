package org.lingua.reader;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import java.util.Random;

/** An open book becomes a moonlit valley. Pure decoration, outside the focus order. */
final class TourArt extends View {
    private final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path shape=new Path();
    private final int chapter;
    private final int sky=0xff1d2943, silver=0xffceddf3, gold=0xfff6c982;
    private final RadialGradient haze,glow;
    private final float mx,my;
    private final float[] stars=new float[3*47];
    public TourArt(Context context){this(context,1);}
    TourArt(Context context,int chapter){
        super(context);
        this.chapter=chapter;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        mx=112+chapter*13;my=37-2*chapter;
        haze=new RadialGradient(150,57,139,0xff33486c,0x00243d72,Shader.TileMode.CLAMP);
        Matrix oval=new Matrix();
        oval.setScale(1,.4f,150,57);haze.setLocalMatrix(oval);
        glow=new RadialGradient(mx,my,my,0x90e9c591,0x00e5c189,Shader.TileMode.CLAMP);
        Random r=new Random(61);
        for(int i=0;i<stars.length;i+=3){
            stars[i]=32+r.nextFloat()*236;stars[i+1]=5+r.nextFloat()*62;stars[i+2]=.25f+r.nextFloat()*.6f;
        }
    }
    private void colour(int c){p.setColor(c);p.setStyle(Paint.Style.FILL);}
    private void star(Canvas c,float x,float y,float radius){
        shape.reset();shape.moveTo(x,y-radius);shape.quadTo(x,y,x+radius*.64f,y);
        shape.quadTo(x,y,x,y+radius);shape.quadTo(x,y,x-radius*.64f,y);
        shape.quadTo(x,y,x,y-radius);c.drawPath(shape,p);
    }
    private void leaf(Canvas c,float y,int fill,float height,float span){
        shape.reset();shape.moveTo(150,94+y);
        shape.cubicTo(126,79+y-height,99,79+y-height,150-span,78+y);
        shape.lineTo(150-span+12,48+y-height);
        shape.quadTo(127,44+y-height,150,63+y);
        shape.close();colour(fill);c.drawPath(shape,p);
    }
    @Override protected void onDraw(Canvas c){
        float s=Math.min(getWidth()/300f,getHeight()/114f);
        c.save();c.translate((getWidth()-s*300)*.5f,(getHeight()-s*114)*.5f);c.scale(s,s);
        p.setShader(haze);c.drawCircle(150,62,139,p);p.setShader(null);
        colour(0x9fcee0ff);
        for(int i=0;i<stars.length;i+=3)c.drawCircle(stars[i],stars[i+1],stars[i+2],p);
        colour(gold);star(c,65,39,5);star(c,226,22,4);star(c,101,16,2.8f);
        p.setShader(glow);c.drawCircle(mx,my,44,p);p.setShader(null);
        colour(0xffffe4ae);c.drawCircle(mx,my,11,p);
        for(int side=0;side<2;side++){
            c.save();if(side==1)c.scale(-1,1,150,0);
            leaf(c,6,0xff5778a4,1,86);
            leaf(c,3,sky,1,84);
            leaf(c,1,0xff9bb4d4,1,79);
            leaf(c,0,0xff5c779d,4,76);
            leaf(c,-2,silver,6,73);
            c.clipPath(shape);
            colour(side==0?0xff92afce:0xff7797bd);
            shape.reset();shape.moveTo(68,66);shape.lineTo(99,53);shape.lineTo(110,61);
            shape.lineTo(119,57);shape.lineTo(154,76);shape.lineTo(154,99);shape.lineTo(68,99);
            shape.close();c.drawPath(shape,p);
            colour(side==0?0xff496590:0xff344d77);
            shape.reset();shape.moveTo(69,59);shape.quadTo(101,64,154,83);
            shape.lineTo(154,98);shape.lineTo(69,98);shape.close();c.drawPath(shape,p);
            colour(0xff263a59);
            for(int i=0;i<12;i++){
                float x=81+i*3.9f,y=63+i*1.18f,h=4+(i*19%9)*(1-i/14f);
                shape.reset();shape.moveTo(x,y-h);shape.lineTo(x-3,y+6);shape.lineTo(x+3,y+6);
                shape.close();c.drawPath(shape,p);
            }
            c.restore();
        }
        colour(gold);shape.reset();shape.moveTo(186,73);shape.lineTo(195,71);
        shape.lineTo(201,97);shape.lineTo(195,93);shape.lineTo(192,100);shape.close();c.drawPath(shape,p);
        p.setStrokeWidth(.8f);c.drawLine(150,62,150,93,p);
        for(int i=0;i<chapter;i++)star(c,141+i*3,74+(float)Math.sin(i*2.7)*3,1.7f);
        c.restore();
    }
}
