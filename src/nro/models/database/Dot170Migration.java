package nro.models.database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import nro.models.utils.Logger;

import static nro.models.database.Dot77Migration.exists;
import static nro.models.database.Dot77Migration.update;

/**
 * Đợt 170: mô tả vật phẩm y hệt data gốc (tools/DataNRO_ItemTemplates.json). Cột mô tả nới lên 255 ký tự: cột cũ 77 làm cụt chữ.
 */
public class Dot170Migration {

    /** "id|mô tả" */
    static final String[] DESC = {
        "213|Tiềm năng và sức mạnh của bạn sẽ nhận được gấp đôi trong 1 khoảng thời gian, kể từ lúc mua",
        "214|Cú đấm của bạn sẽ mạnh hơn. Tăng 150% sức đánh hiện có khi bạn đánh Quái trong 1 khoảng thời gian, kể từ lúc mua",
        "215|Tăng sức chịu đòn cho bạn. Khi bị quái đánh, máu sẽ mất ít hơn, chỉ còn 50% bình thường. Có tác dụng trong 1 khoảng thời gian kể từ lúc mua",
        "216|Bạn sẽ oai vệ hơn. Quái Thủ Lĩnh sẽ sợ bạn và đánh bạn yếu đi, y như con quái thường. Có tác dụng trong 1 khoảng thời gian kể từ lúc mua",
        "217|Bạn sẽ không bao giờ bị quái đánh chết. Thay vào đó chỉ còn 1 máu. Tuy nhiên bạn phải bơm máu mới có thể đánh lại. Có tác dụng trong 1 khoảng thời gian kể từ lúc mua.",
        "218|Thể lực của bạn sẽ không bao giờ giảm khi bùa này có tác dụng. Có tác dụng trong 1 khoảng thời gian, kể từ lúc mua",
        "219|Vật phẩm bạn đánh văng ra nếu là của bạn, nó sẽ tự bay vào người. Bạn sẽ không phải nhặt bằng tay. Có tác dụng trong 1 khoảng thời gian, kể từ lúc mua",
        "342|Hỗ trợ chiến đấu cho cá nhân và bang hội trong 30 phút trong phạm vi quỹ đạo của Vệ Tinh",
        "343|Hỗ trợ chiến đấu cho cá nhân và bang hội trong 30 phút trong phạm vi quỹ đạo của Vệ Tinh",
        "344|Hỗ trợ chiến đấu cho cá nhân và bang hội trong 30 phút trong phạm vi quỹ đạo của Vệ Tinh",
        "345|Hỗ trợ chiến đấu cho cá nhân và bang hội trong 30 phút trong phạm vi quỹ đạo của Vệ Tinh",
        "374|Mỗi giờ 10 hạt đậu thần cấp 10 cho toàn bang",
        "375|Mỗi giờ 1 viên ngọc rồng 5 sao cho toàn bang",
        "377|Mỗi giờ 2 vật phẩm hỗ trợ cấp 1 cho toàn bang",
        "385|Khi bạn cần sự riêng tư +10 phút (tối đa 30 phút) hạ địch không để lại tên trong danh sách kẻ thù và không cho phép người khác dịch chuyển tức thời đến",
        "386|Vật phẩm sự kiện, biến mất khi sự kiện kết thúc",
        "387|Vật phẩm sự kiện, biến mất khi sự kiện kết thúc",
        "388|Vật phẩm sự kiện, biến mất khi sự kiện kết thúc",
        "389|Vật phẩm sự kiện, biến mất khi sự kiện kết thúc",
        "390|Vật phẩm sự kiện, biến mất khi sự kiện kết thúc",
        "391|Vật phẩm sự kiện, biến mất khi sự kiện kết thúc",
        "392|Vật phẩm sự kiện, biến mất khi sự kiện kết thúc",
        "393|Vật phẩm sự kiện, biến mất khi sự kiện kết thúc",
        "394|Vật phẩm sự kiện, biến mất khi sự kiện kết thúc",
        "395|Vật phẩm sự kiện, hết hạn vào ngày 28/2 (tự động xóa)",
        "397|Vật phẩm sự kiện, hết hạn vào ngày 28/2 (tự động xóa)",
        "398|Vật phẩm sự kiện, hết hạn vào ngày 28/2 (tự động xóa)",
        "400|Khi có vật phẩm này trong hành trang, chat: 'ten con la abc' để đặt tên 'abc' cho đệ tử",
        "461|Cải trang thành Sói hẹc quyn, tăng tốc độ chạy, thưởng sức mạnh và tiềm năng khi đánh quái",
        "462|Đổi 99 củ cà rốt lấy cải trang hot tại quầy bánh trung thu",
        "465|Vật phẩm sự kiện, tác dụng trong 60 phút",
        "466|Vật phẩm sự kiện, tác dụng trong 90 phút",
        "472|Vật phẩm sự kiện, tác dụng trong 120 phút",
        "473|Vật phẩm sự kiện, tác dụng trong 150 phút",
        "521|Tự động luyện tập, ăn đậu, thu hoạch đậu, và sử dụng các kĩ năng hiển thị trên ô phím tắt theo thứ tự từ kĩ năng có cooldown cao nhất đến thấp nhất",
        "522|Đệ tử bạn sẽ tự đánh quái không cần sư phụ, giảm 50% sát thương từ quái, tăng 100% sức mạnh khi đánh quái",
        "529|Khi mặc vào sẽ đánh yếu hơn bình thường 10%, khi cởi ra sẽ tăng sức đánh 10%",
        "530|Khi mặc vào sẽ đánh yếu hơn bình thường 20%, khi cởi ra sẽ tăng sức đánh 20%",
        "531|Khi mặc vào sẽ đánh yếu hơn bình thường 30%, khi cởi ra sẽ tăng sức đánh 30%",
        "533|Vật phẩm sự kiện, biến mất khi sự kiện kết thúc",
        "534|Khi mặc vào sẽ đánh yếu hơn bình thường 10%, khi cởi ra sẽ tăng sức đánh 10%",
        "535|Khi mặc vào sẽ đánh yếu hơn bình thường 20%, khi cởi ra sẽ tăng sức đánh 20%",
        "536|Khi mặc vào sẽ đánh yếu hơn bình thường 30%, khi cởi ra sẽ tăng sức đánh 30%",
        "537|Vật phẩm sự kiện",
        "538|Vật phẩm sự kiện",
        "539|Vật phẩm sự kiện",
        "540|Vật phẩm sự kiện",
        "543|Vật phẩm sự kiện",
        "553|Vật phẩm sự kiện năm mới, biến mất vào ngày 18/2",
        "554|Vật phẩm sự kiện năm mới, biến mất vào ngày 18/2",
        "579|Vật phẩm sự kiện, biến mất vào ngày 5/10",
        "585|Vật phẩm sự kiện, biến mất vào ngày 20/11",
        "589|Vật phẩm sự kiện, biến mất vào ngày 22/11",
        "598|Vật phẩm sự kiện, biến mất vào ngày 11/2",
        "599|Vật phẩm sự kiện, biến mất vào ngày 11/2",
        "600|Vật phẩm sự kiện, biến mất vào ngày 11/2",
        "663|Thu thập đủ 99 đến gặp Bill tại hành tinh Kaio, hoặc ăn để tăng sức đánh cho sư phụ và đệ tử 10% trong vòng tối đa 10 phút.",
        "664|Thu thập đủ 99 đến gặp Bill tại hành tinh Kaio, hoặc ăn để tăng sức đánh cho sư phụ và đệ tử 10% trong vòng tối đa 10 phút.",
        "665|Thu thập đủ 99 đến gặp Bill tại hành tinh Kaio, hoặc ăn để tăng sức đánh cho sư phụ và đệ tử 10% trong vòng tối đa 10 phút.",
        "666|Thu thập đủ 99 đến gặp Bill tại hành tinh Kaio, hoặc ăn để tăng sức đánh cho sư phụ và đệ tử 10% trong vòng tối đa 10 phút.",
        "667|Thu thập đủ 99 đến gặp Bill tại hành tinh Kaio, hoặc ăn để tăng sức đánh cho sư phụ và đệ tử 10% trong vòng tối đa 10 phút.",
        "671|Tiềm năng và sức mạnh của bạn sẽ nhận được gấp ba trong 1 khoảng thời gian, kể từ lúc mua",
        "672|Tiềm năng và sức mạnh của bạn sẽ nhận được gấp bốn trong 1 khoảng thời gian, kể từ lúc mua",
        "673|",
        "674|Loại đá quý hiếm nhất trong thế giới Ngọc Rồng. Dùng để đục lỗ để gắn Sao Pha Lê cho mọi loại trang bị kể cả cải trang. Dùng để mua những cải trang cực hiếm. Có thể nhặt được khi đánh quái, với tỉ lệ rất thấp. Hãy gặp Thần Hủy Diệt để sử dụng loại đá này.",
        "738|Cải trang thành Dr Lychee",
        "752|Vật phẩm sự kiện, tác dụng trong 60 phút",
        "753|Vật phẩm sự kiện, tác dụng trong 60 phút",
        "829|Lợn lòi có sở thích mài răng nanh dưới đất, vô tình tạo ra những rãnh đất để người Namec trồng trọt",
        "830|Bản tính của Qủy đất khá nhút nhát, chúng thường núp vào cây khi gặp người lạ",
        "832|Lợn lòi có sở thích mài răng nanh dưới đất, vô tình tạo ra những rãnh đất để người Namec trồng trọt",
        "833|Bản tính của Qủy đất khá nhút nhát, chúng thường núp vào cây khi gặp người lạ",
        "834|Thằn lằn bay dùng cái mỏ dài và cứng để tấn công kẻ thù, đôi khi chúng vẫn dùng để gõ hạt óc chó ăn",
        "835|Dùng tốc độ cực nhanh để tiếp cận và hạ gục mục tiêu, Phi long cũng có sở thích hơi lạ là khi bay luôn mở to miệng để đón gió",
        "836|Sở trường tấn công chớp choáng kẻ thù, nhưng đâu ai ngờ Quỷ bay lại có bệnh sợ độ cao",
        "837|Người ta nuôi quân lính dùng trong 1 giờ, Lính độc nhãn thì không dùng được 5 phút",
        "838|Người ta nuôi quân lính dùng trong 1 giờ, Lính độc nhãn thì không dùng được 5 phút",
        "839|Được lính độc nhãn thuần hóa và cho giữ nhà như cún con, sở thích của chúng là được chơi trò nhặt bóng",
        "840|Thân hình hơi béo so với tiêu chuẩn chung, luôn đeo chiếc khăn quàng đỏ, thường hay mơ mộng làm thơ",
        "841|Ninja với nhiều tài năng để trở thành sát thủ, nhưng kỹ thuật ẩn thân lại không có, nên không thể trở thành sát thủ",
        "859|Đầu não của Red Ribbon. Bị chột một mắt. Lúc nhỏ bị mọi người chê là 'Thằng lùn'",
        "881|Tặng cho Whis hoặc ăn vào để tăng 5% sát thương khi chí mạng trong vòng 10 phút",
        "897|Vật phẩm sự kiện. Dùng để bay phục hồi HP, KI",
        "899|Vật phẩm sự kiện. Ăn vào +5% chí mạng trong vòng 20 phút.",
        "900|Vật phẩm sự kiện. Ăn vào +10% HP trong vòng 20 phút.",
        "902|Vật phẩm sự kiện. Ăn vào +10% giáp trong vòng 20 phút.",
        "903|Vật phẩm sự kiện. Ăn vào +10% sức đánh trong vòng 20 phút.",
        "920|Vật phẩm sự kiện. Dùng để bay phục hồi HP, KI",
        "956|Đội trưởng Vàng là một con hổ hình người chắc nịch có cơ thể được bao phủ bởi bộ lông màu vàng, Goku đã đấm hắn ra khỏi máy bay của mình khi đang ở giữa không trung.",
        "957|Khi Hp dưới 15% và ở gần Cải Trang Võ Sĩ khác +20% né đòn +20% sức đánh trong 5 giây",
        "958|Khi Hp dưới 15% và ở gần Cải Trang Võ Sĩ khác +20% né đòn +20% sức đánh trong 5 giây",
        "959|Khi Hp dưới 15% và ở gần Cải Trang Võ Sĩ khác +20% né đòn +20% sức đánh trong 5 giây",
        "995|Vật phẩm sự kiện",
        "998|Vật phẩm sự kiện",
        "999|Vật phẩm sự kiện",
        "1088|Tăng 60% giáp trong 20 giây, mỗi 120 giây, 30% khi ở các võ đài và Ngọc Rồng Sao Đen",
        "1089|Tăng 50% giáp trong 20 giây, mỗi 120 giây, 25% khi ở các võ đài và Ngọc Rồng Sao Đen",
        "1091|Trạng thái điên loạn: Sức đánh +15%, hồi 3% HP, KI cho bản thân và người ở gần trong 10 giây, mỗi 120 giây",
        "1092|Vật phẩm sự kiện. Dùng để bay phục hồi HP, KI",
        "1100|Vật phẩm sự kiện, cắn gây sát thương 5% Hp mọi người xung quanh mỗi 5 giây",
        "1115|Dùng để tìm kiếm Ngọc rồng sự kiện",
        "1154|Khi bạn cần sự riêng tư +10 phút (tối đa 40 phút) hạ địch không để lại tên trong danh sách kẻ thù và không cho phép người khác dịch chuyển tức thời đến",
        "1204|Rồng thần của Namếc do trưởng lão hành tinh này tạo ra. Khác với Rồng thiêng của Trái Đất, Rồng thần Namếc có thân hình màu xanh to lớn, đồ sộ và đáng sợ hơn. Có thể thực hiện 3 điều ước.",
        "1206|Vật phẩm sự kiện, đẹp hơn khi dùng phiên bản 2.2.8 trở lên",
        "1213|Vật phẩm sự kiện, đẹp hơn khi dùng phiên bản 2.2.8 trở lên",
        "1229|Gặp Whis tại hành tinh Bill",
        "1230|Vật phẩm sự kiện, đẹp hơn khi dùng phiên bản 2.2.8 trở lên",
        "1234|Giảm 5% sức đánh của người xung quanh, tối đa ảnh hưởng 10 người 1 lúc. Nếu đang mặc cải trang hè Pic, Poc, King Kong hè sẽ không bị ảnh hưởng lên người",
        "1235|Giảm 5% sức đánh của người xung quanh, tối đa ảnh hưởng 10 người 1 lúc. Nếu đang mặc cải trang hè Pic, Poc, King Kong hè sẽ không bị ảnh hưởng lên người",
        "1236|Giảm 5% sức đánh của người xung quanh, tối đa ảnh hưởng 10 người 1 lúc. Nếu đang mặc cải trang hè Pic, Poc, King Kong hè sẽ không bị ảnh hưởng lên người",
        "1464|Vật phẩm sự kiện, biến mất khi sự kiện kết thúc",
        "1517|Trong vòng tối đa 10 phút có cơ hội gây sát thương chuẩn: 10% lên người, 1% lên boss",
        "1518|Trong vòng tối đa 10 phút có cơ hội gây sát thương chuẩn: 15% lên người, 3% lên boss",
        "1522|Tiềm năng và sức mạnh của đệ tử bạn sẽ nhận được gấp đôi trong 1 khoảng thời gian, kể từ lúc mua",
        "1523|Tự động luyện tập, ăn đậu, thu hoạch đậu, và sử dụng các kĩ năng hiển thị trên ô phím tắt theo thứ tự từ kĩ năng có cooldown cao nhất đến thấp nhất",
        "1524|Tự động luyện tập, ăn đậu, thu hoạch đậu, và sử dụng các kĩ năng hiển thị trên ô phím tắt theo thứ tự từ kĩ năng có cooldown cao nhất đến thấp nhất",
        "1532|Trong vòng 15 phút, tiềm năng và sức mạnh nhận được gấp đôi trong hang kho báu",
        "1533|Tìm thấy trong hang kho báu, thưởng thêm tiềm năng và sức mạnh tùy cấp độ hang",
        "1552|Trong vòng tối đa 10 phút có cơ hội gây sát thương chuẩn: 25% lên người, 5% lên boss",
        "1568|Tạo khí lạnh gây ảnh hưởng xung quanh. Đóng băng mọi người xung quanh mỗi 30 giây",
        "1672|Trong vòng tối đa 10 phút có cơ hội gây sát thương chuẩn: 15% lên người, 3% lên boss",
        "1673|Danh hiệu",
        "1710|Vật phẩm sự kiện",
        "1716|Khi mặc vào sẽ đánh yếu hơn bình thường 40%, khi cởi ra sẽ tăng sức đánh 40%",
        "1765|Danh hiệu",
        "1771|Oozaru là một sinh vật khổng lồ, đó chính là hình dáng của người Xayda khi họ nhìn thấy trăng tròn và biến đổi.",
        "1885|Cách nhận: Đua Top nhận",
        "1896|Đi cùng Pet Rồng Nhí tăng 5% Né, 5% chí mạng. Sưu tập đủ 4 thú cưỡi rồng tăng 2% Sức Đánh,KI,HP.",
        "1897|Đi cùng Pet Rồng Nhí tăng 5% Né, 5% chí mạng. Sưu tập đủ 4 thú cưỡi rồng tăng 2% Sức Đánh,KI,HP.",
        "1898|Đi cùng Pet Rồng Nhí tăng 5% Né, 5% chí mạng. Sưu tập đủ 4 thú cưỡi rồng tăng 2% Sức Đánh,KI,HP.",
        "1899|Đi cùng Pet Rồng Nhí tăng 5% Né, 5% chí mạng. Sưu tập đủ 4 thú cưỡi rồng tăng 2% Sức Đánh,KI,HP.",
        "1904|Cách nhận: Thắng ngọc rồng 1 sao đen tại khu 1 vào ngày chủ nhật.",
        "1930|Vật phẩm sự kiện (chỉ dành cho đệ tử 2)",
        "1978|Vật phẩm sự kiện",
        "1981|Vật phẩm sự kiện",
        "2000|Gặp bà Hạt Mít để sử dụng",
        "2001|Gặp bà Hạt Mít để sử dụng",
        "2002|Gặp bà Hạt Mít để sử dụng",
        "2003|Gặp bà Hạt Mít để sử dụng",
        "2004|Gặp bà Hạt Mít để sử dụng",
        "2006|Khi mặc vào sẽ đánh yếu hơn bình thường 40%, khi cởi ra sẽ tăng sức đánh 50%",
        "2021|Vật phẩm sự kiện",
        "2022|Đủ 4 món Mèo thần tài, ván sao băng, bóng ngôi sao, Cờ ngôi sao may mắn +10% vàng rơi",
        "2023|Đủ 4 món Mèo thần tài, ván sao băng, bóng ngôi sao, Cờ ngôi sao may mắn +10% vàng rơi",
        "2024|Đủ 4 món Mèo thần tài, ván sao băng, bóng ngôi sao, Cờ ngôi sao may mắn +10% vàng rơi",
        "2025|Đủ 4 món Mèo thần tài, ván sao băng, bóng ngôi sao, Cờ ngôi sao may mắn +10% vàng rơi",
        "2032|Gặp NPC Santa để bán.",
        "2034|Vật phẩm sự kiện",
        "2064|Sát Thương Cuối 1%-3%",
        "2065|Sức Đánh 3%-10%",
        "2066|HP 5%-20%",
        "2067|KI 5%-20%",
        "2068|Chí Mạng 1%-5%",
        "2069|Giảm Sát Thương 3%-10%",
        "2070|Biến tấn công thành HP, KI 5%-10%",
        "2071|Chứa 1 viên ngọc rồng xanh tùy chọn",
        "2076|Vật phẩm sự kiện",
        "2081|Vật phẩm sự kiện",
        "2084|Nở ra pet Xên Bọ Hung chỉ số tối đa",
    };

    public static void run(Connection con) {
        try {
            if (exists(con, "select 1 from server_migration where name = 'mo_ta_day_du_170'")) {
                return;
            }
            update(con, "alter table item_template modify description varchar(255)");
            int n = 0;
            try (PreparedStatement ps = con.prepareStatement("update item_template set description = ? where id = ?")) {
                for (String s : DESC) {
                    int i = s.indexOf('|');
                    ps.setString(1, s.substring(i + 1));
                    ps.setInt(2, Integer.parseInt(s.substring(0, i)));
                    n += ps.executeUpdate();
                }
            }
            update(con, "insert into server_migration (name) values ('mo_ta_day_du_170')");
            Logger.success("Đợt 170: " + n + " mô tả vật phẩm theo data gốc\n");
        } catch (Exception e) {
            Logger.error("Đợt 170: " + e.getMessage() + "\n");
        }
    }
}
