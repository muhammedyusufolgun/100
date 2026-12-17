package com.olgun.yuz;
public final class ChargeSessionTest {
    private static void check(boolean condition,String label){
        if(!condition)throw new AssertionError(label);
    }
    public static void main(String[] args){
        ChargeSession s=new ChargeSession(false,false,false);
        var e=s.battery(true,53,true);
        check(e.connected&&!e.full,"Locked attach: Bismillah");
        check(!s.mayDisplay(false,true),"Screen asleep: no forced wake");
        check(s.mayDisplay(true,true),"Naturally lit locked screen: show");
        check(!s.mayDisplay(true,false),"Never show when unlocked");
        e=s.battery(true,53,true);
        check(!e.connected&&!e.full&&!e.changed,"Duplicate broadcast ignored");
        e=s.battery(false,53,true);
        check(e.disconnected&&!s.mayDisplay(true,true),"Unplug: close display");
        e=s.battery(true,54,false);
        check(e.connected&&!s.mayDisplay(true,false)&&!s.mayDisplay(true,true),
                "Unlocked reconnect: sound only for entire cable session");
        e=s.battery(true,100,false);
        check(e.full,"Full: announce Elhamdülillah Şarj yüzde yüz");
        check(!s.battery(true,100,false).full,"Full announced only once");
        check(!s.battery(true,99,false).full&&!s.battery(true,100,false).full,
                "Level dip: no repeat full");
        s.battery(false,100,false);
        e=s.battery(true,100,true);
        check(e.connected&&e.full,"New cable at 100: two sequential announcements");
        check(s.dismissDisplay()&&!s.mayDisplay(true,true),"Dismiss remains until unplug");
        s.battery(false,100,true);
        check(s.battery(true,100,true).connected&&s.mayDisplay(true,true),"Next locked attach resets");
        ChargeSession restored=new ChargeSession(true,true,true);
        e=restored.battery(true,100,true);
        check(!e.connected&&!e.full&&restored.mayDisplay(true,true),"Service restart: no duplicate speech");
        System.out.println("PASS: locked/unlocked connection, sleeping screen, unplug/reconnect, duplicate events, %100, restore");
    }
}
