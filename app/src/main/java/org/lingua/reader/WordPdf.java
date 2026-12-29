package org.lingua.reader;

import android.graphics.*;
import android.graphics.pdf.PdfDocument;
import android.text.*;
import java.io.*;
import java.util.List;

/** A4 pages in points. StaticLayout preserves shaping and breaks at complete lines. */
final class WordPdf {
    private static final int INK=0xff202931,BLUE=0xff335986,MUTED=0xff566471,WIDTH=503,BOTTOM=786;
    private final PdfDocument doc=new PdfDocument();
    private PdfDocument.Page page;
    private int y,number;
    private TextPaint font(int size,int color,boolean bold){
        TextPaint paint=new TextPaint(Paint.ANTI_ALIAS_FLAG);
        paint.setTextSize(size);paint.setColor(color);
        paint.setTypeface(Typeface.create("sans-serif",bold?Typeface.BOLD:Typeface.NORMAL));
        return paint;
    }
    private void next(){
        if(page!=null)doc.finishPage(page);
        page=doc.startPage(new PdfDocument.PageInfo.Builder(595,842,++number).create());
        Canvas c=page.getCanvas();
        c.drawText("SerenReader",46,43,font(14,BLUE,true));
        c.drawText("Personal dictionary",158,43,font(12,INK,false));
        c.drawLine(46,55,549,55,font(10,BLUE,false));
        c.drawText("Page "+number,46,816,font(10,MUTED,false));
        y=70;
    }
    private void block(String value,int size,int color,boolean bold){
        if(value.isEmpty())return;
        StaticLayout layout=StaticLayout.Builder.obtain(value,0,value.length(),font(size,color,bold),WIDTH)
            .setIncludePad(true).setLineSpacing(2,1).build();
        int first=0;
        while(first<layout.getLineCount()){
            int top=layout.getLineTop(first);
            if(y+layout.getLineBottom(first)-top>BOTTOM)next();
            int last=first;
            while(last+1<layout.getLineCount()&&y+layout.getLineBottom(last+1)-top<=BOTTOM)last++;
            int height=layout.getLineBottom(last)-top;
            Canvas canvas=page.getCanvas();canvas.save();
            canvas.clipRect(46,y,549,y+height);canvas.translate(46,y-top);
            layout.draw(canvas);canvas.restore();y+=height+2;first=last+1;
        }
    }
    private String join(String... values){
        StringBuilder result=new StringBuilder();
        for(String v:values)if(!v.isEmpty()){if(result.length()>0)result.append("   ·   ");result.append(v);}
        return result.toString();
    }
    void write(OutputStream out,List<String[]> entries)throws IOException{
        try{
            next();
            block(entries.size()==1?"1 entry":entries.size()+" entries",11,MUTED,false);y+=10;
            for(String[] f:entries){
                if(y+112>BOTTOM)next();
                block(f[0],17,INK,true);
                block(join(f[1],f[2],f[5]+" → "+f[6]),11,BLUE,false);
                String[] scopes=f[16].split("\n",-1);
                java.util.List<String> meanings=PersonalLexicon.meanings(f[4]);
                int primary=meanings.indexOf(f[3]);
                block(f[3]+(primary>=0&&primary<scopes.length?EntryText.suffix(scopes[primary]):""),13,INK,true);
                for(int i=0;i<meanings.size();i++)if(i!=primary)
                    block(meanings.get(i)+(i<scopes.length?EntryText.suffix(scopes[i]):""),12,INK,false);
                if(!f[13].isEmpty())block("Dictionary form   "+f[13],11,MUTED,false);
                if(!f[15].isEmpty())block("Thai reading   "+f[15],11,MUTED,false);
                block(f[7],11,MUTED,false);
                if(!f[9].isEmpty())block("Notes   "+f[9],11,INK,false);
                block(join(f[8],f[10],f[14]),9,MUTED,false);
                y+=7;
                if(y<BOTTOM)page.getCanvas().drawLine(46,y,549,y,font(10,0xffd2d9e1,false));
                y+=11;
            }
            doc.finishPage(page);page=null;doc.writeTo(out);
        }finally{
            if(page!=null)doc.finishPage(page);
            doc.close();
        }
    }
}
