package nro.models.database;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import nro.models.utils.Logger;

/**
 * Dồn số bản đồ cho liền mạch: 183-190 -> 167-174 (167-182 chưa từng có map).
 * 183 Thành cổ 1 -> 167, 184 Thành cổ 2 -> 168, 185 Đấu trường thành cổ -> 169, 186 Rừng nguyên sinh (Bản đồ truyền thuyết) -> 170,
 * 187 Ngục tù may mắn -> 171, 188 Map Mùa hè -> 172, 189 Thung lũng Maima riêng tư -> 173, 190 Rừng nguyên sinh riêng tư -> 174.
 * Chạy trước mọi migration khác (các migration tạo map đã đổi sang số mới); map nào đã sang số mới thì bỏ qua.
 */
public final class MapRenumMigration {

    private MapRenumMigration() {
    }

    public static void run(Connection con) {
        try {
            int moved = 0;
            for (int old = 183; old <= 190; old++) { // từng map: DB cài mới đã có sẵn 171-174 nhưng 183-186 vẫn số cũ
                int id = old - 16;
                if (!exists(con, "select 1 from map_template where id = " + old) || exists(con, "select 1 from map_template where id = " + id)) {
                    continue;
                }
                update(con, "update map_template set id = " + id + " where id = " + old);
                // vị trí nhân vật [mapId, x, y]
                update(con, "update player set data_location = concat('[', " + id + ", substring(data_location, locate(',', data_location))) "
                        + "where json_valid(data_location) and json_extract(data_location, '$[0]') = " + old);
                for (String[] tc : new String[][]{{"season_event_npc", "map_id"}, {"season_event_mob", "map_id"}, {"task_sub_template", "map"},
                    {"bot_map_learn", "map_id"}, {"bot_map_stat", "map_id"}}) {
                    try {
                        update(con, "update " + tc[0] + " set " + tc[1] + " = " + id + " where " + tc[1] + " = " + old);
                    } catch (Exception ignored) {
                        // bảng / khoá trùng: bỏ qua bảng đó
                    }
                }
                // danh sách map dạng "a,b,c"
                update(con, "update season_event_drop set maps = trim(both ',' from replace(concat(',', maps, ','), '," + old + ",', '," + id + ",')) "
                        + "where concat(',', maps, ',') like '%," + old + ",%'");
                moved++;
            }
            if (moved > 0) {
                Logger.success("Dồn số " + moved + " map 183-190 -> 167-174\n");
            }
        } catch (Exception e) {
            Logger.error("Dồn số map: " + e.getMessage() + "\n");
        }
    }

    private static boolean exists(Connection con, String sql) throws Exception {
        try (PreparedStatement ps = con.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            return rs.next();
        }
    }

    private static int update(Connection con, String sql) throws Exception {
        try (PreparedStatement ps = con.prepareStatement(sql)) {
            return ps.executeUpdate();
        }
    }
}
