#!/bin/bash
# Gộp server vào game: 1 APK, mở là chơi (server chạy ngầm trong app, tự bật / tự lưu khi tắt).
#   bash merge.sh <client.apk> <rt.zip> <khoá.p12> <mật khẩu> [file ra]
# client.apk: DragonBoy bản kết nối 127.0.0.1. Cần apktool, Android SDK (d8, zipalign, apksigner).
set -e
cd "$(dirname "$0")"
CL="$1"; RT="$2"; KEY="$3"; PASS="$4"; OUT="${5:-out/NRO_Offline_Game.apk}"
[ -f "$CL" ] && [ -f "$RT" ] && [ -f "$KEY" ] && [ -n "$PASS" ] || { echo "Dùng: bash merge.sh <client.apk> <rt.zip> <khoá.p12> <mật khẩu> [file ra]"; exit 1; }
SDK="${ANDROID_HOME:-$ANDROID_SDK_ROOT}"
BT=""; [ -n "$SDK" ] && BT="$(ls -d "$SDK"/build-tools/* 2>/dev/null | sort -V | tail -1)"
tool() { if [ -n "$BT" ] && [ -x "$BT/$1" ]; then echo "$BT/$1"; else command -v "$1" || { echo "Thiếu $1" >&2; exit 1; }; fi; }
JAR="${ANDROID_JAR:-$SDK/platforms/android-34/android.jar}"
[ -f "$JAR" ] || JAR="$(ls "$SDK"/platforms/android-*/android.jar 2>/dev/null | sort -V | tail -1)"
D8=$(tool d8); ZIPALIGN=$(tool zipalign); APKSIGNER=$(tool apksigner)
W=out/merge; rm -rf "$W"; mkdir -p "$W/cls" "$W/dex" "$(dirname "$OUT")"
AAPT2=$(tool aapt2)
# Tài nguyên của client đã bị làm rối tên (apktool / aapt không dựng lại được): giữ nguyên resources.arsc, chỉ dựng lại manifest
# bằng aapt2 với client.apk làm thư viện (-I) để tham chiếu @drawable / @string ra đúng mã gốc.
apktool d -s -f -o "$W/c" "$CL" >/dev/null
python3 - "$W/c/AndroidManifest.xml" "$W/man.xml" <<'PY'
import sys
s = open(sys.argv[1], encoding="utf-8").read()
# màn game thôi làm màn mở app; màn Boot (bật server ngầm rồi vào game) thành màn mở app
s = s.replace('<intent-filter>\n                <action android:name="android.intent.action.MAIN"/>\n                <category android:name="android.intent.category.LAUNCHER"/>\n            </intent-filter>', '', 1)
assert 'category.LAUNCHER' not in s, "không bỏ được LAUNCHER của màn game"
boot = ('<activity android:exported="true" android:name="vn.nro.offline.Boot" android:screenOrientation="sensorLandscape" '
        'android:theme="@android:style/Theme.Material.NoActionBar.Fullscreen" android:label="@string/Hung_Hero">'
        '<intent-filter><action android:name="android.intent.action.MAIN"/><category android:name="android.intent.category.LAUNCHER"/></intent-filter></activity>'
        '<service android:exported="false" android:name="vn.nro.offline.ServerService" android:foregroundServiceType="dataSync"/>')
s = s.replace('</application>', boot + '</application>', 1)
s = s.replace('android:extractNativeLibs="false"', 'android:extractNativeLibs="true" android:largeHeap="true"', 1)
s = s.replace(' android:compileSdkVersion="23" android:compileSdkVersionCodename="6.0-2438415"', '').replace(' platformBuildVersionCode="23" platformBuildVersionName="6.0-2438415"', '')
s = s.replace('package="com.hunghero.boysss"', 'package="com.hunghero.boysss" android:versionCode="291" android:versionName="2.4.9"', 1)
# API 28: Android chỉ cho app nhắm API <= 28 chạy java / mariadbd nằm trong thư mục dữ liệu của app
s = s.replace('<uses-permission android:name="android.permission.INTERNET"/>', '<uses-sdk android:minSdkVersion="24" android:targetSdkVersion="28"/>\n    <uses-permission android:name="android.permission.INTERNET"/>', 1)
open(sys.argv[2], "w", encoding="utf-8").write(s)
PY
"$AAPT2" link -I "$JAR" -I "$CL" --manifest "$W/man.xml" -o "$W/man.apk"
javac --release 8 -Xlint:-options -encoding UTF-8 -cp "$JAR" -d "$W/cls" $(find src -name '*.java')
"$D8" --release --min-api 24 --lib "$JAR" --output "$W/dex" $(find "$W/cls" -name '*.class')
python3 - "$CL" "$W/man.apk" "$W/dex/classes.dex" "$RT" "$W/unsigned.apk" <<'PY'
import sys, zipfile
src, man, dex, rt, out = sys.argv[1:]
mz = zipfile.ZipFile(man).read("AndroidManifest.xml")
zi, zo = zipfile.ZipFile(src), zipfile.ZipFile(out, "w")
for e in zi.infolist():
    n = e.filename
    if n == "AndroidManifest.xml" or (n.startswith("META-INF/") and n.split(".")[-1] in ("SF", "RSA", "DSA", "EC", "MF")):
        continue
    zo.writestr(e, zi.read(n), compress_type=e.compress_type)  # giữ kiểu nén (resources.arsc phải để nguyên)
zo.writestr("AndroidManifest.xml", mz, compress_type=zipfile.ZIP_DEFLATED)
zo.writestr("classes2.dex", open(dex, "rb").read(), compress_type=zipfile.ZIP_DEFLATED)  # dex thứ 2: Android 5+ tự nạp
zo.write(rt, "assets/rt.zip", compress_type=zipfile.ZIP_STORED)
zo.close()
PY
"$ZIPALIGN" -f -p 4 "$W/unsigned.apk" "$W/aligned.apk"
"$APKSIGNER" sign --v4-signing-enabled false --ks "$KEY" --ks-pass "pass:$PASS" --out "$OUT" "$W/aligned.apk"
rm -rf "$W"
echo "Xong: $OUT"
