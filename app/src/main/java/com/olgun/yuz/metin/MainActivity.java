package com.olgun.yuz.metin;
import android.app.Activity;
import android.graphics.Typeface;
import android.graphics.Rect;
import android.graphics.Insets;
import android.graphics.drawable.GradientDrawable;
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
    private FrameLayout root;
    private ScrollView settingsPanel;
    private LinearLayout settingsContent;
    private EditText connectedField, fullField;
    private int keyboardInset=-1;
    private int savedColor=IndicatorPalette.DEFAULT, selectedColor=IndicatorPalette.DEFAULT;
    private final TextView[] colorTiles=new TextView[IndicatorPalette.COLORS.length];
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
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE|WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        if(Build.VERSION.SDK_INT>=30)getWindow().setDecorFitsSystemWindows(false);
        root=new FrameLayout(this);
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
            if(Build.VERSION.SDK_INT>=30){
                Insets bars=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                Insets ime=insets.getInsets(WindowInsets.Type.ime());
                permissions.setPadding(pad,pad,pad,pad+bars.bottom);
                if(settingsPanel!=null){
                    FrameLayout.LayoutParams lp=(FrameLayout.LayoutParams)settingsPanel.getLayoutParams();
                    // The actual scroll viewport ends ABOVE the keyboard. Padding
                    // the scroll contents alone leaves the lower field obscured.
                    int bottom=Math.max(bars.bottom,ime.bottom);
                    if(lp.leftMargin!=bars.left||lp.topMargin!=bars.top||lp.rightMargin!=bars.right||lp.bottomMargin!=bottom){
                        lp.setMargins(bars.left,bars.top,bars.right,bottom);
                        settingsPanel.setLayoutParams(lp);
                    }
                    if(keyboardInset!=ime.bottom){
                        keyboardInset=ime.bottom;
                        if(ime.bottom>0)revealFocusedFieldAfterLayout();
                    }
                }
            }else{
                // On older Android, the decor itself is resized by adjustResize.
                permissions.setPadding(pad,pad,pad,pad+insets.getSystemWindowInsetBottom());
            }
            return insets;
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
        if(settingsPanel==null)restoreSavedColor();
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
    private void revealFocusedFieldAfterLayout(){
        final ScrollView panel=settingsPanel;
        if(panel==null)return;
        panel.post(()->{
            if(panel!=settingsPanel)return;
            View focused=panel.findFocus();
            if(focused instanceof EditText){
                Rect caret=new Rect();
                focused.getFocusedRect(caret);
                caret.top=Math.max(0,caret.top-dp(8));caret.bottom+=dp(12);
                focused.requestRectangleOnScreen(caret,false);
            }
        });
    }
    private int dp(float n){return Math.round(n*getResources().getDisplayMetrics().density);}
    private EditText speechField(LinearLayout layout,String label,String value){
        LinearLayout frame=new LinearLayout(this);
        frame.setOrientation(LinearLayout.VERTICAL);
        frame.setPadding(dp(12),dp(10),dp(12),dp(8));
        GradientDrawable border=new GradientDrawable();
        border.setColor(0xff090909);border.setStroke(dp(1),0xff777777);border.setCornerRadius(dp(5));
        frame.setBackground(border);
        LinearLayout.LayoutParams frameParams=new LinearLayout.LayoutParams(-1,-2);
        frameParams.bottomMargin=dp(10);
        layout.addView(frame,frameParams);
        TextView title=new TextView(this);
        title.setText(label);title.setTextColor(0xffeeeeee);
        title.setTextSize(16);title.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        frame.addView(title);
        EditText field=new EditText(this);
        field.setInputType(InputType.TYPE_CLASS_TEXT|InputType.TYPE_TEXT_FLAG_MULTI_LINE|InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);
        field.setTypeface(Typeface.DEFAULT,Typeface.NORMAL);
        field.setTextSize(16);field.setTextColor(0xffeeeeee);
        field.setGravity(Gravity.TOP|Gravity.START);
        field.setLines(4);field.setMaxLines(4);
        field.setHorizontallyScrolling(false);field.setVerticalScrollBarEnabled(true);
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(1000)});
        field.setText(value);
        // Let a drag cross the text editor into the outer page when the
        // editor has no additional text to scroll. Long text remains editable.
        field.setOnTouchListener(new View.OnTouchListener(){
            private float lastY;
            @Override public boolean onTouch(View view,MotionEvent event){
                if(event.getActionMasked()==MotionEvent.ACTION_DOWN){
                    lastY=event.getY();
                    view.getParent().requestDisallowInterceptTouchEvent(false);
                }else if(event.getActionMasked()==MotionEvent.ACTION_MOVE){
                    float y=event.getY();
                    int direction=y<lastY?1:-1;
                    view.getParent().requestDisallowInterceptTouchEvent(view.canScrollVertically(direction));
                    lastY=y;
                }else if(event.getActionMasked()==MotionEvent.ACTION_UP||event.getActionMasked()==MotionEvent.ACTION_CANCEL){
                    view.getParent().requestDisallowInterceptTouchEvent(false);
                }
                return false;
            }
        });
        field.setOnFocusChangeListener((view,focused)->{if(focused)revealFocusedFieldAfterLayout();});
        frame.addView(field,new LinearLayout.LayoutParams(-1,-2));
        return field;
    }
    private void showSpeechSettings(){
        if(isFinishing()||isDestroyed()||settingsPanel!=null){return;}
        Bundle values;
        try{values=getContentResolver().call(SpeechSettings.URI,"read",null,null);}
        catch(RuntimeException e){values=null;}
        if(values==null){preview.setSettingsMode(false);Toast.makeText(this,"Ayarlar okunamadı.",Toast.LENGTH_LONG).show();return;}
        savedColor=IndicatorPalette.sanitize(values.getInt(SpeechSettings.COLOR,IndicatorPalette.DEFAULT));
        selectedColor=savedColor;preview.setIndicatorColor(savedColor);
        settingsPanel=new ScrollView(this);
        settingsPanel.setFillViewport(true);
        settingsPanel.setVerticalScrollBarEnabled(true);
        settingsPanel.setScrollbarFadingEnabled(false);
        settingsPanel.addOnLayoutChangeListener((view,l,t,r,b,ol,ot,orr,ob)->{if(b-t<ob-ot)revealFocusedFieldAfterLayout();});
        keyboardInset=-1;
        settingsPanel.setBackgroundColor(0xff000000);
        settingsContent=new LinearLayout(this);
        settingsContent.setOrientation(LinearLayout.VERTICAL);
        settingsContent.setPadding(dp(16),dp(12),dp(16),dp(16));
        settingsContent.setFocusableInTouchMode(true);
        root.removeView(preview);
        permissions.setVisibility(View.GONE);
        settingsContent.addView(preview,new LinearLayout.LayoutParams(-1,dp(230)));
        connectedField=speechField(settingsContent,"Şarja Takılınca:",values.getString(SpeechSettings.CONNECTED,SpeechSettings.DEFAULT_CONNECTED));
        fullField=speechField(settingsContent,"Şarja %100 Dolduğunda:",values.getString(SpeechSettings.FULL,SpeechSettings.DEFAULT_FULL));
        addPalette(settingsContent);
        Button save=new Button(this);save.setText("Kaydet");
        save.setOnClickListener(v->saveSpeechSettings());
        settingsContent.addView(save,new LinearLayout.LayoutParams(-1,-2));
        settingsPanel.addView(settingsContent,new ScrollView.LayoutParams(-1,-2));
        root.addView(settingsPanel,new FrameLayout.LayoutParams(-1,-1));
        root.requestApplyInsets();
        settingsContent.requestFocus();
    }
    private void restoreSavedColor(){
        try{
            Bundle values=getContentResolver().call(SpeechSettings.URI,"read",null,null);
            if(values!=null)savedColor=IndicatorPalette.sanitize(values.getInt(SpeechSettings.COLOR,IndicatorPalette.DEFAULT));
        }catch(RuntimeException ignored){}
        preview.setIndicatorColor(savedColor);
    }
    private void addPalette(LinearLayout layout){
        TextView title=new TextView(this);title.setText("Gösterge rengi");
        title.setTextColor(0xffeeeeee);title.setTextSize(16);
        title.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        layout.addView(title);
        for(int row=0;row<4;row++){
            LinearLayout colors=new LinearLayout(this);colors.setOrientation(LinearLayout.HORIZONTAL);
            layout.addView(colors,new LinearLayout.LayoutParams(-1,dp(48)));
            for(int column=0;column<5;column++){
                final int index=row*5+column;
                TextView tile=new TextView(this);
                tile.setGravity(Gravity.CENTER);tile.setTextSize(20);tile.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(0,-1,1f);
                lp.setMargins(dp(3),dp(3),dp(3),dp(3));
                colors.addView(tile,lp);colorTiles[index]=tile;
                tile.setContentDescription(IndicatorPalette.NAMES[index]);
                tile.setOnClickListener(v->{selectedColor=IndicatorPalette.COLORS[index];preview.setIndicatorColor(selectedColor);updatePalette();});
            }
        }
        updatePalette();
    }
    private void updatePalette(){
        for(int i=0;i<colorTiles.length;i++){
            TextView tile=colorTiles[i];
            if(tile==null)continue;
            int color=IndicatorPalette.COLORS[i];
            boolean selected=color==selectedColor;
            GradientDrawable shape=new GradientDrawable();
            shape.setColor(color);shape.setCornerRadius(dp(6));
            if(selected)shape.setStroke(dp(3),0xffeeeeee);
            tile.setBackground(shape);
            int brightness=(android.graphics.Color.red(color)*299+android.graphics.Color.green(color)*587+android.graphics.Color.blue(color)*114)/1000;
            tile.setTextColor(brightness>150?0xff000000:0xffffffff);
            tile.setText(selected?"✓":"");
            tile.setSelected(selected);
            tile.setContentDescription(IndicatorPalette.NAMES[i]+(selected?", seçili":""));
        }
    }
    private void saveSpeechSettings(){
        Bundle data=new Bundle();
        data.putString(SpeechSettings.CONNECTED,connectedField.getText().toString());
        data.putString(SpeechSettings.FULL,fullField.getText().toString());
        data.putInt(SpeechSettings.COLOR,selectedColor);
        try{
            Bundle result=getContentResolver().call(SpeechSettings.URI,"save",null,data);
            if(result!=null&&result.getBoolean("saved")){savedColor=selectedColor;closeSpeechSettings();return;}
        }catch(RuntimeException ignored){}
        Toast.makeText(this,"Ayarlar kaydedilemedi. Tekrar deneyin.",Toast.LENGTH_LONG).show();
    }
    private void closeSpeechSettings(){
        if(settingsPanel==null)return;
        ((android.view.inputmethod.InputMethodManager)getSystemService(INPUT_METHOD_SERVICE))
                .hideSoftInputFromWindow(settingsContent.getWindowToken(),0);
        settingsContent.removeView(preview);
        root.removeView(settingsPanel);
        settingsPanel=null;settingsContent=null;connectedField=null;fullField=null;keyboardInset=-1;
        java.util.Arrays.fill(colorTiles,null);
        preview.setIndicatorColor(savedColor);
        preview.setSettingsMode(false);
        root.addView(preview,0,new FrameLayout.LayoutParams(-1,-1));
        refresh();
    }
    @Override public void onBackPressed(){
        if(settingsPanel!=null)closeSpeechSettings();
        else super.onBackPressed();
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
        permissions.setVisibility(settingsPanel!=null||(overlay.getVisibility()==View.GONE&&batteryOpt.getVisibility()==View.GONE)?View.GONE:View.VISIBLE);
    }
}
