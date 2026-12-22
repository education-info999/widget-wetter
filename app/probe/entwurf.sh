#!/usr/bin/env bash
# Entwurf ansehen: alle Beispielwetter im echten Widget auf dem Startbildschirm, dazu kurze Aufnahmen
set -x
A=/tmp/aus; mkdir -p $A/w; P=de.lengenfeld.wetter
adb wait-for-device; adb shell settings put global hide_error_dialogs 1; adb shell settings put global window_animation_scale 0; sleep 15; adb install -g -r /tmp/probe.apk; adb logcat -c
adb shell cmd location set-location-enabled true; for i in 1 2 3; do adb emu geo fix 10.9 49.01; sleep 1; done
adb shell am start -n $P/.App; for i in $(seq 8); do adb emu geo fix 10.9 49.01; sleep 4; done; sleep 10; adb exec-out screencap -p > $A/app.png
tipp() { adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null; python3 - "$1" <<'PY' | xargs -r adb shell input tap
import re,sys
s=open('/tmp/u.xml',encoding='utf8').read()
for m in re.finditer(r'<node [^>]*>',s):
    n=m.group(); t=re.search(r' text="([^"]*)"',n).group(1)
    if re.search(sys.argv[1],t,re.I):
        a=list(map(int,re.findall(r'\d+',re.search(r'bounds="([^"]*)"',n).group(1))));print((a[0]+a[2])//2,(a[1]+a[3])//2);break
PY
}
for v in 1 2 3; do
  adb shell am force-stop $P; adb shell am start -n $P/.Probe --ez pin true; sleep 6; adb exec-out screencap -p > $A/pin$v.png; tipp "add to home|add automatically|^add$"; sleep 5
  adb shell dumpsys appwidget | grep -A3 -i "id=.*host" | grep -q -i lengenfeld && break; adb shell dumpsys appwidget | sed -n '/^Widgets/,/^Hosts/p' | grep -q lengenfeld && break
done
adb shell input keyevent HOME; sleep 8; adb exec-out screencap -p > $A/start.png; adb shell dumpsys appwidget | sed -n '/^Widgets/,/^Hosts/p' > $A/appwidget.txt
adb logcat -c
for n in ${NUMMERN:-$(seq 1 22)}; do
  adb shell am start -f 0x18000000 -n $P/.Probe --ei nr $n; for i in $(seq 30); do adb logcat -d -s Probe | grep -q -E "(AUF|FEHLER) $n( |$)" && break; sleep 1; done
  adb shell input keyevent HOME; sleep 3; for k in 1 2; do adb exec-out screencap -p > $A/w/$(printf %02d $n)_$k.png; sleep 1; done
done
for n in ${FILME:-5 7 17}; do adb shell am start -f 0x18000000 -n $P/.Probe --ei nr $n; sleep 9; adb shell input keyevent HOME; sleep 3; adb shell screenrecord --bit-rate 9000000 --time-limit 14 /sdcard/f$n.mp4; adb pull /sdcard/f$n.mp4 $A/film$n.mp4; done
adb logcat -d | grep -E "Probe|$P|AndroidRuntime|Wetter|RemoteViews|AppWidget|AnimatedImage" | grep -v -E "WindowManager|InputManager|CoreBackPreview|SplashScreen" | tail -300 | cut -c1-300 > $A/log.txt
true
