package org.lingua.reader;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.text.style.ReplacementSpan;

/** A short, low-contrast rule that scales with the reading font. */
final class ThaiBar extends ReplacementSpan {
    @Override public int getSize(Paint p,CharSequence text,int start,int end,Paint.FontMetricsInt fm){
        return Math.round(p.getTextSize()*.27f);
    }
    @Override public void draw(Canvas canvas,CharSequence text,int start,int end,float x,int top,int baseline,int bottom,Paint p){
        float size=p.getTextSize(),mid=x+getSize(p,text,start,end,null)/2f;
        Paint rule=new Paint(Paint.ANTI_ALIAS_FLAG);
        rule.setColor(p.getColor());rule.setAlpha(105);
        rule.setStrokeWidth(Math.max(1,size*.044f));rule.setStrokeCap(Paint.Cap.ROUND);
        canvas.drawLine(mid,baseline-size*.56f,mid,baseline-size*.08f,rule);
    }
}
