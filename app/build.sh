#!/bin/bash
# Builds only the main app, app/out/main.apk, inside Docker; the SDK stays in the image. The arrow
# packages for the Watch R and the Gear Fit still need build.ps1 on Windows.
set -euo pipefail
image=band-navi-build

if [ "${1:-}" != inside ]; then
    root=$(cd "$(dirname "$0")" && pwd)
    docker build -t "$image" "$root/docker"
    # As the caller, so that the files in app/ are not root's. No network is needed any more.
    exec docker run --rm --network none -u "$(id -u):$(id -g)" -v "$root:/app" "$image" bash /app/build.sh inside
fi

out=/app/out work=/tmp/work
mkdir -p $out $work/{classes,dex,res/drawable-xxhdpi}
cd $work

# Version and manifest parts have one home, build.ps1; the main app's come first there.
from_ps1() {
    local value
    value=$(tr -d '\r' < /app/build.ps1 | grep -m1 -oP "$1")
    [ -n "$value" ] || { echo "build.ps1: not found: $1" >&2; exit 1; }
    printf '%s' "$value"
}
version=$(from_ps1 '^\$version = \K\d+')
perm=$(from_ps1 "^\s*\\\$perm = '\K<permission [^']+")
body=$(from_ps1 "^\s*\\\$body = '\K<meta-data [^']+")

find /app/src -name '*.java' > sources
javac -encoding UTF-8 --release 8 -Xlint:-options -cp "$ANDROID_JAR:$CUP_JAR:$XMS_JAR" -d classes @sources
find classes -name '*.class' > compiled
d8 --min-api 28 --lib "$ANDROID_JAR" --output dex "$CUP_JAR" "$XMS_JAR" @compiled

# Keep this key: updates must use the same one.
ks=/app/debug.keystore
[ -f $ks ] || keytool -genkeypair -keystore $ks -storepass android -keypass android -alias debug \
    -keyalg RSA -keysize 2048 -validity 10000 -dname CN=Debug

java /app/docker/Icon.java res/drawable-xxhdpi/icon.png
cat > AndroidManifest.xml <<XML
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android" package="app.maimonav" android:versionCode="$version" android:versionName="0.$version">
<uses-sdk android:minSdkVersion="28" android:targetSdkVersion="28"/>
$perm
<application android:label="Band_Navi" android:icon="@drawable/icon" android:allowBackup="false">$body</application>
</manifest>
XML
aapt2 compile --dir res -o res.zip
aapt2 link -I "$ANDROID_JAR" --manifest AndroidManifest.xml -o raw.apk res.zip
jar uf raw.apk -C dex classes.dex
jar uf raw.apk -C /app/assets-main assets
zipalign -f 4 raw.apk aligned.apk
apksigner sign --ks $ks --ks-pass pass:android --out $out/main.apk aligned.apk
apksigner verify $out/main.apk
echo "built app/out/main.apk 0.$version, $(stat -c %s $out/main.apk) bytes"
