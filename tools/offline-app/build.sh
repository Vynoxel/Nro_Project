#!/bin/bash
# Đóng gói NRO Offline (chơi một mình, server chạy ngay trong điện thoại).
#   bash build.sh <khoá.p12> <mật khẩu> <rt.zip> [thư mục ra]
# rt.zip: Java 21 + MariaDB bản Android (arm64 cho điện thoại, x86_64 cho trình giả lập), tạo bằng tools/offline-app/pack_rt.py.
set -e
cd "$(dirname "$0")"
KEY="$1"; PASS="$2"; RT="$3"; OUT="${4:-out}"
[ -f "$KEY" ] && [ -n "$PASS" ] && [ -f "$RT" ] || { echo "Dùng: bash build.sh <khoá.p12> <mật khẩu> <rt.zip> [thư mục ra]"; exit 1; }
SDK="${ANDROID_HOME:-$ANDROID_SDK_ROOT}"
BT=""; [ -n "$SDK" ] && BT="$(ls -d "$SDK"/build-tools/* 2>/dev/null | sort -V | tail -1)"
tool() { if [ -n "$BT" ] && [ -x "$BT/$1" ]; then echo "$BT/$1"; else command -v "$1" || { echo "Thiếu $1" >&2; exit 1; }; fi; }
JAR="${ANDROID_JAR:-$SDK/platforms/android-34/android.jar}"
[ -f "$JAR" ] || JAR="$(ls "$SDK"/platforms/android-*/android.jar 2>/dev/null | sort -V | tail -1)"
AAPT2=$(tool aapt2); D8=$(tool d8); ZIPALIGN=$(tool zipalign); APKSIGNER=$(tool apksigner)
B="$OUT/build"; rm -rf "$B"; mkdir -p "$B/cls" "$B/dex" "$B/assets"
cp "$RT" "$B/assets/rt.zip"
"$AAPT2" compile --dir res -o "$B/res.zip"
"$AAPT2" link -I "$JAR" --manifest AndroidManifest.xml -o "$B/base.apk" "$B/res.zip" -A "$B/assets" -0 zip --min-sdk-version 24 --target-sdk-version 28
javac --release 8 -Xlint:-options -encoding UTF-8 -cp "$JAR" -d "$B/cls" $(find src -name '*.java')
"$D8" --release --min-api 24 --lib "$JAR" --output "$B/dex" $(find "$B/cls" -name '*.class')
cp "$B/base.apk" "$B/unsigned.apk"
(cd "$B/dex" && zip -q -j ../unsigned.apk classes.dex)
"$ZIPALIGN" -f -p 4 "$B/unsigned.apk" "$B/aligned.apk"
"$APKSIGNER" sign --v4-signing-enabled false --ks "$KEY" --ks-pass "pass:$PASS" --out "$OUT/NRO_Offline.apk" "$B/aligned.apk"
rm -rf "$B"
echo "Xong: $OUT/NRO_Offline.apk"
