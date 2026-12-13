#!/data/data/com.termux/files/usr/bin/bash
# Cài / cập nhật server NRO trên Termux (lệnh một dòng trong HUONG_DAN_TERMUX.md).
# Tải server từ GitHub về ~/nro_server, cài Java 21 + MariaDB, tạo database, tạo lệnh `nro` (menu) rồi bật server.
set -e
DIR="$HOME/nro_server"

echo ">> Cài gói cần thiết (vài phút) ..."
yes | pkg update || true
pkg install -y curl git openjdk-21 mariadb
[ -d "$HOME/storage" ] || termux-setup-storage || true   # cho phép lưu bản sao lưu vào Download

# repo riêng tư: tải qua Cloudflare Worker (giữ token GitHub), máy gửi khoá chung. Bộ tải chỉ lấy file server cần chạy
# (bỏ mã nguồn / công cụ / file Windows), máy đã có thì chỉ tải file đổi và giữ Config.properties.
K='GBWqj7ptB_fj8MPWnnPf3Yg61_ssu6AP'
W=https://nro-web.dov77471.workers.dev/update
[ "$(uname -m)" = aarch64 ] || { echo "Máy $(uname -m) chưa có bộ tải (chỉ có cho Android 64-bit arm)."; exit 1; }
mkdir -p "$DIR"
echo ">> Tải server (lần đầu khoảng 900 MB) ..."
curl -sfL -H "x-update-key: $K" -o "$DIR/.nro_dl" "$W/main/tools/NroRepoDownloader-android-arm64"
chmod +x "$DIR/.nro_dl"
"$DIR/.nro_dl" -out "$DIR" -nopause < /dev/null
chmod +x "$DIR/nro_termux.sh"
bash "$DIR/nro_termux.sh" setup
bash "$DIR/nro_termux.sh" start
echo
echo ">> Xong. Gõ:  nro   để mở menu (bật / tắt / cập nhật / sao lưu ...)"
