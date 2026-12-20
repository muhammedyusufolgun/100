package com.olgun.yuz.metin;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.UserManager;
/** Monitor process is the only writer, including direct boot. */
final class MonitorStore {
    private MonitorStore(){}
    static SharedPreferences open(Context context){
        Context device=context.createDeviceProtectedStorageContext();
        SharedPreferences p=device.getSharedPreferences(ChargeService.PREFS,Context.MODE_PRIVATE);
        UserManager users=context.getSystemService(UserManager.class);
        if(!p.contains(ChargeService.ENABLED)&&users!=null&&users.isUserUnlocked()){
            try{
                if(device.moveSharedPreferencesFrom(context,ChargeService.PREFS))
                    p=device.getSharedPreferences(ChargeService.PREFS,Context.MODE_PRIVATE);
            }catch(RuntimeException ignored){}
        }
        return p;
    }
}
