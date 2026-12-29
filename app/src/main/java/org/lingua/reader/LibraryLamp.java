package org.lingua.reader;

import android.graphics.*;
import static java.lang.Math.*;

/** A brass oil lamp in the distance. Coordinates are relative to its foot.
 * A change in the wick warms its own pool of light, never the entire page. */
final class LibraryLamp {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path chimney=new Path(),flame=new Path();
    private final Shader glow=new RadialGradient(0,0,1,
        new int[]{0xffff9633,0xf6ff892c,0x7eea7226,0x2ed95a20,0x00dc491d},
        new float[]{0,.08f,.38f,.68f,1},Shader.TileMode.CLAMP);
    private final Shader brass=new LinearGradient(-14,0,14,0,
        new int[]{0xff34201b,0xff94512b,0xffefb361,0xff66361d,0xff321e1b},null,Shader.TileMode.CLAMP);
    private final Shader fire=new LinearGradient(0,0,0,-18,
        new int[]{0xffff9b24,0xffffed94,0xffffa638},null,Shader.TileMode.CLAMP);
    LibraryLamp(){
        chimney.moveTo(-6,-23);
        chimney.cubicTo(-18,-37,-5,-40,-6,-60);
        chimney.quadTo(0,-61,6,-60);
        chimney.cubicTo(5,-40,18,-37,6,-23);
        chimney.close();
        flame.moveTo(0,0);
        flame.cubicTo(-7,-2,-1,-12,0,-18);
        flame.cubicTo(2,-11,8,-1,0,0);
    }
    private void fill(int rgb,float alpha){
        paint.setShader(null);paint.setStyle(Paint.Style.FILL);
        paint.setColor(rgb);paint.setAlpha(round(alpha));
    }
    void draw(Canvas c,float x,float y,float scale,float wide,float alpha,float clearance,double time,boolean far){
        if(alpha<.01f)return;
        double t=far?time*.77+14:time;
        float lean=(float)(.68*sin(t*.83)+.29*sin(t*1.47+2.1));
        float heat=(float)(.48*sin(t*.61+1.4)+.28*sin(t*1.18)+.21*sin(t*2.07));
        c.save();c.translate(x,y);c.scale(scale,scale);
        c.save();c.translate(lean*1.4f,-36-heat);
        c.scale(wide*(1+.055f*heat),wide*.77f);
        paint.setShader(glow);paint.setStyle(Paint.Style.FILL);paint.setAlpha(round(alpha*(10+clearance*(25+4*heat))));
        c.drawCircle(0,0,1,paint);c.restore();
        alpha*=.025f+.975f*clearance;
        // Foot, stem, oil reservoir, wick and the rim of the chimney.
        fill(0xff1a110e,alpha*149);c.drawOval(-25,-3,25,2,paint);
        paint.setShader(brass);paint.setAlpha(round(alpha*79));
        c.drawOval(-14,-6,14,0,paint);
        c.drawRect(-3,-13,3,-4,paint);
        c.drawOval(-12,-21,12,-10,paint);
        c.drawRoundRect(-9,-26,9,-20,2,2,paint);
        fill(0xffffac55,alpha*11);c.drawPath(chimney,paint);
        paint.setStyle(Paint.Style.STROKE);paint.setStrokeWidth(1.35f);
        paint.setAlpha(round(alpha*55));c.drawPath(chimney,paint);
        c.drawOval(-6,-61,6,-59,paint);
        c.drawLine(-8,-39,-6,-47,paint);
        fill(0xff251715,alpha*150);c.drawRect(-2,-32,2,-25,paint);
        c.translate(0,-29);
        c.skew(.21f*lean,0);c.scale(1-.14f*heat,1+.21f*heat);
        paint.setShader(fire);paint.setAlpha(round(alpha*(133+18*heat)));
        c.drawPath(flame,paint);
        c.restore();
    }
}
