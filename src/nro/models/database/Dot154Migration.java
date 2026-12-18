package nro.models.database;

import java.sql.Connection;
import nro.models.utils.Logger;

import static nro.models.database.Dot77Migration.exists;
import static nro.models.database.Dot77Migration.update;

/**
 * Đợt 154: nguồn Ngọc rồng băng (Rồng Thần Băng, Noel 2026) trong bảng rơi sự kiện Giáng sinh:
 * 7 sao đánh quái (99 / ngày), 6 sao quái bản đồ băng tuyết (10 / ngày), 4 sao hạ boss (12 / ngày), 2 sao Sói (10 / ngày),
 * 1 sao boss Xên / Cumber (5 / ngày) và Chilled, 2 - 3 sao boss Kuku / Mập Đầu Đinh / Rambo (5 / ngày), Túi ngọc rồng băng (2 / ngày).
 * 5 sao: nhiệm vụ Bò Mộng (TaskService.paySideTask).
 */
public class Dot154Migration {

    /** {item, item_to, tỉ lệ /10000, nguồn (1 = boss), tối đa / ngày, mobs, maps} */
    static final Object[][] DROPS = {
        {931, 0, 300, 0, 99, "", ""},
        {930, 0, 300, 0, 10, "", "105,106,107,108,109,110,152"},
        {928, 0, 5000, 1, 12, "", ""},
        {926, 0, 500, 0, 10, "36", ""},
        {925, 0, 10000, 1, 5, "-100,-203999", ""},
        {925, 0, 10000, 1, 3, "-800", ""},
        {926, 927, 10000, 1, 5, "-20,-21,-22", ""},
        {1958, 0, 5, 0, 2, "", ""},};

    public static void run(Connection con) {
        try {
            if (exists(con, "select 1 from server_migration where name = 'ngoc_rong_bang_roi'")) {
                return;
            }
            for (Object[] d : DROPS) {
                update(con, "insert into season_event_drop (event_id, item_id, rate, qty_min, qty_max, source, daily_max, item_to, need_item, mobs, maps) values (4, "
                        + d[0] + ", " + d[2] + ", 1, 1, '" + ((int) d[3] == 1 ? "boss" : "mob") + "', " + d[4] + ", " + d[1] + ", 0, '" + d[5] + "', '" + d[6] + "')");
            }
            update(con, "insert into server_migration (name) values ('ngoc_rong_bang_roi')");
            Logger.success("Đợt 154: nguồn Ngọc rồng băng\n");
        } catch (Exception e) {
            Logger.error("Đợt 154: " + e.getMessage() + "\n");
        }
    }
}
