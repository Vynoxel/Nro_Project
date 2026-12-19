package nro.models.event;

import nro.models.item.Item;
import nro.models.npc.Npc;
import nro.models.player.Player;
import nro.models.services.Event2026Service;
import nro.models.services.InventoryService;
import nro.models.services.SeasonEventService;
import nro.models.services.Service;
import nro.models.utils.Logger;
import nro.models.utils.Util;

/**
 * Điểm danh Noel ở Quy Lão (Noel 2026, theo video hướng dẫn): nhiệm vụ Bò Mộng cho Bông tuyết (dễ 1, khó 3, siêu khó 5).
 * Mỗi ngày điểm danh 1 lần bằng 10 hoặc 50 Bông tuyết (50 lợi hơn); đủ 4 mốc số ngày điểm danh nhận quà. Cống hiến ngọc 1.000 / 10.000.
 * Điểm cống hiến tính vào đua top "Cống hiến Noel" (xem ở Chi Chi).
 * shortcut: video không cho thấy quà mốc và quà top, đang đặt theo các món Noel có sẵn; số liệu ở các mảng bên dưới.
 */
public final class DiemDanhNoel {

    public static final int BONG_TUYET = 2142, TOP_CONG_HIEN = 4004, MENU = 7_900_101;
    private static final int GIANG_SINH = 4;
    /** {bông tuyết cần, điểm cống hiến} */
    private static final int[][] DIEM_DANH = {{10, 10}, {50, 60}};
    /** {ngọc, điểm cống hiến} */
    private static final int[][] CONG_HIEN = {{1_000, 100}, {10_000, 1_100}};
    /** {số ngày điểm danh, vật phẩm, số lượng, hạn ngày} */
    private static final int[][] MOC = {{3, 648, 5, 0}, {7, 1961, 1, 30}, {14, 2140, 3, 30}, {21, 2129, 1, 30}};

    private DiemDanhNoel() {
    }

    public static boolean active() {
        return SeasonEventService.gI().isActive(GIANG_SINH);
    }

    /** Bông tuyết thưởng khi trả nhiệm vụ Bò Mộng (level ConstTask: 0 dễ ... 4 địa ngục). */
    public static int bongTuyetTask(int level) {
        return switch (level) {
            case 0 -> 1;
            case 1 -> 2;
            case 2 -> 3;
            default -> 5;
        };
    }

    public static void open(Npc npc, Player pl) {
        int days = kv(pl, "days");
        boolean today = String.valueOf(today()).equals(kvs(pl, "last"));
        StringBuilder sb = new StringBuilder("|1|Điểm danh Noel\n|7|Bông tuyết: ").append(count(pl, BONG_TUYET))
                .append("\nĐã điểm danh: ").append(days).append(" ngày").append(today ? " (hôm nay đã điểm danh)" : "");
        for (int[] m : MOC) {
            sb.append("\n|").append(days >= m[0] ? 2 : 1).append("|Mốc ").append(m[0]).append(" ngày: ")
                    .append(m[2] > 1 ? "x" + m[2] + " " : "").append(nro.models.services.ItemService.gI().getTemplate(m[1]).name);
        }
        sb.append("\n|7|Điểm danh 10 bông tuyết: +10 điểm cống hiến, 50 bông tuyết: +60 điểm\nCống hiến 1.000 ngọc: +100 điểm, 10.000 ngọc: +1.100 điểm\nXem top Cống hiến Noel ở Chi Chi");
        npc.createOtherMenu(pl, MENU, sb.toString(), "Điểm danh\n10 bông\ntuyết", "Điểm danh\n50 bông\ntuyết", "Cống hiến\n1.000\nngọc", "Cống hiến\n10.000\nngọc", "Đóng");
    }

    public static void select(Npc npc, Player pl, int select) {
        if (!active()) {
            Service.gI().sendThongBao(pl, "Sự kiện Giáng sinh đã kết thúc");
            return;
        }
        if (select == 0 || select == 1) {
            diemDanh(pl, DIEM_DANH[select]);
        } else if (select == 2 || select == 3) {
            congHien(pl, CONG_HIEN[select - 2]);
        }
    }

