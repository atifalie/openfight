#!/usr/bin/env bash
set -euo pipefail

project="$(cd "$(dirname "$0")" && pwd)"
output="${1:-$project/build/Pulse-Arena.apk}"
sdk="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-$HOME/Android/Sdk}}"
jdk="${JAVA_HOME:?Set JAVA_HOME to a JDK (17 or newer)}"
tools="$sdk/build-tools/36.0.0"
platform="$sdk/platforms/android-36/android.jar"
build="$project/build"
keystore="$build/debug.keystore"

mkdir -p "$build/classes" "$build/dex" "$(dirname "$output")"
export JAVA_HOME="$jdk"
export PATH="$jdk/bin:$PATH"
"$tools/aapt2" link -I "$platform" --manifest "$project/AndroidManifest.xml" -o "$build/raw.apk"
"$jdk/bin/javac" --release 11 -cp "$platform" -d "$build/classes" "$project"/src/com/pulsearena/prototype/*.java
"$jdk/bin/jar" --create --file "$build/classes.jar" -C "$build/classes" .
"$tools/d8" --min-api 23 --lib "$platform" --output "$build/dex" "$build/classes.jar"
"$jdk/bin/jar" --update --file "$build/raw.apk" -C "$build/dex" classes.dex
"$tools/zipalign" -f 4 "$build/raw.apk" "$build/aligned.apk"

if [[ ! -f "$keystore" ]]; then
    "$jdk/bin/keytool" -genkeypair -keystore "$keystore" -storepass android -keypass android \
        -alias androiddebugkey -dname 'CN=Android Debug' -keyalg RSA -keysize 2048 -validity 10000
fi
"$tools/apksigner" sign --v4-signing-enabled false --ks "$keystore" --ks-pass pass:android \
    --out "$output" "$build/aligned.apk"
"$tools/apksigner" verify "$output"
