#!/bin/bash
set -eu
export JAVA_HOME=${JAVA_HOME:-$HOME/tools/jdk21}
export PATH="$JAVA_HOME/bin:$PATH"
sdk=${ANDROID_HOME:-$HOME/Android/Sdk}
b=$sdk/build-tools/36.0.0
jar=$sdk/platforms/android-36/android.jar
mkdir -p build/classes
source runtime.sh
"$b/aapt2" compile --dir res -o build/res.zip
"$b/aapt2" link -A assets -0 ogg -I "$jar" --manifest AndroidManifest.xml -o build/base.apk build/res.zip
javac -cp "build/ai/*" -source 8 -target 8 -bootclasspath "$jar:$b/core-lambda-stubs.jar" -d build/classes Arena.java Tag.java Battle.java WeaponView.java Performance.java Room.java Pose.java Detector.java Squad.java TeamLook.java Practice.java LanRoute.java
"$b/d8" --lib "$jar" --min-api 26 --output build build/classes/pk/pulsetag/ar/*.class build/ai/*.jar
cd build
zip -q base.apk classes.dex lib/*/*.so
"$b/zipalign" -f 4 base.apk aligned.apk
[ -f test.jks ] || keytool -genkeypair -keystore test.jks -storepass android -alias test -keyalg RSA -validity 3650 -dname CN=PulseTest
"$b/apksigner" sign --ks test.jks --ks-pass pass:android --out OpenFight.apk aligned.apk
"$b/apksigner" verify --verbose OpenFight.apk
