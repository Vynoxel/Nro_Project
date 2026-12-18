package nro.models.npc_list;

import nro.models.consts.ConstNpc;
import nro.models.consts.ConstPlayer;
import nro.models.item.Item;
import nro.models.services.InventoryService;
import nro.models.services.ItemService;
import nro.models.services.Service;
import nro.models.utils.Util;
import nro.models.npc.Npc;
import nro.models.player.Player;
import nro.models.map.service.NpcService;
import nro.models.services.TaskService;
import nro.models.shop.ShopService;

/**
 *
 * @author Việt
 * 
 */

public class Bulma extends Npc {

    public Bulma(int mapId, int status, int cx, int cy, int tempId, int avartar) {
        super(mapId, status, cx, cy, tempId, avartar);
    }

    @Override
    public void openBaseMenu(Player player) {
        if (canOpenNpc(player)) {
            if (!TaskService.gI().checkDoneTaskTalkNpc(player, this)) {
                if (player.gender != 0) {
                    NpcService.gI().createTutorial(player, tempId, this.avartar, "Xin lỗi cưng, chị chỉ bán đồ cho người Trái Đất");
                } else if (!player.inventory.itemsDaBan.isEmpty()) {
                    this.createOtherMenu(player, ConstNpc.BASE_MENU,
                            "Cậu cần trang bị gì cứ đến chỗ tôi nhé", "Cửa\nhàng", CHE_TAO, "Mua lại vật phẩm đã bán");
                } else {
                    this.createOtherMenu(player, ConstNpc.BASE_MENU,
                            "Cậu cần trang bị gì cứ đến chỗ tôi nhé", "Cửa\nhàng", CHE_TAO);
                }
            }
        }
    }

    @Override
    public void confirmMenu(Player player, int select) {
        if (canOpenNpc(player)) {
            if (player.idMark.isBaseMenu()) {
                switch (select) {
                    case 0 -> {
                        //Shop
                        if (player.gender == ConstPlayer.TRAI_DAT) {
                            ShopService.gI().opendShop(player, "BUNMA", true);
                        } else {
                            this.createOtherMenu(player, ConstNpc.IGNORE_MENU, "Xin lỗi cưng, chị chỉ bán đồ cho người Trái Đất", "Đóng");
                        }
                    }
                    case 1 -> this.createOtherMenu(player, MENU_CHE_TAO, "Chế tạo Giáp tập luyện cấp 6 cần:\n- 1 Giáp tập luyện cấp 5\n- "
                            + Util.numberToMoney(GOLD) + " vàng\n\nMặc vào đánh yếu hơn 20%, cởi ra tăng sức đánh 55%.\nHP +15%, KI +15%, giảm 5% sát thương, giáp +50000",
                            "Chế tạo", "Từ chối");
                    case 2 -> {
                        if (!player.inventory.itemsDaBan.isEmpty()) {
                            ShopService.gI().opendShop(player, "ITEMS_DABAN", true);
                        }
                    }
                }
            } else if (player.idMark.getIndexMenu() == MENU_CHE_TAO && select == 0) {
                cheTaoGiapCap6(player);
            }
        }
    }

    static final String CHE_TAO = "Chế tạo\nGiáp Luyện Tập\ncấp 6";
    static final int MENU_CHE_TAO = 3701;
    static final int GIAP_CAP_5 = 2006, GIAP_CAP_6 = 2128;
    static final long GOLD = 500_000_000L;

    private void cheTaoGiapCap6(Player player) {
        Item giap5 = InventoryService.gI().findItemBag(player, GIAP_CAP_5);
        String err = giap5 == null ? "Cậu cần 1 Giáp tập luyện cấp 5 trong hành trang"
                : player.inventory.gold < GOLD ? "Cậu không đủ " + Util.numberToMoney(GOLD) + " vàng"
                : InventoryService.gI().getCountEmptyBag(player) < 1 ? "Hành trang đã đầy" : null;
        if (err != null) {
            this.createOtherMenu(player, ConstNpc.IGNORE_MENU, err, "Đóng");
            return;
        }
        InventoryService.gI().subQuantityItemsBag(player, giap5, 1);
        player.inventory.gold -= GOLD;
        Item giap6 = ItemService.gI().createNewItem((short) GIAP_CAP_6);
        giap6.itemOptions.addAll(ItemService.gI().getMaxOptions((short) GIAP_CAP_6));
        InventoryService.gI().addItemBag(player, giap6);
        InventoryService.gI().sendItemBags(player);
        Service.gI().sendMoney(player);
        this.createOtherMenu(player, ConstNpc.IGNORE_MENU, "Chế tạo thành công Giáp tập luyện cấp 6", "Đóng");
    }
}
