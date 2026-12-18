package nro.models.database;

import java.sql.Connection;
import nro.models.utils.Logger;

import static nro.models.database.Dot77Migration.exists;
import static nro.models.database.Dot77Migration.update;

/**
 * Đợt 144: Giáp tập luyện cấp 6 (2128, hình 17852): HP +15%, KI +15%, giảm 5% sát thương, giáp +50000.
 * Mặc giảm 20% sức đánh, tháo ra tăng 55% (ItemService.getPercentTrainArmor / getPercentTrainArmorWorn). Chế tạo ở Bunma.
 */
public class Dot144Migration {

    public static void run(Connection con) {
        try {
            if (exists(con, "select 1 from server_migration where name = 'giap_tap_luyen_cap_6'")) {
                return;
            }
            update(con, "insert into item_template (id, TYPE, gender, NAME, description, level, icon_id, part, is_up_to_up, power_require, gold, gem, head, body, leg) "
                    + "select 2128, 32, 3, 'Giáp tập luyện cấp 6', 'Khi mặc vào sẽ đánh yếu hơn bình thường 20%, khi cởi ra sẽ tăng sức đánh 55%', 0, 17852, -1, 0, 1500000, 0, 0, -1, -1, -1 "
                    + "from dual where not exists (select 1 from item_template where id = 2128)");
            update(con, "delete from item_template_option where template_id = 2128");
            update(con, "insert into item_template_option (template_id, option_id, param, param_max, chance, group_id) values "
                    + "(2128, 77, 15, 15, 100, 0), (2128, 103, 15, 15, 100, 0), (2128, 94, 5, 5, 100, 0), (2128, 47, 50000, 50000, 100, 0), (2128, 9, 0, 0, 100, 0)");
            update(con, "insert into server_migration (name) values ('giap_tap_luyen_cap_6')");
            Logger.success("Đợt 144: thêm Giáp tập luyện cấp 6 (2128)\n");
        } catch (Exception e) {
            Logger.error("Đợt 144: " + e.getMessage() + "\n");
        }
    }
}
