# NRO Offline (chơi một mình trên điện thoại)

App chạy server NRO ngay trong điện thoại: không cần Termux, VPS hay máy tính.
Bên trong app có Java 21 và MariaDB bản Android (lấy từ gói Termux). App giải nén chúng vào thư mục riêng của app, rồi chạy `20.jar` như trên máy chủ thật.

## Dùng
1. Cài `NRO_Offline.apk` và game DragonBoy bản kết nối `127.0.0.1` (gói `com.hunghero.boysss`).
2. Mở NRO Offline, bấm **CHƠI**. Lần đầu app làm các bước sau, mất vài phút và cần mạng:
   - giải nén runtime;
   - tải dữ liệu game qua Cloudflare Worker (khoảng 900 MB);
   - tạo database từ `sql/team2026.sql`.
3. Server sẵn sàng thì app tự mở game. Lần đầu game xin tải dữ liệu từ server trong máy; sau đó bấm **Đổi tài khoản**, đăng nhập tài khoản `1` (hoặc `11`, `111`), mật khẩu `1`. Server chạy nền, có thông báo, kể cả khi đang ở trong game.
4. Chơi xong bấm **Tắt server** trong app hoặc trên thông báo. Server lưu người chơi đang online rồi mới tắt.

Từ lần thứ hai chơi không cần mạng. Mở app lúc có mạng thì app tự lấy các file server đã đổi (so danh sách file lưu lúc cài với bản mới nhất), không tải lại cả gói và không mất nhân vật. Dữ liệu (database, người chơi) nằm trong app; gỡ app là mất hết.

Panel quản trị vẫn chạy trong máy ở `127.0.0.1:8088`. App NRO Panel trên cùng điện thoại nhập địa chỉ `127.0.0.1:8088` là quản lý được. Mật khẩu tạm in trong nhật ký server.

## Bản gộp: một APK, mở là chơi
`merge.sh` gộp server vào thẳng game DragonBoy (bản kết nối `127.0.0.1`), không còn app riêng:
- Mở game sẽ hiện màn **NGỌC RỒNG OFFLINE**. Server được bật ngầm; lần đầu màn này hiện tiến độ chuẩn bị. Server sẵn sàng thì tự vào màn game.
- Vuốt tắt game: server lưu người chơi rồi tắt theo. Khi đang chơi có một thông báo "Ngọc Rồng Offline" (Android bắt buộc với việc chạy nền), trên đó có nút **Lưu và thoát**.

```
bash merge.sh DragonBoy249_127.0.0.1.apk rt-arm64.zip <khoá.p12> <mật khẩu> NRO_Offline_Game.apk
```
Tài nguyên của client đã bị làm rối tên nên không dựng lại được. Script giữ nguyên `resources.arsc`, chỉ dựng lại `AndroidManifest.xml` bằng aapt2 (lấy client.apk làm thư viện để tham chiếu đúng mã tài nguyên). Sau đó thêm `classes2.dex` (Boot, ServerService, Server) và `assets/rt.zip`, rồi ký lại.
APK ký bằng khoá khác bản DragonBoy gốc, nên máy đã cài bản gốc phải gỡ trước.

## Cấu hình
- MariaDB chạy ở cổng `3307` (khác 3306, để không đụng Termux), dùng socket ảo `@nro_offline_db`.
- RAM server tự chọn theo máy: 384 MB (máy dưới 3 GB), 640 MB (dưới 6 GB), 1 GB.
- Khoá ngoại trong `team2026.sql` được bỏ khi nạp, vì MariaDB 13 của Termux lỗi với bảng có 2 khoá ngoại; game không dựa vào khoá ngoại.

## Build
```
python3 fetch_rt.py aarch64 /tmp/rt-a openjdk-21 mariadb
python3 pack_rt.py /tmp/rt-a/data/data/com.termux/files/usr rt-arm64.zip
bash build.sh <khoá.p12> <mật khẩu> rt-arm64.zip
```
`targetSdk` là 28 (như Termux): Android chỉ cho app nhắm API 28 trở xuống chạy chương trình nằm trong thư mục dữ liệu của app.

## Giấy phép
OpenJDK (GPLv2 + Classpath Exception) và MariaDB (GPLv2) được đóng gói nguyên bản từ kho Termux (packages.termux.dev).
Mã nguồn có tại github.com/termux/termux-packages. Phát hành APK ra ngoài thì kèm theo thông tin này.
