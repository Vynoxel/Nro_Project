package nro.models.event;

import nro.models.consts.ConstNpc;
import nro.models.item.Item;
import nro.models.map.service.ChangeMapService;
import nro.models.npc.Npc;
import nro.models.player.Player;
import nro.models.server.ServerNotify;
import nro.models.services.InventoryService;
import nro.models.services.ItemService;
import nro.models.services.Service;
import nro.models.utils.Logger;

/**
 * Cây thông Noel (Noel 2026, như ảnh server chính thức): người chơi trang trí, lượt trang trí cộng chung cả máy chủ.
 * 100 lượt: x2 exp toàn máy chủ 12 giờ, 200 lượt: x3 24 giờ, 500 lượt: x3 72 giờ. Lượt và mốc x exp lưu ở season_event_kv.
 * "Vùng đất băng giá": cần có 1 Cây thông vàng.
 */
public class CayThongNoel extends Npc {

    static final int CHUONG = 1459, QUA_CHAU = 1460, NGOI_SAO = 1461, DAY_KIM_TUYEN = 1462, MOC_TREO = 1463;
    static final int NR_1 = 14, NR_2 = 15, NR_3 = 16, GEM_NR = 5;
    public static final int CAY_THONG_VANG = 2141;
    static final int MAP_BANG_GIA = nro.models.database.Dot169Migration.CANH_DONG; // không dùng 152: phó bản Khí Gas Hủy Diệt
    static final int MENU_QUA_CHAU = 7_900_001, MENU_NGOC_RONG = 7_900_002;
    static final int[][] NEED_QUA_CHAU = {{CHUONG, 30}, {QUA_CHAU, 30}, {NGOI_SAO, 30}, {DAY_KIM_TUYEN, 2}, {MOC_TREO, 1}};
    static final int[][] NEED_NGOC_RONG = {{NR_1, 1}, {NR_2, 1}, {NR_3, 1}};
    /** {lượt, hệ số exp, số giờ} */
    static final int[][] MOC = {{100, 2, 12}, {200, 3, 24}, {500, 3, 72}};

    private static volatile int luot = -1;
    private static volatile int mult = 1;
    private static volatile long until = 0;

    public CayThongNoel(int mapId, int status, int cx, int cy, int tempId, int avatar) {
        super(mapId, status, cx, cy, tempId, avatar);
    }

    /** Effect 72 (cây thông sao vàng, nơ đỏ) vẽ tại chỗ NPC Cây thông trên bản đồ: chuỗi "mã.lớp.x.y" cho phần eff của thông tin map. */
    public static java.util.List<String> mapEffects(nro.models.map.Map map) {
        java.util.List<String> out = new java.util.ArrayList<>();
        if (map != null && map.npcs != null) {
            for (Npc n : map.npcs) {
                if (n instanceof CayThongNoel) {
                    out.add(EFFECT + ".2." + n.cx + "." + n.cy);
                }
            }
        }
        return out;
    }

    static final int EFFECT = 72;

    /** Hệ số exp toàn máy chủ đang có (1 = không có). */
    public static int expMult() {
        load();
        return System.currentTimeMillis() < until ? mult : 1;
    }

    @Override
    public void openBaseMenu(Player player) {
        if (!canOpenNpc(player)) {
            return;
        }
        load();
        StringBuilder sb = new StringBuilder("Đang có " + luot + " lượt trang trí");
        for (int[] m : MOC) {
            sb.append("\nTrang trí ").append(m[0]).append(" lượt sẽ tặng: x").append(m[1]).append(" exp toàn máy chủ ").append(m[2]).append(" giờ");
        }
        if (System.currentTimeMillis() < until) {
            sb.append("\nĐang x").append(mult).append(" exp toàn máy chủ, còn ").append((until - System.currentTimeMillis()) / 60_000).append(" phút");
        }
        createOtherMenu(player, ConstNpc.BASE_MENU, sb.toString(), "Trang trí\nQuả châu", "Trang trí\nNgọc Rồng 1\nsao", "Vùng đất\nbăng giá\nSự kiện Noel", "Đóng");
    }

