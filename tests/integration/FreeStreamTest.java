package org.lingua.reader;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

// Supply org.json on the JVM classpath. No network or API keys are needed.
public class FreeStreamTest {
    static class Fake extends HttpURLConnection {
        final String data;
        Fake(int code,String data){super(null);this.data=data;responseCode=code;}
        public void connect(){}
        public void disconnect(){}
        public boolean usingProxy(){return false;}
        public int getResponseCode(){return responseCode;}
        public OutputStream getOutputStream(){return new ByteArrayOutputStream();}
        public InputStream getInputStream(){return new ByteArrayInputStream(data.getBytes(StandardCharsets.UTF_8));}
    }
    static String event(String value){return "data: {\"choices\":[{\"delta\":{\"content\":"+value+"}}]}\n\n";}
    public static void main(String[] args)throws Exception{
        String route=QuickLookup.ROUTER,done="data: [DONE]\n\n";
        List<String> emitted=new ArrayList<>();
        FreeStream stream=new FreeStream(route,(model,s)->emitted.add(s));
        String data=": ping\n"+event("\"**read\"")+event("\" aloud**\"")+done;
        assert stream.read(new Fake(200,data),route,new byte[0]).equals("read aloud");
        assert emitted.get(0).equals("read");
        String credited=data.replace("{\"choices\":","{\"model\":\"google/gemma-4-26b-a4b-it\",\"choices\":");
        stream.read(new Fake(200,credited),route,new byte[0]);
        assert stream.attribution().equals("google/gemma-4-26b-a4b-it")&&stream.route.equals(route);
        stream.read(new Fake(200,data),route,new byte[0]);
        assert stream.attribution().equals(route);
        for(String bad:new String[]{"",event("\"read\""),event("null")+done,event("\"null\"")+done,"data: {\"error\":{}}\n"+done,"data: bad\n"}){
            try{stream.read(new Fake(200,bad),route,new byte[0]);throw new AssertionError();}
            catch(QuickLookup.Retry expected){}
        }
        List<String> calls=new ArrayList<>();
        assert QuickLookup.fetch("OpenRouter",route,model->{
            calls.add(model);
            return stream.read(new Fake(calls.size()==1?429:200,data),model,new byte[0]);
        }).equals("read aloud");
        assert calls.size()==2&&stream.route.endsWith(":free");
        stream.cancel();
        try{stream.read(new Fake(200,data),route,new byte[0]);throw new AssertionError();}
        catch(InterruptedIOException expected){}
        System.out.println("Stream partials, cleanup, malformed/incomplete responses, HTTP 429 fallback and cancellation passed");
    }
}
