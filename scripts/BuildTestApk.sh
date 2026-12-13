#!/usr/bin/env bash
set -euo pipefail
p=$(cd "$(dirname "$0")/.." && pwd)
sdk=${ANDROID_HOME:?Use ANDROID_HOME for your Android SDK}
bt=${QUICKBAR_BUILD_TOOLS:-"$sdk/build-tools/35.0.0"}
jar=${QUICKBAR_ANDROID_JAR:-"$sdk/platforms/android-35/android.jar"}
dest=${1:-"$p/out"}
mkdir -p "$dest"; dest=$(cd "$dest" && pwd)
scratch=$(mktemp -d)
trap 'rm -rf "$scratch"' EXIT
cd "$p/app/src/main"
mkdir -p "$scratch/gen" "$scratch/classes"
"$bt/aapt2" compile --dir res -o "$scratch/res.zip"
"$bt/aapt2" link -I "$jar" --manifest AndroidManifest.xml --min-sdk-version 26 --target-sdk-version 35 --version-code 13 --version-name 0.13-test --java "$scratch/gen" -o "$scratch/res.apk" "$scratch/res.zip"
find java "$scratch/gen" -name '*.java' -print > "$scratch/source.txt"
if [[ -n "${QUICKBAR_ECJ:-}" ]]; then
    compiler=(java -jar "$QUICKBAR_ECJ" -17)
    cp "$jar" "$scratch/android-compile.jar"
    zip -qd "$scratch/android-compile.jar" 'java/*' 'javax/*' 'org/w3c/dom/*' 'org/xml/sax/*'
    compileJar="$scratch/android-compile.jar"
else
    compiler=(javac --release 17)
    compileJar="$jar"
fi
"${compiler[@]}" -cp "$compileJar" -d "$scratch/classes" @"$scratch/source.txt"
"${compiler[@]}" -cp "$compileJar:$scratch/classes" -d "$scratch" "$p/scripts/HomeSmoke.java"
java -cp "$jar:$scratch/classes:$scratch" app.quickbar.mobile.HomeSmoke

(cd "$scratch/classes"; zip -qr "$scratch/classes.jar" .)
"$bt/d8" --min-api 26 --lib "$jar" --output "$scratch" "$scratch/classes.jar"
(cd "$scratch"; zip -q res.apk classes.dex)
"$bt/zipalign" -f -p 4 "$scratch/res.apk" "$scratch/aligned.apk"
signing=${QUICKBAR_TEST_KEYSTORE:-"$dest/quickbar-local-test.jks"}
if [[ ! -f "$signing" ]]; then
    keytool -genkeypair -keystore "$signing" -storepass android -keypass android -alias quickbar-test -keyalg RSA -keysize 2048 -validity 365 -dname "CN=Quick Bar Local Test" >/dev/null 2>&1
fi
"$bt/apksigner" sign --ks "$signing" --ks-key-alias quickbar-test --ks-pass pass:android --key-pass pass:android --out "$dest/Quick-Bar-Android-0.13-test.apk" "$scratch/aligned.apk"
"$bt/apksigner" verify --verbose "$dest/Quick-Bar-Android-0.13-test.apk"
"$bt/aapt2" dump badging "$dest/Quick-Bar-Android-0.13-test.apk" | head -15 || true
