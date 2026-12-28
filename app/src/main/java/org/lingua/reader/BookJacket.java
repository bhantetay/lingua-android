package org.lingua.reader;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.widget.FrameLayout;

/** Draw the crease and paper edge on the artwork itself, including photographic covers. */
final class BookJacket extends FrameLayout {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    final String bookId;
    private final float density;
    private LinearGradient binding;
    public BookJacket(Context context){this(context,null);}
    BookJacket(Context context,String bookId){
        super(context);this.bookId=bookId;
        density=getResources().getDisplayMetrics().density;
        setClipToOutline(true);
    }
    @Override protected void onSizeChanged(int w,int h,int oldW,int oldH){
        super.onSizeChanged(w,h,oldW,oldH);
        binding=new LinearGradient(0,0,Math.max(1,Math.min(16*density,w*.13f)),0,
                new int[]{0x58000000,0x06ffffff,0x36ffffff,0x35000000,0x0f000000,0x00000000},
                new float[]{0,.12f,.29f,.38f,.52f,1},Shader.TileMode.CLAMP);
    }
    @Override protected void dispatchDraw(Canvas c){
        super.dispatchDraw(c);
        paint.setAlpha(255);
        paint.setShader(binding);
        c.drawRect(0,0,getWidth(),getHeight(),paint);
        paint.setShader(null);
        paint.setColor(0x44000000);
        c.drawRect(0,getHeight()-density,getWidth(),getHeight(),paint);
        paint.setColor(0x38ffffff);
        c.drawRect(0,0,getWidth(),density*.55f,paint);
        c.drawRect(getWidth()-density*.5f,0,getWidth(),getHeight(),paint);
    }
}
