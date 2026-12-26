#!/bin/bash
# Installs the app on a virtual phone, walks through it, and fails if it crashes.
P=com.tuannaziq.quran.test; O=device-report; mkdir -p $O
shot() { adb exec-out screencap -p > "$O/$1.png"; }
size=$(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1); X=${size%x*}; Y=${size#*x}
tap() { adb shell input tap $((X * $1 / 100)) $((Y * $2 / 100)); sleep "${3:-2}"; }
adb install -g "$1" || { echo "::error::Install failed"; exit 1; }
adb logcat -c
adb shell cmd location set-location-enabled true; adb emu geo fix 79.8655 6.8519
adb shell dumpsys deviceidle whitelist +$P >/dev/null
adb shell am start -W -n $P/com.tuannaziq.quran.MainActivity; sleep 12; shot 01-language
tap 50 49 5; for i in 1 2 3 4 5; do adb emu geo fix 79.8655 6.8519; sleep 3; done; shot 02-surahs
adb shell am start -n $P/com.tuannaziq.quran.MainActivity --es page prayers; sleep 4; shot 03-prayers
adb shell am start -n $P/com.tuannaziq.quran.MainActivity --es page calendar; sleep 4; shot 04-calendar
adb shell am start -n $P/com.tuannaziq.quran.MainActivity --es page qibla; sleep 4; shot 05-qibla
adb shell am start -n $P/com.tuannaziq.quran.MainActivity --es page verse/67/1; sleep 5; tap 50 92 25; shot 06-playing
adb shell dumpsys media_session > $O/media.txt; adb shell dumpsys alarm > $O/alarm.txt; adb shell dumpsys notification --noredact > $O/notification.txt
adb shell cmd statusbar expand-notifications; sleep 3; shot 07-notifications; adb shell cmd statusbar collapse
adb shell input keyevent 26; sleep 20; adb shell dumpsys media_session > $O/media-screen-off.txt; adb shell input keyevent 26; sleep 2; shot 08-lock
adb shell input keyevent 82; sleep 2; adb shell input keyevent 3
adb shell am broadcast -a android.intent.action.TIMEZONE_CHANGED -n $P/com.tuannaziq.quran.BootReceiver >/dev/null; sleep 2
adb logcat -d > $O/log.txt
alarms=$(grep -c "tag=\*walarm\*:.*\|$P" $O/alarm.txt); state=$(grep -A25 "$P" $O/media.txt | grep -m1 -o 'state=[A-Z_]*([0-9])\|state=[0-9]*'); desc=$(grep -A40 "$P" $O/media.txt | grep -m1 -o 'description=.*')
state2=$(grep -A25 "$P" $O/media-screen-off.txt | grep -m1 -o 'state=[A-Z_]*([0-9])\|state=[0-9]*'); desc2=$(grep -A40 "$P" $O/media-screen-off.txt | grep -m1 -o 'description=.*')
web=$(grep -i 'chromium.*CONSOLE' $O/log.txt | head -5 | cut -c1-250 | tr '\n' '~')
echo "::notice title=Phone test::Android $(adb shell getprop ro.build.version.release), alarm lines $alarms%0APlaying: $state $desc%0AScreen off 20s: $state2 $desc2%0AConsole: ${web:-none}"
if grep -A12 'FATAL EXCEPTION' $O/log.txt | grep -q "$P"; then echo "::error title=Crash::$(grep -A14 'FATAL EXCEPTION' $O/log.txt | cut -c1-220 | head -16 | sed ':a;N;$!ba;s/\n/%0A/g')"; exit 1; fi
