package com.olgun.yuz.metin;

/** Cable edges and lock cycles are deliberately independent. No Android dependency. */
public final class ChargeSession {
    private boolean plugged, fullAnnounced, displayDismissed, unlockedSinceLock;
    private int percent;
    public ChargeSession(boolean plugged,boolean fullAnnounced){
        this.plugged=plugged;
        this.fullAnnounced=plugged&&fullAnnounced;
    }
    public static final class Event {
        public final boolean connected,disconnected,changed;
        Event(boolean connected,boolean disconnected){
            this.connected=connected;this.disconnected=disconnected;
            this.changed=connected||disconnected;
        }
    }
    public Event power(boolean power){
        boolean connected=power&&!plugged,disconnected=!power&&plugged;
        if(connected||disconnected){
            plugged=power;
            fullAnnounced=false;
            displayDismissed=false;
            unlockedSinceLock=false;
        }
        return new Event(connected,disconnected);
    }
    /** Opposite-power snapshots must not synthesize extra cable events. */
    public boolean level(int level,boolean snapshotPlugged){
        if(snapshotPlugged!=plugged)return false;
        percent=Math.max(0,Math.min(100,level));
        if(plugged&&percent==100&&!fullAnnounced){
            fullAnnounced=true;
            return true;
        }
        return false;
    }
    /** Unlocking never shows the display, but arms the next NEW lock cycle. */
    public void unlocked(){
        if(plugged){unlockedSinceLock=true;displayDismissed=false;}
    }
    /** One wake is allowed when a charging phone transitions from unlocked to locked.
     * A screen timeout while our indicator is already shown must NOT wake it again. */
    public boolean screenOff(){
        boolean wake=plugged&&unlockedSinceLock;
        unlockedSinceLock=false;
        displayDismissed=false;
        return wake;
    }
    /** A visible locked screen consumes the new-lock wake opportunity. */
    public void lockedVisible(){unlockedSinceLock=false;}
    public void dismissDisplay(){displayDismissed=true;unlockedSinceLock=false;}
    public boolean mayDisplay(boolean keyguardLocked){
        return plugged&&keyguardLocked&&!displayDismissed;
    }
    public boolean plugged(){return plugged;}
    public boolean fullAnnounced(){return fullAnnounced;}
    public int percent(){return percent;}
}
