package nro.models.database;

import java.sql.Connection;
import nro.models.utils.Logger;

import static nro.models.database.Dot77Migration.exists;
import static nro.models.database.Dot77Migration.update;

/**
 * Đợt 146: 7 Ván bay cho đệ tử 2 (2131 - 2137, chỉ đệ tử 2 mặc: InventoryService.DE2_ONLY) và Hộp Rồng Đất Sét (2138) mở ra 1 trong 7 ván vĩnh viễn.
 * Icon 1 - 5 sao 17799 - 17803, 7 sao 17741 (như Ván Rồng 7 sao), 6 sao 17855 (đổi màu từ 7 sao, bỏ sao giữa); hộp 17806.
 * Hình cưỡi: 7 sao dùng mount_80, 1 - 6 sao mount_85 - 90 (mount_80 đổi màu mây).
 */
public class Dot146Migration {

    /** {id, icon, part, {option, min, max}...} */
    static final int[][][] VAN = {
        {{2131, 17799, 85}, {50, 7, 13}, {0, 10000, 15000}},
        {{2132, 17800, 86}, {77, 7, 13}, {6, 25000, 50000}},
        {{2133, 17801, 87}, {50, 7, 15}},
        {{2134, 17802, 88}, {77, 7, 15}},
        {{2135, 17803, 89}, {103, 7, 13}, {7, 25000, 50000}},
        {{2136, 17855, 90}, {50, 8, 8}, {77, 8, 8}, {103, 8, 8}, {101, 50, 150}},
        {{2137, 17741, 80}, {50, 7, 7}, {77, 7, 7}, {103, 7, 7}},};
    static final int HOP = 2138;

    public static void run(Connection con) {
        try {
            if (exists(con, "select 1 from server_migration where name = 'van_bay_de_2'")) {
                return;
            }
            for (int p = 85; p <= 90; p++) {
                for (String name : new String[]{"mount_" + p + "_0", "mount_" + p + "_1"}) {
                    update(con, "insert into img_by_name (NAME, n_frame) select '" + name + "', 8 from dual where not exists (select 1 from img_by_name where NAME = '" + name + "')");
                }
            }
            StringBuilder box = new StringBuilder();
            for (int i = 0; i < VAN.length; i++) {
                int[][] v = VAN[i];
                int id = v[0][0];
                update(con, "insert into item_template (id, TYPE, gender, NAME, description, level, icon_id, part, is_up_to_up, power_require, gold, gem, head, body, leg) "
                        + "select " + id + ", 23, 3, 'Ván " + (i + 1) + " sao (Đệ 2)', 'Ván bay dành cho đệ tử 2', 0, " + v[0][1] + ", " + v[0][2] + ", 0, 0, 0, 0, -1, -1, -1 "
                        + "from dual where not exists (select 1 from item_template where id = " + id + ")");
                update(con, "delete from item_template_option where template_id = " + id);
                for (int k = 1; k < v.length; k++) {
                    update(con, "insert into item_template_option (template_id, option_id, param, param_max, chance, group_id) values (" + id + ", " + v[k][0] + ", " + v[k][1] + ", " + v[k][2] + ", 100, 0)");
                }
                update(con, "insert into item_template_option (template_id, option_id, param, param_max, chance, group_id) values (" + id + ", 258, 0, 0, 100, 0)"); // Dành cho đệ tử 2
                box.append(i > 0 ? ", " : "").append("(" + HOP + ", " + id + ", 1, 1, 1, '', 0, 0)");
            }
            update(con, "insert into item_template (id, TYPE, gender, NAME, description, level, icon_id, part, is_up_to_up, power_require, gold, gem, head, body, leg) "
                    + "select " + HOP + ", 27, 3, 'Hộp Rồng Đất Sét', 'Mở ra 1 trong 7 Ván Bay cho Đệ 2 vĩnh viễn', 0, 17806, -1, 1, 0, 0, 0, -1, -1, -1 "
                    + "from dual where not exists (select 1 from item_template where id = " + HOP + ")");
            update(con, "delete from item_box_reward where box_id = " + HOP);
            update(con, "insert into item_box_reward (box_id, item_id, qty_min, qty_max, weight, hsd_days, perm_rate, pity) values " + box);
            update(con, "insert into server_migration (name) values ('van_bay_de_2')");
            Logger.success("Đợt 146: 7 Ván bay cho đệ tử 2 (2131 - 2137), Hộp Rồng Đất Sét (2138)\n");
        } catch (Exception e) {
            Logger.error("Đợt 146: " + e.getMessage() + "\n");
        }
    }
}
