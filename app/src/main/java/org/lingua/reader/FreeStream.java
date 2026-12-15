package org.lingua.reader;

import org.json.*;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.function.BiConsumer;

/** One reader action, at most two zero-price OpenRouter attempts. */
final class FreeStream {
    private final BiConsumer<String,String> progress;
    private volatile boolean cancelled;
    private volatile HttpURLConnection connection;
    volatile String route,reported="";
    String attribution(){return reported.isEmpty()?route:reported;}
    FreeStream(String model,BiConsumer<String,String> listener){route=model;progress=listener;}
    void cancel(){
        cancelled=true;
        HttpURLConnection pending=connection;
        if(pending!=null)new Thread(pending::disconnect,"Cancel lookup").start();
    }
    void check() throws InterruptedIOException {
        if(cancelled||Thread.currentThread().isInterrupted())throw new InterruptedIOException("Stopped");
    }
    String read(HttpURLConnection con,String model,byte[] payload) throws Exception {
        check();
        if(!PersonalLexicon.freeRoute("OpenRouter",model))throw new IOException("Free models only");
        connection=con;reported="";
        try{
            check();
            if(!model.equals(route)){route=model;progress.accept(route,"");}
            return consume(con,payload);
        }finally{connection=null;}
    }
    private String consume(HttpURLConnection con,byte[] payload) throws Exception {
        con.setConnectTimeout(6000);con.setReadTimeout(14000);
        con.setRequestProperty("Accept","text/event-stream");
        try(OutputStream out=con.getOutputStream()){out.write(payload);}
        int code=con.getResponseCode();
        if(code==429)throw new QuickLookup.Retry("Free rate limit reached. Try again later.");
        if(code==408||code==404||code>=500)throw new QuickLookup.Retry("Free model unavailable (HTTP "+code+").");
        if(code!=200)throw new IOException("OpenRouter returned HTTP "+code+". Check the free model and key.");
        StringBuilder result=new StringBuilder();
        long last=0,begin=System.nanoTime();
        int size=0;
        try(BufferedReader reader=new BufferedReader(new InputStreamReader(con.getInputStream(),StandardCharsets.UTF_8))){
            for(String line;(line=reader.readLine())!=null;){
                check();
                if((size+=line.length()+1)>512000||System.nanoTime()-begin>20_000_000_000L)throw new QuickLookup.Retry();
                if(!line.startsWith("data:"))continue;
                String data=line.substring(5).trim();
                if(data.equals("[DONE]")){
                    String value=QuickLookup.clean(result.toString());
                    if(value.isEmpty())throw new QuickLookup.Retry("The free model returned no usable text.");
                    return value;
                }
                JSONObject event=new JSONObject(data);
                if(!event.isNull("error"))throw new QuickLookup.Retry("The provider interrupted this answer.");
                String id=event.optString("model","");
                if(id.length()<=160&&id.matches("[a-zA-Z0-9._-]+/[a-zA-Z0-9._:-]+")&&!QuickLookup.ROUTER.equals(id))reported=id;
                JSONArray choices=event.optJSONArray("choices");
                if(choices==null||choices.length()==0)continue;
                JSONObject choice=choices.getJSONObject(0);
                if("length".equals(choice.optString("finish_reason")))throw new QuickLookup.Retry("The model reached its answer limit.");
                if(!choice.isNull("finish_reason")&&!"stop".equals(choice.optString("finish_reason")))throw new QuickLookup.Retry();
                JSONObject delta=choice.optJSONObject("delta");
                if(delta==null||delta.isNull("content"))continue;
                result.append(delta.getString("content"));
                if(result.length()>4800)throw new QuickLookup.Retry();
                long now=System.nanoTime();
                if(last==0||now-last>65_000_000L){
                    String partial=QuickLookup.clean(result.toString());
                    if(!partial.isEmpty()){progress.accept(route,partial);last=now;}
                }
            }
        }catch(JSONException malformed){throw new QuickLookup.Retry();}
        throw new QuickLookup.Retry();
    }
}
