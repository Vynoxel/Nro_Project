package nro.models.database;

import java.sql.Connection;
import nro.models.utils.Logger;

import static nro.models.database.Dot77Migration.exists;
import static nro.models.database.Dot77Migration.update;

/**
 * Đợt 169: "Vùng đất băng giá" của sự kiện Noel là 3 bản đồ riêng 191 - 193 (nhân từ Cánh đồng tuyết / Rừng tuyết / Núi tuyết 105 - 107, như video
 * "Cánh đồng tuyết 2"). Map 152 cùng tên là phó bản Khí Gas Hủy Diệt nên không vào được nếu bang không mở phó bản.
 * Sửa nguồn Ngọc rồng băng: 6 sao thêm hành tinh Thực Vật (160 - 163), 2 sao thêm boss Ăn trộm (-365) / Ở dơ (-78).
 */
public class Dot169Migration {

    public static final int CANH_DONG = 191, RUNG = 192, NUI = 193;
    static final String MAPS = CANH_DONG + "," + RUNG + "," + NUI;

    public static void run(Connection con) {
        try {
            if (exists(con, "select 1 from server_migration where name = 'map_noel_191_193'")) {
                return;
            }
            map(con, CANH_DONG, 105, "Cánh đồng tuyết 2", "[[\"Đảo Kamê\",0,384,24,408,0,0,5,60,288],[\"Rừng tuyết 2\",1656,384,1680,408,0,0," + RUNG + ",60,408]]");
            map(con, RUNG, 106, "Rừng tuyết 2", "[[\"Cánh đồng tuyết 2\",0,384,24,408,0,0," + CANH_DONG + ",1620,408],[\"Núi tuyết 2\",1656,144,1680,168,0,0," + NUI + ",60,144]]");
            map(con, NUI, 107, "Núi tuyết 2", "[[\"Rừng tuyết 2\",0,120,24,144,0,0," + RUNG + ",1620,168]]");
            update(con, "update season_event_drop set maps = '105,106,107,108,109,110," + MAPS + "' where event_id = 4 and item_id = 1459");
            update(con, "update season_event_drop set maps = '105,106,107,108,109,110,160,161,162,163," + MAPS + "' where event_id = 4 and item_id = 930");
            update(con, "update season_event_drop set maps = '" + MAPS + "' where event_id = 4 and item_id = 2140");
            update(con, "insert into season_event_drop (event_id, item_id, rate, qty_min, qty_max, source, daily_max, item_to, need_item, mobs, maps) "
                    + "values (4, 926, 10000, 1, 1, 'boss', 10, 0, 0, '-365,-78', '')");
            update(con, "insert into server_migration (name) values ('map_noel_191_193')");
            Logger.success("Đợt 169: 3 bản đồ Vùng đất băng giá sự kiện Noel (191 - 193)\n");
        } catch (Exception e) {
            Logger.error("Đợt 169: " + e.getMessage() + "\n");
        }
    }

    static void map(Connection con, int id, int from, String name, String wps) throws Exception {
        update(con, "insert into map_template (id, NAME, zones, max_player, data, type, planet_id, bg_type, tile_id, bg_id, waypoints, mobs, npcs, is_map_double) "
                + "select " + id + ", '" + name + "', zones, max_player, data, type, planet_id, bg_type, tile_id, bg_id, '" + wps + "', mobs, '[]', is_map_double "
                + "from map_template where id = " + from + " and not exists (select 1 from map_template where id = " + id + ")");
    }
}
