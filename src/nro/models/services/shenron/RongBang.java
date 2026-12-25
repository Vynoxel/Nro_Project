package nro.models.services.shenron;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import nro.models.item.Item;
import nro.models.map.Zone;
import nro.models.map.service.NpcService;
import nro.models.network.Message;
import nro.models.player.Player;
import nro.models.server.Client;
import nro.models.services.Event2026Service;
import nro.models.services.IntrinsicService;
import nro.models.services.InventoryService;
import nro.models.services.ItemService;
import nro.models.services.SeasonEventService;
import nro.models.services.Service;
import nro.models.utils.Logger;
import nro.models.utils.Util;

/**
 * Rồng Thần Băng (sự kiện Noel 2026 "Điều ước đêm đông", theo diễn đàn): đủ 7 viên Ngọc rồng băng 1 - 7 sao thì gọi rồng, ban 1 trong 7 điều ước.
 * Tối đa 30 lần gọi / ngày. Điều ước 6 (1.200 ngọc hồng): từ 60 tỷ sức mạnh, đã ước trên 20 bộ, 1 lần cả sự kiện.
 * Điều ước 7 (cập nhật 26/12): giảm 200 triệu sức mạnh, cần trên 40 tỷ sức mạnh như điều ước 7 của Rồng Xương.
 * Hình rồng: lệnh gọi rồng loại 1 của client (Rồng Băng, hiệu ứng 25 gốc).
 */
public class RongBang {

    public static final int NGOC_1_SAO = 925, NGOC_7_SAO = 931;
    public static final int MENU_SUMMON = 31720400, MENU_WISH = 31720401, MENU_CONFIRM = 31720402;
    private static final int GIANG_SINH = 4;
    private static final long WAIT_MS = 5 * 60_000L;
    private static final int MAX_PER_DAY = 30, RUBY = 1200, RUBY_NEED_WISH = 20;
    private static final long RUBY_POWER = 60_000_000_000L, INTRINSIC_POWER = 10_000_000_000L,
            REDUCE_MIN_POWER = 40_000_000_000L, REDUCE_POWER = 200_000_000L;
    private static final int CT_BLACK_GOHAN_ROSE = 883, DEO_LUNG_KEO_NOEL = 1760;

    private static final String SAY = "Ta sẽ ban cho ngươi một điều ước, ngươi có 5 phút, hãy chọn đi:\n"
            + "1) Đổi kỹ năng 3 và 4 của đệ tử\n"
            + "2) Đổi nội tại của sư phụ (từ 10 tỷ sức mạnh)\n"
            + "3) Cải trang Siêu Thần (90 ngày)\n"
            + "4) Cải trang Black Gohan Rose (90 ngày)\n"
            + "5) Đeo lưng Kẹo Noel (15 - 30 ngày, có cơ hội vĩnh viễn)\n"
            + "6) 1.200 ngọc hồng (từ 60 tỷ sức mạnh, đã ước trên 20 lần, 1 lần cả sự kiện)\n"
            + "7) Giảm 200 triệu sức mạnh bản thân (yêu cầu trên 40 tỷ sức mạnh)";

    private static class State {

        Zone zone;
        int x, y;
        long appear;
        int wish = -1;
    }

    private static final Map<Long, State> dragons = new ConcurrentHashMap<>();

    public static boolean isNgocBang(int id) {
        return id >= NGOC_1_SAO && id <= NGOC_7_SAO;
    }

    public static void openSummon(Player pl) {
        NpcService.gI().createMenuConMeo(pl, MENU_SUMMON, -1, "Bạn có muốn gọi Rồng Thần Băng không?", "Đồng ý", "Từ chối");
    }

