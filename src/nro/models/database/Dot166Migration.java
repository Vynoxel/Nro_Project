package nro.models.database;

import java.sql.Connection;
import nro.models.utils.Logger;

import static nro.models.database.Dot77Migration.exists;
import static nro.models.database.Dot77Migration.update;

/**
 * Đợt 166: bảo hiểm Chuông Vàng Noel (đổi ở Quy Lão) tính theo từng món: ra món đó có hạn đủ N - 1 lần thì lần ra thứ N vĩnh viễn
 * (perm_pity: Malfoy, Bóng hoa hồng xanh / đỏ 200, Beerus 1000). Bỏ kiểu "N lần chưa ra thì ép ra".
 */
public class Dot166Migration {

    public static void run(Connection con) {
        try {
            if (exists(con, "select 1 from server_migration where name = 'chuong_vang_perm_pity'")) {
                return;
            }
            update(con, "update item_box_reward set perm_pity = pity, pity = 0 where box_id = 1961 and pity > 0");
            update(con, "insert into server_migration (name) values ('chuong_vang_perm_pity')");
            Logger.success("Đợt 166: Chuông Vàng Noel bảo hiểm vĩnh viễn theo từng món\n");
        } catch (Exception e) {
            Logger.error("Đợt 166: " + e.getMessage() + "\n");
        }
    }
}
