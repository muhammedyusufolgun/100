package com.olgun.yuz;

import android.app.Activity;
import android.content.*;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import android.widget.*;

/** First launch performs one-time setup; all later charging events are automatic. */
public final class MainActivity extends Activity {
    private static final String ASKED="display_permission_asked";
    private SharedPreferences prefs;
    private ChargeView preview;
    private TextView state,hint;
    private boolean receiverRegistered;
    private final BroadcastReceiver battery=new BroadcastReceiver(){
        @Override public void onReceive(Context context,Intent intent){
            if(Intent.ACTION_BATTERY_CHANGED.equals(intent.getAction()))
                preview.setLevel(ChargeService.readPercent(intent,0),true);
        }
    };
    private int dp(float x){return Math.round(x*getResources().getDisplayMetrics().density);}
    @Override public void onCreate(Bundle saved){
        super.onCreate(saved);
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
        hint=label("",13,0xffa2b9a9,false);
        hint.setPadding(0,dp(10),0,dp(7));
        outer.addView(hint);
        setContentView(outer);outer.requestApplyInsets();
        refresh();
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
        // Android only permits asking for special access after the first launch,
        // not while the package installer is installing the application.
        prefs.edit().putBoolean(ChargeService.ENABLED,true).apply();
        try{startForegroundService(new Intent(this,ChargeService.class));}
        catch(RuntimeException e){state.setText("Android şarj servisini başlatamadı. Uygulamayı yeniden açın.");return;}
        refresh();
        if(!Settings.canDrawOverlays(this)&&!prefs.getBoolean(ASKED,false)){
            prefs.edit().putBoolean(ASKED,true).apply();
            requestDisplayPermission();
        }
    }
    @Override protected void onStop(){
        if(receiverRegistered){unregisterReceiver(battery);receiverRegistered=false;}
        super.onStop();
    }
    private void requestDisplayPermission(){
        // If a user denies or revokes it, only this explicit setup action retries.
        // Plugging/unplugging never opens this permission screen.
        try{startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                Uri.parse("package:"+getPackageName())));}
        catch(ActivityNotFoundException e){
            try{startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION));}
            catch(ActivityNotFoundException ignored){
                Toast.makeText(this,"Telefon ayarlarından üstte gösterme iznini verin.",Toast.LENGTH_LONG).show();
            }
        }
    }
    private void refresh(){
        boolean allowed=Settings.canDrawOverlays(this);
        state.setText(allowed?"Otomatik şarj bildirimi • Çevrimdışı":"Sesli bildirim hazır • Ekran izni eksik");
        hint.setText(allowed
                ?"Şarjdayken ekran kilitlenirse gösterge açılır. Kilit açıkken yalnızca ses duyulur. Kablo çıkarıldığında gösterge kapanır."
                :"Kilitli ekran göstergesi için üstte gösterme izni verin.");
        hint.setTextColor(allowed?0xffa2b9a9:0xff6bf58b);
        hint.setOnClickListener(allowed?null:v->requestDisplayPermission());
        hint.setClickable(!allowed);
    }
}
