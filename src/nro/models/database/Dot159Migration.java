package nro.models.database;

import java.sql.Connection;
import nro.models.utils.Logger;

import static nro.models.database.Dot77Migration.exists;
import static nro.models.database.Dot77Migration.update;

/**
 * Đợt 159: Noel 2026 theo video hướng dẫn: Ông già Noel đi khắp nơi phát Hộp quà giáng sinh (cần Tất để nhặt), hộp có thêm Quả bóng tuyết
 * (15 / 30 ngày, có cơ hội vĩnh viễn); Cây thông Noel ở cả 3 làng (Aru, Mori, Kakarot); Ngôi sao rơi ở phó bản Doanh trại;
 * Ngôi sao tinh tú rơi từ quái Vùng đất băng giá; Cacao nóng hiện HP +10%, KI +50%, chống lạnh.
 */
public class Dot159Migration {

    public static void run(Connection con) {
        try {
            if (exists(con, "select 1 from server_migration where name = 'noel_2026_video'")) {
                return;
            }
            update(con, "update season_event set bosses = '-4001:1,-4002:3,-353:10' where id = 4");
            update(con, "delete from item_box_reward where box_id = 648 and item_id = 1455");
            update(con, "insert into item_box_reward (box_id, item_id, qty_min, qty_max, weight, hsd_days, perm_rate, pity, perm_pity) values (648, 1455, 1, 1, 33, '15,30', 1, 0, 0)");
            for (int map : new int[]{7, 14}) {
                update(con, "insert into season_event_npc (event_id, npc_id, map_id, x, y) select 4, 79, " + map + ", 0, 0 from dual "
                        + "where not exists (select 1 from season_event_npc where event_id = 4 and npc_id = 79 and map_id = " + map + ")");
            }
            update(con, "update season_event_drop set maps = '53,54,55,56,57,58,59,60,61,62', rate = 1500 where event_id = 4 and item_id = 1461");
            update(con, "insert into season_event_drop (event_id, item_id, rate, qty_min, qty_max, source, daily_max, item_to, need_item, mobs, maps) "
                    + "values (4, 2140, 100, 1, 1, 'mob', 0, 0, 0, '', '152')");
            update(con, "delete from item_template_option where template_id = 1959");
            update(con, "insert into item_template_option (template_id, option_id, param, param_max, chance, group_id) values "
                    + "(1959, 77, 10, 10, 100, 0), (1959, 103, 50, 50, 100, 0), (1959, 106, 0, 0, 100, 0), (1959, 30, 0, 0, 100, 0)");
            update(con, "insert into server_migration (name) values ('noel_2026_video')");
            Logger.success("Đợt 159: Noel 2026 theo video hướng dẫn\n");
        } catch (Exception e) {
            Logger.error("Đợt 159: " + e.getMessage() + "\n");
        }
    }
}
