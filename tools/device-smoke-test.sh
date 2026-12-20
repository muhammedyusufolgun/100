#!/usr/bin/env bash
# Run on a disposable test emulator only; simulates charging and sets a test PIN.
set -Eeuo pipefail
set -x
trap 'echo "Failure at line $LINENO"; adb shell dumpsys activity activities | tail -90 || true; adb shell dumpsys battery || true; adb shell dumpsys activity services com.olgun.yuz.metin || true; adb logcat -d -s ChargeMonitor:I AndroidRuntime:E ActivityManager:W || true' ERR
PKG=com.olgun.yuz.metin
adb wait-for-device
[[ "$(adb shell getprop ro.kernel.qemu | tr -d '\r')" == "1" ]] || { echo "Disposable emulator required"; exit 1; }
adb root # Disposable Google APIs emulator only; do not make the APK debuggable.
adb wait-for-device
adb install /tmp/legacy-charge/100.apk
adb install -r "%100-Metin.apk"
adb shell pm path com.olgun.yuz | grep 'package:'
adb shell pm path "$PKG" | grep 'package:'
adb shell am force-stop com.olgun.yuz
echo "PASS: original and text-input APK coexist as independent packages"
adb shell settings put secure show_ime_with_hard_keyboard 1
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
    if grep -E '(topResumedActivity|mResumedActivity).*com.olgun.yuz.metin/.MainActivity' <<< "$ACT"; then break; fi
    adb shell input keyevent KEYCODE_BACK
    sleep 1
