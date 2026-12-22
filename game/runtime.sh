# LiteRT CPU interpreter. Cache verified Android archives between builds.
mkdir -p build/ai
for a in litert litert-api; do
 f=build/ai/$a.aar
 if [ ! -f "$f" ]; then
 curl -fsSL --retry 3 "https://dl.google.com/dl/android/maven2/com/google/ai/edge/litert/$a/1.4.0/$a-1.4.0.aar" -o "$f.tmp"
 mv "$f.tmp" "$f"
 fi
done
sha256sum -c <<'HASH'
6308d3789d7905d36f7aa98111295dde3e57f094f16b76794d5c41f1e1919865  build/ai/litert-api.aar
54b567572cb2d1295571c785198f87597809cbf22d6cb8acfeac23869041887d  build/ai/litert.aar
0fac2226112d0371903ca86e3853cec24ef603a0b2f96f589b180f0ebdd135ab  assets/pose.tflite
HASH
for a in litert litert-api; do unzip -p build/ai/$a.aar classes.jar > build/ai/$a.jar; done
for abi in arm64-v8a armeabi-v7a x86 x86_64; do
 mkdir -p "build/lib/$abi"
 unzip -p build/ai/litert.aar "jni/$abi/libtensorflowlite_jni.so" > "build/lib/$abi/libtensorflowlite_jni.so"
done
