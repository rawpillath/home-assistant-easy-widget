#!/usr/bin/env bash
set -euo pipefail
p=$(cd "$(dirname "$0")/.." && pwd)
sdk=${ANDROID_HOME:?Use ANDROID_HOME for your Android SDK}
bt=${QUICKBAR_BUILD_TOOLS:-"$sdk/build-tools/36.0.0"}
jar=${QUICKBAR_ANDROID_JAR:-"$sdk/platforms/android-36/android.jar"}
bundletool=${QUICKBAR_BUNDLETOOL_JAR:?Point to a verified official bundletool JAR}
dest=${1:-"$p/out"}
mkdir -p "$dest"; dest=$(cd "$dest" && pwd)
scratch=$(mktemp -d)
trap 'rm -rf "$scratch"' EXIT
cd "$p/app/src/main"
mkdir -p "$scratch/gen" "$scratch/classes" "$scratch/module/manifest" "$scratch/module/dex"
"$bt/aapt2" compile --dir res -o "$scratch/res.zip"
"$bt/aapt2" link --proto-format -I "$jar" --manifest AndroidManifest.xml --min-sdk-version 26 --target-sdk-version 36 --version-code 11 --version-name 0.11.0 --java "$scratch/gen" -o "$scratch/res.apk" "$scratch/res.zip"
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
"$bt/d8" --min-api 26 --lib "$jar" --output "$scratch/module/dex" "$scratch/classes.jar"
unzip -qo "$scratch/res.apk" -d "$scratch/module"
mv "$scratch/module/AndroidManifest.xml" "$scratch/module/manifest/"
(cd "$scratch/module"; zip -qr "$scratch/base.zip" manifest dex res resources.pb)
candidate="$dest/Quick-Bar-Android-0.11.0-unsigned.aab"
java -jar "$bundletool" build-bundle --modules="$scratch/base.zip" --output="$candidate" --overwrite
java -jar "$bundletool" validate --bundle="$candidate"
java -jar "$bundletool" dump manifest --bundle="$candidate" --module=base
