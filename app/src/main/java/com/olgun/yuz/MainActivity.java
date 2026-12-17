package com.olgun.yuz;
import android.app.Activity;
import android.content.*;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;

/** Launcher window is independent of the started monitor service. */
public final class MainActivity extends Activity {
    private static final String ASK_DISPLAY="display_asked_v15",ASK_BATTERY="battery_asked_v15";
    private SharedPreferences setup;
    private ChargeView preview;
    private LinearLayout permissions;
    private Button overlay,batteryOpt;
    private boolean receiverRegistered;
    private final BroadcastReceiver battery=new BroadcastReceiver(){
        @Override public void onReceive(Context context,Intent intent){
            if(Intent.ACTION_BATTERY_CHANGED.equals(intent.getAction()))
                preview.setLevel(ChargeService.readPercent(intent,0),false);
        }
    };
    private boolean unrestricted(){
        return getSystemService(PowerManager.class).isIgnoringBatteryOptimizations(getPackageName());
    }
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        setup=getSharedPreferences("setup_settings",MODE_PRIVATE);
        getWindow().setBackgroundDrawableResource(android.R.color.black);
        FrameLayout root=new FrameLayout(this);
        root.setBackgroundColor(0xff000000);
        preview=new ChargeView(this);
        root.addView(preview,new FrameLayout.LayoutParams(-1,-1));
        permissions=new LinearLayout(this);
        permissions.setOrientation(LinearLayout.VERTICAL);
        int pad=(int)(16*getResources().getDisplayMetrics().density);
        permissions.setPadding(pad,pad,pad,pad);
        root.addView(permissions,new FrameLayout.LayoutParams(-1,-2,Gravity.BOTTOM));
        overlay=new Button(this);overlay.setText("Kilit ekranı iznini ver");
        overlay.setOnClickListener(v->requestDisplay());permissions.addView(overlay);
        batteryOpt=new Button(this);batteryOpt.setText("Arka planda çalışmaya izin ver");
        batteryOpt.setOnClickListener(v->requestBattery());permissions.addView(batteryOpt);
        root.setOnApplyWindowInsetsListener((v,insets)->{
            permissions.setPadding(pad,pad,pad,pad+insets.getSystemWindowInsetBottom());return insets;
        });
        setContentView(root);refresh();
    }
    @Override protected void onStart(){
        super.onStart();
        IntentFilter f=new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        Intent sticky=Build.VERSION.SDK_INT>=33?registerReceiver(battery,f,Context.RECEIVER_NOT_EXPORTED):registerReceiver(battery,f);
        receiverRegistered=true;
        if(sticky!=null)preview.setLevel(ChargeService.readPercent(sticky,0),false);
    }
    @Override protected void onResume(){
        super.onResume();
        try{startForegroundService(new Intent(this,ChargeService.class).setAction(ChargeService.ACTION_ENABLE));}
        catch(RuntimeException e){Toast.makeText(this,"Şarj hizmeti başlatılamadı. Uygulamayı yeniden açın.",Toast.LENGTH_LONG).show();}
        refresh();
        if(!Settings.canDrawOverlays(this)&&!setup.getBoolean(ASK_DISPLAY,false)){
            setup.edit().putBoolean(ASK_DISPLAY,true).apply();requestDisplay();
        }else if(Settings.canDrawOverlays(this)&&!unrestricted()&&!setup.getBoolean(ASK_BATTERY,false)){
            setup.edit().putBoolean(ASK_BATTERY,true).apply();requestBattery();
        }
    }
    @Override protected void onStop(){
        if(receiverRegistered){unregisterReceiver(battery);receiverRegistered=false;}
        super.onStop(); // Never stop the independent monitor.
    }
    private void requestDisplay(){
        try{startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,Uri.parse("package:"+getPackageName())));}
        catch(ActivityNotFoundException|SecurityException e){
            try{startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION));}
            catch(ActivityNotFoundException|SecurityException ignored){}
        }
    }
    private void requestBattery(){
        try{startActivity(new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,Uri.parse("package:"+getPackageName())));}
        catch(ActivityNotFoundException|SecurityException e){
            try{startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));}
            catch(ActivityNotFoundException|SecurityException ignored){}
        }
    }
    private void refresh(){
        overlay.setVisibility(Settings.canDrawOverlays(this)?View.GONE:View.VISIBLE);
        batteryOpt.setVisibility(unrestricted()?View.GONE:View.VISIBLE);
        permissions.setVisibility(overlay.getVisibility()==View.GONE&&batteryOpt.getVisibility()==View.GONE?View.GONE:View.VISIBLE);
    }
}
