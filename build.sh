#!/bin/bash
# Build GPS Camion senza Gradle.
# Prerequisiti (vedi BUILDING.md):
#   JAVA_HOME, ANDROID_SDK con build-tools e platforms/android-34,
#   cartella car-libs/ con AndroidX Car App Library 1.7.0 e dipendenze,
#   KEYSTORE, KEYSTORE_PASS, KEY_ALIAS, KEY_PASS per la firma.
# Nessuna chiave o password è contenuta in questo script.
set -e
ROOT="$(cd "$(dirname "$0")" && pwd)"
BT="${ANDROID_SDK:?Imposta ANDROID_SDK}/build-tools/${BUILD_TOOLS:-35.0.0}"
AJ="$ANDROID_SDK/platforms/android-34/android.jar"
OUT="${OUT:-$ROOT/GPS-Camion-v0.4.apk}"
: "${KEYSTORE:?Imposta KEYSTORE con il percorso del tuo keystore}"
: "${KEYSTORE_PASS:?Imposta KEYSTORE_PASS}"
: "${KEY_ALIAS:?Imposta KEY_ALIAS}"
: "${KEY_PASS:?Imposta KEY_PASS}"
rm -rf "$ROOT/build"; mkdir -p "$ROOT/build/classes" "$ROOT/build/gen" "$ROOT/build/aars"
for aar in "$ROOT"/car-libs/*.aar; do
  name=$(basename "$aar" .aar); mkdir -p "$ROOT/build/aars/$name"
  (cd "$ROOT/build/aars/$name" && jar xf "$aar")
done
"$BT/aapt2" compile --dir "$ROOT/res" -o "$ROOT/build/res-app.zip"
RES_ZIPS="$ROOT/build/res-app.zip"; EXTRA_PACKAGES=""
for dir in "$ROOT"/build/aars/*; do
  name=$(basename "$dir")
  if [ -d "$dir/res" ]; then
    "$BT/aapt2" compile --dir "$dir/res" -o "$ROOT/build/res-$name.zip"
    RES_ZIPS="$RES_ZIPS $ROOT/build/res-$name.zip"
  fi
  pkg=$(sed -n 's/.*package="\([^"]*\)".*/\1/p' "$dir/AndroidManifest.xml" | head -1)
  if [ -n "$pkg" ]; then EXTRA_PACKAGES="${EXTRA_PACKAGES:+$EXTRA_PACKAGES:}$pkg"; fi
done
"$BT/aapt2" link -o "$ROOT/build/unsigned.apk" -I "$AJ" --manifest "$ROOT/AndroidManifest.xml" \
  $RES_ZIPS -A "$ROOT/assets" --java "$ROOT/build/gen" --extra-packages "$EXTRA_PACKAGES" \
  --min-sdk-version 24 --target-sdk-version 34 --version-code 4 --version-name 0.4
CP="$AJ"; DEX_INPUTS=""
for dir in "$ROOT"/build/aars/*; do
  if [ -f "$dir/classes.jar" ]; then CP="$CP:$dir/classes.jar"; DEX_INPUTS="$DEX_INPUTS $dir/classes.jar"; fi
done
for jar in "$ROOT"/car-libs/*.jar; do
  base=$(basename "$jar")
  case "$base" in
    annotation-*.jar|annotations-*.jar|checker-qual-*.jar|error_prone_annotations-*.jar|j2objc-annotations-*.jar|jspecify-*.jar|jsr305-*.jar|kotlin-stdlib-common-*.jar|listenablefuture-*.jar)
      CP="$CP:$jar" ;;
    *) CP="$CP:$jar"; DEX_INPUTS="$DEX_INPUTS $jar" ;;
  esac
done
find "$ROOT/src" "$ROOT/build/gen" -name '*.java' > "$ROOT/build/sources.txt"
javac -encoding UTF-8 -source 8 -target 8 -cp "$CP" -d "$ROOT/build/classes" @"$ROOT/build/sources.txt"
"$BT/d8" --lib "$AJ" --min-api 24 --output "$ROOT/build" $(find "$ROOT/build/classes" -name '*.class') $DEX_INPUTS
(cd "$ROOT/build" && zip -q unsigned.apk classes*.dex)
"$BT/zipalign" -f 4 "$ROOT/build/unsigned.apk" "$ROOT/build/aligned.apk"
"$BT/apksigner" sign --ks "$KEYSTORE" --ks-pass "pass:$KEYSTORE_PASS" \
  --ks-key-alias "$KEY_ALIAS" --key-pass "pass:$KEY_PASS" \
  --out "$OUT" "$ROOT/build/aligned.apk"
"$BT/apksigner" verify "$OUT" && echo APK_OK
ls -lh "$OUT"
