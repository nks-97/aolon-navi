package com.nks.aolonnavi;
import android.app.Notification;
import android.os.Bundle;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
public final class MapsListener extends NotificationListenerService {
    static volatile boolean connected;
    static volatile String lastDirection="";
    private final Handler handler=new Handler(Looper.getMainLooper());
    private String lastSent="", pending="", activeKey="";
    private long lastAt=-10000, generation=Long.MIN_VALUE;
    private final Runnable deliver=()->{
        if(getSharedPreferences(Bridge.PREF,0).getLong("generation",0)!=generation||!Bridge.enabled(this)||pending.isEmpty()||pending.equals(lastSent))return;
        if(Bridge.post(this,pending,false)){lastSent=pending;lastAt=SystemClock.elapsedRealtime();lastDirection=pending;}
    };
    @Override public void onListenerConnected(){
        connected=true;
        lastSent=""; pending=""; activeKey=""; lastAt=-10000;
        try {for(StatusBarNotification n:getActiveNotifications()) onNotificationPosted(n);}catch(Exception ignored){}
    }
    @Override public void onListenerDisconnected(){
        connected=false; handler.removeCallbacks(deliver);
    }
    @Override public void onDestroy(){connected=false;handler.removeCallbacks(deliver);super.onDestroy();}
    @Override public void onNotificationPosted(StatusBarNotification sbn){
        if(!"com.google.android.apps.maps".equals(sbn.getPackageName())||!Bridge.enabled(this))return;
        long current=getSharedPreferences(Bridge.PREF,0).getLong("generation",0); if(current!=generation){generation=current;lastSent="";pending="";activeKey="";lastAt=-10000;handler.removeCallbacks(deliver);}
        Notification n=sbn.getNotification(); if(n==null||n.extras==null)return;
        Bundle e=n.extras;
        String text=NavText.extract(sbn.isOngoing(),n.category,e.getCharSequence(Notification.EXTRA_TITLE),
          e.getCharSequence(Notification.EXTRA_TEXT),e.getCharSequence(Notification.EXTRA_BIG_TEXT),e.getCharSequence(Notification.EXTRA_SUB_TEXT));
        if(text.isEmpty())return;
        activeKey=sbn.getKey(); pending=text;
        handler.removeCallbacks(deliver);
        if(!text.equals(lastSent)) handler.postDelayed(deliver,Math.max(0,5000-(SystemClock.elapsedRealtime()-lastAt)));
    }
    @Override public void onNotificationRemoved(StatusBarNotification sbn){
        if(!sbn.getKey().equals(activeKey))return;
        handler.removeCallbacks(deliver); pending="";lastSent="";activeKey="";lastDirection="";
        Bridge.manager(this).cancel(Bridge.ALERT);
    }
}
