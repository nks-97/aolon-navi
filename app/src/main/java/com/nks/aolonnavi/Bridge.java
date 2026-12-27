package com.nks.aolonnavi;
import android.Manifest;
import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;
import android.os.Build;
public final class Bridge {
    static final String PREF="navi", CHANNEL="navigation_v1";
    static final int ALERT=101, TEST=102;
    static boolean enabled(Context c){return c.getSharedPreferences(PREF,0).getBoolean("enabled",false);}
    static void enable(Context c,boolean on){
        c.getSharedPreferences(PREF,0).edit().putBoolean("enabled",on).putLong("generation",System.nanoTime()).apply();
        if(!on) manager(c).cancel(ALERT);
    }
    static NotificationManager manager(Context c){return c.getSystemService(NotificationManager.class);}
    static void init(Context c){
        if(Build.VERSION.SDK_INT>=26){
            NotificationChannel ch=new NotificationChannel(CHANNEL,"Navigation directions",NotificationManager.IMPORTANCE_HIGH);
            ch.enableVibration(true); ch.setDescription("Directions forwarded to the Aolon companion app");
            manager(c).createNotificationChannel(ch);
        }
    }
    static boolean allowed(Context c){
        return (Build.VERSION.SDK_INT<33||c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED)&&manager(c).areNotificationsEnabled();
    }
    static boolean post(Context c,String text,boolean test){
        if(!allowed(c))return false;
        init(c);
        Intent launch=new Intent(c,MainActivity.class);
        PendingIntent pi=PendingIntent.getActivity(c,0,launch,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        Notification.Builder b=Build.VERSION.SDK_INT>=26?new Notification.Builder(c,CHANNEL):new Notification.Builder(c);
        b.setSmallIcon(R.drawable.ic_navi).setContentTitle(test?"Aolon Navi test":"Aolon Navi")
         .setContentText(text).setStyle(new Notification.BigTextStyle().bigText(text))
         .setContentIntent(pi).setAutoCancel(test).setShowWhen(true)
         .setCategory("navigation").setVisibility(Notification.VISIBILITY_PRIVATE);
        if(Build.VERSION.SDK_INT<26)b.setPriority(Notification.PRIORITY_HIGH).setDefaults(Notification.DEFAULT_VIBRATE);
        manager(c).notify(test?TEST:ALERT,b.build());
        return true;
    }
}
