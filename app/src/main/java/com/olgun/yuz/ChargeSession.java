package com.olgun.yuz;

/** Event-only charging session. Each cable connection has one start and one full announcement. */
public final class ChargeSession {
    private boolean plugged, fullAnnounced, lockedSession;
    private int percent;
    public ChargeSession(boolean plugged,boolean fullAnnounced,boolean lockedSession){
        this.plugged=plugged;
        this.fullAnnounced=plugged && fullAnnounced;
        this.lockedSession=plugged && lockedSession;
    }
    public static final class Event {
        public final boolean connected, disconnected, full, changed;
        Event(boolean connected,boolean disconnected,boolean full,boolean changed){
            this.connected=connected;this.disconnected=disconnected;
            this.full=full;this.changed=changed;
        }
    }
    public Event battery(boolean power,int level,boolean lockedOrSleeping){
        level=Math.max(0,Math.min(100,level));
        boolean connect=power&&!plugged;
        boolean disconnect=!power&&plugged;
        boolean changed=percent!=level||connect||disconnect;
        percent=level;
        if(connect){
            plugged=true;
            fullAnnounced=false;
            lockedSession=lockedOrSleeping;
        }else if(disconnect){
            plugged=false;
            fullAnnounced=false;
            lockedSession=false;
        }
        boolean full=plugged&&percent==100&&!fullAnnounced;
        if(full){fullAnnounced=true;changed=true;}
        return new Event(connect,disconnect,full,changed);
    }
    public boolean dismissDisplay(){
        if(!lockedSession)return false;
        lockedSession=false;
        return true;
    }
    public boolean mayDisplay(boolean interactive,boolean keyguardLocked){
        return plugged&&lockedSession&&interactive&&keyguardLocked;
    }
    public boolean plugged(){return plugged;}
    public boolean fullAnnounced(){return fullAnnounced;}
    public boolean lockedSession(){return lockedSession;}
    public int percent(){return percent;}
}
