#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
SDK="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-}}"
if [[ -z "$SDK" ]]; then echo "Set ANDROID_HOME to Android SDK path"; exit 1; fi
BT="$SDK/build-tools/35.0.0"
ANDROID_JAR="$SDK/platforms/android-35/android.jar"
BUILD="$(pwd)/build/manual"
rm -rf "$BUILD"
mkdir -p "$BUILD"/{gen,classes,dex}
# AGP defines the namespace in build.gradle. Android SDK's standalone AAPT2
# accepts the same manifest when the namespace is declared in the temporary copy.
sed 's/<manifest xmlns:android=/<manifest package="com.olgun.yuz.metin" xmlns:android=/' \
  app/src/main/AndroidManifest.xml > "$BUILD/AndroidManifest.xml"
"$BT/aapt2" compile --dir app/src/main/res -o "$BUILD/resources.zip"
"$BT/aapt2" link -I "$ANDROID_JAR" --manifest "$BUILD/AndroidManifest.xml" \
  --java "$BUILD/gen" --min-sdk-version 26 --target-sdk-version 35 \
  --version-code 12 --version-name 2.1 -o "$BUILD/resources.apk" "$BUILD/resources.zip"
find app/src/main/java "$BUILD/gen" -name '*.java' > "$BUILD/sources.txt"
javac --release 8 -encoding UTF-8 -classpath "$ANDROID_JAR" -d "$BUILD/classes" @"$BUILD/sources.txt"
jar cf "$BUILD/classes.jar" -C "$BUILD/classes" .
"$BT/d8" --min-api 26 --lib "$ANDROID_JAR" --output "$BUILD/dex" "$BUILD/classes.jar"
cp "$BUILD/resources.apk" "$BUILD/unsigned.apk"
(cd "$BUILD/dex" && zip -q -0 "$BUILD/unsigned.apk" classes*.dex)
"$BT/zipalign" -f -p 4 "$BUILD/unsigned.apk" "$BUILD/aligned.apk"
# Test APK: the private key is generated on the runner and never published.
keytool -genkeypair -keystore "$BUILD/debug.keystore" -storepass android \
  -keypass android -alias androiddebugkey -keyalg RSA -keysize 2048 \
  -validity 10000 -dname 'CN=Android Debug,O=Android,C=US' -noprompt
"$BT/apksigner" sign --ks "$BUILD/debug.keystore" --ks-key-alias androiddebugkey \
  --ks-pass pass:android --key-pass pass:android --out "%100-Metin.apk" "$BUILD/aligned.apk"
