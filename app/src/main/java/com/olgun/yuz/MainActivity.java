package com.olgun.yuz;
import android.app.Activity;
import android.app.AlertDialog;
import android.text.InputFilter;
import android.text.InputType;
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
        preview.enableSettingsGesture(this::showSpeechSettings);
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
        Intent sticky=Build.VERSION.SDK_INT>=33?registerReceiver(battery,f,Context.RECEIVER_EXPORTED):registerReceiver(battery,f);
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
    private EditText speechField(LinearLayout layout,String label,String value){
        TextView title=new TextView(this);
        title.setText(label);layout.addView(title);
        EditText field=new EditText(this);
        field.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        field.setMinLines(2);field.setMaxLines(4);
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(1000)});
        field.setText(value);layout.addView(field,new LinearLayout.LayoutParams(-1,-2));
        return field;
    }
    private void showSpeechSettings(){
        if(isFinishing()||isDestroyed())return;
        Bundle values;
        try{values=getContentResolver().call(SpeechSettings.URI,"read",null,null);}
        catch(RuntimeException e){values=null;}
        if(values==null){Toast.makeText(this,"Ayarlar okunamadı.",Toast.LENGTH_LONG).show();return;}
        LinearLayout layout=new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        int pad=(int)(20*getResources().getDisplayMetrics().density);
        layout.setPadding(pad,pad,pad,0);
        EditText connected=speechField(layout,"Şarj takıldığında seslendirilecek metin",values.getString(SpeechSettings.CONNECTED,SpeechSettings.DEFAULT_CONNECTED));
        EditText full=speechField(layout,"Şarj %100 olduğunda seslendirilecek metin",values.getString(SpeechSettings.FULL,SpeechSettings.DEFAULT_FULL));
        ScrollView scroll=new ScrollView(this);scroll.addView(layout);
        AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Şarj seslendirme ayarları")
                .setView(scroll).setPositiveButton("Tamam",null).create();
        dialog.setOnDismissListener(d->preview.setSettingsMode(false));
        dialog.getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            Bundle data=new Bundle();
            data.putString(SpeechSettings.CONNECTED,connected.getText().toString());
            data.putString(SpeechSettings.FULL,full.getText().toString());
            try{
                Bundle result=getContentResolver().call(SpeechSettings.URI,"save",null,data);
                if(result!=null&&result.getBoolean("saved")){dialog.dismiss();return;}
            }catch(RuntimeException ignored){}
            Toast.makeText(this,"Ayarlar kaydedilemedi. Tekrar deneyin.",Toast.LENGTH_LONG).show();
        });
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
