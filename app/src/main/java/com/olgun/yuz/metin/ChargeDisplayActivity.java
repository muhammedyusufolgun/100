package com.olgun.yuz.metin;

import android.app.Activity;
import android.os.Build;
import android.os.Bundle;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;

/** Displays the charge circle above keyguard; never dismisses or unlocks keyguard. */
public final class ChargeDisplayActivity extends Activity {
    static final String SESSION="charge_session", WAKE="charge_wake";
    private ChargeView view;
    private boolean closing, appearanceAnimated;
    private long token;
    @Override protected void onCreate(Bundle state){
        super.onCreate(state);
        token=getIntent().getLongExtra(SESSION,-1L);
        boolean wake=getIntent().getBooleanExtra(WAKE,false);
        // A delayed/replayed start must not wake a phone after unplug or unlock.
        if(!ChargeService.isCurrentLockedSession(token)){closeDisplay();return;}
        if(Build.VERSION.SDK_INT>=27){
            setShowWhenLocked(true);
            setTurnScreenOn(wake);
        }else{
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED);
            if(wake)getWindow().addFlags(WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }
        // Full-screen black; system navigation can be revealed by a swipe.
        getWindow().setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
                WindowManager.LayoutParams.FLAG_FULLSCREEN);
        view=new ChargeView(this);
        view.setIndicatorColor(SpeechSettings.indicatorColor(this));
        view.setOnClickListener(v->dismissForSession());
        // Create the window decor BEFORE asking for its insets controller.
        // Calling PhoneWindow.getInsetsController on a null DecorView caused
        // a fatal crash when launched over a sleeping/locked phone.
        setContentView(view);
        applyImmersive();
        if(!ChargeService.attachDisplay(this,token)){closeDisplay();return;}
        sync();
    }
    private void applyImmersive(){
        // getDecorView() initializes the decor even if the window is not yet
        // attached. View.getWindowInsetsController() safely returns null then.
        View decor=getWindow().getDecorView();
        if(Build.VERSION.SDK_INT>=30){
            getWindow().setDecorFitsSystemWindows(false);
            WindowInsetsController controller=decor.getWindowInsetsController();
            if(controller!=null){
                controller.hide(WindowInsets.Type.systemBars());
                controller.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                return;
            }
        }
        // Initial layout fallback; onWindowFocusChanged reapplies the modern API.
        decor.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN|
                View.SYSTEM_UI_FLAG_HIDE_NAVIGATION|View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
    }
    @Override protected void onResume(){
        super.onResume();
        sync();
        // This is a one-shot wake, never a repeated wake or KEEP_SCREEN_ON.
        if(!closing)getWindow().getDecorView().postDelayed(()->{
            if(Build.VERSION.SDK_INT>=27)setTurnScreenOn(false);
            else getWindow().clearFlags(WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        },1000);
    }
    @Override public void onWindowFocusChanged(boolean hasFocus){
        super.onWindowFocusChanged(hasFocus);
        // Biometric unlock can change keyguard while this Activity stays resumed.
        if(hasFocus&&!closing){
            applyImmersive();sync();
            if(!closing&&view!=null&&!appearanceAnimated){
                appearanceAnimated=true;view.animateAppearance();
            }
        }
    }
    private void sync(){
        if(!ChargeService.syncDisplay(this,token))closeDisplay();
    }
    void showPercent(int percent){
        if(!closing&&view!=null){view.setIndicatorColor(SpeechSettings.indicatorColor(this));view.setLevel(percent,true);}
    }
    void closeDisplay(){
        if(closing)return;
        closing=true;
        finishAndRemoveTask();
        overridePendingTransition(0,0);
    }
    private void dismissForSession(){
        ChargeService.dismissCurrentDisplay(token);
        closeDisplay();
    }
    @Override public void onBackPressed(){dismissForSession();}
    @Override protected void onDestroy(){
        ChargeService.detachDisplay(this);
        super.onDestroy();
    }
}
