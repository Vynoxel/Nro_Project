package nro.models.database;

import java.sql.Connection;
import nro.models.utils.Logger;

import static nro.models.database.Dot77Migration.exists;
import static nro.models.database.Dot77Migration.update;

/**
 * Đợt 145: đồ Noel theo banner. Ván Bay Rồng Xanh Noel (2129, icon 17851; hình cưỡi tạm dùng của Thú cưỡi rồng Băng, part 61)
 * và Cờ Thông Noel (2130, icon 17850, đeo lưng flag_bag 194 = 17846 - 17849). Mặc cả hai: HP, KI +7% (NPoint.applyHiddenCombos).
 * Chưa phát ở đâu.
 */
public class Dot145Migration {

    public static void run(Connection con) {
        try {
            update(con, "update item_template set description = 'Đi cùng Cờ Thông Noel tăng HP, KI 7%' where id = 2129");
            update(con, "update item_template set description = 'Đi cùng Ván Bay Rồng Xanh Noel tăng HP, KI 7%' where id = 2130");
            if (exists(con, "select 1 from server_migration where name = 'do_noel_rong_xanh_co_thong'")) {
                return;
            }
            update(con, "insert into flag_bag (id, icon_data, NAME, gold, gem, icon_id) select 194, '17846, 17847, 17848, 17849', 'flag_bag', -1, -1, 0 "
                    + "from dual where not exists (select 1 from flag_bag where id = 194)");
            item(con, 2129, 23, "Ván Bay Rồng Xanh Noel", 17851, 61, new int[][]{{50, 9}, {77, 9}, {103, 9}, {14, 5}, {101, 100}, {161, 1}});
            item(con, 2130, 11, "Cờ Thông Noel", 17850, 194, new int[][]{{50, 14}, {77, 14}, {103, 14}, {204, 5}, {14, 3}});
            update(con, "insert into server_migration (name) values ('do_noel_rong_xanh_co_thong')");
            Logger.success("Đợt 145: thêm Ván Bay Rồng Xanh Noel (2129), Cờ Thông Noel (2130)\n");
        } catch (Exception e) {
            Logger.error("Đợt 145: " + e.getMessage() + "\n");
        }
    }

    static void item(Connection con, int id, int type, String name, int icon, int part, int[][] opts) throws Exception {
        update(con, "insert into item_template (id, TYPE, gender, NAME, description, level, icon_id, part, is_up_to_up, power_require, gold, gem, head, body, leg) "
                + "select " + id + ", " + type + ", 3, '" + name + "', '', 0, " + icon + ", " + part + ", 0, 1500000, 0, 0, -1, -1, -1 "
                + "from dual where not exists (select 1 from item_template where id = " + id + ")");
        update(con, "delete from item_template_option where template_id = " + id);
        for (int[] o : opts) {
            update(con, "insert into item_template_option (template_id, option_id, param, param_max, chance, group_id) values (" + id + ", " + o[0] + ", " + o[1] + ", " + o[1] + ", 100, 0)");
        }
    }
}
