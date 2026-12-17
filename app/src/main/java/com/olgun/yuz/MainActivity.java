package com.olgun.yuz;

import android.Manifest;
import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;

public final class MainActivity extends Activity {
    private SharedPreferences prefs;
    private ChargeView preview;
    private TextView state;
    private Button toggle;
    private boolean pendingPermission;
    private boolean receiverRegistered;
    private final BroadcastReceiver battery=new BroadcastReceiver(){
        @Override public void onReceive(Context context,Intent intent){
            preview.setLevel(ChargeService.readPercent(intent,0),true);
        }
    };
    private int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
        pendingPermission=saved!=null && saved.getBoolean("pending");
        prefs=getSharedPreferences(ChargeService.PREFS,MODE_PRIVATE);
        LinearLayout outer=new LinearLayout(this);
        outer.setOrientation(LinearLayout.VERTICAL);
        outer.setBackgroundColor(0xff080d0a);
        outer.setPadding(dp(18),dp(14),dp(18),dp(14));
        outer.setOnApplyWindowInsetsListener((v,insets)->{
            if(Build.VERSION.SDK_INT>=30){
                android.graphics.Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                v.setPadding(dp(18)+bars.left,dp(14)+bars.top,dp(18)+bars.right,dp(14)+bars.bottom);
            }else{
                v.setPadding(dp(18)+insets.getSystemWindowInsetLeft(),dp(14)+insets.getSystemWindowInsetTop(),
                        dp(18)+insets.getSystemWindowInsetRight(),dp(14)+insets.getSystemWindowInsetBottom());
            }
            return insets;
        });
        TextView title=label("%100",29,0xff6bf58b,true);
        outer.addView(title);
        state=label("",14,0xffd0e8d5,false);
        state.setPadding(0,dp(3),0,dp(8));
        outer.addView(state);
        preview=new ChargeView(this);
        outer.addView(preview,new LinearLayout.LayoutParams(-1,0,1));
        TextView hint=label("Şarja takıldığında gösterge ekran kilidi açıkken görünür. Göstergeye dokunarak kapatabilirsiniz.",13,0xffa2b9a9,false);
        hint.setPadding(0,dp(10),0,dp(7));outer.addView(hint);
        toggle=new Button(this);
        toggle.setAllCaps(false);toggle.setTextSize(16);
        toggle.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        toggle.setTextColor(0xff051a0a);
        GradientDrawable bg=new GradientDrawable();
        bg.setColor(0xff6bf58b);bg.setCornerRadius(dp(10));toggle.setBackground(bg);
        toggle.setOnClickListener(v->{
            if(prefs.getBoolean(ChargeService.ENABLED,false)) disable();
            else beginEnable();
        });
        outer.addView(toggle,new LinearLayout.LayoutParams(-1,dp(48)));
        setContentView(outer);outer.requestApplyInsets();refresh();
    }
    private TextView label(String text,int size,int color,boolean bold){
        TextView t=new TextView(this);t.setText(text);t.setTextSize(size);t.setTextColor(color);
        if(bold)t.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        return t;
    }
    @Override protected void onStart(){
        super.onStart();
        IntentFilter filter=new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
        Intent sticky;
        if(Build.VERSION.SDK_INT>=33)sticky=registerReceiver(battery,filter,Context.RECEIVER_NOT_EXPORTED);
        else sticky=registerReceiver(battery,filter);
        receiverRegistered=true;
        if(sticky!=null)preview.setLevel(ChargeService.readPercent(sticky,0),false);
    }
    @Override protected void onResume(){
        super.onResume();
        if(pendingPermission){
            pendingPermission=false;
            if(Settings.canDrawOverlays(this))enable();
        }else if(prefs.getBoolean(ChargeService.ENABLED,false)){
            try{startForegroundService(new Intent(this,ChargeService.class));}
            catch(RuntimeException ignored){}
        }
        refresh();
    }
    @Override protected void onSaveInstanceState(Bundle state){
        state.putBoolean("pending",pendingPermission);
        super.onSaveInstanceState(state);
    }
    @Override protected void onStop(){
        if(receiverRegistered){unregisterReceiver(battery);receiverRegistered=false;}
        super.onStop();
    }
    private void beginEnable(){
        if(!Settings.canDrawOverlays(this)){
            pendingPermission=true;
            try {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:"+getPackageName())));
            } catch(ActivityNotFoundException e){
                pendingPermission=false;Toast.makeText(this,"Üstte gösterme iznini telefon ayarlarından verin.",Toast.LENGTH_LONG).show();
            }
            return;
        }
        enable();
    }
    private void enable(){
        prefs.edit().putBoolean(ChargeService.ENABLED,true).apply();
        try{
            startForegroundService(new Intent(this,ChargeService.class));
            if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED)
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS},100);
        }catch(RuntimeException e){
            prefs.edit().putBoolean(ChargeService.ENABLED,false).apply();
            Toast.makeText(this,"Şarj izleme başlatılamadı.",Toast.LENGTH_LONG).show();
        }
        refresh();
    }
    private void disable(){
        prefs.edit().putBoolean(ChargeService.ENABLED,false).remove("plugged")
                .remove("full_announced").remove("dismissed").apply();
        stopService(new Intent(this,ChargeService.class));refresh();
    }
    private void refresh(){
        boolean active=prefs.getBoolean(ChargeService.ENABLED,false);
        state.setText(active?(Settings.canDrawOverlays(this)?"Şarj izleme etkin • Çevrimdışı":"Şarj izleme etkin • Üstte gösterme izni eksik"):"Şarj izleme kapalı • Çevrimdışı");
        toggle.setText(active?"İzlemeyi durdur":"İzlemeyi etkinleştir");
    }
}
