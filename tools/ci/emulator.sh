#!/usr/bin/env bash
set -u
timeout -k 10 35m ./gradlew --no-daemon :app:connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=io.github.ih8legal.hearthsounds.StylesTest
result=$?
rm -rf shots; adb pull /sdcard/Download/shots shots > /dev/null
for f in shots/styles/*/; do
  name=$(basename "$f")
  ffmpeg -loglevel error -y -framerate 30 -i "$f/%03d.jpg" -c:v libx264 -preset slow -crf 24 -pix_fmt yuv420p "shots/$name.mp4"
  ls -l "shots/$name.mp4"
  echo "FILM-BEGIN $name"; base64 -w 4000 "shots/$name.mp4"; echo "FILM-END"
done
rm -rf shots/styles
[ $result -ne 0 ] && grep -h -A12 '<failure' -r app/build/outputs/androidTest-results --include='*.xml' -B1 | cut -c1-600
exit $result
