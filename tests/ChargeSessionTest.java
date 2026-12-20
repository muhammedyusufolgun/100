package com.olgun.yuz.metin;
public final class ChargeSessionTest {
    private static void check(boolean condition,String label){
        if(!condition)throw new AssertionError(label);
    }
    public static void main(String[] args){
        ChargeSession s=new ChargeSession(false,false);
        check(!s.screenOff()&&!s.mayDisplay(true),"No charger: no display or wake");
        check(s.power(true).connected,"Locked attach: Bismillah");
        check(s.mayDisplay(true),"Locked screen can show/wake without dismissing keyguard");
        check(!s.mayDisplay(false),"Unlocked screen must not show");
        s.lockedVisible();
        check(!s.screenOff(),"Locked screen timeout cannot re-wake phone");
        check(s.mayDisplay(true),"Next natural screen wake while locked: show again");
        check(!s.power(true).connected&&!s.level(53,true),"Duplicate plug/level ignored");
        check(s.power(false).disconnected&&!s.mayDisplay(true),"Unplug: close");
        check(!s.level(53,true)&&!s.plugged(),"Stale sticky sample must not reconnect");
        check(s.power(true).connected&&s.mayDisplay(true),"Immediate locked replug");
        check(!s.level(53,false)&&s.plugged(),"Stale unplug sample must not disconnect");
        for(int i=0;i<5;i++){
            check(s.power(false).disconnected,"Every real disconnect");
            check(s.power(true).connected&&s.mayDisplay(true),"Every real locked reconnect");
        }
        s.power(false);
        check(s.power(true).connected&&!s.mayDisplay(false),"Unlocked attach: only sound");
        s.unlocked();
        check(s.screenOff()&&s.mayDisplay(true),"Lock AFTER cable attach: one wake and display");
        s.lockedVisible();
        check(!s.screenOff(),"No screen wake loop");
        s.unlocked();
        check(!s.mayDisplay(false),"Unlock restores previous screen");
        check(s.screenOff()&&s.mayDisplay(true),"Lock again in same cable session");
        s.dismissDisplay();
        check(!s.mayDisplay(true)&&!s.screenOff()&&s.mayDisplay(true),"Dismiss only current lock screen");
        check(s.level(100,true),"Full: announce once");
        check(!s.level(100,true)&&!s.level(99,true)&&!s.level(100,true),"No duplicate full");
        s.power(false);
        check(s.power(true).connected&&s.level(100,true),"Replug at 100: both sounds");
        ChargeSession restored=new ChargeSession(true,true);
        check(!restored.power(true).connected&&!restored.level(100,true)&&restored.mayDisplay(true),"Restore without duplicate sounds");
        System.out.println("PASS: every connection, lock after connection, re-lock, no wake loop, reconnect, 100%, restore");
    }
}
