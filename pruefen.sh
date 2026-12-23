#!/usr/bin/env bash
# Update von der Vorversion mit den echten, signierten Dateien: Widget bleibt, sieht neu aus und reagiert auf Tippen
A=/tmp/a; P=de.lengenfeld.wetter
bild() { adb exec-out screencap -p > $A/$1.png; }
dump() { for i in 1 2 3; do adb shell uiautomator dump /sdcard/u.xml 2>&1 | grep -q dumped && break; sleep 2; done; adb pull /sdcard/u.xml $A/$1.xml >/dev/null; }
knopf() { dump $2; python3 - "$1" $A/$2.xml <<'PY' | xargs -r adb shell input tap
import re,sys
for m in re.finditer(r'<node [^>]*>',open(sys.argv[2],encoding='utf8').read()):
    n=m.group(); t=re.search(r' text="([^"]*)"',n).group(1)
    if re.search(sys.argv[1],t,re.I):
        a=list(map(int,re.findall(r'\d+',re.search(r'bounds="([^"]*)"',n).group(1)))); print((a[0]+a[2])//2,(a[1]+a[3])//2); break
PY
}
start() { adb shell input keyevent HOME; sleep 4; for i in 1 2 3; do dump h; grep -q "$P:id" $A/h.xml && break; adb shell input swipe 950 1300 150 1300 200; sleep 3; done; }
geo() { for i in $(seq $1); do adb emu geo fix 11.184 48.892; sleep 4; done; }
adb shell settings put global window_animation_scale 0; adb shell settings put global hide_error_dialogs 1
adb shell cmd location set-location-enabled true; geo 1
adb install -g alt.apk >> $A/p.txt 2>&1
adb shell am start -W -n $P/.App; geo 12; sleep 15; bild 1_alt_app
knopf "startbildschirm hinzu" k1; sleep 6; bild 2_anheften; knopf "add to home|^add$|add automatically" k2; sleep 6
start; sleep 4; bild 3_alt_widget
adb logcat -c; adb install -r app.apk >> $A/p.txt 2>&1; sleep 45; bild 4_neu_ohne_oeffnen
adb shell am start -W -n $P/.App >> $A/p.txt 2>&1; geo 6; sleep 15; bild 5_neu_app
start; sleep 6; bild 6_neu_widget; cp $A/h.xml $A/widget.xml
python3 - > $A/punkt.txt <<'PY'
import re
b=[]
for m in re.finditer(r'<node [^>]*>',open('/tmp/a/widget.xml',encoding='utf8').read()):
    n=m.group(); r=re.search(r'resource-id="de\.lengenfeld\.wetter:id/([^"]*)"',n)
    if r: b.append((r.group(1),list(map(int,re.findall(r'\d+',re.search(r'bounds="([^"]*)"',n).group(1))))))
f=[x for x in b if x[0]=='seitenbild'] or b
if f: a=max(f,key=lambda x:x[1][3]-0)[1]; print((a[0]+a[2])//2,(a[1]+a[3])//2)
PY
read X Y < $A/punkt.txt; echo "Tippunkt $X $Y" >> $A/p.txt
for i in 0 1 2 3 4 5; do bild t$i; adb shell input tap $X $Y; sleep 2; done; bild t6
adb shell am kill $P; sleep 1; adb shell input tap $X $Y; sleep 3; bild t7_beendet
adb shell dumpsys package $P | grep -E "versionName|versionCode|granted=true" >> $A/p.txt
adb logcat -d | grep -E "FATAL|AndroidRuntime.*lengenfeld|exceeds|ActionException" >> $A/p.txt
true
