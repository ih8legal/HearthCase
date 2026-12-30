#!/usr/bin/env bash
set -u
C=-Pandroid.testInstrumentationRunnerArguments.class=io.github.ih8legal.hearthsounds.TimesTest
rm -rf shots
timeout -k 10 15m ./gradlew --no-daemon :app:connectedDebugAndroidTest $C; a=$?
adb pull /sdcard/Download/shots shots
timeout -k 10 15m ./gradlew --no-daemon -Ptested=release :app:connectedReleaseAndroidTest $C; b=$?
adb pull /sdcard/Download/shots shots2
echo "REPORT"; cat shots/*.txt shots2/*release.txt
[ $((a+b)) -ne 0 ] && grep -h -A12 '<failure' -r app/build/outputs/androidTest-results --include='*.xml' -B1 | cut -c1-600
exit $((a+b))
