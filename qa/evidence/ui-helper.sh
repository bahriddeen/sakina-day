#!/bin/bash
# usage: ui.sh tap "text" | shot name | texts | back | key
export PATH="$PATH:$HOME/Library/Android/sdk/platform-tools"
S=/private/tmp/claude-501/-Users-bahriddin-project-mindful-android/bc0ff368-8080-4271-b87a-d9d115ba90b5/scratchpad
dump(){ adb shell uiautomator dump /sdcard/u.xml >/dev/null 2>&1; adb pull /sdcard/u.xml $S/u.xml >/dev/null 2>&1; }
case $1 in
 tap) dump; python3 - "$2" <<'P'
import sys,re,xml.etree.ElementTree as ET,subprocess
S="/private/tmp/claude-501/-Users-bahriddin-project-mindful-android/bc0ff368-8080-4271-b87a-d9d115ba90b5/scratchpad"
q=sys.argv[1].lower()
for n in ET.parse(S+"/u.xml").iter("node"):
    t=(n.get("text") or n.get("content-desc") or "")
    if q in t.lower():
        x1,y1,x2,y2=map(int,re.findall(r"\d+",n.get("bounds")))
        subprocess.run(["adb","shell","input","tap",str((x1+x2)//2),str((y1+y2)//2)]);print("tapped",t);break
else: print("NOT FOUND",q)
P
 ;;
 texts) dump; python3 - <<'P'
import xml.etree.ElementTree as ET
S="/private/tmp/claude-501/-Users-bahriddin-project-mindful-android/bc0ff368-8080-4271-b87a-d9d115ba90b5/scratchpad"
print(" | ".join(filter(None,[(n.get("text") or n.get("content-desc")) for n in ET.parse(S+"/u.xml").iter("node")])))
P
 ;;
 shot) adb exec-out screencap -p > $S/$2.png;;
 back) adb shell input keyevent 4;;
esac
