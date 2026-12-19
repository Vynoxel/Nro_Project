package nro.models.database;

import java.sql.Connection;
import nro.models.utils.Logger;

import static nro.models.database.Dot77Migration.exists;
import static nro.models.database.Dot77Migration.update;

/**
 * Đợt 160: Điểm danh Noel (nro.models.event.DiemDanhNoel): Bông tuyết 2142 (icon 17854), đua top Cống hiến Noel 4004 ở Chi Chi.
 * Quà top đặt theo top Ngôi sao tinh tú (video không cho thấy quà top cống hiến).
 */
public class Dot160Migration {

    public static void run(Connection con) {
        try {
            if (exists(con, "select 1 from server_migration where name = 'diem_danh_noel'")) {
                return;
            }
            update(con, "insert into item_template (id, TYPE, gender, NAME, description, level, icon_id, part, is_up_to_up, power_require, gold, gem, head, body, leg) "
                    + "select 2142, 27, 3, 'Bông tuyết', 'Vật phẩm sự kiện', 0, 17854, -1, 1, 0, 0, 0, -1, -1, -1 from dual where not exists (select 1 from item_template where id = 2142)");
            Dot152Migration.top(con, 4004, "Cống hiến Noel", Dot152Migration.NGOI_SAO);
            update(con, "delete from season_event_top_reward where top_id = 4004 and min_point > 0"); // mốc điểm của top Ngôi sao không áp cho cống hiến
            update(con, "insert into server_migration (name) values ('diem_danh_noel')");
            Logger.success("Đợt 160: Điểm danh Noel, Bông tuyết, top Cống hiến Noel\n");
        } catch (Exception e) {
            Logger.error("Đợt 160: " + e.getMessage() + "\n");
        }
    }
}
