#!/usr/bin/env bash
# Läuft im Emulator: Probe-Bilder, echte Orte über das Netz, Widget auf dem Startbildschirm
set -x
A=/tmp/aus; mkdir -p $A; P=de.lengenfeld.wetter
adb wait-for-device; adb shell settings put global window_animation_scale 0
adb install -g -r /tmp/probe.apk
adb logcat -c
adb shell am start -W -n $P/.Probe; for i in $(seq 40); do adb logcat -d -s Probe | grep -q -E "FERTIG|FEHLER" && break; sleep 2; done
adb pull /sdcard/Android/data/$P/files $A/probe
adb shell cmd location set-location-enabled true
ort() { for i in 1 2 3 4 5 6; do adb emu geo fix $2 $3; sleep 1; done; adb shell am force-stop $P; adb shell am start -n $P/.App; for i in $(seq 8); do adb emu geo fix $2 $3; sleep 4; done; sleep 12; adb exec-out screencap -p > $A/$1.png; }
ort app1_muenchen 11.575 48.137
adb shell run-as $P cat shared_prefs/w.xml > $A/prefs1.xml || true
# Widget anheften
adb shell uiautomator dump /sdcard/u.xml; adb pull /sdcard/u.xml $A/u1.xml
tipp() { adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null; python3 - "$1" <<'PY' | xargs -r adb shell input tap
import re,sys
s=open('/tmp/u.xml',encoding='utf8').read()
for m in re.finditer(r'<node [^>]*>',s):
    n=m.group()
    t=re.search(r' text="([^"]*)"',n).group(1)
    if re.search(sys.argv[1],t,re.I):
        a=list(map(int,re.findall(r'\d+',re.search(r'bounds="([^"]*)"',n).group(1))));print((a[0]+a[2])//2,(a[1]+a[3])//2);break
PY
}
adb shell input swipe 500 1500 500 1100 300; sleep 1
tipp "Startbildschirm hinzuf"; sleep 4; adb exec-out screencap -p > $A/anheften.png
tipp "add to home|add automatically|^add$"; sleep 4
adb shell input keyevent HOME; sleep 6; adb exec-out screencap -p > $A/start1.png; sleep 11; adb exec-out screencap -p > $A/start2.png
ort app2_koeln 6.957 50.938; adb shell input keyevent HOME; sleep 3; adb exec-out screencap -p > $A/start3.png
ort app3_weissenburg 10.971 49.030; adb shell input keyevent HOME; sleep 3; adb exec-out screencap -p > $A/start4.png
adb shell dumpsys jobscheduler $P | grep -E "JOB #|Period|READY|satisfied" | head -20 > $A/jobs.txt
adb logcat -d | grep -E "$P|AndroidRuntime|Wetter|Probe|RemoteViews|AppWidget" | tail -200 > $A/log.txt
true
