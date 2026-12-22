package org.lingua.reader;

/** Same centred portrait crop in the preview and the offline JPEG. */
final class CoverLayout {
    final int width,height;
    final float left,top,right,bottom;
    CoverLayout(int w,int h,boolean fill){
        if(w<=0||h<=0)throw new IllegalArgumentException();
        int units=Math.max(1,Math.min(120,(int)Math.ceil(Math.max(w/7d,h/10d))));
        width=units*7;height=units*10;
        float x=(float)width/w,y=(float)height/h;
        float scale=fill?Math.max(x,y):Math.min(x,y);
        left=(width-w*scale)/2;top=(height-h*scale)/2;
        right=width-left;bottom=height-top;
    }
    static String terms(String title,String author){
        String q=(title.trim()+" "+author.trim()).trim();
        if(q.length()>180)q=q.substring(0,Character.isHighSurrogate(q.charAt(179))?179:180);
        return q;
    }
}
