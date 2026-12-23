package org.lingua.reader;

import android.content.Context;
import android.graphics.Bitmap;
import android.view.*;
import android.webkit.*;
import org.json.*;
import java.util.concurrent.*;
import java.util.function.*;

/** Read the image under a deliberate tap. No JavaScript bridge or automated browsing. */
final class ImagePickerWeb extends WebView {
    private final ExecutorService executor;
    private final Consumer<String> hint;
    private final BiConsumer<Bitmap,String> preview;
    private final int slop;
    private float startX,startY;
    private boolean moved,closed;
    private int sequence,load;
    private boolean retried;
    private String initial;
    private static final String READY="Boolean(document.body && (document.body.innerText.trim() || document.querySelector('input, img, canvas, iframe')))";
    void start(String address){
        initial=address;retried=false;sequence++;
        hint.accept("Loading pictures…");loadUrl(address);
    }
    private void checkPage(int request){
        if(closed||request!=load||!ImageSearch.page(getUrl()))return;
        evaluateJavascript(READY,visible->{
            if(closed||request!=load)return;
            if("true".equals(visible)){
                if(fetch==null)hint.accept("Tap a picture to preview it");
            }else if(!retried){
                retried=true;hint.accept("Trying again…");loadUrl(initial);
            }else hint.accept("No pictures loaded. Tap retry or use Browser.");
        });
    }
    private Future<?> fetch;

