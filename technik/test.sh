set -x; A=/tmp/aus; adb wait-for-device; adb install -g -r /tmp/t.apk; adb logcat -c; adb shell am start -W -n t.t/.A; for i in $(seq 30); do adb logcat -d -s T | grep -q FERTIG && break; sleep 2; done; sleep 5
adb logcat -d -s T > $A/log.txt; adb pull /sdcard/Android/data/t.t/files $A/gl
tipp() { adb shell uiautomator dump /sdcard/u.xml >/dev/null; adb pull /sdcard/u.xml /tmp/u.xml >/dev/null; python3 - "$1" <<'PY' | xargs -r adb shell input tap
import re,sys
s=open('/tmp/u.xml',encoding='utf8').read()
for m in re.finditer(r'<node [^>]*>',s):
    n=m.group(); t=re.search(r' text="([^"]*)"',n).group(1)
    if re.search(sys.argv[1],t,re.I):
        a=list(map(int,re.findall(r'\d+',re.search(r'bounds="([^"]*)"',n).group(1))));print((a[0]+a[2])//2,(a[1]+a[3])//2);break
PY
}
tipp "add to home|add automatically|^add$"; sleep 5; adb shell input keyevent HOME; sleep 5
adb shell "screenrecord --bit-rate 8000000 --time-limit 12 /sdcard/a.mp4 & sleep 5; am start -n t.t/.A --ei n 5; sleep 8"; sleep 2; adb pull /sdcard/a.mp4 $A/a.mp4; adb exec-out screencap -p > $A/ende.png; true
