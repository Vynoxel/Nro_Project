package nro.models.boss.event_noel;

import nro.models.boss.Boss;
import nro.models.boss.BossID;
import nro.models.boss.BossesData;
import nro.models.map.ItemMap;
import nro.models.player.Player;
import nro.models.services.ItemService;
import nro.models.services.Service;
import nro.models.utils.Util;

/**
 * Cooler Vàng (Noel 2026, theo diễn đàn): đồ thần linh, 1 - 3 ngọc hồng, Cải trang Cooler vàng (3 - 30 ngày), Phượng hoàng băng
 * (có hạn hoặc vĩnh viễn), 20 Hộp diêm, 1 - 2 Năng lượng tà ác.
 */
public class CoolerVang extends Boss {

    static final int CT_COOLER_VANG = 878, PHUONG_HOANG_BANG = 1443, HOP_DIEM = 1758, TA_AC = 2098;

    public CoolerVang() throws Exception {
        super(BossID.COOLER_VANG, BossesData.COOLER_VANG);
    }

    @Override
    public void reward(Player plKill) {
        if (Util.isTrue(30, 100)) { // trang bị thần linh rơi xuống đất như boss thường
            int x = this.location.x;
            ItemMap it = ItemService.gI().randDoTLBoss(this.zone, 1, x, this.zone.map.yPhysicInTop(x, this.location.y - 24), plKill.id);
            if (it != null) {
                Service.gI().dropItemMap(zone, it);
            }
        }
        if (plKill == null || !plKill.isPl()) {
            return;
        }
        int ruby = Util.nextInt(1, 3);
        plKill.inventory.ruby += ruby;
        Service.gI().sendMoney(plKill);
        NoelReward.give(plKill, HOP_DIEM, 20, 0);
        NoelReward.give(plKill, TA_AC, Util.nextInt(1, 2), 0);
        if (Util.isTrue(30, 100)) {
            NoelReward.give(plKill, CT_COOLER_VANG, 1, Util.nextInt(3, 30));
        }
        if (Util.isTrue(10, 100)) {
            NoelReward.give(plKill, PHUONG_HOANG_BANG, 1, Util.isTrue(5, 100) ? 0 : Util.nextInt(3, 30));
        }
        Service.gI().sendThongBao(plKill, "Bạn nhận được " + ruby + " ngọc hồng");
    }
}
