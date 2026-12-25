package org.lingua.reader;

import android.app.*;
import android.app.job.*;
import android.content.*;
import android.os.Build;

public final class UpdateJob extends JobService {
    private static final int ID=7413;
    private static final String CHANNEL="software";
    static final String OPEN="org.lingua.reader.UPDATES";
    private volatile JobParameters current;

    static void schedule(Context context,boolean enabled){
        JobScheduler jobs=context.getSystemService(JobScheduler.class);
        if(!enabled){
            jobs.cancel(ID);
            context.getSystemService(NotificationManager.class).cancel(ID);
        }else if(jobs.getPendingJob(ID)==null){
            jobs.schedule(new JobInfo.Builder(ID,new ComponentName(context,UpdateJob.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY).setPersisted(true)
                .setPeriodic(ReleaseCheck.PERIOD).build());
        }
    }

    static synchronized void announce(Context context,SharedPreferences prefs,long version){
        try{
            long installed=context.getPackageManager().getPackageInfo(context.getPackageName(),0).versionCode;
            NotificationManager manager=context.getSystemService(NotificationManager.class);
            if(version<=installed){manager.cancel(ID);return;}
            if(!prefs.getBoolean("settings:autoUpdates",true)||prefs.getLong("release:notified",0)>=version)return;
            manager.createNotificationChannel(new NotificationChannel(CHANNEL,"Software updates",NotificationManager.IMPORTANCE_DEFAULT));
            if(!manager.areNotificationsEnabled()||manager.getNotificationChannel(CHANNEL).getImportance()==0)return;
            if(Build.VERSION.SDK_INT>=33&&context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)return;
            Intent intent=new Intent(context,MainActivity.class).setAction(OPEN).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
            Notification notice=new Notification.Builder(context,CHANNEL)
                .setSmallIcon(android.R.drawable.stat_sys_download_done).setContentTitle("Lingua update available")
                .setContentText("Version 0.1."+(version-100)+" · Tap to review and install")
                .setContentIntent(PendingIntent.getActivity(context,ID,intent,PendingIntent.FLAG_IMMUTABLE))
                .setAutoCancel(true).build();
            manager.notify(ID,notice);
            prefs.edit().putLong("release:notified",version).apply();
        }catch(Exception unavailable){ /* Settings still displays the update. */ }
    }

    @Override public boolean onStartJob(JobParameters job){
        current=job;
        SharedPreferences p=getSharedPreferences("lingua",MODE_PRIVATE);
        new Thread(()->{
            try{
                long code=p.getLong("release:latest",0);
                if(ReleaseCheck.waitTime(System.currentTimeMillis(),p.getLong("release:checked",0))==0)
                    code=ReleaseCheck.code(OnlineBooks.release("").getString("tag_name"));
                if(current==job&&p.getBoolean("settings:autoUpdates",true)){
                    p.edit().putLong("release:latest",Math.max(code,p.getLong("release:latest",0))).apply();
                    announce(this,p,code);
                }
            }catch(Exception unavailable){ /* Retry at next scheduled check. */ }
            finally{if(current==job)jobFinished(job,false);}
        },"Lingua updates").start();
        return true;
    }
    @Override public boolean onStopJob(JobParameters job){current=null;return false;}
}
