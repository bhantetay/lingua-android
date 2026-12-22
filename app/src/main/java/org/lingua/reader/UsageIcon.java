package org.lingua.reader;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import androidx.core.graphics.PathParser;

final class UsageIcon extends View {
    private final Path shape;
    private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    public UsageIcon(Context context){this(context,UsageLabels.SPOKEN,Color.GRAY);}
    UsageIcon(Context context,UsageLabels kind,int color){
        super(context);
        shape=PathParser.createPathFromPathData(kind.path);
        pen.setColor(color);pen.setStrokeWidth(1.65f);pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeJoin(Paint.Join.ROUND);pen.setStrokeCap(Paint.Cap.ROUND);
    }
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        canvas.save();canvas.scale(getWidth()/24f,getHeight()/24f);
        canvas.drawPath(shape,pen);canvas.restore();
    }
}
