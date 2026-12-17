package com.olgun.yuz;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.graphics.PixelFormat;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.*;
import android.provider.Settings;
import android.view.*;
import java.util.ArrayDeque;

/** No polling, no network, no continuous animation or wake lock. */
public final class ChargeService extends Service {
    static final String PREFS="charge_settings", ENABLED="enabled";
    static final String ACTION_STOP="com.olgun.yuz.STOP";
    private static final String CHANNEL="charge_monitor";
    private static final int NOTICE=100;
    private final ArrayDeque<Integer> speechQueue=new ArrayDeque<>();
    private SharedPreferences prefs;
    private WindowManager windows;
    private KeyguardManager keyguard;
    private PowerManager power;
    private ChargeView overlay;
    private MediaPlayer speech;
    private boolean registered, plugged, fullAnnounced, dismissed, batteryInitialized;
    private int percent=0;
    private final BroadcastReceiver receiver=new BroadcastReceiver(){
        @Override public void onReceive(Context context,Intent intent){
            String action=intent.getAction();
            if(Intent.ACTION_BATTERY_CHANGED.equals(action)) {
                updateBattery(intent);
            } else if(Intent.ACTION_POWER_DISCONNECTED.equals(action)){
                applyPower(false,percent);
            } else if(Intent.ACTION_POWER_CONNECTED.equals(action)) {
                // Battery sticky broadcast supplies the actual percentage and plug state.
                // Power-connected can arrive before the sticky state; trust its connection.
                Intent b=registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
                int value=b==null?percent:readPercent(b,percent);
                applyPower(true,value);
            } else if(Intent.ACTION_SCREEN_OFF.equals(action)){
                removeOverlay();
            } else {
                refreshOverlay();
            }
        }
    };
    @Override public void onCreate(){
        super.onCreate();
        prefs=getSharedPreferences(PREFS,MODE_PRIVATE);
        windows=getSystemService(WindowManager.class);
        keyguard=getSystemService(KeyguardManager.class);
        power=getSystemService(PowerManager.class);
        plugged=prefs.getBoolean("plugged",false);
        fullAnnounced=prefs.getBoolean("full_announced",false);
        dismissed=prefs.getBoolean("dismissed",false);
    }
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(intent!=null && ACTION_STOP.equals(intent.getAction())){
            prefs.edit().putBoolean(ENABLED,false).remove("plugged").remove("full_announced").remove("dismissed").apply();
            stopForeground(STOP_FOREGROUND_REMOVE);
            stopSelf();
            return START_NOT_STICKY;
        }
        if(!prefs.getBoolean(ENABLED,false)){
            stopSelf(); return START_NOT_STICKY;
        }
        Notification notification=buildNotice();
        if(Build.VERSION.SDK_INT>=34)
            startForeground(NOTICE,notification,ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(NOTICE,notification);
        if(!registered){
            IntentFilter filter=new IntentFilter();
            filter.addAction(Intent.ACTION_BATTERY_CHANGED);
            filter.addAction(Intent.ACTION_POWER_CONNECTED);
            filter.addAction(Intent.ACTION_POWER_DISCONNECTED);
            filter.addAction(Intent.ACTION_SCREEN_ON);
            filter.addAction(Intent.ACTION_SCREEN_OFF);
            filter.addAction(Intent.ACTION_USER_PRESENT);
            Intent sticky;
            if(Build.VERSION.SDK_INT>=33)
                sticky=registerReceiver(receiver,filter,Context.RECEIVER_NOT_EXPORTED);
            else sticky=registerReceiver(receiver,filter);
            registered=true;
            if(sticky!=null) updateBattery(sticky);
        } else refreshOverlay();
        return START_STICKY;
    }
    private Notification buildNotice(){
        NotificationManager manager=getSystemService(NotificationManager.class);
        NotificationChannel channel=new NotificationChannel(CHANNEL,"Şarj izleme",NotificationManager.IMPORTANCE_LOW);
        channel.setDescription("Kablo ve pil durumu için çevrimdışı izleme");
        channel.setShowBadge(false);
        manager.createNotificationChannel(channel);
        PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        PendingIntent stop=PendingIntent.getService(this,1,
                new Intent(this,ChargeService.class).setAction(ACTION_STOP),
                PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this,CHANNEL)
                .setSmallIcon(R.drawable.ic_status).setContentTitle("%100 • Şarj izleme")
                .setContentText("Çevrimdışı izleme etkin").setContentIntent(open)
                .setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false)
                .addAction(new Notification.Action.Builder(null,"Durdur",stop).build())
                .setVisibility(Notification.VISIBILITY_PRIVATE).build();
    }
    static int readPercent(Intent b,int fallback){
        int level=b.getIntExtra(BatteryManager.EXTRA_LEVEL,-1),scale=b.getIntExtra(BatteryManager.EXTRA_SCALE,-1);
        if(level<0 || scale<=0) return fallback;
        return Math.min(100,Math.max(0,(int)(level*100L/scale)));
    }
    private void updateBattery(Intent b){
        applyPower(b.getIntExtra(BatteryManager.EXTRA_PLUGGED,0)!=0,readPercent(b,percent));
    }
    private void applyPower(boolean connected,int newPercent){
        boolean needsRefresh=!batteryInitialized || percent!=newPercent || plugged!=connected;
        batteryInitialized=true;
        percent=newPercent;
        boolean changed=plugged!=connected;
        if(changed){
            plugged=connected;
            fullAnnounced=false;
            dismissed=false;
            if(connected) enqueue(R.raw.bismillah);
            else stopSpeech();
        }
        if(plugged && percent==100 && !fullAnnounced){
            fullAnnounced=true;
            enqueue(R.raw.full_charge);
            changed=true;
        }
        if(changed) persistSession();
        // Some system battery broadcasts reflect temperature or voltage changes;
        // they must not redraw or query window permissions if % and plug are unchanged.
        if(needsRefresh) refreshOverlay();
    }
    private void persistSession(){
        prefs.edit().putBoolean("plugged",plugged).putBoolean("full_announced",fullAnnounced)
                .putBoolean("dismissed",dismissed).apply();
    }
    private void refreshOverlay(){
        if(!plugged || dismissed || !power.isInteractive() || keyguard.isKeyguardLocked()
                || !Settings.canDrawOverlays(this)){
            removeOverlay(); return;
        }
        if(overlay!=null){
            overlay.setLevel(percent,true); return;
        }
        ChargeView view=new ChargeView(this);
        view.setLevel(percent,false);
        view.setOnClickListener(v->{
            dismissed=true; persistSession(); removeOverlay();
        });
        // The original wallpaper and the active app are not changed. The system lock,
        // status bar and navigation remain under Android's control.
        WindowManager.LayoutParams lp=new WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.OPAQUE);
        lp.gravity=Gravity.CENTER;
        try{
            windows.addView(view,lp);
            overlay=view;
        }catch(RuntimeException ignored){
            // Permission can be revoked while the monitor is active.
            overlay=null;
        }
    }
    private void removeOverlay(){
        ChargeView old=overlay;
        overlay=null;
        if(old!=null){
            try{windows.removeViewImmediate(old);}catch(IllegalArgumentException ignored){}
        }
    }
    private void enqueue(int resId){
        speechQueue.add(resId);
        playNext();
    }
    private void playNext(){
        if(speech!=null || speechQueue.isEmpty()) return;
        Integer id=speechQueue.poll();
        try{
            AudioAttributes attributes=new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
            MediaPlayer player=MediaPlayer.create(this,id,attributes,0);
            if(player==null){playNext();return;}
            speech=player;
            // Use the full media-stream level, but never change the user's phone volume.
            player.setVolume(1f,1f);
            player.setOnCompletionListener(this::finishPlayer);
            player.setOnErrorListener((mp,what,extra)->{finishPlayer(mp);return true;});
            player.start();
        }catch(RuntimeException e){
            if(speech!=null){speech.release();speech=null;}
            playNext();
        }
    }
    private void finishPlayer(MediaPlayer player){
        if(player!=speech) return;
        speech=null;
        player.release();
        playNext();
    }
    private void stopSpeech(){
        speechQueue.clear();
        if(speech!=null){
            MediaPlayer old=speech;speech=null;
            old.release();
        }
    }
    @Override public void onDestroy(){
        removeOverlay();stopSpeech();
        if(registered){unregisterReceiver(receiver);registered=false;}
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent){return null;}
}
