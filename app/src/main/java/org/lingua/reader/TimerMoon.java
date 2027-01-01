package org.lingua.reader;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.util.LruCache;
import android.view.View;
import java.lang.ref.WeakReference;
import java.util.concurrent.*;

/** Only the visible phase and a handful of recent images. No full 101-frame atlas. */
final class TimerMoon {
    private static final LruCache<Integer,Bitmap> phases=new LruCache<>(8);
    private static final ExecutorService worker=Executors.newSingleThreadExecutor();
    private static MoonSurface surface;
    static Bitmap get(int phase){return phases.get(phase);}
    static synchronized void load(AssetManager assets,int phase){
        if(get(phase)!=null)return;
        if(surface==null)surface=new MoonSurface(assets);
        phases.put(phase,surface.renderTimer(LunarPhase.waning(phase/100.)));
    }
    private volatile int latest=-1;
    private boolean busy;
    void request(View host,float progress,boolean ending,boolean cameo){
        int phase=Math.min(99,(int)(progress*100));
        latest=phase;
        if(busy)return;
        boolean tail=ending||phase<=7;
        if(get(phase)!=null&&get(phase+1)!=null
                &&(phase==0||get(phase-1)!=null)&&(phase==99||get(phase+2)!=null)
                &&(!tail||(get(0)!=null&&get(1)!=null&&(!cameo||get(100)!=null))))return;
        busy=true;
        AssetManager assets=host.getContext().getApplicationContext().getAssets();
        WeakReference<View> ref=new WeakReference<>(host);
        worker.execute(()->{
            int wanted=latest;
            load(assets,wanted);load(assets,wanted+1);
            if(wanted>0)load(assets,wanted-1);
            if(wanted<99)load(assets,wanted+2);
            if(ending||wanted<=7){load(assets,1);load(assets,0);if(cameo)load(assets,100);}
            View v=ref.get();
            if(v!=null)v.post(()->{busy=false;if(v.isShown())v.invalidate();});
        });
    }
}
