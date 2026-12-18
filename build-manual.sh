#!/bin/bash
# Manual APK build without Gradle (Gradle's daemon cannot stay connected in the Muse VM).
# Uses: JDK 17, Kotlin compiler 1.9.24, Android build-tools 34.0.0 — all under ~/workspace/android-toolchain/
set -e
cd "$(dirname "$0")"

TC=~/workspace/android-toolchain
export JAVA_HOME=$TC/jdk
export PATH=$JAVA_HOME/bin:$TC/kotlinc/bin:$PATH
BT=$TC/sdk/build-tools/34.0.0
AJ=$TC/sdk/platforms/android-34/android.jar

OUT=manual-build
rm -rf $OUT
mkdir -p $OUT/gen $OUT/dex

echo "== aapt2 compile + link =="
$BT/aapt2 compile --dir app/src/main/res -o $OUT/compiled.zip
$BT/aapt2 link -o $OUT/unsigned.apk -I "$AJ" \
  --manifest app/src/main/AndroidManifest.xml \
  --java $OUT/gen \
  --min-sdk-version 26 --target-sdk-version 34 \
  --version-code 10 --version-name 1.10 \
  $OUT/compiled.zip

echo "== kotlinc =="
find app/src/main/java -name '*.kt' > $OUT/sources.txt
find $OUT/gen -name '*.java' >> $OUT/sources.txt
kotlinc @"$OUT/sources.txt" -classpath "$AJ" -include-runtime -d $OUT/app.jar

echo "== d8 =="
$BT/d8 --lib "$AJ" --min-api 26 --output $OUT/dex $OUT/app.jar

echo "== package + align + sign =="
cp $OUT/unsigned.apk $OUT/TikTokLikeLoop.apk
cd $OUT/dex
zip -q ../TikTokLikeLoop.apk classes.dex
cd ../..
$BT/zipalign -f 4 $OUT/TikTokLikeLoop.apk $OUT/aligned.apk
# Persistent signing key OUTSIDE $OUT (which is wiped each build) — Android
# refuses to update an app signed with a different key, so this key must
# survive across builds. Keep debug.keystore with the project.
if [ ! -f debug.keystore ]; then
  keytool -genkeypair -keystore debug.keystore -storepass android -keypass android \
    -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug,O=Android,C=US" >/dev/null 2>&1
fi
$BT/apksigner sign --ks debug.keystore --ks-pass pass:android --key-pass pass:android \
  --out TikTokLikeLoop.apk $OUT/aligned.apk

echo "== verify =="
$BT/apksigner verify --print-certs TikTokLikeLoop.apk | head -3
$BT/aapt dump badging TikTokLikeLoop.apk | head -5
ls -lh TikTokLikeLoop.apk
echo "BUILD OK: TikTokLikeLoop.apk"
