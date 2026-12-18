package nro.models.boss.event_noel;

import nro.models.item.Item;
import nro.models.player.Player;
import nro.models.services.Event2026Service;
import nro.models.services.InventoryService;
import nro.models.services.Service;

/** Quà boss Noel 2026: vào thẳng hành trang người hạ boss (đầy thì báo). */
final class NoelReward {

    private NoelReward() {
    }

    static void give(Player pl, int itemId, int qty, int days) {
        if (pl == null || !pl.isPl()) {
            return;
        }
        if (InventoryService.gI().getCountEmptyBag(pl) <= 0) {
            Service.gI().sendThongBao(pl, "Hành trang đầy, không nhận được quà boss");
            return;
        }
        Item it = Event2026Service.gI().createItem(itemId, qty, days);
        InventoryService.gI().addItemBag(pl, it);
        InventoryService.gI().sendItemBags(pl);
        Service.gI().sendThongBao(pl, "Bạn nhận được " + (qty > 1 ? "x" + qty + " " : "") + it.template.name);
    }
}
