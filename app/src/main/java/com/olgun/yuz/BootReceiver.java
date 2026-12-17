package com.olgun.yuz;

import android.content.*;

public final class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context,Intent intent){
        if(!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction()) && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction())) return;
        if(context.getSharedPreferences(ChargeService.PREFS,Context.MODE_PRIVATE)
                .getBoolean(ChargeService.ENABLED,false)) {
            try { context.startForegroundService(new Intent(context,ChargeService.class)); }
            catch(IllegalStateException | SecurityException ignored) {
                // Some OEM power restrictions require the user to reopen the app.
            }
        }
    }
}
