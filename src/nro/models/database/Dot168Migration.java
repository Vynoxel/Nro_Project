package nro.models.database;

import java.sql.Connection;
import nro.models.utils.Logger;

import static nro.models.database.Dot77Migration.exists;
import static nro.models.database.Dot77Migration.update;

/** Đợt 168: NPC Cây thông Noel (79) trong suốt (part trống 2004); hình cây là effect 72 gửi kèm thông tin map (Zone, CayThongNoel.mapEffects). */
public class Dot168Migration {

    public static void run(Connection con) {
        try {
            if (exists(con, "select 1 from server_migration where name = 'npc_cay_thong_eff72'")) {
                return;
            }
            update(con, "update npc_template set head = 2004, body = 2004, leg = 2004 where id = 79");
            update(con, "insert into server_migration (name) values ('npc_cay_thong_eff72')");
            Logger.success("Đợt 168: Cây thông Noel dùng effect 72\n");
        } catch (Exception e) {
            Logger.error("Đợt 168: " + e.getMessage() + "\n");
        }
    }
}