    public static void summon(Player pl) {
        if (!SeasonEventService.gI().isActive(GIANG_SINH)) {
            Service.gI().sendThongBao(pl, "Chỉ gọi được Rồng Thần Băng trong sự kiện Giáng sinh");
            return;
        }
        int map = pl.zone.map.mapId;
        if (map == 0 || map == 7 || map == 14 || map == 21 || map == 22 || map == 23) {
            Service.gI().sendThongBao(pl, "Không thể gọi rồng ở đây");
            return;
        }
        if (dragons.containsKey(pl.id) || pl.isShenronAppear || pl.shenronEvent != null) {
            Service.gI().sendThongBao(pl, "Không thể thực hiện");
            return;
        }
        for (int i = NGOC_1_SAO; i <= NGOC_7_SAO; i++) {
            if (InventoryService.gI().findItemBag(pl, i) == null) {
                Service.gI().sendThongBao(pl, "Bạn còn thiếu 1 viên " + ItemService.gI().getTemplate(i).name);
                return;
            }
        }
        if (SeasonEventService.gI().takeDaily(pl, "rong_bang", MAX_PER_DAY, 1) <= 0) {
            Service.gI().sendThongBao(pl, "Mỗi ngày chỉ gọi được Rồng Thần Băng " + MAX_PER_DAY + " lần");
            return;
        }
        for (int i = NGOC_1_SAO; i <= NGOC_7_SAO; i++) {
            InventoryService.gI().subQuantityItemsBag(pl, InventoryService.gI().findItemBag(pl, i), 1);
        }
        InventoryService.gI().sendItemBags(pl);
        State st = new State();
        st.zone = pl.zone;
        st.x = pl.location.x;
        st.y = pl.location.y;
        st.appear = System.currentTimeMillis();
        dragons.put(pl.id, st);
        sendDragon(pl, st, true);
        menu(pl);
    }

    private static void sendDragon(Player pl, State st, boolean appear) {
        try {
            Message msg = new Message(-83);
            msg.writer().writeByte(appear ? 0 : 1);
            if (appear) {
                st.zone.shenronType = -1; // hình gốc hiệu ứng 25 (Rồng Băng)
                msg.writer().writeShort(st.zone.map.mapId);
                msg.writer().writeShort(st.zone.map.bgId);
                msg.writer().writeByte(st.zone.zoneId);
                msg.writer().writeInt((int) pl.id);
                msg.writer().writeUTF("null");
                msg.writer().writeShort(st.x);
                msg.writer().writeShort(st.y);
                msg.writer().writeByte(1);
                pl.isShenronAppear = true;
            }
            Service.gI().sendMessAllPlayerInMap(pl, msg);
            msg.cleanup();
        } catch (Exception ignored) {
        }
    }

    private static void menu(Player pl) {
        NpcService.gI().createMenuRongThieng(pl, MENU_WISH, SAY, "Điều\nước 1", "Điều\nước 2", "Điều\nước 3", "Điều\nước 4", "Điều\nước 5", "Điều\nước 6", "Điều\nước 7");
    }

    /** Menu con mèo (gọi rồng) và rồng thiêng (chọn điều ước). Trả về true nếu đúng menu Rồng Thần Băng. */
    public static boolean confirmMenu(Player pl, int menu, int select) {
        switch (menu) {
            case MENU_SUMMON -> {
                if (select == 0) {
                    summon(pl);
                }
                return true;
            }
            case MENU_WISH, MENU_CONFIRM -> {
                State st = dragons.get(pl.id);
                if (st == null) {
                    return true;
                }
                if (System.currentTimeMillis() - st.appear > WAIT_MS) {
                    leave(pl, "Hết giờ rồi, ta đi đây...");
                    return true;
                }
                if (menu == MENU_WISH) {
                    if (select >= 0 && select < 7) {
                        st.wish = select + 1;
                        NpcService.gI().createMenuRongThieng(pl, MENU_CONFIRM, "Ngươi có chắc muốn ước ?", "Điều\nước " + st.wish, "Từ chối");
                    }
                } else if (select == 0) {
                    doWish(pl, st);
                } else {
                    menu(pl);
                }
                return true;
            }
            default -> {
                return false;
            }
        }
    }

