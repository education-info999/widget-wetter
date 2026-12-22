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
adb shell dumpsys location | grep -E "last location|last coarse" >> $A/orte.txt; adb shell run-as $P cat shared_prefs/w.xml > $A/prefs1.xml || true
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
adb shell input tap 540 1365; sleep 5; adb exec-out screencap -p > $A/anheften.png
tipp "add to home|add automatically|^add$"; sleep 5; adb exec-out screencap -p > $A/anheften2.png
adb shell input keyevent HOME; sleep 6; adb exec-out screencap -p > $A/start1.png; sleep 11; adb exec-out screencap -p > $A/start2.png
# Ortswechsel nur im Hintergrund: App beendet, nur der regelmäßige Auftrag läuft
hinten() { adb shell am kill $P; for i in $(seq 5); do adb emu geo fix $2 $3; sleep 1; done; adb shell cmd jobscheduler run -f $P 1; for i in $(seq 17); do adb emu geo fix $2 $3; sleep 4; done; adb exec-out screencap -p > $A/$1.png; adb shell dumpsys location | grep -E "last location|last coarse" >> $A/orte.txt; adb shell run-as $P cat shared_prefs/w.xml | grep -o -E "name=.(ort|fotokey|fotovon|lage).>[^<]*" >> $A/orte.txt; }
adb shell settings put global location_background_throttle_interval_ms 1000; adb shell settings get global location_background_throttle_interval_ms
hinten hinten1_koeln 6.957 50.938
hinten hinten2_weissenburg 10.971 49.030
hinten hinten3_dollnstein 11.074 48.873
hinten hinten4_prag 14.421 50.087
adb shell input tap 940 600; sleep 12; adb exec-out screencap -p > $A/tipp_neu.png
adb shell dumpsys jobscheduler $P | grep -E "JOB #|Period|READY|satisfied" | head -20 > $A/jobs.txt
adb shell dumpsys appwidget | grep -A6 -i lengenfeld | head -40 > $A/appwidget.txt
adb shell dumpsys jobscheduler | grep -B2 -A40 -i "lengenfeld" | head -150 >> $A/jobs.txt
adb logcat -d | grep -E "$P|AndroidRuntime|Wetter|Probe|RemoteViews|AppWidget" | tail -200 > $A/log.txt
true
