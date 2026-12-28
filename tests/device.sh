#!/bin/bash
# Installs the app on a virtual phone, walks through it, and fails if it crashes.
P=com.tuannaziq.quran.test; O=device-report; mkdir -p $O
shot() { adb exec-out screencap -p > "$O/$1.png"; }
size=$(adb shell wm size | grep -o '[0-9]*x[0-9]*' | tail -1); X=${size%x*}; Y=${size#*x}
tap() { adb shell input tap $((X * $1 / 100)) $((Y * $2 / 100)); sleep "${3:-2}"; }
# What the recitation is doing, from the phone's own list of media players
play() { grep -A25 "quran $P/quran" "$1" | grep -m1 -o 'state=[A-Z_]*([0-9]*)'; }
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
adb shell input keyevent 82; sleep 2
# A real prayer time: Dehiwala, recitation playing, clock just before Maghrib (6:05 PM). First on vibrate, then on ring at Isha
adb root >/dev/null; sleep 4; adb wait-for-device
adb shell settings put global auto_time 0; adb shell settings put global auto_time_zone 0; adb shell cmd alarm set-timezone Asia/Colombo >/dev/null 2>&1; sleep 3
ringer() { adb shell am instrument -w -e ringer $1 $P.test/com.tuannaziq.quran.CarCheck | grep -o "ringer [0-9]" | head -1; }
adb install -g CarCheck.apk >/dev/null 2>&1; mode1=$(ringer 1)
adb shell am force-stop $P # so the app starts in the new time zone, as it would on a real phone
adb shell am start -W -n $P/com.tuannaziq.quran.MainActivity >/dev/null; sleep 6; adb shell am start -n $P/com.tuannaziq.quran.MainActivity --es page verse/67/1 >/dev/null; sleep 5; tap 50 92 15
adb shell am start -n $P/com.tuannaziq.quran.MainActivity --es page prayers >/dev/null; sleep 3
# The last hour before Maghrib: the live countdown in the status bar
adb shell "date 122717472026.28" >/dev/null; adb shell am broadcast -a android.intent.action.TIME_SET >/dev/null; sleep 5
adb shell input keyevent 3; sleep 2; shot 14-status; adb shell cmd statusbar expand-notifications; sleep 3; shot 15-live; adb shell cmd statusbar collapse; adb shell dumpsys notification --noredact > $O/live.txt
if grep -A40 "pkg=$P" $O/live.txt | grep -q PROMOTED_ONGOING; then live="promoted"; else live="NOT promoted"; fi
echo "::notice title=Live countdown::$live, on channel $(grep "id=4 " $O/live.txt | grep -o 'channel=[a-z]*' | head -1). $(grep -A3 "pkg=$P" $O/live.txt | grep -m2 -oE 'channel=[a-z]*|flags=[A-Z_|]*' | tr '\n' ' ')"
adb shell "date 122718042026.20" >/dev/null; adb shell am broadcast -a android.intent.action.TIME_SET >/dev/null; sleep 2
adb shell input keyevent 3; adb shell input keyevent 26; sleep 55
adb shell dumpsys activity services $P > $O/vibrate-service.txt; adb shell dumpsys notification --noredact > $O/vibrate-notification.txt
if grep -q AthaanService $O/vibrate-service.txt; then q="athaan played, wrong"; fail=1; echo "::error title=Vibrate::The athaan played on vibrate"; else q="no athaan"; fi
if grep "$P" $O/vibrate-notification.txt | grep -q 'channel=prayer_'; then q="$q, reminder shown"; else fail=1; echo "::error title=Vibrate::No reminder on vibrate"; fi
echo "::notice title=Maghrib on vibrate::$q. Set to: $mode1 (1 is vibrate)"
# Then on ring, at Isha (7:19 PM)
mode2=$(ringer 2)
adb shell input keyevent 82; adb shell am start -W -n $P/com.tuannaziq.quran.MainActivity >/dev/null; sleep 6; adb shell am start -n $P/com.tuannaziq.quran.MainActivity --es page verse/67/1 >/dev/null; sleep 5; tap 50 92 12; adb shell input keyevent 3
adb shell "date 122719182026.20" >/dev/null; adb shell am broadcast -a android.intent.action.TIME_SET >/dev/null; sleep 57
adb shell dumpsys media_session > $O/athaan-media.txt; adb shell dumpsys activity services $P > $O/athaan-service.txt; adb shell dumpsys audio > $O/audio.txt; when=$(adb shell date)
adb shell input keyevent 26; sleep 2; adb shell input keyevent 82; sleep 1; adb shell cmd statusbar expand-notifications; sleep 3; shot 09-athaan; adb shell cmd statusbar collapse
if grep -q AthaanService $O/athaan-service.txt; then ath="playing by itself at $when"; else ath="NOT playing at $when"; fi
quran1=$(play $O/athaan-media.txt)
adb shell dumpsys media_session | grep -E "Volume|volume" > $O/volume.txt; for k in 1 2; do adb shell input keyevent 25; sleep 1; done; sleep 4; if adb shell dumpsys activity services $P | grep -q AthaanService; then vol="did not stop it"; fail=1; echo "::error title=Volume key::$(grep -A14 "Sessions Stack" $O/athaan-media.txt | tr "\n" "~" | cut -c1-900)"; else vol="stopped it"; fi
adb shell dumpsys media_session > $O/after-athaan.txt; quran2=$(play $O/after-athaan.txt)
echo "::notice title=Athaan test::On $mode2 (2 is ring). Athaan $ath. Quran during it: ${quran1:-none}. Volume key $vol. Quran after it: ${quran2:-none}"
# Controls on the main screens, then closing the app from recent apps
adb shell am start -n $P/com.tuannaziq.quran.MainActivity --es page surahs >/dev/null; sleep 4; shot 11-home-playing
st0=$(adb shell dumpsys media_session > $O/before-close.txt; play $O/before-close.txt)
adb shell input keyevent 3; sleep 1; task=$(adb shell am stack list | grep "$P/" | grep -o 'taskId=[0-9]*' | head -1 | cut -d= -f2); adb shell am stack remove "$task"; sleep 5
adb shell dumpsys media_session > $O/closed.txt; adb shell dumpsys activity recents > $O/recents.txt
if adb shell dumpsys activity services $P | grep -q PlayerService; then closed="recitation still there, $(play $O/closed.txt)"; else closed="recitation stopped"; fi
echo "::notice title=Closed from recent apps::before: $st0, task ${task:-not found}, after: $closed"
if adb install -g CarCheck.apk >/dev/null 2>&1; then adb shell am instrument -w $P.test/com.tuannaziq.quran.CarCheck > $O/car.txt 2>&1; else echo "check could not be installed" > $O/car.txt; fi
echo "::notice title=Android Auto::$(tr '\n' ' ' < $O/car.txt | cut -c1-600)"
grep -q PASS $O/car.txt || { fail=1; echo "::error title=Android Auto::Check did not pass"; }
case "$closed" in *stopped) ;; *) echo "::notice title=Closed::The recitation did not stop";; esac
adb shell "date 122717472026.28" >/dev/null; w=$(adb shell am instrument -w -e widget 1 $P.test/com.tuannaziq.quran.CarCheck | grep -o "widget .*" | head -1); echo "::notice title=Big widget::${w:-no answer}"
case "$w" in *drawn*) ;; *) fail=1; echo "::error title=Big widget::$w";; esac
for f in $(adb shell ls /data/data/$P/files | tr -d '\r' | grep widget-); do adb exec-out cat /data/data/$P/files/$f > $O/$f; done
for g in more masjids duas; do adb shell am start -n $P/com.tuannaziq.quran.MainActivity --es page $g >/dev/null; sleep 9; shot 10-$g; done
case "$ath" in NOT*) fail=1; echo "::error title=Athaan::The athaan did not start at prayer time"
  adb logcat -d > $O/log.txt
  { grep -m3 -A7 "$P" <(adb shell dumpsys alarm | grep -A400 'pending alarms\|Pending alarm' ) | cut -c1-170 | head -12; echo ---; grep -iE "AthaanService|AlarmReceiver|BootReceiver|ForegroundService|startForeground|MediaPlayer.*(error|Error)|BroadcastQueue.*tuannaziq|Exception" $O/log.txt | grep -iE "tuannaziq|MediaPlayer|quran" | tail -14 | cut -c1-260; } | sed ':a;N;$!ba;s/%/%25/g;s/\n/%0A/g;s/^/::notice title=Athaan details::/';; esac
adb logcat -d > $O/log.txt
alarms=$(grep -c "tag=\*walarm\*:.*\|$P" $O/alarm.txt); state=$(play $O/media.txt); desc=$(grep -A40 "$P" $O/media.txt | grep -m1 -o 'description=.*')
state2=$(play $O/media-screen-off.txt); desc2=$(grep -A40 "$P" $O/media-screen-off.txt | grep -m1 -o 'description=.*')
web=$(grep -i 'chromium.*CONSOLE' $O/log.txt | head -5 | cut -c1-250 | tr '\n' '~')
echo "::notice title=Phone test::Android $(adb shell getprop ro.build.version.release), alarm lines $alarms%0APlaying: $state $desc%0AScreen off 20s: $state2 $desc2%0AConsole: ${web:-none}"
if grep -A12 'FATAL EXCEPTION' $O/log.txt | grep -q "$P"; then echo "::error title=Crash::$(grep -A14 'FATAL EXCEPTION' $O/log.txt | cut -c1-220 | head -16 | sed ':a;N;$!ba;s/\n/%0A/g')"; exit 1; fi
[ -z "$fail" ] || exit 1
