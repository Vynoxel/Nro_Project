package nro.models.database;

import java.sql.Connection;
import nro.models.utils.Logger;

import static nro.models.database.Dot77Migration.exists;
import static nro.models.database.Dot77Migration.update;

/**
 * Đợt 156: mô tả vật phẩm theo kiểu data gốc NRO: đồ sự kiện ghi "Vật phẩm sự kiện" (Hộp diêm, Chuông vàng Noel về như data gốc;
 * 7 Ván bay đệ 2, Hộp Rồng Đất Sét, Ngôi sao tinh tú). Giữ mô tả của Giáp tập luyện cấp 6 (theo ảnh) và dòng "Đi cùng ..." của đồ Noel.
 */
public class Dot156Migration {

    public static void run(Connection con) {
        try {
            if (exists(con, "select 1 from server_migration where name = 'mo_ta_data_goc'")) {
                return;
            }
            update(con, "update item_template set description = 'Vật phẩm sự kiện' where id in (1758, 1961, 2131, 2132, 2133, 2134, 2135, 2136, 2137, 2138, 2140)");
            update(con, "insert into server_migration (name) values ('mo_ta_data_goc')");
            Logger.success("Đợt 156: mô tả vật phẩm theo data gốc\n");
        } catch (Exception e) {
            Logger.error("Đợt 156: " + e.getMessage() + "\n");
        }
    }
}
