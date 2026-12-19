package org.lingua.reader;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.widget.Toast;

/** Relay only a granted picture to the dictionary task. Never forward arbitrary intent extras. */
public final class PictureShareActivity extends Activity {
    @Override public void onCreate(Bundle state){
        super.onCreate(state);
        try{
            Intent in=getIntent();
            if(!Intent.ACTION_SEND.equals(in.getAction())||in.getType()==null||!in.getType().startsWith("image/"))return;
            Uri uri=in.getParcelableExtra(Intent.EXTRA_STREAM);
            if(!allowed(this,uri))throw new SecurityException();
            startActivity(new Intent(this,MainActivity.class).setAction(Intent.ACTION_SEND)
                .setDataAndType(uri,"image/*")
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|
                    Intent.FLAG_ACTIVITY_SINGLE_TOP|Intent.FLAG_GRANT_READ_URI_PERMISSION));
        }catch(RuntimeException invalid){
            Toast.makeText(this,"Share a picture from your browser or choose a downloaded image.",Toast.LENGTH_LONG).show();
        }finally{finish();}
    }
    static boolean allowed(Activity activity,Uri uri){
        return uri!=null&&"content".equals(uri.getScheme())&&uri.getAuthority()!=null&&
            !uri.getAuthority().contains("@")&&!uri.getAuthority().startsWith(activity.getPackageName())&&
            activity.checkUriPermission(uri,android.os.Process.myPid(),android.os.Process.myUid(),
                Intent.FLAG_GRANT_READ_URI_PERMISSION)==android.content.pm.PackageManager.PERMISSION_GRANTED;
    }
}
