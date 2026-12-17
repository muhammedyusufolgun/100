package com.olgun.yuz;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.*;
import android.provider.Settings;
import java.util.ArrayDeque;

/** Event-driven cable monitor. No network, polling, persistent wake locks or unlocking. */
public final class ChargeService extends Service {
    static final String PREFS="charge_settings", ENABLED="enabled";
    private static final String CHANNEL="charge_monitor";
    private static final int NOTICE=100;
    private static ChargeService active;
    private final ArrayDeque<Integer> speechQueue=new ArrayDeque<>();
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable reconcile=this::reconcileBattery;
    private final Runnable retryDisplay=()->requestDisplay(false,false);
    private SharedPreferences prefs;
    private KeyguardManager keyguard;
    private PowerManager power;
    private ChargeSession session;
    private ChargeDisplayActivity display;
    private MediaPlayer speech;
    private boolean registered, displayRequested, initialSync;
    private long token=SystemClock.elapsedRealtimeNanos();

    private final BroadcastReceiver receiver=new BroadcastReceiver(){
        @Override public void onReceive(Context context,Intent intent){
            String action=intent.getAction();
            if(Intent.ACTION_POWER_CONNECTED.equals(action)){
                handler.removeCallbacks(reconcile);
                applyPower(true,true);
                readMatchingSticky();
            }else if(Intent.ACTION_POWER_DISCONNECTED.equals(action)){
                handler.removeCallbacks(reconcile);
                applyPower(false,false);
                readMatchingSticky();
            }else if(Intent.ACTION_BATTERY_CHANGED.equals(action)){
                boolean connected=isPlugged(intent);
                if(connected==session.plugged()){
                    handler.removeCallbacks(reconcile);
                    applyLevel(intent);
                }else{
                    // Power events are authoritative. Re-read one stable snapshot
                    // after a short delay only if a manufacturer missed the edge.
                    handler.removeCallbacks(reconcile);
                    handler.postDelayed(reconcile,500);
                }
            }else if(Intent.ACTION_SCREEN_OFF.equals(action)){
                closeDisplay();
            }else if(Intent.ACTION_USER_PRESENT.equals(action)){
                dismissSessionDisplay();
            }else if(Intent.ACTION_SCREEN_ON.equals(action)){
                // A screen naturally woken during this locked cable session can show
                // the indicator. Never wake on ordinary battery level changes.
                if(display==null&&!displayRequested){
                    requestDisplay(false,false);
                    if(session.plugged()&&session.lockedSession()&&!displayRequested){
                        handler.removeCallbacks(retryDisplay);
                        handler.postDelayed(retryDisplay,180);
                    }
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
        session=new ChargeSession(prefs.getBoolean("plugged",false),prefs.getBoolean("full_announced",false),
                prefs.getBoolean("locked_session",false));
    }
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(!prefs.getBoolean(ENABLED,false)){stopSelf();return START_NOT_STICKY;}
        Notification notice=buildNotice();
        if(Build.VERSION.SDK_INT>=34)startForeground(NOTICE,notice,ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(NOTICE,notice);
        if(!registered){
            IntentFilter f=new IntentFilter();
            f.addAction(Intent.ACTION_POWER_CONNECTED);
            f.addAction(Intent.ACTION_POWER_DISCONNECTED);
            f.addAction(Intent.ACTION_BATTERY_CHANGED);
            f.addAction(Intent.ACTION_SCREEN_ON);
            f.addAction(Intent.ACTION_SCREEN_OFF);
            f.addAction(Intent.ACTION_USER_PRESENT);
            Intent sticky;
            if(Build.VERSION.SDK_INT>=33)sticky=registerReceiver(receiver,f,Context.RECEIVER_NOT_EXPORTED);
            else sticky=registerReceiver(receiver,f);
            registered=true;
            if(sticky!=null){
                applyPower(isPlugged(sticky),false);
                applyLevel(sticky);
                initialSync=true;
            }
        }else if(initialSync)requestDisplay(false,false);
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
    private static boolean isPlugged(Intent b){return b.getIntExtra(BatteryManager.EXTRA_PLUGGED,0)!=0;}
    private boolean locked(){return keyguard.isKeyguardLocked()||keyguard.isDeviceLocked();}
    private Intent stickyBattery(){
        return registerReceiver(null,new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
    }
    private void readMatchingSticky(){
        Intent b=stickyBattery();
        if(b!=null&&isPlugged(b)==session.plugged())applyLevel(b);
    }
    private void reconcileBattery(){
        Intent b=stickyBattery();
        if(b==null)return;
        applyPower(isPlugged(b),true);
        applyLevel(b);
        initialSync=true;
    }
    private void applyPower(boolean connected,boolean wakeNewConnection){
        // Query the actual lock state only when entering a new cable session.
        ChargeSession.Event e=session.power(connected,connected&&!session.plugged()&&(locked()||!power.isInteractive()));
        if(!e.changed)return;
        token++;
        closeDisplay();
        persist();
        if(e.connected){
            enqueue(R.raw.bismillah);
            // A real new locked connection gets one permitted wake; the secure
            // keyguard remains engaged and its ordinary timeout stays unchanged.
            requestDisplay(wakeNewConnection,true);
            // A sleeping display may report the keyguard transition a fraction
            // later. Confirm that it is actually locked before requesting wake.
            if(wakeNewConnection&&session.lockedSession()&&!displayRequested){
                final long currentToken=token;
                handler.postDelayed(()->{
                    if(token==currentToken&&display==null&&!displayRequested)
                        requestDisplay(true,true);
                },250);
            }
        }
    }
    private void applyLevel(Intent b){
        boolean connected=isPlugged(b);
        if(connected!=session.plugged())return;
        int previous=session.percent();
        boolean full=session.level(readPercent(b,previous),connected);
        if(full){persist();enqueue(R.raw.full_charge);}
        if(display!=null&&previous!=session.percent())display.showPercent(session.percent());
        initialSync=true;
        // This also handles service restoration when the display is already lit.
        if(display==null&&!displayRequested&&power.isInteractive())requestDisplay(false,false);
    }
    private void persist(){
        prefs.edit().putBoolean("plugged",session.plugged())
                .putBoolean("full_announced",session.fullAnnounced())
                .putBoolean("locked_session",session.lockedSession())
                .remove("dismissed").apply();
    }
    private boolean displayAllowed(){
        return session.mayDisplay(locked())&&Settings.canDrawOverlays(this);
    }
    private void requestDisplay(boolean wake,boolean allowRetry){
        if(!displayAllowed()||(!wake&&!power.isInteractive())||display!=null||displayRequested)return;
        displayRequested=true;
        final long requestedToken=token;
        Intent i=new Intent(this,ChargeDisplayActivity.class)
                .putExtra(ChargeDisplayActivity.SESSION,requestedToken)
                .putExtra(ChargeDisplayActivity.WAKE,wake)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_MULTIPLE_TASK|
                        Intent.FLAG_ACTIVITY_NO_ANIMATION|Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
        try{startActivity(i);}catch(RuntimeException ignored){}
        if(allowRetry){
            // A single recovery attempt covers the previous task's finish during
            // rapid unplug/replug. It does not poll or repeatedly wake the screen.
            handler.postDelayed(()->{
                if(token==requestedToken&&displayAllowed()&&display==null&&displayRequested){
                    displayRequested=false;
                    requestDisplay(wake,false);
                }
            },650);
        }
    }
    private void closeDisplay(){
        handler.removeCallbacks(retryDisplay);
        displayRequested=false;
        ChargeDisplayActivity old=display;display=null;
        if(old!=null)old.closeDisplay();
    }
    private void dismissSessionDisplay(){
        if(session.dismissDisplay())persist();
        closeDisplay();
    }
    static boolean isCurrentLockedSession(long t){
        ChargeService s=active;
        return s!=null&&s.token==t&&s.displayAllowed();
    }
    static boolean attachDisplay(ChargeDisplayActivity a,long t){
        ChargeService s=active;
        if(s==null||s.token!=t||!s.displayAllowed())return false;
        ChargeDisplayActivity old=s.display;
        s.display=a;s.displayRequested=true;
        if(old!=null&&old!=a)old.closeDisplay();
        return true;
    }
    static boolean syncDisplay(ChargeDisplayActivity a,long t){
        ChargeService s=active;
        if(s==null||s.token!=t||!s.displayAllowed()||s.display!=a)return false;
        a.showPercent(s.session.percent());
        return true;
    }
    static void detachDisplay(ChargeDisplayActivity a){
        ChargeService s=active;
        if(s!=null&&s.display==a)s.display=null;
    }
    static void dismissCurrentDisplay(long t){
        ChargeService s=active;
        if(s!=null&&s.token==t)s.dismissSessionDisplay();
    }
    private void enqueue(int id){
        speechQueue.add(id);
        playNext();
    }
    private void playNext(){
        if(speech!=null||speechQueue.isEmpty())return;
        Integer id=speechQueue.poll();
        try{
            AudioAttributes attrs=new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
            MediaPlayer player=MediaPlayer.create(this,id,attrs,0);
            if(player==null){playNext();return;}
            speech=player;player.setVolume(1f,1f);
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
        speech=null;player.release();playNext();
    }
    @Override public void onDestroy(){
        handler.removeCallbacksAndMessages(null);closeDisplay();speechQueue.clear();
        if(speech!=null){speech.release();speech=null;}
        if(registered){unregisterReceiver(receiver);registered=false;}
        if(active==this)active=null;
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent){return null;}
}
