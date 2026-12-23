#!/usr/bin/env bash
# Läuft im Emulator: Probe-Bilder, echte Orte über das Netz, Widget auf dem Startbildschirm
set -x
A=/tmp/aus; mkdir -p $A; P=de.lengenfeld.wetter
adb wait-for-device; adb shell settings put global window_animation_scale 0
adb shell settings put global hide_error_dialogs 1; sleep 10; adb install -g -r /tmp/probe.apk
adb logcat -c
adb shell am start -W -n $P/.Probe; for i in $(seq 100); do adb logcat -d -s Probe | grep -q -E "FERTIG|FEHLER" && break; sleep 2; done
adb logcat -d -s Probe > $A/probe.txt; adb pull /sdcard/Android/data/$P/files $A/probe
adb shell cmd location set-location-enabled true
ort() { for i in 1 2 3 4 5 6; do adb emu geo fix $2 $3; sleep 1; done; adb shell am force-stop $P; adb shell am start -n $P/.App; for i in $(seq 8); do adb emu geo fix $2 $3; sleep 4; done; sleep 12; adb exec-out screencap -p > $A/$1.png; }
ort app1_muenchen 11.575 48.137
adb shell dumpsys location | grep -E "last location|last coarse" >> $A/orte.txt; adb shell run-as $P cat shared_prefs/w.xml > $A/prefs1.xml || true
for o in "altmuehlsee 10.72 49.128" "brombachsee 10.93 49.13" "neuschwanstein 10.75 47.558" "eichstaett 11.184 48.892" "daheim 10.9 49.01"; do ort ort_$o; adb shell run-as $P cat shared_prefs/w.xml | grep -o -E "name=.(ort|fotokey|fotovon|lage).>[^<]*" >> $A/plaetze.txt; done
ort app1_muenchen 11.575 48.137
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
for v in 1 2 3; do
  adb shell am force-stop $P; adb shell am start -f 0x18000000 -n $P/.Probe --ez pin true; sleep 6; adb exec-out screencap -p > $A/anheften$v.png; tipp "add to home|add automatically|^add$"; sleep 5
  adb shell dumpsys appwidget | sed -n '/^Widgets/,/^Hosts/p' | grep -q lengenfeld && break
done
adb shell input keyevent HOME; sleep 6; adb exec-out screencap -p > $A/start1.png; sleep 11; adb exec-out screencap -p > $A/start2.png
# Ortswechsel nur im Hintergrund: App beendet, nur der regelmäßige Auftrag läuft
hinten() { adb shell am kill $P; for i in $(seq 5); do adb emu geo fix $2 $3; sleep 1; done; adb shell cmd jobscheduler run -f $P 1; for i in $(seq 17); do adb emu geo fix $2 $3; sleep 4; done; adb exec-out screencap -p > $A/$1.png; adb shell dumpsys location | grep -E "last location|last coarse" >> $A/orte.txt; adb shell run-as $P cat shared_prefs/w.xml | grep -o -E "name=.(ort|fotokey|fotovon|lage).>[^<]*" >> $A/orte.txt; }
# Beispielwetter im echten Widget, Freiwischen der beschlagenen Scheibe
mkdir -p $A/w; auf() { adb logcat -c; adb shell am start -f 0x18000000 -n $P/.Probe --ei nr $1; for i in $(seq 30); do adb logcat -d -s Probe | grep -q -E "(AUF|FEHLER) $1( |$)" && break; sleep 1; done; adb logcat -d -s Probe >> $A/auf.txt; sleep 4; }
for n in 4 7 8 16; do auf $n; adb exec-out screencap -p > $A/w/$n.png; done
auf 11; adb exec-out screencap -p > $A/w/wisch0.png; for x in 300 460 620; do adb shell input tap $x 500; sleep 3; done; sleep 6; auf 11; adb exec-out screencap -p > $A/w/wisch1.png
auf 7; adb shell screenrecord --bit-rate 8000000 --time-limit 12 /sdcard/g.mp4; adb pull /sdcard/g.mp4 $A/gewitter.mp4; adb shell input tap 960 280; sleep 25; adb exec-out screencap -p > $A/start3.png
adb shell dumpsys battery unplug; adb shell cmd power set-mode 1; adb shell am start -n $P/.App; sleep 12; adb exec-out screencap -p > $A/sparen.png; adb shell cmd power set-mode 0; adb shell dumpsys battery reset; adb shell input keyevent HOME; sleep 4
# Tippen auf die untere Leiste: jede Aufnahme muss eine Seite weiter sein
adb logcat -c
for i in 0 1 2 3 4 5 6; do adb exec-out screencap -p > $A/tipp$i.png; adb shell input tap 540 760; sleep 2; done
# dasselbe, wenn die App beendet ist
adb shell am kill $P; sleep 1; adb exec-out screencap -p > $A/tot0.png; adb shell input tap 540 760; sleep 4; adb exec-out screencap -p > $A/tot1.png
for i in 0 1 2; do adb shell run-as $P true; adb shell input tap 540 760; sleep 1; adb exec-out screencap -p > $A/schnell$i.png; done
adb shell am start -n $P/.App; sleep 8; adb shell input tap 550 768; sleep 3; n=1
for y in 1445 1608 1771 1934 2097 2260; do adb shell input tap 540 $y; sleep 2; adb shell input swipe 540 1900 540 1300 600; sleep 1; adb exec-out screencap -p > $A/auf$n.png; n=$((n+1)); adb shell input swipe 540 1300 540 2300 200; adb shell input swipe 540 1300 540 2300 200; sleep 1; adb shell input tap 540 $y; sleep 1; done
# zweiter Weg fürs Tippen
adb shell am force-stop $P; adb shell am broadcast -a x >/dev/null; adb shell run-as $P sed -i 's#</map>#<boolean name="tippweg" value="true" /></map>#' shared_prefs/w.xml; adb shell am start -n $P/.App; sleep 12; adb exec-out screencap -p > $A/einst4.png; adb shell input keyevent HOME; sleep 4
for i in 0 1 2 3; do adb exec-out screencap -p > $A/weg$i.png; adb shell input tap 540 760; sleep 3; done
adb logcat -d | grep -i -E "WEITER|BroadcastQueue|AppWidget|lengenfeld" | tail -80 > $A/tipplog.txt
adb shell dumpsys jobscheduler $P | grep -E "JOB #|Period|READY|satisfied" | head -20 > $A/jobs.txt
adb shell dumpsys appwidget | grep -A6 -i lengenfeld | head -40 > $A/appwidget.txt
adb shell dumpsys jobscheduler | grep -B2 -A40 -i "lengenfeld" | head -150 >> $A/jobs.txt
adb logcat -d | grep -E "$P|AndroidRuntime|Wetter|Probe|RemoteViews|AppWidget" | tail -200 > $A/log.txt
true
