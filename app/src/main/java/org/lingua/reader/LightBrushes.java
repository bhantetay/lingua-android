package org.lingua.reader;

import android.graphics.*;
import static java.lang.Math.*;

/** Small, reusable light shapes on one texture. The renderer can batch them
 * without submitting a separate gradient or tessellated path for every star. */
final class LightBrushes {
    private static final int[] STAR={0xfff9ead2,0xffd6dcff,0xffcad9ff,0xfff8eee5,
        0xffbcd4ff,0xffe3e8ff,0xffecf2ff,0xffe2eafe};
    private static final int[] GLOW={0xfff5a735,0xffffbf42,0xffffd477,0xff89ed49,0xff62ea76,0xffafffb4};
    private static final int[] CORE={0xffffebb1,0xffffe297,0xfffff0c2,0xffd4ff9e,0xffc4ffa1,0xffe8ff96};
    static final int HALO=8,DUST=9,LIGHT=10,BODY=16,WING=22;
    private static final class Sheet {
        final Bitmap image=Bitmap.createBitmap(512,160,Bitmap.Config.ARGB_8888);
        final Rect[] cells=new Rect[23];
        final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG);
        final Canvas c=new Canvas(image);
        Sheet(){
            for(int i=0;i<STAR.length;i++){
                cell(i,i*32,0,32);
                radial(new int[]{STAR[i],STAR[i],STAR[i]&0xffffff},new float[]{0,.41f,.92f});
            }
            cell(HALO,0,32,64);
            radial(new int[]{0xffe5ecff,0x768695ef,0x15758abc,0x00e3e9ff},new float[]{0,.17f,.54f,1});
            cell(DUST,64,32,64);
            radial(new int[]{0xffffecc4,0xbcffd89b,0x46ffd08a,0x00ffc47e},new float[]{0,.36f,.73f,1});
            for(int i=0;i<6;i++){
                int tint=GLOW[i]&0xffffff;
                cell(LIGHT+i,i*80,96,64);
                radial(new int[]{GLOW[i],tint|0xad000000,tint|0x45000000,tint|0x11000000,tint},
                    new float[]{0,.055f,.20f,.50f,1});
                cell(BODY+i,128+32*i,32,32);
                p.setShader(null);p.setColor(CORE[i]);c.drawOval(-.7f,-.96f,.7f,.96f,p);
            }
            cell(WING,320,32,64);
            p.setColor(0xfff9f4db);
            Path wing=new Path();
            wing.moveTo(.03f,-.05f);
            wing.cubicTo(.21f,-.48f,.69f,-.78f,.83f,-.49f);
            wing.cubicTo(1.01f,-.16f,.44f,-.08f,.03f,-.05f);
            wing.close();
            p.setAlpha(170);c.drawPath(wing,p);
            p.setStyle(Paint.Style.STROKE);p.setStrokeWidth(.072f);p.setAlpha(249);
            c.drawPath(wing,p);
            c.restore();image.prepareToDraw();
        }
        private void cell(int id,int x,int y,int size){
            if(id!=0)c.restore();
            cells[id]=new Rect(x,y,x+size,y+size);
            c.save();c.translate(x+size*.5f,y+size*.5f);c.scale(size*.5f,size*.5f);
        }
        private void radial(int[] colors,float[] stops){
            p.setShader(new RadialGradient(0,0,1,colors,stops,Shader.TileMode.CLAMP));
            c.drawCircle(0,0,1,p);
        }
    }
    private static final Sheet SHEET=new Sheet();
    private final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG);
    private final RectF dest=new RectF();
    void put(Canvas c,int id,float x,float y,float radius,int alpha){
        if(alpha<=1||radius<=0)return;
        paint.setAlpha(min(255,alpha));
        dest.set(x-radius,y-radius,x+radius,y+radius);
        c.drawBitmap(SHEET.image,SHEET.cells[id],dest,paint);
    }
    void star(Canvas c,int tint,float x,float y,float radius,int alpha){
        // Leave a soft edge at subpixel sizes so a drifting point never pops.
        float size=max(.89f,radius*1.48f);
        if(radius<.60f)alpha=round(alpha*radius*radius/.36f);
        put(c,tint,x,y,size,alpha);
    }
}