    @android.annotation.SuppressLint("SetJavaScriptEnabled")
    ImagePickerWeb(Context context,ExecutorService executor,Consumer<String> hint,BiConsumer<Bitmap,String> preview){
        super(context);
        this.executor=executor;this.hint=hint;this.preview=preview;
        slop=ViewConfiguration.get(context).getScaledTouchSlop();
        WebSettings settings=getSettings();
        settings.setAllowContentAccess(false);settings.setAllowFileAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setDomStorageEnabled(true);settings.setJavaScriptEnabled(true);
        setWebViewClient(new WebViewClient(){
            @Override public boolean shouldOverrideUrlLoading(WebView view,WebResourceRequest req){
                if(!req.isForMainFrame()||ImageSearch.navigation(req.getUrl().toString()))return false;
                hint.accept("Use Browser to open other sites.");
                return true;
            }
            @Override public void onPageStarted(WebView view,String url,Bitmap icon){
                load++;
                if(!ImageSearch.page(url))hint.accept("Google Images");
            }
            @Override public void onPageFinished(WebView view,String url){
                int request=load;
                postDelayed(()->checkPage(request),950);
            }
            @Override public void onReceivedHttpError(WebView view,WebResourceRequest request,WebResourceResponse response){
                if(request.isForMainFrame()&&!closed)hint.accept("Google is unavailable. Try Browser.");
            }
            @Override public void onReceivedError(WebView v,WebResourceRequest request,WebResourceError error){
                if(request.isForMainFrame()&&!closed)hint.accept("Couldn’t load pictures. Try the browser.");
            }
        });
    }
    void closePicker(){
        closed=true;sequence++;
        if(fetch!=null)fetch.cancel(true);
        stopLoading();
        if(getParent() instanceof ViewGroup)((ViewGroup)getParent()).removeView(this);
        destroy();
    }
    private boolean current(int id){return !closed&&id==sequence&&isAttachedToWindow();}
    private String hit;
    private boolean released,previewShown;
    private void select(int id){
        if(!released||moved||hit==null||hit.equals("null")||!current(id))return;
        try{
            JSONArray info=new JSONArray(hit);
            String small=info.getString(0);
            if(!ImageSearch.image(small))return;
            hint.accept("Opening picture…");
            if(info.getInt(1)>=520||info.getBoolean(2))open(id,small,"");
            else larger(id,small,info.getString(3),0);
        }catch(JSONException ignored){}
    }
    @Override public boolean dispatchTouchEvent(MotionEvent event){
        int action=event.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            startX=event.getX();startY=event.getY();moved=false;sequence++;
            hit=null;released=false;
            // A rapid close can remove the viewer before the WebView evaluates
            // the hit test. Forward the toolbar tap to Google only.
            boolean toolbar=PictureMatch.viewerControl(previewShown,getWidth()-startX,startY,
                    getResources().getDisplayMetrics().density);
            previewShown=false;
            if(!toolbar&&getWidth()>0&&ImageSearch.page(getUrl())){
                int id=sequence;
                String js="(()=>{let v=window.visualViewport,w=v?v.width:innerWidth,x="+(startX/getWidth())+
                    "*w+(v?v.offsetLeft:0),y="+(startY/getWidth())+"*w+(v?v.offsetTop:0);"+HIT;
                evaluateJavascript(js,result->{
                    if(current(id)){hit=result;select(id);}
                });
            }
            if(fetch!=null)fetch.cancel(true);
            hint.accept("Tap a picture to preview it");
        }
        if(event.getPointerCount()!=1||Math.hypot(event.getX()-startX,event.getY()-startY)>slop)moved=true;
        if(action==MotionEvent.ACTION_UP&&!moved&&event.getEventTime()-event.getDownTime()<ViewConfiguration.getLongPressTimeout()
                &&getWidth()>0&&ImageSearch.page(getUrl())){
            released=true;select(sequence);
        }
        return super.dispatchTouchEvent(event);
    }
    private static final String HIT="""
        // Google keeps the grid mounted below its viewer. Never tap through
        // a close button, toolbar, unrelated panel or a smaller foreground image.
        const stack=document.elementsFromPoint(x,y),top=stack[0];
        if(!top)return null;
        const control=top.closest('button,a,[role="button"],[role="link"],input,svg');
        const box=(control||top).getBoundingClientRect();
        if(box.width<65||box.height<55)return null;
        for(let img of stack){
            if(img.tagName!=='IMG')continue;
            const style=getComputedStyle(img);
            if(style.visibility!=='visible'||Number(style.opacity)<.1)continue;
            let r=img.getBoundingClientRect();
            if(r.width<65||r.height<55||x<r.left||x>r.right||y<r.top||y>r.bottom||!img.naturalWidth)return null;
            if(control&&!control.contains(img))return null;
            if(!top.contains(img)){
                const overlap=Math.max(0,Math.min(r.right,box.right)-Math.max(r.left,box.left))*
                    Math.max(0,Math.min(r.bottom,box.bottom)-Math.max(r.top,box.top));
                if(overlap<.85*Math.max(r.width*r.height,box.width*box.height))return null;
            }
            let src=img.currentSrc||img.src;
            if(src.length>3000000)continue;
            return [src,Math.max(img.naturalWidth,img.naturalHeight),r.width>innerWidth*.74,(img.alt||'').slice(0,300)];
        }
        return null})()
        """;
    // Google normally opens its larger viewer after the original tap. Prefer a matching
    // visible photo and fall back to the actual tapped thumbnail if the viewer changes.
    private static final String LARGE="""
        (()=>{let best=null,score=0;
        for(let img of document.images){
            let r=img.getBoundingClientRect(),src=img.currentSrc||img.src;
            if(r.width<innerWidth*.60||r.height<100||r.bottom<100||r.top>innerHeight*.54||
               !src.startsWith('https://')||src.length>8192||!img.complete||img.naturalWidth<1)continue;
            let area=r.width*r.height;
            if(area>score){score=area;best=[src,(img.alt||'').slice(0,300),Math.max(img.naturalWidth,img.naturalHeight)]}
        }
        return best})()
        """;
    private void larger(int id,String small,String alt,int attempt){
        postDelayed(()->{
            if(!current(id))return;
            if(!ImageSearch.page(getUrl())){open(id,small,"");return;}
            evaluateJavascript(LARGE,value->{
                if(!current(id))return;
                try{
                    JSONArray info=new JSONArray(value);
                    String src=info.getString(0),label=info.getString(1);
                    if(!src.equals(small)&&ImageSearch.image(src)&&info.getInt(2)>=350
                            &&(alt.isEmpty()||label.isEmpty()||label.equals(alt)||label.contains(alt)||alt.contains(label))){
                        open(id,src,small);return;
                    }
                }catch(JSONException ignored){}
                if(attempt<7)larger(id,small,alt,attempt+1);
                else open(id,small,"");
            });
        },attempt==0?240:320);
    }
    private static int[] signature(Bitmap image){
        Bitmap tiny=Bitmap.createScaledBitmap(image,24,24,true);
        int[] pixels=new int[24*24];
        tiny.getPixels(pixels,0,24,0,0,24,24);
        if(tiny!=image)tiny.recycle();
        return pixels;
    }
    private void open(int id,String address,String fallback){
        fetch=executor.submit(()->{
            String selected=fallback.isEmpty()?address:fallback;
            try{
                Bitmap original=PictureStore.web(selected);
                if(!fallback.isEmpty()&&!Thread.currentThread().isInterrupted()){
                    try{
                        Bitmap candidate=PictureStore.web(address);
                        if(candidate.getWidth()>original.getWidth()&&candidate.getHeight()>original.getHeight()
                                &&PictureMatch.matches(signature(original),signature(candidate))){
                            original.recycle();deliver(id,address,candidate);return;
                        }
                        candidate.recycle();
                    }catch(Exception ignored){}
                }
                deliver(id,selected,original);
            }catch(Exception ignored){
                post(()->{if(current(id))hint.accept("Couldn’t open this picture. Try another.");});
            }
        });
    }
    private void deliver(int id,String address,Bitmap bitmap){
        post(()->{
            if(!current(id))return;
            hint.accept("Tap a picture to preview it");
            sequence++;
            hit=null;released=false;previewShown=true;
            preview.accept(bitmap,address.startsWith("https://")?address:"");
        });
    }
}
