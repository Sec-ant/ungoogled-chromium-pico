#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")"
root=$PWD
sdk=${ANDROID_HOME:?Set ANDROID_HOME to an SDK with platform 36 and build-tools 36.0.0}
tools=$sdk/build-tools/36.0.0
android=$sdk/platforms/android-36/android.jar
work=$(mktemp -d)
trap 'rm -rf "$work"' EXIT
out=$root/../out
mkdir -p "$out" "$work/app" "$work/builder"
cd "$work"

fetch() {
    local url=$1 file=$2 hash=$3
    if [[ -n "${PICO_INPUTS:-}" ]]; then
        ln -s "$PICO_INPUTS/$file" "$file"
    else
        curl --fail --location --silent --show-error "$url" -o "$file"
    fi
    printf '%s  %s\n' "$hash" "$file" | shasum -a 256 -c -
}

fetch https://github.com/ungoogled-software/ungoogled-chromium-android/releases/download/158.0.8127.88-1/ChromePublic_arm64.aab \
    ChromePublic_arm64.aab 48a8401be47156daf48120758a861a26c93fe8223b0a5378a5d3b26e03c03a0d
fetch https://github.com/google/bundletool/releases/download/1.18.3/bundletool-all-1.18.3.jar \
    bundletool.jar a099cfa1543f55593bc2ed16a70a7c67fe54b1747bb7301f37fdfd6d91028e29

"$tools/aapt2" link --proto-format -I "$android" --manifest "$root/AndroidManifest.xml" -o overlay.apk
unzip -p overlay.apk AndroidManifest.xml > overlay.xml
javac --release 17 -encoding UTF-8 -cp "$android" -d app \
    "$root/XrFeatureStatus.java" "$root/OpenInPico.java" "$root/PicoDefaults.java" \
    "$root/MacShortcut.java" "$root/ShortcutWindow.java"
javac --release 17 -cp "app:$android" -d tests "$root/tests/MacShortcutTest.java"
java -cp "tests:app:$android" org.ungoogled.chromium.picoxr.MacShortcutTest
jar cf pico.jar -C app .
"$tools/d8" --release --min-api 29 --lib "$android" --output . pico.jar

classpath="$tools/lib/d8.jar:bundletool.jar"
javac --release 17 -cp "$classpath" -d builder "$root/PicoBundle.java"
java -Xmx3g -cp "builder:$classpath" PicoBundle ChromePublic_arm64.aab "$work"
java -jar bundletool.jar validate --bundle=Pico.aab >validation.log

keydir="${XDG_DATA_HOME:-$HOME/.local/share}/ungoogled-chromium-pico"
(
    umask 077
    mkdir -p "$keydir"
    if [[ ! -e "$keydir/pico.p12" ]]; then
        openssl rand -hex 32 > "$keydir/pass"
        keytool -genkeypair -storetype PKCS12 -alias pico -keystore "$keydir/pico.p12" \
            -storepass:file "$keydir/pass" -keyalg RSA -keysize 3072 -validity 10000 \
            -dname "CN=Ungoogled Chromium for PICO"
    fi
)
java -Xmx3g -jar bundletool.jar build-apks --mode=universal --bundle=Pico.aab --output=Pico.apks \
    --modules=base,chrome,dev_ui,on_demand,stack_unwinder,xr \
    --ks="$keydir/pico.p12" --ks-key-alias=pico --ks-pass=file:"$keydir/pass"
unzip -p Pico.apks universal.apk > Pico.apk
"$tools/apksigner" verify Pico.apk
"$tools/zipalign" -c -P 16 4 Pico.apk
"$tools/aapt2" dump badging Pico.apk > badging.txt
grep -F "package: name='org.ungoogled.chromium.picoxr'" badging.txt
grep -F "native-code: 'arm64-v8a'" badging.txt

# Verify that the installed engine is the upstream ARM64 binary.
for lib in libchrome.so libandroidx.xr.runtime.openxr.so; do
    module=base
    if [[ "$lib" != libchrome.so ]]; then module=xr; fi
    original=$(unzip -p ChromePublic_arm64.aab "$module/lib/arm64-v8a/$lib" | shasum -a 256)
    packaged=$(unzip -p Pico.apk "lib/arm64-v8a/$lib" | shasum -a 256)
    [[ "$original" == "$packaged" ]] || { echo "Mismatched library: $lib" >&2; exit 1; }
done
mv Pico.apk "$out/Ungoogled-Chromium-PICO-arm64.apk"
