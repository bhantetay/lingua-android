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
        phases.put(phase,surface.render(LunarPhase.waning(phase/100.)));
    }
    private volatile int latest=-1;
    private boolean busy;
    void request(View host,int phase){
        latest=phase;
        if(busy||get(phase)!=null)return;
        busy=true;
        AssetManager assets=host.getContext().getApplicationContext().getAssets();
        WeakReference<View> ref=new WeakReference<>(host);
        worker.execute(()->{
            int wanted=latest;
            load(assets,wanted);
            if(wanted<=10){load(assets,1);load(assets,0);load(assets,100);}
            View v=ref.get();
            if(v!=null)v.post(()->{busy=false;if(v.isShown())v.invalidate();});
        });
    }
}
