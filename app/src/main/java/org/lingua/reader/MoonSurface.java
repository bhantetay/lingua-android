package org.lingua.reader;

import android.content.res.AssetManager;
import android.graphics.*;
import java.io.*;
import static java.lang.Math.*;

/** Project the near side once. Only the light direction changes during the month.
 * Source maps and credits are packaged with the app. All large work runs off the UI thread. */
final class MoonSurface {
    private static final int N=192;
    private final byte[] albedo=new byte[N*N],height=new byte[N*N];

    MoonSurface(AssetManager assets){
        try{
            project(assets,"lroc_color_2k.jpg",albedo);
            project(assets,"ldem_3_8bit.jpg",height);
        }catch(IOException missing){
            // A smooth, correctly phased moon still works without the optional maps.
            java.util.Arrays.fill(albedo,(byte)184);
            java.util.Arrays.fill(height,(byte)100);
        }
    }
    private void project(AssetManager assets,String file,byte[] dest)throws IOException{
        Bitmap map;
        try(InputStream stream=assets.open("moon/"+file)){
            BitmapFactory.Options opt=new BitmapFactory.Options();
            opt.inSampleSize=file.startsWith("lroc")?2:1;
            map=BitmapFactory.decodeStream(stream,null,opt);
        }
        if(map==null)throw new IOException(file);
        int w=map.getWidth(),h=map.getHeight();
        int[] row=new int[w];
        for(int j=0;j<N;j++){
            double y=(j+.5)*2/N-1;
            int v=(int)(h*(.5+asin(y)/PI));
            map.getPixels(row,0,w,0,v,w,1);
            for(int i=0;i<N;i++){
                double x=(i+.5)*2/N-1,z=sqrt(max(0,1-x*x-y*y));
                int u=(int)(w*(.5+atan2(x,z)/(2*PI)));
                dest[j*N+i]=(byte)Color.green(row[u]);
            }
        }
        map.recycle();
    }
    Bitmap render(LunarPhase phase){return render(phase,false);}
    Bitmap renderTimer(LunarPhase phase){return render(phase,true);}
    private Bitmap render(LunarPhase phase,boolean timer){
        int[] out=new int[N*N];
        double sz=2*phase.lit-1,sx=copySign(sqrt(max(0,1-sz*sz)),PI-phase.angle);
        for(int j=0;j<N;j++)for(int i=0;i<N;i++){
            int k=j*N+i;
            double x=(i+.5)*2/N-1,y=(j+.5)*2/N-1,r2=x*x+y*y;
            if(r2>1)continue;
            double z=sqrt(1-r2);
            double slope=((height[j*N+min(i+1,N-1)]&255)-(height[j*N+max(i-1,0)]&255))*.0022;
            double light=sz*z+sx*x;
            // Relief roughens the terminator. Grazing light fades across the
            // highlands. The unlit side takes on the colour of the sky.
            double incidence=max(0,light-slope*(sx-x*light)*z);
            double day=min(1,incidence*10);
            double rock=max(.39,min(1.08,((albedo[k]&255)-54)/153.));
            double silver=rock*(.31+.69*sqrt(incidence))*(.84+.16*z);
            double a=(.075+.925*day)*min(1,(1-r2)*N*.30);
            int red=min(255,(int)(69+day*(174*silver-2)));
            int green=min(255,(int)(86+day*(166*silver-9)));
            int blue=min(255,(int)(109+day*(145*silver-3)));
            if(timer&&day<1){
                // In a tiny dial the shadow needs its own earthlight. Keep the
                // same maria and relief in register as the terminator passes.
                double terrain=max(-1,min(1,((albedo[k]&255)-163)/55.+slope*2));
                double shade=(.65+.35*z)*(25+19*terrain);
                double dark=1-day;
                a=(1-.08*dark)*min(1,(1-r2)*N*.30);
                red=(int)(red*day+(13+shade)*dark);
                green=(int)(green*day+(19+shade*1.06)*dark);
                blue=(int)(blue*day+(29+shade*1.16)*dark);
            }
            out[k]=Color.argb((int)(a*255),red,green,blue);
        }
        Bitmap result=Bitmap.createBitmap(out,N,N,Bitmap.Config.ARGB_8888);
        result.prepareToDraw();
        return result;
    }
    // The 14dp chooser illustration stays synchronous and does not load the maps.
    static void miniature(Canvas c,Paint p,LunarPhase phase,float x,float y,float r){
        Path lit=new Path();
        lit.addArc(new RectF(-r,-r,r,r),-90,180);
        float w=(float)(r*abs(1-2*phase.lit));
        if(w<.001f)lit.lineTo(0,-r);
        else lit.arcTo(new RectF(-w,-r,w,r),90,phase.lit<.5?-180:180);
        lit.close();c.save();c.translate(x,y);c.rotate(-12);
        if(phase.angle>PI)c.scale(-1,1);
        p.setColor(0xffdae7fc);c.drawPath(lit,p);c.restore();
    }
}
