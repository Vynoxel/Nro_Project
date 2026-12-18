package nro.models.database;

import java.sql.Connection;
import nro.models.utils.Logger;

import static nro.models.database.Dot77Migration.exists;
import static nro.models.database.Dot77Migration.update;

/**
 * Đợt 148: xoá toàn bộ sự kiện Giáng sinh (mã 4 và dòng ẩn -4): lịch, boss, rơi đồ, đổi quà, NPC, quái, đua top cùng điểm / quà top.
 * Vật phẩm (item_template) giữ nguyên.
 */
public class Dot148Migration {

    public static void run(Connection con) {
        try {
            if (exists(con, "select 1 from server_migration where name = 'xoa_su_kien_giang_sinh'")) {
                return;
            }
            String ids = "(4, -4)";
            String tops = "(select id from season_event_top where event_id in " + ids + ")";
            for (String t : new String[]{"season_event_top_reward", "season_event_top_closed", "season_event_reward_pending", "season_event_point"}) {
                update(con, "delete from " + t + " where top_id in " + tops);
            }
            update(con, "delete from season_event_cook where exchange_id in (select id from season_event_exchange where event_id in " + ids + ")"); // nồi đang nấu món Giáng sinh
            for (String t : new String[]{"season_event_top", "season_event_drop", "season_event_exchange", "season_event_npc", "season_event_mob", "season_event_force"}) {
                update(con, "delete from " + t + " where event_id in " + ids);
            }
            update(con, "delete from season_event where id in " + ids);
            update(con, "insert into server_migration (name) values ('xoa_su_kien_giang_sinh')");
            Logger.success("Đợt 148: xoá sự kiện Giáng sinh\n");
        } catch (Exception e) {
            Logger.error("Đợt 148: " + e.getMessage() + "\n");
        }
    }
}
