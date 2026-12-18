package nro.models.database;

import java.sql.Connection;
import nro.models.utils.Logger;

import static nro.models.database.Dot77Migration.exists;
import static nro.models.database.Dot77Migration.update;

/**
 * Đợt 151: Giáp tập luyện cấp 6 về như trước đợt 150 (cởi ra +55%, yêu cầu 1,5 triệu sức mạnh, mô tả cũ);
 * giữ luyện 1 phút tính 3 phút, tối đa 32000 phút (EffectSkin).
 */
public class Dot151Migration {

    public static void run(Connection con) {
        try {
            if (exists(con, "select 1 from server_migration where name = 'giap_6_nhu_truoc'")) {
                return;
            }
            update(con, "update item_template set description = 'Khi mặc vào sẽ đánh yếu hơn bình thường 20%, khi cởi ra sẽ tăng sức đánh 55%', "
                    + "power_require = 1500000 where id = 2128");
            update(con, "insert into server_migration (name) values ('giap_6_nhu_truoc')");
            Logger.success("Đợt 151: Giáp tập luyện cấp 6 về như trước, giữ luyện x3\n");
        } catch (Exception e) {
            Logger.error("Đợt 151: " + e.getMessage() + "\n");
        }
    }
}
