package org.lingua.reader;

import android.content.Context;
import android.content.res.AssetFileDescriptor;
import android.media.*;
import android.os.*;
import java.io.IOException;
import static org.lingua.reader.StudySession.Style;

/** A single unboosted media voice. Prepare during the visual lead-in and abandon focus at decay. */
final class TimerChime {
    private final Context app;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final AudioManager audio;
    private final AudioAttributes attrs=new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
    private AudioFocusRequest focus;
    private MediaPlayer player;
    TimerChime(Context context){
        app=context.getApplicationContext();audio=app.getSystemService(AudioManager.class);
    }
    static int sound(Style style){
        return switch(style){
            case FIREFLIES -> R.raw.timer_fireflies;
            case CANDLE -> R.raw.timer_old_library;
            case GALAXY -> R.raw.timer_galaxy;
            case STARLIGHT -> R.raw.timer_starlight;
            case MOON -> R.raw.timer_moonlight;
            default -> R.raw.timer_stillness;
        };
    }
    static int delay(Style style){
        return switch(style){
            case FIREFLIES -> 850;
            case GALAXY -> 1130;
            case CANDLE -> 1040;
            case MOON -> 950;
            default -> 420;
        };
    }
    static float gain(StudySession timer){
        return timer.sound?Math.max(0,Math.min(100,timer.volume))*.01f:0;
    }
    private boolean allowed(){
        return audio!=null&&audio.getRingerMode()==AudioManager.RINGER_MODE_NORMAL&&
            !audio.isStreamMute(AudioManager.STREAM_MUSIC)&&audio.getStreamVolume(AudioManager.STREAM_MUSIC)>0;
    }
    void stop(){
        handler.removeCallbacksAndMessages(null);
        if(player!=null){player.release();player=null;}
        if(focus!=null){audio.abandonAudioFocusRequest(focus);focus=null;}
    }
    void play(StudySession timer,Style style,int delay){
        stop();
        if(gain(timer)==0||!allowed())return;
        long when=SystemClock.uptimeMillis()+delay;
        try(AssetFileDescriptor file=app.getResources().openRawResourceFd(sound(style))){
            MediaPlayer voice=player=new MediaPlayer();
            voice.setAudioAttributes(attrs);
            voice.setDataSource(file.getFileDescriptor(),file.getStartOffset(),file.getLength());
            voice.setOnErrorListener((mp,w,e)->{if(mp==player)stop();return true;});
            voice.setOnCompletionListener(mp->{if(mp==player)stop();});
            voice.setOnPreparedListener(mp->{if(mp==player)handler.postAtTime(()->start(mp,timer),when);});
            voice.prepareAsync();
        }catch(IOException|RuntimeException e){stop();}
    }
    private void start(MediaPlayer voice,StudySession timer){
        if(voice!=player)return;
        float v=gain(timer);
        if(!allowed()||v==0){stop();return;}
        try{
            focus=new AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
                .setAudioAttributes(attrs).setOnAudioFocusChangeListener(change->{
                    if(change<0&&voice==player)stop();
                },handler).build();
            if(audio.requestAudioFocus(focus)!=AudioManager.AUDIOFOCUS_REQUEST_GRANTED){stop();return;}
            voice.setVolume(v,v);voice.start();
        }catch(RuntimeException e){stop();}
    }
}
