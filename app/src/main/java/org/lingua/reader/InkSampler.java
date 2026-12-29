package org.lingua.reader;

import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.PorterDuff;
import android.text.Layout;
import android.text.Spanned;
import android.text.style.ReplacementSpan;
import android.util.SparseArray;
import android.view.View;
import java.lang.ref.WeakReference;
import java.util.WeakHashMap;
import static java.lang.Math.*;

/** Sample Android's own shaping, including marks, ligatures, wrapped titles
 * and ellipses. Reuse one line of scratch space, never a page-sized bitmap. */
final class InkSampler {
    interface Icon {int shapeId();}
    private static final int WIDTH=768,HEIGHT=112;
    private static final class Lines {
        final WeakReference<CharSequence> text;
        final SparseArray<InkEdge> edges=new SparseArray<>();
        final int width;
        final float size;
        Lines(Layout l){
            text=new WeakReference<>(l.getText());
            width=l.getWidth();size=l.getPaint().getTextSize();
        }
    }
    private final WeakHashMap<Layout,Lines> cache=new WeakHashMap<>();
    private final android.util.LongSparseArray<InkEdge> icons=new android.util.LongSparseArray<>();
    private final float density;
    private Bitmap bitmap;
    private Canvas canvas;
    private int[] pixels;

    InkSampler(float density){this.density=density;}
    InkEdge line(Layout layout,int i){
        Lines lines=cache.get(layout);
        if(lines==null||lines.text.get()!=layout.getText()||lines.width!=layout.getWidth()
                ||lines.size!=layout.getPaint().getTextSize()){
            lines=new Lines(layout);cache.put(layout,lines);
        }
        InkEdge edge=lines.edges.get(i);
        if(edge!=null)return edge;
        int from=layout.getLineStart(i),end=layout.getLineEnd(i);
        if(end-from>512)return null;
        if(layout.getText() instanceof Spanned spans&&spans.getSpans(from,end,ReplacementSpan.class).length>0)return null;
        int top=layout.getLineTop(i),left=(int)floor(layout.getLineLeft(i));
        edge=sample(layout,null,left,top,(int)ceil(layout.getLineRight(i))-left,layout.getLineBottom(i)-top);
        if(edge!=null){
            if(lines.edges.size()>=64)lines.edges.clear();
            lines.edges.put(i,edge);
        }
        return edge;
    }
    InkEdge icon(View view){
        long key=((long)((Icon)view).shapeId()<<32)^((long)view.getWidth()<<16)^view.getHeight();
        InkEdge edge=icons.get(key);
        if(edge==null){
            edge=sample(null,view,0,0,view.getWidth(),view.getHeight());
            if(edge!=null)icons.put(key,edge);
        }
        return edge;
    }
    private InkEdge sample(Layout layout,View icon,int x,int y,int w,int h){
        if(w<=0||h<=0||w>960*density||h>112*density)return null;
        float scale=min(min(1,1.5f/density),min(WIDTH/(float)w,HEIGHT/(float)h));
        int width=min(WIDTH,(int)ceil(w*scale)),height=min(HEIGHT,(int)ceil(h*scale));
        if(bitmap==null){
            bitmap=Bitmap.createBitmap(WIDTH,HEIGHT,Bitmap.Config.ARGB_8888);
            pixels=new int[WIDTH*HEIGHT];
            canvas=new Canvas(bitmap);
        }
        canvas.save();
        try{
            canvas.clipRect(0,0,width,height);
            canvas.drawColor(Color.TRANSPARENT,PorterDuff.Mode.CLEAR);
            canvas.scale(scale,scale);canvas.translate(-x,-y);
            if(layout!=null)layout.draw(canvas);else icon.draw(canvas);
            bitmap.getPixels(pixels,0,width,0,0,width,height);
            return new InkEdge(pixels,width,height,1/(scale*density));
        }finally{
            canvas.drawColor(Color.TRANSPARENT,PorterDuff.Mode.CLEAR);
            java.util.Arrays.fill(pixels,0,width*height,0);
            canvas.restore();
        }
    }
}
