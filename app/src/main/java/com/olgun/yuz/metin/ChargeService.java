package com.olgun.yuz.metin;

import android.app.*;
import android.content.*;
import android.content.pm.ServiceInfo;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.os.*;
import android.provider.Settings;
import java.util.ArrayDeque;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import android.speech.tts.UtteranceProgressListener;

/** Event-driven cable monitor. No network, polling, persistent wake locks or unlocking. */
public final class ChargeService extends Service {
    static final String PREFS="charge_settings", ENABLED="enabled";
    static final String ACTION_ENABLE="com.olgun.yuz.metin.ENABLE_MONITOR";
    private static final String TAG="ChargeMonitor";
    private static final String CHANNEL="charge_monitor";
    private static final int NOTICE=100;
    private static ChargeService active;
    private final ArrayDeque<Integer> speechQueue=new ArrayDeque<>();
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final Runnable reconcile=this::reconcileBattery;
    private Runnable lockCheck, displayRetry;
    private SharedPreferences prefs;
    private KeyguardManager keyguard;
    private PowerManager power;
    private ChargeSession session;
    private ChargeDisplayActivity display;
    private MediaPlayer speech;
    private TextToSpeech tts;
    private boolean ttsReady, customPlaying;
    private long customGeneration;
    private PowerManager.WakeLock speechWake;
    private Runnable speechTimeout;
    private SharedPreferences speechPrefs;
    private PowerManager.WakeLock displayWake;
    private boolean registered, displayRequested;
    private long token=SystemClock.elapsedRealtimeNanos();

    private final BroadcastReceiver receiver=new BroadcastReceiver(){
        @Override public void onReceive(Context context,Intent intent){
            String action=intent.getAction();
            if(Intent.ACTION_POWER_CONNECTED.equals(action)){
                android.util.Log.i(TAG,"System power connected");
                handler.removeCallbacks(reconcile);
                applyPower(true,true);
                readMatchingSticky();
            }else if(Intent.ACTION_POWER_DISCONNECTED.equals(action)){
                android.util.Log.i(TAG,"System power disconnected");
                handler.removeCallbacks(reconcile);
                applyPower(false,false);
                readMatchingSticky();
            }else if(Intent.ACTION_BATTERY_CHANGED.equals(action)){
                boolean connected=isPlugged(intent);
                if(connected==session.plugged()){
                    handler.removeCallbacks(reconcile);
                    applyLevel(intent);
                }else{
                    android.util.Log.i(TAG,"Battery snapshot plug transition: "+connected);
                    // Power events are authoritative. Re-read one stable snapshot
                    // after a short delay only if a manufacturer missed the edge.
                    handler.removeCallbacks(reconcile);
                    handler.postDelayed(reconcile,500);
                }
            }else if(Intent.ACTION_SCREEN_OFF.equals(action)){
                boolean wake=session.screenOff();
                closeDisplay();
                // Only an unlocked -> newly locked transition may wake again.
                // Normal timeout of the locked indicator never starts a wake loop.
                if(wake)checkLock(true,0);
            }else if(Intent.ACTION_USER_PRESENT.equals(action)){
                session.unlocked();
                closeDisplay();
            }else if(Intent.ACTION_SCREEN_ON.equals(action)){
                // Screen state can arrive before the lock manager updates.
                if(display==null&&!displayRequested&&lockCheck==null)checkLock(false,0);
            }
        }
    };

