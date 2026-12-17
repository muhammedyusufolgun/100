#!/usr/bin/env bash
# Run on a disposable test emulator only; simulates charging and sets a test PIN.
set -Eeuo pipefail
set -x
trap 'echo "Failure at line $LINENO"; adb shell dumpsys activity activities | tail -90 || true; adb shell dumpsys battery || true; adb shell dumpsys activity services com.olgun.yuz || true; adb logcat -d -s ChargeMonitor:I AndroidRuntime:E ActivityManager:W || true' ERR
PKG=com.olgun.yuz
adb wait-for-device
[[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == "1" ]] || { echo "Disposable emulator required"; exit 1; }
adb install -r 100.apk
adb shell appops set "$PKG" SYSTEM_ALERT_WINDOW allow
adb shell cmd appops set --uid "$PKG" SYSTEM_ALERT_WINDOW allow
adb shell cmd appops get "$PKG" SYSTEM_ALERT_WINDOW
adb shell dumpsys deviceidle whitelist +"$PKG"
adb shell svc power stayon false
adb shell cmd battery unplug -f
adb shell cmd battery set -f level 57
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
# First-run Android settings may briefly be launched even after adb grants.
# Bring the real launcher activity forward only after both one-time setup
# prompts have returned; otherwise an overview swipe removes Settings instead.
for i in 1 2 3 4; do
    adb shell am start -W -n "$PKG/.MainActivity"
    sleep 2
    ACT=$(adb shell dumpsys activity activities)
    if grep -E '(topResumedActivity|mResumedActivity).*com.olgun.yuz/.MainActivity' <<< "$ACT"; then break; fi
    adb shell input keyevent KEYCODE_BACK
    sleep 1
done
ACT=$(adb shell dumpsys activity activities)
grep -E '(topResumedActivity|mResumedActivity).*com.olgun.yuz/.MainActivity' <<< "$ACT"
adb shell dumpsys activity services "$PKG" | grep ChargeService
BEFORE=$(adb shell pidof "$PKG:monitor" | tr -d '\r')
test -n "$BEFORE"
adb logcat -d -s ChargeMonitor:I
adb logcat -c
# Use Android's actual task-removal operation rather than unreliable
# display-coordinate gestures on a headless launcher. This calls
# ActivityTaskManager.removeTask, the same framework task-removal path.
TASK=$(grep -E '(topResumedActivity|mResumedActivity).*com.olgun.yuz/.MainActivity' <<< "$ACT" | head -1 | sed -E 's/.* t([0-9]+).*/\1/')
[[ "$TASK" =~ ^[0-9]+$ ]]
adb shell am stack remove "$TASK"
sleep 3
adb shell dumpsys activity services "$PKG" | grep ChargeService
AFTER=$(adb shell pidof "$PKG:monitor" | tr -d '\r')
test "$BEFORE" = "$AFTER"
RECENTS=$(adb shell dumpsys activity recents)
if grep -E 'Recent #[0-9]+:.*com.olgun.yuz' <<< "$RECENTS"; then
  echo "Launcher task still present"; exit 1
fi
adb logcat -d -s ChargeMonitor:I | grep 'Task removed; monitor remains active'
echo "PASS: launcher task removed while monitor PID remains $AFTER"
# A cable connected while unlocked produces sound, not charge UI.
adb shell cmd battery set -f ac 1
adb shell dumpsys battery
sleep 6
adb logcat -d -s ChargeMonitor:I | grep 'Playing Bismillah'
if adb logcat -d -s ChargeMonitor:I | grep 'Locked charge display attached'; then exit 1; fi
adb shell cmd battery unplug -f
sleep 1
adb shell locksettings set-pin 5731
adb shell settings put secure lock_screen_lock_after_timeout 0
adb shell input keyevent KEYCODE_SLEEP
sleep 3
adb logcat -c
adb shell cmd battery set -f ac 1
adb shell dumpsys battery
sleep 7
adb logcat -d -s ChargeMonitor:I | grep 'Playing Bismillah'
adb logcat -d -s ChargeMonitor:I | grep 'Locked charge display attached'
ACT=$(adb shell dumpsys activity activities)
grep -E '(topResumedActivity|mResumedActivity).*com.olgun.yuz/.ChargeDisplayActivity' <<< "$ACT"
adb shell cmd battery set -f level 100
sleep 4
adb logcat -d -s ChargeMonitor:I | grep 'Playing full-charge speech'
adb shell cmd battery unplug -f
sleep 2
ACT=$(adb shell dumpsys activity activities)
if grep -E '(topResumedActivity|mResumedActivity).*com.olgun.yuz/.ChargeDisplayActivity' <<< "$ACT"; then exit 1; fi
test "$(adb shell pidof "$PKG:monitor" | tr -d '\r')" = "$BEFORE"
# A repeated locked cable connection must create a new audible and visual session.
adb shell cmd battery set -f level 59
adb logcat -c
adb shell cmd battery set -f ac 1
sleep 7
adb logcat -d -s ChargeMonitor:I | grep 'Playing Bismillah'
adb logcat -d -s ChargeMonitor:I | grep 'Locked charge display attached'
adb shell cmd battery unplug -f
sleep 2
test "$(adb shell pidof "$PKG:monitor" | tr -d '\r')" = "$BEFORE"
adb shell cmd battery reset -f
echo "PASS: Android task removal, live monitor PID, unlocked speech only, locked display, full speech"
