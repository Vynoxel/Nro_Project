package nro.models.database;

import java.sql.Connection;
import nro.models.utils.Logger;

import static nro.models.database.Dot77Migration.exists;
import static nro.models.database.Dot77Migration.update;

/**
 * Đợt 150: hộp Noel theo banner. Chuông Vàng Noel (1961), Hộp diêm thống nhất (1758, cần 1 Que diêm để mở), Ngôi sao tinh tú (2140 mới,
 * icon 17844, bán ở Chi Chi 20 triệu vàng, hạn 30 ngày). Bảo hiểm: món có pity ra chắc chắn sau N lần chưa ra và luôn vĩnh viễn
 * (Event2026Service.PITY_PERM_BOXES). Hộp diêm lại rơi từ quái map 105 - 110 như trước.
 * Giáp tập luyện cấp 6: tháo ra +50%, không yêu cầu sức mạnh, 1 phút luyện tính 3 phút, tối đa 32000 phút (EffectSkin).
 */
public class Dot150Migration {

    static final int NGOI_SAO = 2140;

    /** {hộp, vật phẩm, trọng số, bảo hiểm} ; hạn: HSD = có hạn 3 / 7 / 15 ngày, 1% vĩnh viễn; NO = vật phẩm không hạn */
    static final int HSD = 1, NO = 0;
    static final int[][] BOX = {
        // Hộp diêm thống nhất
        {1758, 1456, 30, 0, HSD}, {1758, 1705, 30, 0, HSD}, {1758, 1457, 30, 0, HSD}, {1758, 1437, 30, 0, HSD}, {1758, 1732, 30, 0, HSD},
        {1758, 1454, 30, 0, HSD}, {1758, 2129, 30, 0, HSD}, {1758, 922, 10, 0, HSD}, {1758, 923, 10, 0, HSD}, {1758, 924, 10, 0, HSD},
        {1758, 937, 30, 0, HSD}, {1758, 1951, 30, 200, HSD}, {1758, 1760, 30, 0, HSD}, {1758, 1949, 30, 0, HSD},
        // Ngôi sao tinh tú
        {NGOI_SAO, 1567, 20, 200, HSD}, {NGOI_SAO, 1571, 20, 200, HSD}, {NGOI_SAO, 860, 30, 0, HSD}, {NGOI_SAO, 1453, 30, 0, NO},
        {NGOI_SAO, 2115, 30, 0, HSD}, {NGOI_SAO, 2027, 30, 0, HSD}, {NGOI_SAO, 1957, 30, 0, HSD}, {NGOI_SAO, 1820, 30, 0, NO},
        {NGOI_SAO, 1875, 30, 0, HSD}, {NGOI_SAO, 2129, 30, 0, HSD},
        // Chuông Vàng Noel
        {1961, 2116, 10, 200, HSD}, {1961, 1454, 15, 0, HSD}, {1961, 1457, 15, 0, HSD}, {1961, 2045, 20, 0, NO}, {1961, 2082, 2, 1000, HSD},
        {1961, 1958, 30, 0, NO}, {1961, 2097, 10, 200, HSD}, {1961, 2096, 10, 200, HSD},};

    public static void run(Connection con) {
        try {
            if (exists(con, "select 1 from server_migration where name = 'hop_noel_banner'")) {
                return;
            }
            update(con, "update item_template set description = 'Mặc giảm 20% sức đánh, cởi ra tăng 50%. Luyện x3 thời gian, tối đa 32000 phút', "
                    + "power_require = 0 where id = 2128");
            update(con, "insert into item_template (id, TYPE, gender, NAME, description, level, icon_id, part, is_up_to_up, power_require, gold, gem, head, body, leg) "
                    + "select " + NGOI_SAO + ", 27, 3, 'Ngôi sao tinh tú', 'Mở 200 hộp được 1 món vĩnh viễn (Frieren, Trượng Frieren)', 0, 17844, -1, 1, 0, 0, 0, -1, -1, -1 "
                    + "from dual where not exists (select 1 from item_template where id = " + NGOI_SAO + ")");
            update(con, "update item_template set description = 'Dùng 1 que diêm để mở. Mở 200 hộp được Đeo lưng Bông Tuyết vĩnh viễn' where id = 1758");
            update(con, "update item_template set description = 'Bảo hiểm vĩnh viễn: Malfoy, Bóng hoa hồng xanh / đỏ 200 hộp, Beerus 1000' where id = 1961");
            update(con, "delete from item_box_reward where box_id in (1758, 1961, " + NGOI_SAO + ")");
            StringBuilder v = new StringBuilder();
            for (int[] b : BOX) {
                v.append(v.length() == 0 ? "" : ", ").append("(" + b[0] + ", " + b[1] + ", 1, 1, " + b[2] + ", '" + (b[4] == HSD ? "3,7,15" : "") + "', "
                        + (b[4] == HSD ? 1 : 0) + ", " + b[3] + ", 0)");
            }
            update(con, "insert into item_box_reward (box_id, item_id, qty_min, qty_max, weight, hsd_days, perm_rate, pity, perm_pity) values " + v);
            // Chi Chi: thêm Ngôi sao tinh tú sau Que diêm như ảnh
            update(con, "delete from season_event_exchange where event_id = 4 and npc = '81'");
            for (int[] r : new int[][]{{1463, 10_000_000, 0, 0}, {1759, 0, 20, 30}, {NGOI_SAO, 20_000_000, 0, 30}, {1755, 20_000_000, 0, 30}, {1756, 0, 50, 30},
                {649, 10_000_000, 0, 0}, {386, 1_000_000, 0, 0}, {387, 0, 99, 0}, {388, 0, 149, 0}}) {
                Dot149Migration.ex(con, "Cửa hàng", "81", r[0], r[1], r[2], 0, r[3], 0);
            }
            update(con, "insert into season_event_drop (event_id, item_id, rate, qty_min, qty_max, source, daily_max, item_to, need_item, mobs, maps) "
                    + "select 4, 1758, 200, 1, 1, 'mob', 999, 0, 0, '', '105,106,107,108,109,110' from dual "
                    + "where not exists (select 1 from season_event_drop where event_id = 4 and item_id = 1758)");
            update(con, "insert into server_migration (name) values ('hop_noel_banner')");
            Logger.success("Đợt 150: hộp Noel (Chuông vàng, Hộp diêm, Ngôi sao tinh tú), Giáp tập luyện cấp 6 theo banner\n");
        } catch (Exception e) {
            Logger.error("Đợt 150: " + e.getMessage() + "\n");
        }
    }
}
