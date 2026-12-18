package nro.models.database;

import java.sql.Connection;
import nro.models.utils.Logger;

import static nro.models.database.Dot77Migration.exists;
import static nro.models.database.Dot77Migration.update;

/** Đợt 155: boss sự kiện Giáng sinh (Noel 2026): 1 Cooler Vàng, 3 Ma Bư Noel. */
public class Dot155Migration {

    public static void run(Connection con) {
        try {
            if (exists(con, "select 1 from server_migration where name = 'boss_noel_2026'")) {
                return;
            }
            update(con, "update season_event set bosses = '-4001:1,-4002:3' where id = 4");
            update(con, "insert into server_migration (name) values ('boss_noel_2026')");
            Logger.success("Đợt 155: boss Cooler Vàng, Ma Bư Noel\n");
        } catch (Exception e) {
            Logger.error("Đợt 155: " + e.getMessage() + "\n");
        }
    }
}
