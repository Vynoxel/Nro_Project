package nro.models.database;

import java.sql.Connection;
import nro.models.utils.Logger;

import static nro.models.database.Dot77Migration.exists;
import static nro.models.database.Dot77Migration.update;

/**
 * Đợt 157: Cây thông Noel (NPC 79) ở Làng Aru trong sự kiện Giáng sinh (nro.models.event.CayThongNoel) và Cây thông vàng (2141, icon 17853):
 * vé vào Vùng đất băng giá, bán ở Chi Chi 50 triệu vàng, hạn 3 ngày (sau Ngôi sao tinh tú như ảnh).
 */
public class Dot157Migration {

    public static void run(Connection con) {
        try {
            if (exists(con, "select 1 from server_migration where name = 'cay_thong_noel'")) {
                return;
            }
            update(con, "insert into item_template (id, TYPE, gender, NAME, description, level, icon_id, part, is_up_to_up, power_require, gold, gem, head, body, leg) "
                    + "select 2141, 27, 3, 'Cây thông vàng', 'Vật phẩm sự kiện', 0, 17853, -1, 0, 0, 0, 0, -1, -1, -1 from dual where not exists (select 1 from item_template where id = 2141)");
            update(con, "delete from season_event_npc where event_id = 4 and npc_id = 79");
            update(con, "insert into season_event_npc (event_id, npc_id, map_id, x, y) values (4, 79, 0, 0, 0)");
            update(con, "delete from season_event_exchange where event_id = 4 and npc = '81'");
            for (int[] r : new int[][]{{1463, 10_000_000, 0, 0}, {1759, 0, 20, 30}, {2140, 20_000_000, 0, 30}, {2141, 50_000_000, 0, 3}, {1755, 20_000_000, 0, 30},
                {1756, 0, 50, 30}, {649, 10_000_000, 0, 0}, {386, 1_000_000, 0, 0}, {387, 0, 99, 0}, {388, 0, 149, 0}}) {
                Dot149Migration.ex(con, "Cửa hàng", "81", r[0], r[1], r[2], 0, r[3], 0);
            }
            update(con, "insert into server_migration (name) values ('cay_thong_noel')");
            Logger.success("Đợt 157: Cây thông Noel ở Làng Aru, Cây thông vàng ở Chi Chi\n");
        } catch (Exception e) {
            Logger.error("Đợt 157: " + e.getMessage() + "\n");
        }
    }
}
