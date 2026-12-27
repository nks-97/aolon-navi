package com.nks.aolonnavi;
import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;
public final class MainActivity extends Activity {
    private LinearLayout panel;
    private TextView state,logView;
    private BleDiagnostics diag;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final StringBuilder log=new StringBuilder();
    private final Runnable tick=new Runnable(){public void run(){refresh();handler.postDelayed(this,1500);}};
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private void label(String s,int size){
        TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(Color.WHITE);
        t.setPadding(0,dp(10),0,dp(8));panel.addView(t);
    }
    private void button(String title,Runnable action){
        Button b=new Button(this);b.setText(title);b.setAllCaps(false);b.setOnClickListener(v->action.run());panel.addView(b,new LinearLayout.LayoutParams(-1,-2));
    }
    private void append(String s){log.append(s).append('\n');if(log.length()>24000)log.delete(0,log.length()-18000);logView.setText(log.toString());}
    @Override public void onCreate(Bundle b){
        super.onCreate(b);Bridge.init(this);
        ScrollView scroll=new ScrollView(this);scroll.setFillViewport(true);scroll.setBackgroundColor(0xff101820);
        panel=new LinearLayout(this);panel.setOrientation(LinearLayout.VERTICAL);panel.setPadding(dp(20),dp(24),dp(20),dp(24));
        if(Build.VERSION.SDK_INT>=35)panel.setOnApplyWindowInsetsListener((v,insets)->{
            android.graphics.Insets i=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
            v.setPadding(dp(20)+i.left,dp(18)+i.top,dp(20)+i.right,dp(20)+i.bottom);return insets;
        });
        scroll.addView(panel);setContentView(scroll);
        label("Aolon Navi  •  v0.1.0",26);
        label("Notification bridge — keep the official Aolon app connected and allow Aolon Navi in its app notifications.",15);
        state=new TextView(this);state.setTextColor(0xff8edcc6);state.setTextSize(15);panel.addView(state);
        button("1. Grant notification permission",()->{
            if(Build.VERSION.SDK_INT>=33&&!Bridge.allowed(this))requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},10);
            else startActivity(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,getPackageName()));
        });
        button("2. Open notification access settings",()->startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        button("3. Open Aolon companion app",()->{
            Intent launch=getPackageManager().getLaunchIntentForPackage("com.yc.aolon");
            if(launch==null){toast("Open Aolon manually and enable app notifications.");return;}startActivity(launch);
        });
        button("Send test: Turn right in 200 m",()->toast(Bridge.post(this,"Turn right in 200 m",true)?"Phone test posted. Check the watch.":"Enable app notifications first."));
        button("Start Google Maps forwarding",()->{
            if(!Bridge.allowed(this)||!MapsListener.connected){toast("Grant notification permission and listener access first.");return;}
            Bridge.enable(this,true);refresh();toast("Start turn-by-turn navigation in Google Maps.");
        });
        button("Stop forwarding",()->{Bridge.enable(this,false);Bridge.manager(this).cancel(Bridge.TEST);MapsListener.lastDirection="";refresh();});
        button("Open Google Maps",()->{
            Intent i=getPackageManager().getLaunchIntentForPackage("com.google.android.apps.maps");
            if(i==null){toast("Open Google Maps manually.");return;}startActivity(i);
        });
        label("BLE diagnostics (separate mode)",20);
        label("Stop forwarding and temporarily force-stop Aolon before scanning. This only verifies firmware; it does not send navigation commands.",14);
        button("Scan and verify GTR3",()->{
            Bridge.enable(this,false);
            String[] p=Build.VERSION.SDK_INT>=31?new String[]{Manifest.permission.BLUETOOTH_SCAN,Manifest.permission.BLUETOOTH_CONNECT}:new String[]{Manifest.permission.ACCESS_FINE_LOCATION};
            for(String x:p)if(checkSelfPermission(x)!=PackageManager.PERMISSION_GRANTED){requestPermissions(p,20);return;}
            diag.start();
        });
        button("Disconnect BLE",()->diag.close());
        button("Copy diagnostic log",()->{
            android.content.ClipboardManager cm=getSystemService(android.content.ClipboardManager.class);
            cm.setPrimaryClip(ClipData.newPlainText("Aolon Navi diagnostics",log.toString()));toast("Copied");
        });
        logView=new TextView(this);logView.setTextColor(0xffc2cbd4);logView.setTextSize(12);logView.setTypeface(android.graphics.Typeface.MONOSPACE);panel.addView(logView);
        diag=new BleDiagnostics(this,this::append);refresh();
    }
    private void toast(String s){Toast.makeText(this,s,Toast.LENGTH_LONG).show();}
    private void refresh(){if(state!=null)state.setText("Notifications: "+(Bridge.allowed(this)?"allowed":"not allowed")+"\nMaps listener: "+(MapsListener.connected?"connected":"not connected")+"\nForwarding: "+(Bridge.enabled(this)?"ON":"OFF")+"\nLast direction: "+(MapsListener.lastDirection.isEmpty()?"—":MapsListener.lastDirection));}
    @Override protected void onResume(){super.onResume();handler.removeCallbacks(tick);handler.post(tick);}
    @Override protected void onPause(){handler.removeCallbacks(tick);super.onPause();}
    @Override protected void onDestroy(){handler.removeCallbacks(tick);if(diag!=null)diag.close();super.onDestroy();}
    @Override public void onRequestPermissionsResult(int code,String[] p,int[] grant){
        super.onRequestPermissionsResult(code,p,grant);refresh();
        if(code==20){for(int x:grant)if(x!=PackageManager.PERMISSION_GRANTED){toast("BLE permission denied");return;}if(grant.length>0)diag.start();}
    }
}
