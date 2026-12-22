package org.lingua.reader;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.view.View;

/** A small landscape for books without artwork. The adjoining label owns the title. */
final class ShelfCover extends View {
    private static final int[][] PALETTES = {
        {0xff355887, 0xffffbd87, 0xff9a737c, 0xff574f70, 0xff243654},
        {0xff863f42, 0xffffcf83, 0xffcf7752, 0xff924749, 0xff482c42},
        {0xff20446a, 0xff9ad3e4, 0xff6293b7, 0xff3a628f, 0xff192e51},
        {0xff53396d, 0xffffc1ab, 0xffb67791, 0xff754f75, 0xff342449}
    };
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path ridge = new Path();
    private final LinearGradient sky;
    private final int[] colors;
    private final boolean mirror;

    private static int[] illustration(String id) {
        return PALETTES["sample-thai".equals(id) ? 0 : Math.floorMod(id.hashCode(), PALETTES.length)];
    }

    static int seed(String id) {
        int[] colours = illustration(id);
        return CoverPalette.sample(new int[]{colours[0], colours[0], colours[1], colours[2], colours[3], colours[4]});
    }

    ShelfCover(Context context, String id) {
        super(context);
        int seed = id.hashCode();
        colors = illustration(id);
        mirror = (seed & 4) != 0;
        sky = new LinearGradient(0, 0, 0, 101, colors[0], colors[1], Shader.TileMode.CLAMP);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override protected void onDraw(Canvas c) {
        c.save();
        c.scale(getWidth()/100f, getHeight()/148f);
        c.save();
        if (mirror) { c.translate(100, 0); c.scale(-1, 1); }
        paint.setShader(sky);
        c.drawRect(0, 0, 100, 148, paint);
        paint.setShader(null);
        paint.setColor(0xffffe3ab);
        c.drawCircle(66, 62, 21, paint);
        paint.setColor(colors[4]);
        paint.setStrokeWidth(1.3f);
        for (int i=0; i<3; i++) {
            float x=18+i*9, y=i==1 ? 34 : 42-i*2;
            c.drawLine(x,y,x+4,y+2,paint);
            c.drawLine(x+4,y+2,x+8,y-1,paint);
        }
        for (int layer=0; layer<3; layer++) {
            ridge.reset();
            ridge.moveTo(0,148);
            for (int x=0; x<=100; x++) {
                float y=(float)(78+layer*22+11*Math.sin(x*.046+layer*2.4)
                        +3*Math.sin(x*.115+layer)+Math.sin(x*.49));
                ridge.lineTo(x,y);
            }
            ridge.lineTo(100,148);
            ridge.close();
            paint.setColor(colors[layer+2]);
            c.drawPath(ridge,paint);
        }
        c.restore();
        paint.setColor(0x38000000);
        c.drawRect(0,0,6,148,paint);
        paint.setColor(0x45ffffff);
        c.drawRect(6,0,7,148,paint);
        c.restore();
    }
}