done
ACT=$(adb shell dumpsys activity activities)
grep -E '(topResumedActivity|mResumedActivity).*com.olgun.yuz.metin/.MainActivity' <<< "$ACT"
adb shell dumpsys activity services "$PKG" | grep ChargeService
BEFORE=$(adb shell pidof "$PKG:monitor" | tr -d '\r')
test -n "$BEFORE"
# Exercise one five-second hold, then save the defaults.
SIZE=$(adb shell wm size | tail -1 | grep -oE '[0-9]+x[0-9]+')
CX=$(("${SIZE%x*}"/2))
CY=$(("${SIZE#*x}"/2))
adb shell input swipe "$CX" "$CY" "$CX" "$CY" 5300
sleep 1
adb shell uiautomator dump /sdcard/charge-ui.xml >/dev/null
adb pull /sdcard/charge-ui.xml /tmp/charge-ui.xml >/dev/null
# The real software keyboard must leave the scroll viewport usable. Enter
# temporary text in both fields, scrolling while the keyboard is still open.
read -r UX UY < <(python3 - <<'PY'
import xml.etree.ElementTree as ET,re
root=ET.parse('/tmp/charge-ui.xml')
field=next(n for n in root.iter('node') if n.get('class')=='android.widget.EditText' and n.get('text')=='Bismillah')
x1,y1,x2,y2=map(int,re.findall(r'\d+',field.get('bounds')))
print((x1+x2)//2,y1+min(40,(y2-y1)//2))
PY
)
adb shell input tap "$UX" "$UY"
sleep 2
adb shell dumpsys input_method > /tmp/ime-state.txt
grep -E 'mInputShown=true|mShowRequested=true' /tmp/ime-state.txt
adb shell input keyevent KEYCODE_MOVE_END
adb shell input text Z
sleep 1
adb shell uiautomator dump /sdcard/charge-ui.xml >/dev/null
adb shell cat /sdcard/charge-ui.xml | grep -q 'BismillahZ'
adb shell input keyevent KEYCODE_DEL
# Drag the page at the right margin rather than inside one of the editors.
EDGE=$(("${SIZE%x*}"-55))
adb shell input swipe "$EDGE" "$((CY*4/5))" "$EDGE" "$((CY/3))" 550
sleep 1
adb shell uiautomator dump /sdcard/charge-ui.xml >/dev/null
adb pull /sdcard/charge-ui.xml /tmp/charge-ui.xml >/dev/null
read -r LX LY < <(python3 - <<'PY'
import xml.etree.ElementTree as ET,re
root=ET.parse('/tmp/charge-ui.xml')
field=next(n for n in root.iter('node') if n.get('class')=='android.widget.EditText' and 'Elhamdülillah' in n.get('text',''))
x1,y1,x2,y2=map(int,re.findall(r'\d+',field.get('bounds')))
assert y2>y1+35
print((x1+x2)//2,y1+min(40,(y2-y1)//2))
PY
)
adb shell input tap "$LX" "$LY"
sleep 1
adb shell input keyevent KEYCODE_MOVE_END
adb shell input text Z
sleep 1
adb shell uiautomator dump /sdcard/charge-ui.xml >/dev/null
adb pull /sdcard/charge-ui.xml /tmp/charge-ui.xml >/dev/null
python3 - <<'PY'
import xml.etree.ElementTree as ET
root=ET.parse('/tmp/charge-ui.xml')
assert any(n.get('class')=='android.widget.EditText' and 'Elhamdülillah' in n.get('text','') and 'Z' in n.get('text','') for n in root.iter('node'))
PY
adb shell input keyevent KEYCODE_DEL
adb shell input keyevent KEYCODE_BACK
sleep 1
# Return toward the top once the keyboard is closed, for the existing checks.
adb shell input swipe "$EDGE" "$((CY/3))" "$EDGE" "$((CY*3/2))" 500
sleep 1
adb shell uiautomator dump /sdcard/charge-ui.xml >/dev/null
adb pull /sdcard/charge-ui.xml /tmp/charge-ui.xml >/dev/null
echo "PASS: keyboard-open scroll and text entry in both fields"
read -r TX TY < <(python3 - <<'PY'
import xml.etree.ElementTree as ET
import re
root=ET.parse('/tmp/charge-ui.xml')
assert len([n for n in root.iter('node') if n.get('class')=='android.widget.EditText'])==2
assert {'Şarja Takılınca:','Şarja %100 Dolduğunda:'}.issubset({n.get('text') for n in root.iter('node')})
assert any('Muhammed Yusuf OLGUN' in (n.get('content-desc') or '') for n in root.iter('node'))
assert any(n.get('content-desc')=='Bayrak kırmızısı, seçili' for n in root.iter('node'))
tile=next(n for n in root.iter('node') if n.get('content-desc')=='Turkuaz')
x1,y1,x2,y2=map(int,re.findall(r'\d+',tile.get('bounds')))
print((x1+x2)//2,(y1+y2)//2)
PY
)
adb shell input tap "$TX" "$TY"
sleep 1
adb shell input swipe "$CX" "$((CY+400))" "$CX" "$((CY-400))" 400
adb shell uiautomator dump /sdcard/charge-ui.xml >/dev/null
adb pull /sdcard/charge-ui.xml /tmp/charge-ui.xml >/dev/null
read -r BX BY < <(python3 - <<'PY'
import xml.etree.ElementTree as ET
import re
root=ET.parse('/tmp/charge-ui.xml')
assert any(n.get('content-desc')=='Turkuaz, seçili' for n in root.iter('node'))
button=next(n for n in root.iter('node') if n.get('text','').lower()=='kaydet')
x1,y1,x2,y2=map(int,re.findall(r'\d+',button.get('bounds')))
print((x1+x2)//2,(y1+y2)//2)
PY
)
adb shell input tap "$BX" "$BY"
sleep 1
adb shell cat /data/user_de/0/"$PKG"/shared_prefs/speech_settings.xml | grep 'connected_text'
adb shell cat /data/user_de/0/"$PKG"/shared_prefs/speech_settings.xml | grep 'full_text'
adb shell cat /data/user_de/0/"$PKG"/shared_prefs/speech_settings.xml | grep 'name="indicator_color" value="-16728155"'
echo "PASS: one five-second settings hold and durable text and color save"
ACT=$(adb shell dumpsys activity activities)
adb logcat -d -s ChargeMonitor:I
adb logcat -c
# Use Android's actual task-removal operation rather than unreliable
# display-coordinate gestures on a headless launcher. This calls
# ActivityTaskManager.removeTask, the same framework task-removal path.
TASK=$(grep -E '(topResumedActivity|mResumedActivity).*com.olgun.yuz.metin/.MainActivity' <<< "$ACT" | head -1 | sed -E 's/.* t([0-9]+).*/\1/')
[[ "$TASK" =~ ^[0-9]+$ ]]
adb shell am stack remove "$TASK"
sleep 3
adb shell dumpsys activity services "$PKG" | grep ChargeService
AFTER=$(adb shell pidof "$PKG:monitor" | tr -d '\r')
test "$BEFORE" = "$AFTER"
RECENTS=$(adb shell dumpsys activity recents)
if grep -E 'Recent #[0-9]+:.*com.olgun.yuz.metin' <<< "$RECENTS"; then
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
grep -E '(topResumedActivity|mResumedActivity).*com.olgun.yuz.metin/.ChargeDisplayActivity' <<< "$ACT"
adb shell cmd battery set -f level 100
sleep 4
adb logcat -d -s ChargeMonitor:I | grep 'Playing full-charge speech'
adb shell cmd battery unplug -f
sleep 2
ACT=$(adb shell dumpsys activity activities)
if grep -E '(topResumedActivity|mResumedActivity).*com.olgun.yuz.metin/.ChargeDisplayActivity' <<< "$ACT"; then exit 1; fi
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
