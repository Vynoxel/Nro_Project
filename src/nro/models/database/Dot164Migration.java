package nro.models.database;

import java.sql.Connection;
import nro.models.utils.Logger;

import static nro.models.database.Dot77Migration.exists;
import static nro.models.database.Dot77Migration.update;

/**
 * Đợt 164: chỉ số đồ Noel như video hướng dẫn: Quả bóng tuyết (+20% tốc độ chạy, HP +5%, SĐ +8%), Cờ cây thông 822 (SĐ +13%),
 * Pet Cửu Vĩ Hồ chí mạng +3%, Cacao nóng thêm dòng "Hiệu lực trong 30 phút", Ngọc rồng băng 1 - 7 sao: ký gửi ngọc, không giao dịch, hạn 35 ngày.
 */
public class Dot164Migration {

    static void set(Connection con, int id, int[][] opts) throws Exception {
        update(con, "delete from item_template_option where template_id = " + id);
        StringBuilder v = new StringBuilder();
        for (int[] o : opts) {
            v.append(v.length() == 0 ? "" : ", ").append("(" + id + ", " + o[0] + ", " + o[1] + ", " + o[1] + ", 100, 0)");
        }
        update(con, "insert into item_template_option (template_id, option_id, param, param_max, chance, group_id) values " + v);
    }

    public static void run(Connection con) {
        try {
            if (exists(con, "select 1 from server_migration where name = 'chi_so_do_noel_video'")) {
                return;
            }
            set(con, 1455, new int[][]{{148, 20}, {77, 5}, {50, 8}});
            set(con, 822, new int[][]{{50, 13}});
            set(con, 2019, new int[][]{{50, 13}, {77, 13}, {103, 13}, {204, 9}, {14, 3}, {106, 0}});
            set(con, 1959, new int[][]{{30, 0}, {77, 10}, {103, 50}, {106, 0}, {9, 30}});
            for (int id = 925; id <= 931; id++) {
                set(con, id, new int[][]{{87, 0}, {30, 0}, {93, 35}});
            }
            update(con, "insert into server_migration (name) values ('chi_so_do_noel_video')");
            Logger.success("Đợt 164: chỉ số đồ Noel theo video\n");
        } catch (Exception e) {
            Logger.error("Đợt 164: " + e.getMessage() + "\n");
        }
    }
}
