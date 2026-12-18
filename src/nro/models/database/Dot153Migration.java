package nro.models.database;

import java.sql.Connection;
import nro.models.utils.Logger;

import static nro.models.database.Dot77Migration.exists;
import static nro.models.database.Dot77Migration.update;

/**
 * Đợt 153: theo bài diễn đàn "Sự kiện Noel 2026 - Điều ước đêm đông": sự kiện 18/12/2026 - 18/01/2027 (25/12 trước 7, sau 24 ngày);
 * quà đặc biệt top Hồn Goku (đạt 250 điểm) chỉ cho top 1.
 */
public class Dot153Migration {

    public static void run(Connection con) {
        try {
            if (exists(con, "select 1 from server_migration where name = 'noel_2026_dien_dan'")) {
                return;
            }
            update(con, "update season_event set days_before = 7, days_after = 24 where id = 4");
            update(con, "update season_event_top_reward set rank_to = 1 where top_id = " + Dot152Migration.TOP_HON_GOKU + " and min_point = 250");
            update(con, "insert into server_migration (name) values ('noel_2026_dien_dan')");
            Logger.success("Đợt 153: Giáng sinh 18/12 - 18/01, quà 250 điểm Hồn Goku chỉ top 1\n");
        } catch (Exception e) {
            Logger.error("Đợt 153: " + e.getMessage() + "\n");
        }
    }
}
