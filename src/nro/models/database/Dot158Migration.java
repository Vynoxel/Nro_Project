package nro.models.database;

import java.sql.Connection;
import nro.models.utils.Logger;

import static nro.models.database.Dot77Migration.exists;
import static nro.models.database.Dot77Migration.update;

/**
 * Đợt 158: nguyên liệu trang trí Cây thông Noel (diễn đàn Noel 2026): Chuông đánh quái bản đồ lạnh giá, Quả châu và Ngôi sao đánh quái
 * (server chưa có hành tinh Thực Vật / map phó bản riêng nên rơi mọi bản đồ). Dây kim tuyến: nhiệm vụ Bò Mộng khó trở lên (TaskService).
 */
public class Dot158Migration {

    public static void run(Connection con) {
        try {
            if (exists(con, "select 1 from server_migration where name = 'nguyen_lieu_cay_thong'")) {
                return;
            }
            String v = "(4, %d, %d, 1, 1, 'mob', 0, 0, 0, '', '%s')";
            update(con, "insert into season_event_drop (event_id, item_id, rate, qty_min, qty_max, source, daily_max, item_to, need_item, mobs, maps) values "
                    + String.format(v, 1459, 300, "105,106,107,108,109,110,152") + ", " + String.format(v, 1460, 150, "") + ", " + String.format(v, 1461, 150, ""));
            update(con, "insert into server_migration (name) values ('nguyen_lieu_cay_thong')");
            Logger.success("Đợt 158: nguyên liệu trang trí Cây thông Noel\n");
        } catch (Exception e) {
            Logger.error("Đợt 158: " + e.getMessage() + "\n");
        }
    }
}
