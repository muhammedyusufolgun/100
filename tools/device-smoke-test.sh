#!/usr/bin/env bash
# Run on a disposable test emulator only; simulates charging and sets a test PIN.
set -euo pipefail
PKG=com.olgun.yuz
adb wait-for-device
[[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == "1" ]] || { echo "Disposable emulator required"; exit 1; }
adb install -r 100.apk
adb shell appops set "$PKG" SYSTEM_ALERT_WINDOW allow
adb shell dumpsys deviceidle whitelist +"$PKG"
adb shell svc power stayon false
adb shell dumpsys battery unplug
adb shell dumpsys battery set level 57
adb shell input keyevent KEYCODE_WAKEUP
adb shell wm dismiss-keyguard
adb shell am start -W -n "$PKG/.MainActivity"
sleep 3
adb shell dumpsys activity services "$PKG" | grep -q ChargeService
BEFORE=$(adb shell pidof "$PKG:monitor" | tr -d '\r')
test -n "$BEFORE"
adb logcat -c
# Dismiss the launcher task exactly like an upward overview swipe.
adb shell input keyevent KEYCODE_APP_SWITCH
sleep 2
SIZE=$(adb shell wm size | grep -oE '[0-9]+x[0-9]+' | tail -1 | tr -d '\r')
W=${SIZE%x*}; H=${SIZE#*x}
adb shell input swipe "$((W/2))" "$((H*65/100))" "$((W/2))" "$((H*10/100))" 450
sleep 2
adb shell input keyevent KEYCODE_HOME
adb shell dumpsys activity services "$PKG" | grep -q ChargeService
AFTER=$(adb shell pidof "$PKG:monitor" | tr -d '\r')
test "$BEFORE" = "$AFTER"
adb logcat -d -s ChargeMonitor:I | grep -q 'Task removed; monitor remains active'
# A cable connected while unlocked produces sound, not charge UI.
adb shell dumpsys battery set ac 1
sleep 3
adb logcat -d -s ChargeMonitor:I | grep -q 'Playing Bismillah'
if adb logcat -d -s ChargeMonitor:I | grep -q 'Locked charge display attached'; then exit 1; fi
adb shell dumpsys battery unplug
sleep 1
adb shell locksettings set-pin 5731
adb shell settings put secure lock_screen_lock_after_timeout 0
adb shell input keyevent KEYCODE_SLEEP
sleep 3
adb logcat -c
adb shell dumpsys battery set ac 1
sleep 4
adb logcat -d -s ChargeMonitor:I | grep -q 'Playing Bismillah'
adb logcat -d -s ChargeMonitor:I | grep -q 'Locked charge display attached'
adb shell dumpsys battery set level 100
sleep 4
adb logcat -d -s ChargeMonitor:I | grep -q 'Playing full-charge speech'
adb shell dumpsys battery unplug
sleep 2
adb shell dumpsys battery reset
echo "PASS: overview swipe, live monitor PID, unlocked speech only, locked display, full speech"
