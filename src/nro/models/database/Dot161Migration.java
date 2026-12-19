package nro.models.database;

import java.sql.Connection;
import nro.models.utils.Logger;

import static nro.models.database.Dot77Migration.exists;
import static nro.models.database.Dot77Migration.update;

/**
 * Đợt 161: theo banner "Que Diêm Bùng Cháy & Ngôi Sao Tinh Tú": dùng Hộp diêm thống nhất (cần 1 Que diêm) được 1 Que diêm bùng cháy (1766);
 * Que diêm bùng cháy mới chứa quà (bảo hiểm 200 Đeo lưng bông tuyết vĩnh viễn). Danh sách theo banner: thêm Hộp sao pha lê vàng,
 * Cải trang Gohan SSJ (đệ), bỏ Bông Băng / Mabư Noel. Ngôi sao tinh tú thêm Đeo lưng Cú con cưng (server chưa có Picolo Kid).
 */
public class Dot161Migration {

    static final int QUE_BUNG_CHAY = 1766;
    /** {vật phẩm, trọng số, bảo hiểm, có hạn (1) / không (0)} */
    static final int[][] QUE = {
        {1456, 30, 0, 1}, {1705, 30, 0, 1}, {1457, 30, 0, 1}, {2127, 30, 0, 0}, {1732, 30, 0, 1}, {1454, 30, 0, 1}, {2129, 30, 0, 1},
        {922, 10, 0, 1}, {923, 10, 0, 1}, {924, 10, 0, 1}, {2125, 30, 0, 1}, {1951, 30, 200, 1}, {1760, 30, 0, 1}, {1949, 30, 0, 1},};

    public static void run(Connection con) {
        try {
            if (exists(con, "select 1 from server_migration where name = 'que_diem_bung_chay'")) {
                return;
            }
            update(con, "delete from item_box_reward where box_id in (1758, " + QUE_BUNG_CHAY + ")");
            update(con, "insert into item_box_reward (box_id, item_id, qty_min, qty_max, weight, hsd_days, perm_rate, pity, perm_pity) values (1758, "
                    + QUE_BUNG_CHAY + ", 1, 1, 1, '', 0, 0, 0)");
            StringBuilder v = new StringBuilder();
            for (int[] q : QUE) {
                v.append(v.length() == 0 ? "" : ", ").append("(" + QUE_BUNG_CHAY + ", " + q[0] + ", 1, 1, " + q[1] + ", '" + (q[3] == 1 ? "3,7,15" : "") + "', "
                        + q[3] + ", " + q[2] + ", 0)");
            }
            update(con, "insert into item_box_reward (box_id, item_id, qty_min, qty_max, weight, hsd_days, perm_rate, pity, perm_pity) values " + v);
            update(con, "update item_template set description = 'Vật phẩm sự kiện', is_up_to_up = 1 where id = " + QUE_BUNG_CHAY);
            update(con, "insert into item_box_reward (box_id, item_id, qty_min, qty_max, weight, hsd_days, perm_rate, pity, perm_pity) "
                    + "select 2140, 1923, 1, 1, 30, '3,7,15', 1, 0, 0 from dual where not exists (select 1 from item_box_reward where box_id = 2140 and item_id = 1923)");
            update(con, "insert into server_migration (name) values ('que_diem_bung_chay')");
            Logger.success("Đợt 161: Hộp diêm ra Que diêm bùng cháy, quà theo banner\n");
        } catch (Exception e) {
            Logger.error("Đợt 161: " + e.getMessage() + "\n");
        }
    }
}
