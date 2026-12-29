package org.lingua.reader;

import android.app.*;
import android.app.job.*;
import android.content.*;
import android.os.Build;
import java.io.*;
import java.util.*;
import org.json.*;

public final class UpdateJob extends JobService {
    private static final int ID=7413,DOWNLOAD=7414;
    private static final String CHANNEL="software";
    static final String OPEN="org.lingua.reader.UPDATES";
    private final Map<Integer,JobParameters> active=new java.util.concurrent.ConcurrentHashMap<>();
    static File file(Context c){return new File(new File(c.getCacheDir(),"updates"),"Lingua.apk");}
    static long installed(Context c){
        try{return c.getPackageManager().getPackageInfo(c.getPackageName(),0).versionCode;}
        catch(Exception e){return Long.MAX_VALUE;}
    }
    static void queue(Context c,SharedPreferences prefs,long latest){
        JobScheduler jobs=c.getSystemService(JobScheduler.class);
        if(!prefs.getBoolean("settings:autoUpdates",true)||!prefs.getBoolean("settings:autoDownload",true)){
            jobs.cancel(DOWNLOAD);return;
        }
        if(latest>installed(c)&&jobs.getPendingJob(DOWNLOAD)==null&&
                (!file(c).isFile()||prefs.getLong("release:downloaded",0)<latest)){
            jobs.schedule(new JobInfo.Builder(DOWNLOAD,new ComponentName(c,UpdateJob.class))
                .setRequiredNetworkType(JobInfo.NETWORK_TYPE_UNMETERED).setRequiresStorageNotLow(true)
                .setPersisted(true).build());
        }
    }


    static void schedule(Context context,boolean enabled){
        JobScheduler jobs=context.getSystemService(JobScheduler.class);
        if(!enabled){
            jobs.cancel(ID);jobs.cancel(DOWNLOAD);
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
            queue(context,prefs,version);
            if(!prefs.getBoolean("settings:autoUpdates",true)||prefs.getLong("release:notified",0)>=version)return;
            manager.createNotificationChannel(new NotificationChannel(CHANNEL,"Software updates",NotificationManager.IMPORTANCE_DEFAULT));
            if(!manager.areNotificationsEnabled()||manager.getNotificationChannel(CHANNEL).getImportance()==0)return;
            if(Build.VERSION.SDK_INT>=33&&context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED)return;
            Intent intent=new Intent(context,MainActivity.class).setAction(OPEN).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP);
            Notification notice=new Notification.Builder(context,CHANNEL)
                .setSmallIcon(android.R.drawable.stat_sys_download_done).setContentTitle("SerenReader update available")
                .setContentText("Version 0.1."+(version-100)+" · Tap to review and install")
                .setContentIntent(PendingIntent.getActivity(context,ID,intent,PendingIntent.FLAG_IMMUTABLE))
                .setAutoCancel(true).build();
            manager.notify(ID,notice);
            prefs.edit().putLong("release:notified",version).apply();
        }catch(Exception unavailable){ /* Settings still displays the update. */ }
    }

    static void verify(Context c,File file,long expected)throws Exception{android.content.pm.PackageManager pm=c.getPackageManager();int flags=Build.VERSION.SDK_INT>=28?android.content.pm.PackageManager.GET_SIGNING_CERTIFICATES:android.content.pm.PackageManager.GET_SIGNATURES;android.content.pm.PackageInfo candidate=pm.getPackageArchiveInfo(file.getAbsolutePath(),flags),installed=pm.getPackageInfo(c.getPackageName(),flags);if(candidate==null||!c.getPackageName().equals(candidate.packageName))throw new IOException("Unexpected APK identity");long version=Build.VERSION.SDK_INT>=28?candidate.getLongVersionCode():candidate.versionCode;if(version<=installed(c)||(expected>0&&version!=expected))throw new IOException("APK version mismatch");android.content.pm.Signature[] a=Build.VERSION.SDK_INT>=28?(candidate.signingInfo==null?null:candidate.signingInfo.getApkContentsSigners()):candidate.signatures,b=Build.VERSION.SDK_INT>=28?(installed.signingInfo==null?null:installed.signingInfo.getApkContentsSigners()):installed.signatures;if(a==null||b==null||a.length==0||!new HashSet<>(Arrays.asList(a)).equals(new HashSet<>(Arrays.asList(b))))throw new IOException("APK signing certificate differs");}
    static synchronized void fetch(Context context,JSONObject release,String token,long version,
            java.util.function.IntConsumer progress)throws Exception{
        File dest=file(context);
        if(dest.isFile()){
            try{verify(context,dest,version);return;}catch(Exception stale){ /* Replace only after verification. */ }
        }
        JSONArray assets=release.optJSONArray("assets");
        JSONObject apk=null;
        if(assets!=null)for(int i=0;i<assets.length();i++){
            JSONObject a=assets.optJSONObject(i);
            if(a!=null&&a.optString("name").equals("Lingua.apk")){apk=a;break;}
        }
        if(apk==null)throw new IOException("Missing SerenReader APK");
        String url=apk.optString("url"),digest=apk.optString("digest");
        long size=apk.optLong("size",0);
        if(!url.matches("https://api[.]github[.]com/repos/bhantetay/lingua-android/releases/assets/[0-9]+")||
                size<=0||size>ReleaseCheck.LIMIT)throw new IOException("Invalid release asset");
        File dir=dest.getParentFile();
        if(!dir.isDirectory()&&!dir.mkdirs())throw new IOException("Cannot create update folder");
        File part=new File(dir,"Lingua-part.apk");
        try{
            String actual=OnlineBooks.downloadAsset(url,token,part,size,n->progress.accept((int)(100*n/size)));
            if(digest.startsWith("sha256:")&&!digest.equalsIgnoreCase(actual))throw new IOException("APK checksum mismatch");
            verify(context,part,version);
            if(Thread.currentThread().isInterrupted()||!part.renameTo(dest))throw new IOException("Cannot save verified update");
            context.getSharedPreferences("lingua",MODE_PRIVATE).edit().putLong("release:downloaded",version).apply();
        }finally{part.delete();}
    }
    private final Map<Integer,Thread> workers=new java.util.concurrent.ConcurrentHashMap<>();
    @Override public boolean onStartJob(JobParameters job){
        int id=job.getJobId();
        active.put(id,job);
        SharedPreferences p=getSharedPreferences("lingua",MODE_PRIVATE);
        Thread worker=new Thread(()->{
            try{
                if(!p.getBoolean("settings:autoUpdates",true))return;
                JSONObject release=OnlineBooks.release("");
                long code=ReleaseCheck.code(release.getString("tag_name"));
                if(active.get(id)!=job||!p.getBoolean("settings:autoUpdates",true))return;
                p.edit().putLong("release:latest",code).putLong("release:checked",System.currentTimeMillis()).apply();
                if(id==DOWNLOAD&&code>installed(this)&&p.getBoolean("settings:autoDownload",true))
                    fetch(this,release,"",code,n->{});
                announce(this,p,code);
            }catch(Exception unavailable){ /* The next scheduled check will retry. */ }
            finally{
                workers.remove(id,Thread.currentThread());
                if(active.remove(id,job))jobFinished(job,false);
            }
        },"SerenReader updates");
        workers.put(id,worker);worker.start();return true;
    }
    @Override public boolean onStopJob(JobParameters job){
        if(active.remove(job.getJobId(),job)){
            Thread worker=workers.remove(job.getJobId());if(worker!=null)worker.interrupt();
        }
        return job.getJobId()==DOWNLOAD;
    }
}
