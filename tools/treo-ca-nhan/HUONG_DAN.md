# Treo up đệ tử (dùng riêng cho tài khoản của mình)

Cần Python 3.8 trở lên, không cần cài thêm gì. Giữ nguyên cả thư mục: `treo.py`, `maps.json` và `web/` (giao diện, sửa `web/index.html` rồi tải lại trang là thấy).

- **Termux:** `pkg install python`, rồi `termux-wake-lock`, rồi `python treo.py`
- **Máy tính / VPS:** `python3 treo.py`

Mở http://127.0.0.1:8123, nhập máy chủ, cổng, tài khoản, mật khẩu, chọn chỗ treo rồi bấm Bắt đầu.
Đóng trang web vẫn treo tiếp; tắt `treo.py` thì dừng.

Chạy trên VPS Linux mà muốn xem từ máy khác: `ssh -L 8123:127.0.0.1:8123 user@ip-vps` rồi mở địa chỉ trên. Không mở cổng 8123 ra mạng.

## Điều khiển từ xa qua Cloudflare
Trang https://nro-treo.dov77471.workers.dev chỉ mở được bằng link riêng, in ra khi chạy `treo.py` (cần file `cloudflare.json` cạnh `treo.py`).
Máy chạy `treo.py` tự nối lên Cloudflare, không cần mở cổng hay SSH. Việc treo vẫn nằm ở máy đó: tắt máy là dừng treo.

- Ai có link riêng hoặc `cloudflare.json` đều điều khiển được: không gửi cho ai. Lộ thì đổi khoá bằng `KHOA_MOI=1 bash cloudflare/treo/deploy.sh`, rồi chép `cloudflare.json` mới sang máy treo.
- Bấm Bắt đầu từ xa thì mật khẩu đi qua Worker của mình tới máy treo, không được lưu lại trên Cloudflare.
- Chỉ nối 1 máy treo. Xoá `cloudflare.json` thì chỉ còn mở được tại máy.
- Sửa giao diện xong thì đưa lên: `CF_API_TOKEN=... CF_ACCOUNT_ID=... bash cloudflare/treo/deploy.sh`.

## Nó làm gì
- Đứng ở chỗ treo, bảo đệ tử tấn công. HP / KI / thể lực đệ (hoặc HP sư phụ) dưới 20% thì ăn đậu.
- Hết đậu thì về nhà thu hoạch cây đậu thần, đợi cây ra ít nhất nửa cây rồi quay lại đúng map, khu, vị trí cũ. Không bấm mục tốn ngọc.
- Map đi bộ được từ nhà thì đi bộ. Map xa cần Capsule (193 / 194) trong hành trang.
  Tới map xa trước, thoát game, rồi chọn "Chỗ nhân vật đang đứng".
  Map Tương lai và phó bản thường không có dòng "Về chỗ cũ" trong capsule nên không quay lại được.
- Sư phụ bị hạ: về nhà, lấy đậu, quay lại.

## Khi nào tự dừng
- Game hiện captcha: vào game nhập captcha, xong bấm Bắt đầu lại.
- Sai mật khẩu, nhân vật chưa có đệ tử, cây đậu đang nâng cấp.
- Rớt mạng: 60 giây sau vào lại; vừa vào lại chưa được 3 phút đã rớt thì dừng hẳn.
  Muốn tự chơi thì bấm Dừng trước, không thì hai bên đá nhau ra.

Mật khẩu chỉ nằm trong bộ nhớ, tắt `treo.py` là mất, phải nhập lại.
