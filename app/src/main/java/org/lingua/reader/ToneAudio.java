package org.lingua.reader;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.util.ArrayList;

/** One bounded speech buffer. Build on the analysis worker, play and release on the UI thread. */
final class ToneAudio {
    private ByteArrayOutputStream pcm=new ByteArrayOutputStream();
    private final ArrayList<int[]> marks=new ArrayList<>();
    private final ToneTimeline.Clock clock=new ToneTimeline.Clock();
    private AudioTrack track;
    private int frames,rate,format,channels,frameSize;
    private boolean invalid;
    private long started;
    private float speed;
    float adjust(float requested,int referenceBytes){
        if(referenceBytes>0)speed=VoiceStyle.correction(requested,referenceBytes,pcm.size());
        return speed;
    }
    ToneAudio(float speed){this.speed=speed;}
    ToneTimeline timeline;
    volatile boolean cancelled;

    static boolean synthesize(File cache,TextToSpeech engine,String text,Bundle params,String id){
        // Android passes a duplicate descriptor to the voice. Unlink the private path immediately.
        try{
            File file=File.createTempFile("voice-", ".wav",cache);
            try{return engine.synthesizeToFile(text,params,file,id)==TextToSpeech.SUCCESS;}
            finally{file.delete();}
        }catch(IOException|RuntimeException unavailable){return false;}
    }
    void configure(int rate,int format,int bytes,int channels){
        this.rate=rate;this.format=format;this.channels=channels;frameSize=bytes*channels;
    }
    void append(byte[] data){
        if(pcm==null)return;
        if(pcm.size()+data.length>6*1024*1024)invalid=true;
        if(!invalid)pcm.write(data,0,data.length);
    }
    void range(int start,int end,int frame){
        if(marks.size()<4096)marks.add(new int[]{start,end,frame});
    }
    boolean prepare(ToneFlow flow,int start,int end,VoicePitch pitch,float volume){
        if(cancelled||invalid||pitch==null||frameSize<=0||pcm.size()==0||pcm.size()%frameSize!=0)return false;
        frames=pcm.size()/frameSize;
        try{
            pitch.finish();
            timeline=new ToneTimeline(flow,start,end,frames,rate,marks,pitch);
            AudioFormat audio=new AudioFormat.Builder().setSampleRate(rate).setEncoding(format)
                    .setChannelMask(channels==1?AudioFormat.CHANNEL_OUT_MONO:AudioFormat.CHANNEL_OUT_STEREO).build();
            AudioAttributes attrs=new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
            track=new AudioTrack.Builder().setAudioAttributes(attrs).setAudioFormat(audio)
                    .setTransferMode(AudioTrack.MODE_STATIC).setBufferSizeInBytes(pcm.size()).build();
            byte[] data=pcm.toByteArray();pcm=null;
            if(track.write(data,0,data.length)!=data.length||track.setVolume(volume)!=AudioTrack.SUCCESS){
                release();return false;
            }
            if(speed!=1f)track.setPlaybackParams(new android.media.PlaybackParams()
                    .allowDefaults().setPitch(1f).setSpeed(speed)
                    .setAudioFallbackMode(android.media.PlaybackParams.AUDIO_FALLBACK_MODE_FAIL));
            return true;
        }catch(RuntimeException unavailable){release();return false;}
    }
    boolean play(){
        try{
            track.play();started=android.os.SystemClock.uptimeMillis();clock.reset();return true;
        }catch(RuntimeException unavailable){return false;}
    }
    boolean pause(){
        try{track.pause();return true;}catch(RuntimeException unavailable){return false;}
    }
    // Negative when drained. The timeout also protects against a dead audio device.
    float position(long now){
        int head=track.getPlaybackHeadPosition();
        if(head>=frames||now-started>frames*1000L/rate/speed+1500)return -1;
        return clock.read(now,head*1000f/rate,speed);
    }
    void release(){
        if(track!=null){track.release();track=null;}
    }
}
