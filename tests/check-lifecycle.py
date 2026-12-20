"""Regression guard: task removal must not own or stop the monitor's life."""
from pathlib import Path
import xml.etree.ElementTree as ET
root=ET.parse("app/src/main/AndroidManifest.xml").getroot()
ns="{http://schemas.android.com/apk/res/android}"
app=root.find("application")
def component(kind,name):
    return next(e for e in app.findall(kind) if e.get(ns+"name")==name)
svc=component("service",".ChargeService")
display=component("activity",".ChargeDisplayActivity")
main=component("activity",".MainActivity")
boot=component("receiver",".BootReceiver")
assert svc.get(ns+"stopWithTask")=="false"
assert svc.get(ns+"process")==display.get(ns+"process")==boot.get(ns+"process")==":monitor"
assert main.get(ns+"process") is None
assert svc.get(ns+"foregroundServiceType")=="specialUse"
assert display.get(ns+"excludeFromRecents")=="true" and display.get(ns+"showWhenLocked")=="true"
assert display.get(ns+"exported")==svc.get(ns+"exported")==boot.get(ns+"exported")=="false"
assert all(x.get(ns+"directBootAware")=="true" for x in (svc,display,boot))
permissions={e.get(ns+"name") for e in root.findall("uses-permission")}
assert "android.permission.INTERNET" not in permissions
forbidden=("stopService(","stopForeground(","requestDismissKeyguard(","FLAG_DISMISS_KEYGUARD")
java=Path("app/src/main/java/com/olgun/yuz/metin")
for name in ["MainActivity.java","ChargeDisplayActivity.java","ChargeService.java"]:
    src=(java/name).read_text()
    for term in forbidden: assert term not in src,(name,term)
assert "return START_STICKY;" in (java/"ChargeService.java").read_text()
assert "ACTION_ENABLE" in (java/"MainActivity.java").read_text()
display_code=(java/"ChargeDisplayActivity.java").read_text()
assert display_code.index("setContentView(view);") < display_code.index("applyImmersive();")
assert "getWindow().getInsetsController()" not in display_code
assert "decor.getWindowInsetsController()" in display_code
assert "Context.RECEIVER_EXPORTED" in (java/"ChargeService.java").read_text()
assert component("provider",".SpeechSettings").get(ns+"authorities")=="com.olgun.yuz.metin.speech"
assert display.get(ns+"taskAffinity")=="com.olgun.yuz.metin.charge_display"
assert "adjustResize" in main.get(ns+"windowSoftInputMode")
assert "applicationId 'com.olgun.yuz.metin'" in Path("app/build.gradle").read_text()
print("PASS: independent monitor process, task removal policy, secure lock display, boot recovery, no INTERNET")
