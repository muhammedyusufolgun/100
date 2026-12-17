package com.olgun.yuz;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.*;
import android.provider.Settings;
import java.util.ArrayDeque;

/** Event-driven local monitor. No polling, network, wake lock or keyguard dismissal. */
public final class ChargeService extends Service {
    static final String PREFS="charge_settings", ENABLED="enabled";
    private static final String CHANNEL="charge_monitor";
    private static final int NOTICE=100;
    private static ChargeService active;
    private final ArrayDeque<Integer> speechQueue=new ArrayDeque<>();
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable delayedDisplay=this::refreshDisplay;
    private SharedPreferences prefs;
    private KeyguardManager keyguard;
    private PowerManager power;
    private ChargeSession session;
    private ChargeDisplayActivity display;
    private MediaPlayer speech;
    private boolean registered, displayRequested, batteryInitialized;
    private final BroadcastReceiver receiver=new BroadcastReceiver(){
        @Override public void onReceive(Context context,Intent intent){
            String action=intent.getAction();
            if(Intent.ACTION_BATTERY_CHANGED.equals(action)){
                applyBattery(intent.getIntExtra(BatteryManager.EXTRA_PLUGGED,0)!=0,
                        readPercent(intent,session.percent()));
            }else if(Intent.ACTION_SCREEN_OFF.equals(action)){
                closeDisplay();
            }else if(Intent.ACTION_USER_PRESENT.equals(action)){
                // A genuine system unlock returns to the prior user interface.
                dismissSessionDisplay();
            }else if(Intent.ACTION_SCREEN_ON.equals(action)){
                displayRequested=false;
                refreshDisplay();
                // A single check after the system lock-screen transition; no polling.
                if(session.plugged()&&session.lockedSession()&&display==null&&!displayRequested){
                    handler.removeCallbacks(delayedDisplay);
                    handler.postDelayed(delayedDisplay,220);
                }
            }
        }
    };
    @Override public void onCreate(){
        super.onCreate();
        active=this;
        prefs=getSharedPreferences(PREFS,MODE_PRIVATE);
        keyguard=getSystemService(KeyguardManager.class);
        power=getSystemService(PowerManager.class);
        session=new ChargeSession(prefs.getBoolean("plugged",false),
                prefs.getBoolean("full_announced",false),prefs.getBoolean("locked_session",false));
    }
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(!prefs.getBoolean(ENABLED,false)){
            stopSelf();return START_NOT_STICKY;
        }
        Notification notice=buildNotice();
        if(Build.VERSION.SDK_INT>=34)
            startForeground(NOTICE,notice,ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(NOTICE,notice);
        if(!registered){
            IntentFilter filter=new IntentFilter();
            filter.addAction(Intent.ACTION_BATTERY_CHANGED);
            filter.addAction(Intent.ACTION_SCREEN_ON);
            filter.addAction(Intent.ACTION_SCREEN_OFF);
            filter.addAction(Intent.ACTION_USER_PRESENT);
            Intent sticky;
            if(Build.VERSION.SDK_INT>=33)sticky=registerReceiver(receiver,filter,Context.RECEIVER_NOT_EXPORTED);
            else sticky=registerReceiver(receiver,filter);
            registered=true;
            if(sticky!=null) applyBattery(sticky.getIntExtra(BatteryManager.EXTRA_PLUGGED,0)!=0,
                    readPercent(sticky,session.percent()));
        }else refreshDisplay();
        return START_STICKY;
    }
    private Notification buildNotice(){
        NotificationManager manager=getSystemService(NotificationManager.class);
        NotificationChannel channel=new NotificationChannel(CHANNEL,"Şarj bildirimi",NotificationManager.IMPORTANCE_LOW);
        channel.setDescription("Şarj bağlantısını ve pil yüzdesini çevrimdışı algılar.");
        channel.setShowBadge(false);
        manager.createNotificationChannel(channel);
        PendingIntent open=PendingIntent.getActivity(this,0,new Intent(this,MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE|PendingIntent.FLAG_UPDATE_CURRENT);
        return new Notification.Builder(this,CHANNEL)
                .setSmallIcon(R.drawable.ic_status).setContentTitle("%100")
                .setContentText("Otomatik şarj bildirimi").setContentIntent(open)
                .setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false)
                .setVisibility(Notification.VISIBILITY_PRIVATE).build();
    }
    static int readPercent(Intent b,int fallback){
        int level=b.getIntExtra(BatteryManager.EXTRA_LEVEL,-1),scale=b.getIntExtra(BatteryManager.EXTRA_SCALE,-1);
        if(level<0||scale<=0)return fallback;
        return Math.min(100,Math.max(0,(int)(level*100L/scale)));
    }
    private void applyBattery(boolean connected,int newPercent){
        // Sleeping or locked at the instant the cable session begins. An already
        // unlocked foreground app is never covered by the charging display.
        boolean locked=keyguard.isKeyguardLocked()||!power.isInteractive();
        ChargeSession.Event event=session.battery(connected,newPercent,locked);
        boolean first=!batteryInitialized;
        batteryInitialized=true;
        if(event.connected||event.disconnected||event.full)persist();
        if(event.disconnected)closeDisplay();
        if(event.connected){
            displayRequested=false;
            enqueue(R.raw.bismillah);
        }
        if(event.full)enqueue(R.raw.full_charge);
        if(first||event.changed)refreshDisplay();
    }
    private void persist(){
        prefs.edit().putBoolean("plugged",session.plugged())
                .putBoolean("full_announced",session.fullAnnounced())
                .putBoolean("locked_session",session.lockedSession())
                .remove("dismissed").apply();
    }
    private boolean displayAllowed(){
        return session.mayDisplay(power.isInteractive(),keyguard.isKeyguardLocked())
                && Settings.canDrawOverlays(this);
    }
    private void refreshDisplay(){
        if(!displayAllowed()){
            if(display!=null)closeDisplay();
            return;
        }
        if(display!=null){display.showPercent(session.percent(),true);return;}
        if(displayRequested)return;
        displayRequested=true;
        // User-granted display-over-apps special access is the Android exception
        // that permits starting this lock-screen activity while in the background.
        Intent i=new Intent(this,ChargeDisplayActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TOP|
                        Intent.FLAG_ACTIVITY_NO_ANIMATION|Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
        try{startActivity(i);}catch(RuntimeException ignored){
            // Some devices restrict background activity starts. Voice remains active.
        }
    }
    private void closeDisplay(){
        handler.removeCallbacks(delayedDisplay);
        displayRequested=false;
        ChargeDisplayActivity old=display;
        display=null;
        if(old!=null)old.closeDisplay();
    }
    private void dismissSessionDisplay(){
        if(session.dismissDisplay())persist();
        closeDisplay();
    }
    static void attachDisplay(ChargeDisplayActivity a){
        ChargeService s=active;
        if(s!=null)s.display=a;
    }
    static void detachDisplay(ChargeDisplayActivity a){
        ChargeService s=active;
        if(s!=null&&s.display==a)s.display=null;
    }
    static boolean syncDisplay(ChargeDisplayActivity a){
        ChargeService s=active;
        if(s==null||!s.displayAllowed())return false;
        s.display=a;
        a.showPercent(s.session.percent(),false);
        return true;
    }
    static void dismissCurrentDisplay(){
        ChargeService s=active;
        if(s!=null)s.dismissSessionDisplay();
    }
    private void enqueue(int resId){
        speechQueue.add(resId);
        playNext();
    }
    private void playNext(){
        if(speech!=null||speechQueue.isEmpty())return;
        Integer id=speechQueue.poll();
        try{
            AudioAttributes attributes=new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
            MediaPlayer player=MediaPlayer.create(this,id,attributes,0);
            if(player==null){playNext();return;}
            speech=player;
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
        if(player!=speech)return;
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
        closeDisplay();stopSpeech();
        if(registered){unregisterReceiver(receiver);registered=false;}
        if(active==this)active=null;
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent){return null;}
}