    @Override
    public void confirmMenu(Player player, int select) {
        if (!canOpenNpc(player)) {
            return;
        }
        int menu = player.idMark.getIndexMenu();
        if (player.idMark.isBaseMenu()) {
            switch (select) {
                case 0 -> ask(player, MENU_QUA_CHAU, NEED_QUA_CHAU, 0);
                case 1 -> ask(player, MENU_NGOC_RONG, NEED_NGOC_RONG, GEM_NR);
                case 2 -> {
                    Item cay = InventoryService.gI().findItemBag(player, CAY_THONG_VANG);
                    if (cay == null || !cay.isNotNullItem()) {
                        npcChat(player, "Cần 1 Cây thông vàng");
                    } else {
                        ChangeMapService.gI().changeMapBySpaceShip(player, MAP_BANG_GIA, -1, -1);
                    }
                }
                default -> {
                }
            }
        } else if ((menu == MENU_QUA_CHAU || menu == MENU_NGOC_RONG) && select == 0) {
            boolean qc = menu == MENU_QUA_CHAU;
            decorate(player, qc ? NEED_QUA_CHAU : NEED_NGOC_RONG, qc ? 0 : GEM_NR);
        }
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

    private static boolean enough(Player pl, int[][] need, int gem) {
        for (int[] r : need) {
            if (count(pl, r[0]) < r[1]) {
                return false;
            }
        }
        return pl.inventory.gem >= gem;
    }

    private void ask(Player pl, int menu, int[][] need, int gem) {
        StringBuilder sb = new StringBuilder("|2|Để trang trí cần");
        for (int[] r : need) {
            int have = Math.min(count(pl, r[0]), r[1]);
            sb.append("\n|").append(have >= r[1] ? 1 : 7).append("|").append(ItemService.gI().getTemplate(r[0]).name).append(" ").append(have).append("/").append(r[1]);
        }
        if (gem > 0) {
            sb.append("\n|").append(pl.inventory.gem >= gem ? 1 : 7).append("|Giá ngọc: ").append(gem);
        }
        if (enough(pl, need, gem)) {
            createOtherMenu(pl, menu, sb.toString(), "Trang trí", "Từ chối");
        } else {
            createOtherMenu(pl, ConstNpc.IGNORE_MENU, sb.toString(), "Từ chối");
        }
    }

    private void decorate(Player pl, int[][] need, int gem) {
        if (!enough(pl, need, gem)) {
            Service.gI().sendThongBao(pl, "Không đủ vật phẩm để trang trí");
            return;
        }
        for (int[] r : need) {
            int left = r[1];
            for (Item it : new java.util.ArrayList<>(pl.inventory.itemsBag)) {
                if (left > 0 && it.isNotNullItem() && it.template.id == r[0]) {
                    int n = Math.min(left, it.quantity);
                    InventoryService.gI().subQuantityItemsBag(pl, it, n);
                    left -= n;
                }
            }
        }
        pl.inventory.gem -= gem;
        InventoryService.gI().sendItemBags(pl);
        Service.gI().sendMoney(pl);
        int now = addLuot();
        Service.gI().sendThongBao(pl, "Trang trí thành công, máy chủ đang có " + now + " lượt trang trí");
        for (int[] m : MOC) {
            if (now == m[0]) {
                mult = m[1];
                until = Math.max(until, System.currentTimeMillis()) + m[2] * 3_600_000L;
                save("cay_thong_mult", String.valueOf(mult));
                save("cay_thong_until", String.valueOf(until));
                ServerNotify.gI().notify("Cây thông Noel đã được trang trí " + m[0] + " lượt! Toàn máy chủ được x" + m[1] + " exp trong " + m[2] + " giờ");
            }
        }
    }

    private static synchronized int addLuot() {
        load();
        luot++;
        save("cay_thong_luot", String.valueOf(luot));
        return luot;
    }

    private static synchronized void load() {
        if (luot >= 0) {
            return;
        }
        luot = (int) num("cay_thong_luot");
        mult = (int) Math.max(1, num("cay_thong_mult"));
        until = num("cay_thong_until");
    }

    private static long num(String k) {
        try (java.sql.Connection con = nro.models.data.LocalManager.getConnection();
                java.sql.PreparedStatement ps = con.prepareStatement("select v from season_event_kv where k = ?")) {
            ps.setString(1, k);
            try (java.sql.ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Long.parseLong(rs.getString(1)) : 0;
            }
        } catch (Exception e) {
            return 0;
        }
    }

    private static void save(String k, String v) {
        try {
            nro.models.data.LocalManager.executeUpdate("insert into season_event_kv (k, v) values (?, ?) on duplicate key update v = values(v)", k, v);
        } catch (Exception e) {
            Logger.error("Cây thông Noel: " + e.getMessage() + "\n");
        }
    }
}