    private static void diemDanh(Player pl, int[] dd) {
        String t = String.valueOf(today());
        if (t.equals(kvs(pl, "last"))) {
            Service.gI().sendThongBao(pl, "Hôm nay bạn đã điểm danh rồi");
            return;
        }
        if (count(pl, BONG_TUYET) < dd[0]) {
            Service.gI().sendThongBao(pl, "Cần " + dd[0] + " Bông tuyết để điểm danh");
            return;
        }
        if (InventoryService.gI().getCountEmptyBag(pl) <= 0) {
            Service.gI().sendThongBao(pl, "Hành trang đã đầy");
            return;
        }
        sub(pl, BONG_TUYET, dd[0]);
        int days = kv(pl, "days") + 1;
        set(pl, "days", String.valueOf(days));
        set(pl, "last", t);
        SeasonEventService.gI().addTopPointById(TOP_CONG_HIEN, pl, dd[1]);
        Service.gI().sendThongBao(pl, "Điểm danh thành công ngày thứ " + days + ", +" + dd[1] + " điểm cống hiến");
        for (int[] m : MOC) {
            if (days == m[0]) {
                Item it = Event2026Service.gI().createItem(m[1], m[2], m[3]);
                InventoryService.gI().addItemBag(pl, it);
                Service.gI().sendThongBao(pl, "Đạt mốc " + m[0] + " ngày: nhận " + (m[2] > 1 ? "x" + m[2] + " " : "") + it.template.name);
            }
        }
        InventoryService.gI().sendItemBags(pl);
    }

    private static void congHien(Player pl, int[] ch) {
        if (pl.inventory.gem < ch[0]) {
            Service.gI().sendThongBao(pl, "Bạn không đủ " + Util.numberToMoney(ch[0]) + " ngọc");
            return;
        }
        pl.inventory.gem -= ch[0];
        Service.gI().sendMoney(pl);
        SeasonEventService.gI().addTopPointById(TOP_CONG_HIEN, pl, ch[1]);
        Service.gI().sendThongBao(pl, "Cống hiến " + Util.numberToMoney(ch[0]) + " ngọc, +" + Util.numberToMoney(ch[1]) + " điểm cống hiến");
    }

    private static java.time.LocalDate today() {
        return java.time.LocalDate.now(java.time.ZoneId.of("Asia/Ho_Chi_Minh"));
    }

    private static int count(Player pl, int id) {
        int n = 0;
        for (Item it : pl.inventory.itemsBag) {
            if (it.isNotNullItem() && it.template.id == id) {
                n += it.quantity;
            }
        }
        return n;
    }

    private static void sub(Player pl, int id, int qty) {
        for (Item it : new java.util.ArrayList<>(pl.inventory.itemsBag)) {
            if (qty > 0 && it.isNotNullItem() && it.template.id == id) {
                int n = Math.min(qty, it.quantity);
                InventoryService.gI().subQuantityItemsBag(pl, it, n);
                qty -= n;
            }
        }
    }

    /** Lưu theo nhân vật trong season_event_kv (khoá có năm bắt đầu sự kiện để mùa sau tính lại). */
    private static String key(Player pl, String k) {
        java.time.LocalDate d = today();
        return "dd_noel_" + (d.getMonthValue() == 12 ? d.getYear() : d.getYear() - 1) + "_" + k + "_" + pl.id;
    }

    private static int kv(Player pl, String k) {
        try {
            return Integer.parseInt(kvs(pl, k));
        } catch (Exception e) {
            return 0;
        }
    }

    private static String kvs(Player pl, String k) {
        try (java.sql.Connection con = nro.models.data.LocalManager.getConnection();
                java.sql.PreparedStatement ps = con.prepareStatement("select v from season_event_kv where k = ?")) {
            ps.setString(1, key(pl, k));
            try (java.sql.ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : "";
            }
        } catch (Exception e) {
            return "";
        }
    }

    private static void set(Player pl, String k, String v) {
        try {
            nro.models.data.LocalManager.executeUpdate("insert into season_event_kv (k, v) values (?, ?) on duplicate key update v = values(v)", key(pl, k), v);
        } catch (Exception e) {
            Logger.error("Điểm danh Noel: " + e.getMessage() + "\n");
        }
    }
}
