package nro.models.database;

import java.sql.Connection;
import nro.models.utils.Logger;

import static nro.models.database.Dot77Migration.exists;
import static nro.models.database.Dot77Migration.update;

/**
 * Đợt 147: bật lại lịch tự chạy sự kiện Giáng sinh (mã 4: 18/12 - 1/1), bị tắt từ đợt chỉ giữ Halloween. Chạy 1 lần, admin tắt lại vẫn giữ.
 */
public class Dot147Migration {

    public static void run(Connection con) {
        try {
            if (exists(con, "select 1 from server_migration where name = 'bat_su_kien_giang_sinh'")) {
                return;
            }
            update(con, "update season_event set enabled = 1 where id = 4");
            update(con, "delete from season_event_force where event_id = 4 and force_on = 0");
            update(con, "insert into server_migration (name) values ('bat_su_kien_giang_sinh')");
            Logger.success("Đợt 147: bật sự kiện Giáng sinh\n");
        } catch (Exception e) {
            Logger.error("Đợt 147: " + e.getMessage() + "\n");
        }
    }
}
