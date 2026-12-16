#!/bin/bash
# Builds the Black Todo debug APK without Gradle/AGP:
# aapt2 -> javac R + kotlinc -> d8 -> package -> sign -> verify.
set -euo pipefail
cd "$(dirname "$0")/.."
ROOT="$PWD"
TOOLS="$ROOT/tools"
BUILD="$ROOT/build"
DIST="$ROOT/dist"
APP="$ROOT/app/src/main"

rm -rf "$BUILD/gen" "$BUILD/classes"
mkdir -p "$BUILD/gen" "$BUILD/classes" "$DIST"

echo "== 1/6 aapt2 compile + link"
"$TOOLS/aapt2" compile --dir "$APP/res" -o "$BUILD/res.zip"
"$TOOLS/aapt2" link \
    -o "$BUILD/unsigned.apk" \
    -I "$TOOLS/android-34.jar" \
    --manifest "$APP/AndroidManifest.xml" \
    --java "$BUILD/gen" \
    --min-sdk-version 26 \
    --target-sdk-version 34 \
    --version-code 5 \
    --version-name 3.1.0 \
    --auto-add-overlay \
    "$BUILD/res.zip"

echo "== 2/6 compile R.java"
javac --release 17 -cp "$TOOLS/android-34.jar" -d "$BUILD/classes" \
    "$BUILD/gen/com/blacktodo/R.java"

echo "== 3/6 compile Kotlin"
"$TOOLS/kotlinc/bin/kotlinc" "$APP/java" \
    -cp "$TOOLS/android-34.jar:$BUILD/classes" \
    -jvm-target 17 -d "$BUILD/classes"

echo "== 4/6 dex"
jar cf "$BUILD/app.jar" -C "$BUILD/classes" .
java -cp "$TOOLS/r8.jar" com.android.tools.r8.D8 \
    --release --min-api 26 --lib "$TOOLS/android-34.jar" \
    --output "$BUILD" \
    "$BUILD/app.jar" "$TOOLS/kotlin-stdlib.jar"

echo "== 5/6 package"
python3 scripts/package_apk.py "$BUILD/unsigned.apk" "$BUILD/classes.dex" "$BUILD/app-aligned.apk"

echo "== 6/6 sign + verify"
if [ ! -f "$BUILD/debug.keystore" ]; then
    keytool -genkeypair -keystore "$BUILD/debug.keystore" \
        -storepass android -keypass android -alias androiddebugkey \
        -keyalg RSA -keysize 2048 -validity 10000 \
        -dname "CN=Android Debug,O=Android,C=US"
fi
rm -rf "$BUILD/signer"
mkdir -p "$BUILD/signer"
javac -cp "$TOOLS/apksig.jar" -d "$BUILD/signer" scripts/Signer.java
java -cp "$TOOLS/apksig.jar:$BUILD/signer" Signer sign \
    "$BUILD/debug.keystore" "$BUILD/app-aligned.apk" "$DIST/BlackTodo-3.1.0-debug.apk"
java -cp "$TOOLS/apksig.jar:$BUILD/signer" Signer verify "$DIST/BlackTodo-3.1.0-debug.apk"

echo "APK ready: $DIST/BlackTodo-3.1.0-debug.apk"
