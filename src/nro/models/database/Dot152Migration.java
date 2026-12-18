package nro.models.database;

import java.sql.Connection;
import nro.models.utils.Logger;

import static nro.models.database.Dot77Migration.exists;
import static nro.models.database.Dot77Migration.update;

/**
 * Đợt 152: 3 đua top Giáng sinh ở Chi Chi theo banner. Điểm: Mảnh hồn khỉ con dùng vào thẻ (UseItem.UseCard), mở Hộp diêm thống nhất /
 * Ngôi sao tinh tú (Event2026Service.openBoxOne). Quà {hạng từ, hạng đến, vật phẩm, số lượng, hạn ngày, điểm tối thiểu}.
 */
public class Dot152Migration {

    public static final int TOP_HON_GOKU = 4001, TOP_HOP_DIEM = 4002, TOP_NGOI_SAO = 4003;
    static final int HOP_RONG = 2138, NRJ = 2032, CAP1 = 1559, CAP_VO = 1634, TA_AC = 2098, KHOA_BT = 2046, MANH_BT3 = 1868, BT3 = 1884,
            GIAP5 = 2006, DAU_VIP = 2122, PHIEU = 1690, MANH_CAP = 1909, SKH_BEERUS = 2102, TRUNG_XEN = 2084, SACH = 1283, DH = 1765,
            PHAO_HOA = 1965, SPL_VANG = 1431;

    static final int[][] HON_GOKU = {
        {1, 1, HOP_RONG, 5}, {1, 1, NRJ, 200}, {1, 1, CAP1, 5}, {1, 1, CAP_VO, 5}, {1, 1, TA_AC, 999}, {1, 1, KHOA_BT, 30}, {1, 1, BT3, 1}, {1, 1, GIAP5, 1}, {1, 1, DAU_VIP, 3},
        {2, 2, HOP_RONG, 3}, {2, 2, NRJ, 150}, {2, 2, CAP1, 3}, {2, 2, CAP_VO, 3}, {2, 2, TA_AC, 500}, {2, 2, KHOA_BT, 20}, {2, 2, BT3, 1}, {2, 2, GIAP5, 1}, {2, 2, DAU_VIP, 2},
        {3, 3, HOP_RONG, 2}, {3, 3, NRJ, 100}, {3, 3, CAP1, 2}, {3, 3, CAP_VO, 2}, {3, 3, TA_AC, 200}, {3, 3, KHOA_BT, 15}, {3, 3, BT3, 1}, {3, 3, GIAP5, 1}, {3, 3, DAU_VIP, 1},
        {4, 10, HOP_RONG, 1}, {4, 10, NRJ, 50}, {4, 10, CAP1, 1}, {4, 10, CAP_VO, 1}, {4, 10, TA_AC, 20}, {4, 10, KHOA_BT, 10}, {4, 10, MANH_BT3, 15000},
        {11, 50, PHIEU, 50}, {11, 50, MANH_CAP, 250}, {11, 50, TA_AC, 10}, {11, 50, KHOA_BT, 5}, {11, 50, MANH_BT3, 10000},
        {51, 100, PHIEU, 20}, {51, 100, MANH_CAP, 50}, {51, 100, TA_AC, 5}, {51, 100, KHOA_BT, 2}, {51, 100, MANH_BT3, 5000},
        {1, 100, SKH_BEERUS, 1, 0, 250}, {1, 100, TRUNG_XEN, 1, 0, 250},};
    static final int[][] HOP_DIEM = {
        {1, 1, DH, 1, 365}, {1, 1, SACH, 70}, {1, 1, CAP1, 3}, {1, 1, CAP_VO, 2}, {1, 1, BT3, 1}, {1, 1, GIAP5, 1},
        {2, 2, DH, 1, 365}, {2, 2, SACH, 60}, {2, 2, CAP1, 2}, {2, 2, CAP_VO, 1}, {2, 2, BT3, 1},
        {3, 3, DH, 1, 365}, {3, 3, SACH, 50}, {3, 3, CAP1, 1}, {3, 3, MANH_CAP, 250}, {3, 3, BT3, 1},
        {4, 10, DH, 1, 180}, {4, 10, SACH, 20}, {4, 10, PHIEU, 10}, {4, 10, MANH_CAP, 100},
        {11, 50, DH, 1, 90}, {11, 50, SACH, 15}, {11, 50, PHIEU, 2}, {11, 50, MANH_CAP, 20},
        {51, 100, DH, 1, 60}, {51, 100, SACH, 10},
        {1, 1, SKH_BEERUS, 1, 0, 41250}, {1, 1, PHAO_HOA, 1, 0, 41250},};
    static final int[][] NGOI_SAO = {
        {1, 1, DH, 1, 365}, {1, 1, SACH, 70}, {1, 1, CAP1, 3}, {1, 1, CAP_VO, 2}, {1, 1, SPL_VANG, 1}, {1, 1, GIAP5, 1},
        {2, 2, DH, 1, 365}, {2, 2, SACH, 60}, {2, 2, CAP1, 2}, {2, 2, CAP_VO, 1}, {2, 2, SPL_VANG, 1},
        {3, 3, DH, 1, 365}, {3, 3, SACH, 50}, {3, 3, CAP1, 1}, {3, 3, MANH_CAP, 250},
        {4, 10, DH, 1, 180}, {4, 10, SACH, 20}, {4, 10, PHIEU, 10}, {4, 10, MANH_CAP, 100},
        {11, 50, DH, 1, 90}, {11, 50, SACH, 15}, {11, 50, PHIEU, 2}, {11, 50, MANH_CAP, 20},
        {51, 100, DH, 1, 60}, {51, 100, SACH, 10},
        {1, 1, PHAO_HOA, 1, 0, 65000},};

    public static void run(Connection con) {
        try {
            if (exists(con, "select 1 from server_migration where name = 'top_giang_sinh_3'")) {
                return;
            }
            top(con, TOP_HON_GOKU, "Mảnh hồn khỉ con", HON_GOKU);
            top(con, TOP_HOP_DIEM, "Hộp Diêm thống nhất", HOP_DIEM);
            top(con, TOP_NGOI_SAO, "Ngôi sao tinh tú", NGOI_SAO);
            update(con, "insert into server_migration (name) values ('top_giang_sinh_3')");
            Logger.success("Đợt 152: 3 đua top Giáng sinh (Mảnh hồn khỉ con, Hộp Diêm, Ngôi sao tinh tú)\n");
        } catch (Exception e) {
            Logger.error("Đợt 152: " + e.getMessage() + "\n");
        }
    }

    static void top(Connection con, int id, String name, int[][] rows) throws Exception {
        update(con, "delete from season_event_top_reward where top_id = " + id);
        update(con, "delete from season_event_top where id = " + id);
        update(con, "insert into season_event_top (id, event_id, name) values (" + id + ", 4, '" + name + "')");
        StringBuilder v = new StringBuilder();
        for (int[] r : rows) {
            v.append(v.length() == 0 ? "" : ", ").append("(" + id + ", " + r[0] + ", " + r[1] + ", " + r[2] + ", " + r[3] + ", '"
                    + (r.length > 4 && r[4] > 0 ? r[4] : "") + "', " + (r.length > 5 ? r[5] : 0) + ")");
        }
        update(con, "insert into season_event_top_reward (top_id, rank_from, rank_to, item_id, qty, hsd_days, min_point) values " + v);
    }
}
