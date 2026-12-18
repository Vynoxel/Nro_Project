package nro.models.database;

import java.sql.Connection;
import nro.models.utils.Logger;

import static nro.models.database.Dot77Migration.exists;
import static nro.models.database.Dot77Migration.update;

/**
 * Đợt 149: dựng lại sự kiện Giáng sinh (mã 4, 18/12 - 1/1) chỉ gồm 2 cửa hàng theo ảnh server khác:
 * Chi Chi "Shop sự kiện" (vàng / ngọc) và Quy Lão "Đổi thưởng" (điểm sự kiện NRO). Không boss, không rơi đồ, không đua top.
 * Thêm Phong hỏa luân (Đệ 2) 2139 (hình như Phong hỏa luân 1676; chỉ đệ tử 2 mặc: InventoryService.DE2_ONLY).
 * Chưa có trong server nên bỏ: Ngôi sao tinh tú, Cây thông vàng.
 */
public class Dot149Migration {

    /** Chi Chi: {vật phẩm, vàng, ngọc, hạn ngày (0 = vĩnh viễn)} */
    static final int[][] CHI_CHI = {
        {1463, 10_000_000, 0, 0}, // Móc treo Noel
        {1759, 0, 20, 30}, // Que diêm
        {1755, 20_000_000, 0, 30}, // Hộp quà Cađíc (vàng)
        {1756, 0, 50, 30}, // Hộp quà Cađíc (ngọc)
        {649, 10_000_000, 0, 0}, // Tất, vớ giáng sinh
        {386, 1_000_000, 0, 0}, // Nón Noel Xám
        {387, 0, 99, 0}, // Nón Noel Đỏ
        {388, 0, 149, 0}, // Nón Noel Xanh
    };
    /** Quy Lão: {vật phẩm, điểm, hạn ngày (0 = vĩnh viễn), % ra vĩnh viễn} */
    static final int[][] QUY_LAO = {
        {1757, 79, 30, 0}, {1840, 79, 30, 0}, {2040, 8250, 0, 0}, {1961, 99, 30, 0}, {1632, 119, 0, 0}, {1821, 119, 30, 0},
        {1693, 199, 0, 0}, {1901, 239, 30, 0}, {1698, 399, 0, 0}, {1682, 399, 0, 0}, {1713, 399, 0, 0}, {1709, 400, 0, 0},
        {1711, 600, 0, 0}, {1435, 599, 0, 0}, {1731, 799, 0, 0}, {1768, 799, 0, 0}, {1786, 799, 0, 0}, {1630, 799, 0, 0},
        {1629, 799, 0, 0}, {1777, 799, 0, 0}, {1950, 799, 0, 0}, {1981, 1999, 0, 0}, {2139, 2499, 30, 10},
    };

    public static void run(Connection con) {
        try {
            if (exists(con, "select 1 from server_migration where name = 'giang_sinh_2_shop'")) {
                return;
            }
            update(con, "insert into item_template (id, TYPE, gender, NAME, description, level, icon_id, part, is_up_to_up, power_require, gold, gem, head, body, leg) "
                    + "select 2139, TYPE, 3, 'Phong hỏa luân (Đệ 2)', 'Vật phẩm sự kiện', 0, icon_id, part, 0, 0, 0, 0, -1, -1, -1 from item_template "
                    + "where id = 1676 and not exists (select 1 from item_template where id = 2139)");
            update(con, "delete from item_template_option where template_id = 2139");
            update(con, "insert into item_template_option (template_id, option_id, param, param_max, chance, group_id) values "
                    + "(2139, 50, 5, 5, 100, 0), (2139, 77, 5, 5, 100, 0), (2139, 103, 5, 5, 100, 0), (2139, 258, 0, 0, 100, 0)");
            update(con, "insert into season_event (id, name, lunar, month, day, days_before, days_after, enabled, bosses, description, phu) "
                    + "select 4, 'Giáng sinh', 0, 12, 25, 7, 7, 1, '', 'Cửa hàng Chi Chi và đổi điểm Quy Lão', 0 from dual where not exists (select 1 from season_event where id = 4)");
            update(con, "delete from season_event_exchange where event_id = 4");
            for (int[] r : CHI_CHI) {
                ex(con, "Cửa hàng", "81", r[0], r[1], r[2], 0, r[3], 0);
            }
            for (int[] r : QUY_LAO) {
                ex(con, "Đổi điểm", "13", r[0], 0, 0, r[1], r[2], r[3]);
            }
            update(con, "insert into server_migration (name) values ('giang_sinh_2_shop')");
            Logger.success("Đợt 149: sự kiện Giáng sinh với shop Chi Chi và Quy Lão\n");
        } catch (Exception e) {
            Logger.error("Đợt 149: " + e.getMessage() + "\n");
        }
    }

    static void ex(Connection con, String grp, String npc, int item, long gold, int gem, int point, int days, int perm) throws Exception {
        update(con, "insert into season_event_exchange (event_id, grp, name, need, gold, gem, ruby, cost_point, reward_item, reward_qty, reward_qty_max, reward_days, "
                + "perm_rate, bonus_item, bonus_rate, open_now, event_point, top_id, top_point, npc) select 4, '" + grp + "', name, '', " + gold + ", " + gem + ", 0, " + point
                + ", id, 1, 1, '" + (days > 0 ? String.valueOf(days) : "") + "', " + perm + ", 0, 0, 0, 0, 0, 0, '" + npc + "' from item_template where id = " + item);
    }
}
