package nro.models.database;

import java.sql.Connection;
import nro.models.utils.Logger;

import static nro.models.database.Dot77Migration.exists;
import static nro.models.database.Dot77Migration.update;

/** Đợt 165: Pet Cửu Vĩ Hồ (2019): chí mạng tung ngẫu nhiên 1 - 13% (video chỉ là 1 lần ra 3%). */
public class Dot165Migration {

    public static void run(Connection con) {
        try {
            if (exists(con, "select 1 from server_migration where name = 'cuu_vi_ho_cm_1_13'")) {
                return;
            }
            update(con, "update item_template_option set param = 1, param_max = 13 where template_id = 2019 and option_id = 14");
            update(con, "insert into server_migration (name) values ('cuu_vi_ho_cm_1_13')");
            Logger.success("Đợt 165: Pet Cửu Vĩ Hồ chí mạng 1 - 13%\n");
        } catch (Exception e) {
            Logger.error("Đợt 165: " + e.getMessage() + "\n");
        }
    }
}
