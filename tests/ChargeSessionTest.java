package com.olgun.yuz;
public final class ChargeSessionTest {
    private static void check(boolean condition,String label){
        if(!condition)throw new AssertionError(label);
    }
    public static void main(String[] args){
        ChargeSession s=new ChargeSession(false,false,false);
        check(s.power(true,true).connected,"Locked attach: Bismillah");
        check(s.mayDisplay(true),"Locked screen can show/wake without dismissing keyguard");
        check(!s.mayDisplay(false),"Unlocked screen must not show");
        check(!s.power(true,true).connected&&!s.level(53,true),"Duplicate plug/level ignored");
        check(s.power(false,true).disconnected&&!s.mayDisplay(true),"Unplug: close");
        check(!s.level(53,true)&&!s.plugged(),"Stale sticky sample must not reconnect");
        check(s.power(true,true).connected&&s.mayDisplay(true),"Immediate locked replug: both sound and display");
        check(!s.level(53,false)&&s.plugged(),"Stale unplug sample must not disconnect");
        for(int i=0;i<5;i++){
            check(s.power(false,true).disconnected,"Every real disconnect");
            check(s.power(true,true).connected&&s.mayDisplay(true),"Every real locked reconnect");
        }
        s.power(false,true);
        check(s.power(true,false).connected&&!s.mayDisplay(false)&&!s.mayDisplay(true),"Unlocked session: only sound");
        check(s.level(100,true),"Full: announce once");
        check(!s.level(100,true)&&!s.level(99,true)&&!s.level(100,true),"No duplicate full");
        s.power(false,false);
        check(s.power(true,true).connected&&s.level(100,true),"Replug at 100: both sounds");
        check(s.dismissDisplay()&&!s.mayDisplay(true),"User dismisses or unlocks current session");
        s.power(false,true);
        check(s.power(true,true).connected&&s.mayDisplay(true),"Next locked attach resets dismissal");
        ChargeSession restored=new ChargeSession(true,true,true);
        check(!restored.power(true,true).connected&&!restored.level(100,true)&&restored.mayDisplay(true),"Restore without duplicate sounds");
        System.out.println("PASS: locked/unlocked, five rapid cable cycles, stale battery events, 100%, dismissal/restore");
    }
}
