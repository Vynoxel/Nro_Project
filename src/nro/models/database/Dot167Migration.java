package nro.models.database;

import java.sql.Connection;
import nro.models.utils.Logger;

import static nro.models.database.Dot77Migration.exists;
import static nro.models.database.Dot77Migration.update;

/**
 * Đợt 167: NPC Cây thông Noel (79) dùng hình cây thông phủ tuyết có sao vàng (icon 12224, part 1358 vẽ ở chân) thay cây xanh 15041,
 * gần với cây ở Làng Aru bản chính thức. Đầu / thân dùng part trống 2004.
 */
public class Dot167Migration {

    public static void run(Connection con) {
        try {
            if (exists(con, "select 1 from server_migration where name = 'npc_cay_thong_12224'")) {
                return;
            }
            update(con, "update npc_template set head = 2004, body = 2004, leg = 1358 where id = 79");
            update(con, "insert into server_migration (name) values ('npc_cay_thong_12224')");
            Logger.success("Đợt 167: ngoại hình NPC Cây thông Noel\n");
        } catch (Exception e) {
            Logger.error("Đợt 167: " + e.getMessage() + "\n");
        }
    }
}
