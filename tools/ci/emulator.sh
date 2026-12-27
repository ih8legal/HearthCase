#!/usr/bin/env bash
# Runs the on-device tests on CI's emulator, then prints the screenshots into the log as small
# base64 JPEGs, so agents that can read logs but can't download files can still look at the app.
set -u
app=io.github.ih8legal.hearthsounds
adb logcat -c
# They take about ten minutes. Once in a while the emulator gets stuck, and then it should at least say where.
T="-Pandroid.testInstrumentationRunnerArguments.class=io.github.ih8legal.hearthsounds.ArrivalTest"; for n in 1 2 3 4; do echo "ROUND $n"; timeout -k 10 6m ./gradlew --no-daemon :app:connectedDebugAndroidTest $T --rerun-tasks -q > /tmp/g.txt 2>&1; r=$?; echo "ROUND $n ended with $r"; tail -5 /tmp/g.txt; [ $r -ge 124 ] && break; done; (exit $r)
result=$?
if [ $result -eq 124 ] || [ $result -eq 137 ]; then # It ended when it was told to, or it had to be killed.
  echo "THE TESTS HANG. These started last, and this is what the app is doing:"
  timeout 20 adb logcat -d -s TestRunner:I | grep 'started:\|finished:' | tail -4
  timeout 20 adb logcat -d -v time '*:W' | tail -150 | cut -c1-260
  echo "WINDOWS"; timeout 20 adb shell dumpsys window displays | grep -i "rotation\|mCurrentFocus\|mFocusedApp\|frozen\|screenOn\|orient" | head -30
  echo "ROOTS"; timeout 20 adb shell dumpsys activity top | grep -i "ViewRoot\|mStopped\|mResumed\|Choreographer" | head
  echo "FLINGER"; timeout 20 adb shell dumpsys SurfaceFlinger | grep -i "vsync\|refresh\|fps\|transform" | head -20
  timeout 20 adb exec-out screencap -p > /tmp/s.png; ls -la /tmp/s.png; echo "SHOT-BEGIN hang"; convert /tmp/s.png -resize 600x /tmp/s.jpg; base64 -w 2000 /tmp/s.jpg; echo "SHOT-END"
  timeout 20 adb root > /dev/null
  timeout 20 adb wait-for-device
  timeout 20 adb shell "kill -3 \$(pidof $app)"
  sleep 5
  timeout 20 adb shell 'cat $(ls -t /data/anr/* | head -1)' | grep -A40 '^"main"\|^"Instr' | cut -c1-200 | head -120
fi

rm -rf shots
adb pull /sdcard/Download/shots shots
[ -f shots/clip.mp4 ] && ffmpeg -loglevel error -y -ss 1 -i shots/clip.mp4 -frames:v 1 shots/clip-frame.png
for png in shots/*.png; do
  [ -f "$png" ] || continue
  # Sheets with several pictures have to be larger to see anything on them.
  case "$png" in *-large.png) width=1200 ;; *) width=400 ;; esac
  convert "$png" -resize "${width}x>" -quality 62 shots/small.jpg
  echo "SHOT-BEGIN $(basename "$png" .png)"
  base64 -w 2000 shots/small.jpg
  echo "SHOT-END"
done
rm -f shots/small.jpg
[ -f shots/report.txt ] && echo "REPORT" && cat shots/report.txt
if [ $result -ne 0 ]; then
  echo "FAILED TESTS"
  grep -h -A12 '<failure' -r app/build/outputs/androidTest-results --include='*.xml' -B1 | cut -c1-400
fi
exit $result
