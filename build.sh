#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"

: "${ANDROID_SDK_ROOT:?Set ANDROID_SDK_ROOT to the Android SDK directory}"
sdk="$ANDROID_SDK_ROOT"
tools="$sdk/build-tools/35.0.0"
android="$sdk/platforms/android-35/android.jar"
xposed="${XPOSED_API_JAR:-$PWD/.toolchain/xposed-api-82.jar}"
out="$PWD/app/build"
work="$(mktemp -d)"
trap 'rm -rf "$work"' EXIT

if [[ ! -f "$xposed" ]]; then
    mkdir -p "$(dirname "$xposed")"
    curl -fLsS https://api.xposed.info/de/robv/android/xposed/api/82/api-82.jar -o "$work/xposed.jar"
    mv "$work/xposed.jar" "$xposed"
fi

mkdir -p "$work/classes" "$work/dex" "$out/outputs/apk/debug"
mapfile -d '' sources < <(find app/src/main/java -name '*.java' -print0)
javac --release 8 -encoding UTF-8 -classpath "$android:$xposed" -d "$work/classes" "${sources[@]}"
jar --create --file "$work/classes.jar" -C "$work/classes" .
"$tools/d8" --min-api 28 --lib "$android" --classpath "$xposed" \
    --output "$work/dex" "$work/classes.jar"
"$tools/aapt2" link -I "$android" --manifest app/src/main/AndroidManifest.xml \
    -A app/src/main/assets -o "$work/resources.apk"
zip -qj "$work/resources.apk" "$work/dex/classes.dex"
"$tools/zipalign" -f 4 "$work/resources.apk" "$work/aligned.apk"

keystore="${VOICEBRIDGE_KEYSTORE:-$out/debug.keystore}"
if [[ ! -f "$keystore" ]]; then
    if [[ -n "${VOICEBRIDGE_KEYSTORE:-}" ]]; then
        printf '%s\n' 'VOICEBRIDGE_KEYSTORE does not exist' >&2
        exit 1
    fi
    keytool -genkeypair -keystore "$keystore" -storepass android -keypass android \
        -alias androiddebugkey -keyalg RSA -keysize 2048 -validity 10000 \
        -dname 'CN=Android Debug'
fi
apk="$out/outputs/apk/debug/voicebridge-debug.apk"
"$tools/apksigner" sign --ks "$keystore" --ks-key-alias androiddebugkey \
    --ks-pass pass:android --key-pass pass:android --out "$apk" "$work/aligned.apk"
"$tools/apksigner" verify --verbose "$apk"
printf '%s\n' "$apk"
