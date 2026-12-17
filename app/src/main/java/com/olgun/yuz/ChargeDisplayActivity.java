package com.olgun.yuz;

import android.app.Activity;
import android.os.Build;
import android.os.Bundle;
import android.view.WindowManager;

/** Occludes the lock screen without unlocking it or waking a sleeping display. */
public final class ChargeDisplayActivity extends Activity {
    private ChargeView view;
    private boolean closing;
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        if(Build.VERSION.SDK_INT>=27){
            setShowWhenLocked(true);
            setTurnScreenOn(false);
        }else{
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED);
        }
        // Never request keyguard dismissal, acquire a wake lock or keep the screen on.
        view=new ChargeView(this);
        view.setOnClickListener(v->dismissForSession());
        setContentView(view);
        ChargeService.attachDisplay(this);
        sync();
    }
    @Override protected void onResume(){
        super.onResume();
        sync();
    }
    private void sync(){
        if(!ChargeService.syncDisplay(this)) closeDisplay();
    }
    void showPercent(int percent,boolean animate){
        if(!closing && view!=null)view.setLevel(percent,animate);
    }
    void closeDisplay(){
        if(closing)return;
        closing=true;
        finishAndRemoveTask();
        overridePendingTransition(0,0);
    }
    private void dismissForSession(){
        ChargeService.dismissCurrentDisplay();
        closeDisplay();
    }
    @Override public void onBackPressed(){dismissForSession();}
    @Override protected void onDestroy(){
        ChargeService.detachDisplay(this);
        super.onDestroy();
    }
}
