package com.olgun.yuz.metin;

import android.content.*;

public final class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context,Intent intent){
        if(!Intent.ACTION_LOCKED_BOOT_COMPLETED.equals(intent.getAction()) &&
                !Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction()) &&
                !Intent.ACTION_MY_PACKAGE_REPLACED.equals(intent.getAction())) return;
        if(MonitorStore.open(context)
                .getBoolean(ChargeService.ENABLED,false)) {
            try { context.startForegroundService(new Intent(context,ChargeService.class)); }
            catch(IllegalStateException | SecurityException ignored) {
                // Some OEM power restrictions require the user to reopen the app.
            }
        }
    }
}