    private static void doWish(Player pl, State st) {
        switch (st.wish) {
            case 1 -> {
                if (pl.pet == null || pl.pet.playerSkill.skills.size() < 4) {
                    Service.gI().sendThongBao(pl, "Đệ tử của ngươi chưa có đủ 4 kỹ năng");
                    menu(pl);
                    return;
                }
                pl.pet.openSkill3();
                pl.pet.openSkill4();
                Service.gI().sendThongBao(pl, "Đệ tử đã được đổi kỹ năng 3 và 4");
            }
            case 2 -> {
                if (pl.nPoint.power < INTRINSIC_POWER) {
                    Service.gI().sendThongBao(pl, "Cần từ 10 tỷ sức mạnh để đổi nội tại");
                    menu(pl);
                    return;
                }
                IntrinsicService.gI().doinoitai(pl);
            }
            case 3, 4, 5 -> {
                if (InventoryService.gI().getCountEmptyBag(pl) <= 0) {
                    Service.gI().sendThongBao(pl, "Hành trang đã đầy");
                    menu(pl);
                    return;
                }
                Item it = st.wish == 3 ? Event2026Service.gI().createItem(sieuThan(pl.gender), 1, 90)
                        : st.wish == 4 ? Event2026Service.gI().createItem(CT_BLACK_GOHAN_ROSE, 1, 90)
                        : Event2026Service.gI().createItem(DEO_LUNG_KEO_NOEL, 1, Util.isTrue(5, 100) ? 0 : Util.nextInt(15, 30));
                InventoryService.gI().addItemBag(pl, it);
                InventoryService.gI().sendItemBags(pl);
                Service.gI().sendThongBao(pl, "Bạn nhận được " + it.template.name);
            }
            case 6 -> {
                if (pl.nPoint.power < RUBY_POWER) {
                    Service.gI().sendThongBao(pl, "Cần từ 60 tỷ sức mạnh");
                    menu(pl);
                    return;
                }
                if (kv(pl, "wish") <= RUBY_NEED_WISH) {
                    Service.gI().sendThongBao(pl, "Cần đã ước trên " + RUBY_NEED_WISH + " lần (hiện " + kv(pl, "wish") + ")");
                    menu(pl);
                    return;
                }
                if (kv(pl, "ruby") > 0) {
                    Service.gI().sendThongBao(pl, "Ngươi đã nhận điều ước này rồi");
                    menu(pl);
                    return;
                }
                setKv(pl, "ruby", 1);
                pl.inventory.ruby += RUBY;
                Service.gI().sendMoney(pl);
                Service.gI().sendThongBao(pl, "Bạn nhận được " + Util.numberToMoney(RUBY) + " ngọc hồng");
            }
            case 7 -> {
                if (pl.nPoint.power <= REDUCE_MIN_POWER) {
                    Service.gI().sendThongBao(pl, "Cần trên 40 tỷ sức mạnh");
                    menu(pl);
                    return;
                }
                pl.nPoint.power -= REDUCE_POWER;
                Service.gI().point(pl);
                Service.gI().sendThongBao(pl, "Sức mạnh của bạn đã giảm " + Util.numberToMoney(REDUCE_POWER));
            }
            default -> {
                return;
            }
        }
        setKv(pl, "wish", kv(pl, "wish") + 1);
        leave(pl, "Điều ước " + st.wish + " của các con đã được thực hiện...tạm biệt");
    }

    /** Cải trang Siêu Thần theo hành tinh: Trái Đất 905, Namếc 907, Xayda 911. */
    private static int sieuThan(int gender) {
        return gender == 1 ? 907 : gender == 2 ? 911 : 905;
    }

    /** Đếm theo nhân vật, giữ qua khởi động lại (bảng season_event_kv): số lần ước, đã nhận ngọc hồng. */
    private static int kv(Player pl, String k) {
        try (java.sql.Connection con = nro.models.data.LocalManager.getConnection();
                java.sql.PreparedStatement ps = con.prepareStatement("select v from season_event_kv where k = ?")) {
            ps.setString(1, "rong_bang_" + k + "_" + pl.id);
            try (java.sql.ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Integer.parseInt(rs.getString(1)) : 0;
            }
        } catch (Exception e) {
            return 0;
        }
    }

    private static void setKv(Player pl, String k, int v) {
        try {
            nro.models.data.LocalManager.executeUpdate("insert into season_event_kv (k, v) values (?, ?) on duplicate key update v = values(v)",
                    "rong_bang_" + k + "_" + pl.id, String.valueOf(v));
        } catch (Exception e) {
            Logger.error("Rồng Thần Băng: " + e.getMessage() + "\n");
        }
    }

    private static void leave(Player pl, String text) {
        State st = dragons.remove(pl.id);
        if (st == null) {
            return;
        }
        Service.gI().sendThongBaoOK(pl, text);
        sendDragon(pl, st, false);
        pl.isShenronAppear = false;
    }

    /** Gọi định kỳ: rồng tự đi sau 5 phút không ước. */
    public static void tick() {
        long now = System.currentTimeMillis();
        for (Map.Entry<Long, State> e : dragons.entrySet()) {
            if (now - e.getValue().appear > WAIT_MS) {
                Player pl = Client.gI().getPlayer(e.getKey());
                if (pl != null) {
                    leave(pl, "Có không ước mất đừng tìm...");
                } else {
                    dragons.remove(e.getKey());
                }
            }
        }
    }
}
