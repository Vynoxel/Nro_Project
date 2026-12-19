package nro.models.database;

import java.sql.Connection;
import nro.models.utils.Logger;

import static nro.models.database.Dot77Migration.exists;
import static nro.models.database.Dot77Migration.update;

/** Đợt 163: hộp Noel (Que diêm bùng cháy, Ngôi sao tinh tú, Chuông vàng Noel): đồ có hạn ra 7 / 15 / 30 / 45 ngày, 1% vĩnh viễn. */
public class Dot163Migration {

    public static void run(Connection con) {
        try {
            if (exists(con, "select 1 from server_migration where name = 'hsd_hop_noel_7_45'")) {
                return;
            }
            update(con, "update item_box_reward set hsd_days = '7,15,30,45', perm_rate = 1 where box_id in (1766, 2140, 1961) and hsd_days <> ''");
            update(con, "insert into server_migration (name) values ('hsd_hop_noel_7_45')");
            Logger.success("Đợt 163: hạn đồ hộp Noel 7 / 15 / 30 / 45 ngày, 1% vĩnh viễn\n");
        } catch (Exception e) {
            Logger.error("Đợt 163: " + e.getMessage() + "\n");
        }
    }
}