    @Override public void onCreate(){
        super.onCreate();
        active=this;
        prefs=MonitorStore.open(this);
        speechPrefs=SpeechSettings.open(this);
        keyguard=getSystemService(KeyguardManager.class);
        power=getSystemService(PowerManager.class);
        session=new ChargeSession(prefs.getBoolean("plugged",false),prefs.getBoolean("full_announced",false));
    }
    @Override public int onStartCommand(Intent intent,int flags,int startId){
        if(intent!=null&&ACTION_ENABLE.equals(intent.getAction())&&!prefs.getBoolean(ENABLED,false))
            prefs.edit().putBoolean(ENABLED,true).commit();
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
            // Every action in this filter is a platform protected broadcast.
            // RECEIVER_EXPORTED is required to receive all system senders on
            // Android 13+ (including privileged/OEM system processes).
            // Third-party apps cannot send these protected actions.
            if(Build.VERSION.SDK_INT>=33)sticky=registerReceiver(receiver,f,Context.RECEIVER_EXPORTED);
            else sticky=registerReceiver(receiver,f);
            registered=true;
            android.util.Log.i(TAG,"Monitor registered in independent process");
            if(sticky!=null){
                android.util.Log.i(TAG,"Initial battery plugged="+isPlugged(sticky)+" level="+readPercent(sticky,0));
                applyPower(isPlugged(sticky),false);
                applyLevel(sticky);
            }
        }
        if(session.plugged()&&power.isInteractive()){
            if(locked())requestDisplay(false,true);
            else session.unlocked();
        }
        return START_STICKY;
    }
    @Override public void onTaskRemoved(Intent rootIntent){
        // An Activity task removal is NOT a monitor stop. Android may restart
        // the sticky service if its independent process is reclaimed.
        android.util.Log.i(TAG,"Task removed; monitor remains active");
        super.onTaskRemoved(rootIntent);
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
                .setSmallIcon(R.drawable.ic_status).setContentTitle(getText(R.string.app_name))
                .setContentText("Otomatik şarj bildirimi").setContentIntent(open)
                .setOngoing(true).setOnlyAlertOnce(true).setShowWhen(false)
                .setVisibility(Notification.VISIBILITY_SECRET).setCategory(Notification.CATEGORY_SERVICE).build();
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
    }
    private void applyPower(boolean connected,boolean wakeNewConnection){
        ChargeSession.Event e=session.power(connected);
        if(!e.changed)return;
        closeDisplay();
        persist();
        if(e.connected){
            enqueue(R.raw.bismillah);
            // Unlocked: no activity launch; service stays in background.
            // Locked or sleeping: wait briefly for the actual lock state if needed.
            if(locked()||!power.isInteractive())checkLock(wakeNewConnection,0);
            else session.unlocked();
        }
    }

    /** Bounded one-shot follow-ups only after a power or screen event. No polling. */
    private void checkLock(boolean wake,int attempt){
        if(!session.plugged()||!Settings.canDrawOverlays(this))return;
        if(wake&&attempt==0)holdDisplayWake();
        if(locked()){
            session.lockedVisible();
            requestDisplay(wake,true);
            return;
        }
        // If lock is delayed by the phone, re-evaluate on screen-on as well.
        // These few callbacks cover the immediate Samsung/Android lock transition.
        if(attempt<3){
            if(lockCheck!=null)handler.removeCallbacks(lockCheck);
            final long currentToken=token;
            long delay=attempt==0?180:attempt==1?450:900;
            lockCheck=()->{
                lockCheck=null;
                if(token==currentToken)checkLock(wake,attempt+1);
            };
            handler.postDelayed(lockCheck,delay);
        }else{
            releaseDisplayWake();
            if(power.isInteractive())session.unlocked();
        }
    }
    private void holdDisplayWake(){
        try{
            if(displayWake==null){
                displayWake=power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"100:charge-transition");
                displayWake.setReferenceCounted(false);
            }
            displayWake.acquire(4000L);
        }catch(RuntimeException ignored){}
    }
    private void releaseDisplayWake(){
        if(displayWake!=null&&displayWake.isHeld()){
            try{displayWake.release();}catch(RuntimeException ignored){}
        }
    }
    private void applyLevel(Intent b){
        boolean connected=isPlugged(b);
        if(connected!=session.plugged())return;
        int previous=session.percent();
        boolean full=session.level(readPercent(b,previous),connected);
        if(full){persist();enqueue(R.raw.full_charge);}
        if(display!=null&&previous!=session.percent())display.showPercent(session.percent());
        // Only actual percent changes redraw. Cable and screen events own display launches.
        if(display!=null&&!displayAllowed()){
            if(!locked())session.unlocked();
            closeDisplay();
        }
    }
    private void persist(){
        prefs.edit().putBoolean("plugged",session.plugged())
                .putBoolean("full_announced",session.fullAnnounced())
                .remove("locked_session").remove("dismissed").apply();
    }
    private boolean displayAllowed(){
        return session.mayDisplay(locked())&&Settings.canDrawOverlays(this);
    }
    private void requestDisplay(boolean wake,boolean allowRetry){
        if(!displayAllowed()||(!wake&&!power.isInteractive())||display!=null||displayRequested){
            if(!displayRequested)releaseDisplayWake();
            return;
        }
        displayRequested=true;
        final long requestedToken=token;
        Intent i=new Intent(this,ChargeDisplayActivity.class)
                .putExtra(ChargeDisplayActivity.SESSION,requestedToken)
                .putExtra(ChargeDisplayActivity.WAKE,wake)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_MULTIPLE_TASK|
                        Intent.FLAG_ACTIVITY_NO_ANIMATION|Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS);
        try{startActivity(i);}catch(RuntimeException ignored){}
        if(allowRetry){
            // A single recovery attempt covers an older task finishing or a
            // temporarily deferred activity launch. No persistent wake or polling.
            displayRetry=()->{
                displayRetry=null;
                if(token==requestedToken&&display==null&&displayRequested){
                    displayRequested=false;
                    if(displayAllowed())requestDisplay(wake,false);
                    else releaseDisplayWake();
                }
            };
            handler.postDelayed(displayRetry,650);
        }else{
            // A refused start must not leave future screen events permanently blocked.
            displayRetry=()->{
                displayRetry=null;
                if(token==requestedToken&&display==null){displayRequested=false;releaseDisplayWake();}
            };
            handler.postDelayed(displayRetry,950);
        }
    }
    private void closeDisplay(){
        if(lockCheck!=null){handler.removeCallbacks(lockCheck);lockCheck=null;}
        if(displayRetry!=null){handler.removeCallbacks(displayRetry);displayRetry=null;}
        releaseDisplayWake();
        token++; // Invalidate delayed Activity launches even within the same cable session.
        displayRequested=false;
        ChargeDisplayActivity old=display;display=null;
        if(old!=null)old.closeDisplay();
    }
    private void dismissSessionDisplay(){
        session.dismissDisplay();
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
        s.releaseDisplayWake();
        android.util.Log.i(TAG,"Locked charge display attached");
        s.session.lockedVisible();
        if(s.displayRetry!=null){s.handler.removeCallbacks(s.displayRetry);s.displayRetry=null;}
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
        if(s!=null&&s.display==a){s.display=null;s.displayRequested=false;}
    }
    static void dismissCurrentDisplay(long t){
        ChargeService s=active;
        if(s!=null&&s.token==t)s.dismissSessionDisplay();
    }
    private void enqueue(int id){
        speechQueue.add(id);
        android.util.Log.i(TAG,id==R.raw.bismillah?"Queued Bismillah":"Queued full-charge speech");
        playNext();
    }
    private void playNext(){
        if(speech!=null||customPlaying||speechQueue.isEmpty())return;
        Integer id=speechQueue.poll();
        boolean connected=id==R.raw.bismillah;
        String defaultText=connected?SpeechSettings.DEFAULT_CONNECTED:SpeechSettings.DEFAULT_FULL;
        String message=speechPrefs.getString(connected?SpeechSettings.CONNECTED:SpeechSettings.FULL,defaultText);
        if(message.trim().isEmpty()){playNext();return;}
        if(!defaultText.equals(message)){playCustom(message);return;}
        try{
            AudioAttributes attrs=new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build();
            MediaPlayer player=MediaPlayer.create(this,id,attrs,0);
            if(player==null){playNext();return;}
            speech=player;player.setVolume(1f,1f);
            player.setWakeMode(this,PowerManager.PARTIAL_WAKE_LOCK);
            player.setOnCompletionListener(this::finishPlayer);
            player.setOnErrorListener((mp,what,extra)->{finishPlayer(mp);return true;});
            player.start();
            android.util.Log.i(TAG,id==R.raw.bismillah?"Playing Bismillah":"Playing full-charge speech");
        }catch(RuntimeException e){
            if(speech!=null){speech.release();speech=null;}
            playNext();
        }
    }
    private void playCustom(String message){
        customPlaying=true;
        final long generation=++customGeneration;
        try{
            if(speechWake==null){
                speechWake=power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"100:custom-speech");
                speechWake.setReferenceCounted(false);
            }
            speechWake.acquire(180000L);
        }catch(RuntimeException ignored){}
        speechTimeout=()->failCustom(generation);
        handler.postDelayed(speechTimeout,10000L);
        if(ttsReady){speakCustom(message,generation);return;}
        try{
            tts=new TextToSpeech(this,status->handler.post(()->{
                if(!customPlaying||generation!=customGeneration||tts==null)return;
                if(status!=TextToSpeech.SUCCESS){failCustom(generation);return;}
                try{
                    Voice selected=null;
                    if(tts.getVoices()!=null)for(Voice voice:tts.getVoices()){
                        if(!"tr".equals(voice.getLocale().getLanguage())||voice.isNetworkConnectionRequired())continue;
                        if(voice.getFeatures()!=null&&voice.getFeatures().contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED))continue;
                        if(selected==null||voice.getQuality()>selected.getQuality())selected=voice;
                    }
                    if(selected==null||tts.setVoice(selected)!=TextToSpeech.SUCCESS){failCustom(generation);return;}
                    tts.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH).build());
                    tts.setOnUtteranceProgressListener(new UtteranceProgressListener(){
                        private void finish(String id,boolean error){
                            handler.post(()->{
                                if(!customPlaying||!Long.toString(customGeneration).equals(id))return;
                                if(error)failCustom(customGeneration);else finishCustom(customGeneration);
                            });
                        }
                        @Override public void onStart(String id){}
                        @Override public void onDone(String id){finish(id,false);}
                        @Override public void onError(String id){finish(id,true);}
                    });
                    ttsReady=true;speakCustom(message,generation);
                }catch(RuntimeException e){failCustom(generation);}
            }));
        }catch(RuntimeException e){failCustom(generation);}
    }
    private void speakCustom(String message,long generation){
        try{
            handler.removeCallbacks(speechTimeout);
            speechTimeout=()->failCustom(generation);
            handler.postDelayed(speechTimeout,170000L);
            if(tts.speak(message,TextToSpeech.QUEUE_FLUSH,null,Long.toString(generation))!=TextToSpeech.SUCCESS)
                failCustom(generation);
            else android.util.Log.i(TAG,"Playing custom Turkish speech");
        }catch(RuntimeException e){failCustom(generation);}
    }
    private void failCustom(long generation){
        if(!customPlaying||generation!=customGeneration)return;
        android.util.Log.w(TAG,"Custom Turkish speech unavailable; install an offline Turkish TTS voice.");
        shutdownTts();
        finishCustom(generation);
    }
    private void finishCustom(long generation){
        if(!customPlaying||generation!=customGeneration)return;
        if(speechTimeout!=null){handler.removeCallbacks(speechTimeout);speechTimeout=null;}
        customPlaying=false;
        releaseSpeechWake();
        playNext();
    }
    private void releaseSpeechWake(){
        if(speechWake!=null&&speechWake.isHeld())try{speechWake.release();}catch(RuntimeException ignored){}
    }
    private void shutdownTts(){
        ttsReady=false;
        if(tts!=null){try{tts.stop();tts.shutdown();}catch(RuntimeException ignored){}tts=null;}
    }
    private void finishPlayer(MediaPlayer player){
        if(player!=speech)return;
        speech=null;player.release();playNext();
    }
    @Override public void onDestroy(){
        android.util.Log.i(TAG,"Monitor destroyed");
        handler.removeCallbacksAndMessages(null);closeDisplay();speechQueue.clear();
        customPlaying=false;shutdownTts();releaseSpeechWake();
        if(speech!=null){speech.release();speech=null;}
        if(registered){unregisterReceiver(receiver);registered=false;}
        if(active==this)active=null;
        super.onDestroy();
    }
    @Override public IBinder onBind(Intent intent){return null;}
}
