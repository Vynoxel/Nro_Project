package nro.models.database;

import java.sql.Connection;
import nro.models.utils.Logger;

import static nro.models.database.Dot77Migration.exists;
import static nro.models.database.Dot77Migration.update;

/**
 * Đợt 162: Que diêm bùng cháy và Ngôi sao tinh tú: bảo hiểm là "mở 200 hộp được 1 món ngẫu nhiên trong hộp vĩnh viễn"
 * (Event2026Service.BOX_PERM_200), bỏ bảo hiểm theo từng món.
 */
public class Dot162Migration {

    public static void run(Connection con) {
        try {
            if (exists(con, "select 1 from server_migration where name = 'bao_hiem_200_hop'")) {
                return;
            }
            update(con, "update item_box_reward set pity = 0 where box_id in (1766, 2140)");
            update(con, "update item_template set description = 'Vật phẩm sự kiện' where id = 2140");
            update(con, "insert into server_migration (name) values ('bao_hiem_200_hop')");
            Logger.success("Đợt 162: bảo hiểm 200 hộp ra 1 món ngẫu nhiên vĩnh viễn\n");
        } catch (Exception e) {
            Logger.error("Đợt 162: " + e.getMessage() + "\n");
        }
    }
}
