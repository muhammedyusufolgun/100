package com.olgun.yuz;

/** Explicit power edges identify sessions. Battery snapshots only report the % and
 * can reconcile a missed edge. A new cable can announce full once, even if at 100. */
public final class ChargeSession {
    private boolean plugged, fullAnnounced, lockedSession;
    private int percent;
    public ChargeSession(boolean plugged,boolean fullAnnounced,boolean lockedSession){
        this.plugged=plugged;
        this.fullAnnounced=plugged&&fullAnnounced;
        this.lockedSession=plugged&&lockedSession;
    }
    public static final class Event {
        public final boolean connected,disconnected,changed;
        Event(boolean connected,boolean disconnected){
            this.connected=connected;this.disconnected=disconnected;
            this.changed=connected||disconnected;
        }
    }
    public Event power(boolean power,boolean locked){
        boolean connected=power&&!plugged,disconnected=!power&&plugged;
        if(connected){
            plugged=true;fullAnnounced=false;lockedSession=locked;
        }else if(disconnected){
            plugged=false;fullAnnounced=false;lockedSession=false;
        }
        return new Event(connected,disconnected);
    }
    /** An actual matching snapshot supplies the level and allows full notification.
     * A stale opposite-power snapshot must never create another cable session. */
    public boolean level(int level,boolean snapshotPlugged){
        if(snapshotPlugged!=plugged)return false;
        percent=Math.max(0,Math.min(100,level));
        if(plugged&&percent==100&&!fullAnnounced){
            fullAnnounced=true;
            return true;
        }
        return false;
    }
    public boolean dismissDisplay(){
        if(!lockedSession)return false;
        lockedSession=false;return true;
    }
    public boolean mayDisplay(boolean keyguardLocked){
        return plugged&&lockedSession&&keyguardLocked;
    }
    public boolean plugged(){return plugged;}
    public boolean fullAnnounced(){return fullAnnounced;}
    public boolean lockedSession(){return lockedSession;}
    public int percent(){return percent;}
}
