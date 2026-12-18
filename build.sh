#!/bin/bash
set -e
cd "$(dirname "$0")"
SDK="$HOME/workspace/tools/android-sdk"; BT="$SDK/build-tools/34.0.0"; JAR="$SDK/platforms/android-34/android.jar"
export PATH="$HOME/workspace/tools/jdk17/bin:$PATH"
KS="$HOME/workspace/your_files/dual_space/dualspace.keystore"
OUT="$HOME/workspace/your_files/dual_space/DualSpace.apk"
if [ ! -f "$KS" ]; then keytool -genkeypair -keystore "$KS" -alias dualspace -keyalg RSA -keysize 2048 -validity 10000 -storepass dualspace123 -keypass dualspace123 -dname "CN=Sifat, O=DualSpace, C=BD"; fi
rm -rf build; mkdir -p build/classes build/dex build/gen
"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -o build/unsigned.apk -I "$JAR" --manifest AndroidManifest.xml -A assets --java build/gen build/res.zip
find src build/gen -name "*.java" > build/sources.txt
javac -encoding UTF-8 -cp "$JAR" -d build/classes @build/sources.txt
"$BT/d8" --lib "$JAR" --output build/dex $(find build/classes -name "*.class")
cp build/unsigned.apk build/withdex.apk; (cd build/dex && zip -q ../withdex.apk classes.dex)
"$BT/zipalign" -f -p 4 build/withdex.apk build/aligned.apk
"$BT/apksigner" sign --ks "$KS" --ks-key-alias dualspace --ks-pass pass:dualspace123 --key-pass pass:dualspace123 --out "$OUT" build/aligned.apk
"$BT/apksigner" verify "$OUT" && echo "SIGNED OK $OUT"
