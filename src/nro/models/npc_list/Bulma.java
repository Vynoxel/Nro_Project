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
                    case 1 -> this.createOtherMenu(player, MENU_CHE_TAO, "Chế tạo Giáp tập luyện cấp 6 cần:\n- " + NEED + " Giáp tập luyện cấp 5\n- "
                            + GEM / 1000 + " k ngọc\nTỉ lệ thành công " + RATE + "%, thất bại mất hết nguyên liệu",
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
    static final int NEED = 3, RATE = 50;
    static final long GEM = 10_000L;

    private void cheTaoGiapCap6(Player player) {
        java.util.List<Item> giap5 = player.inventory.itemsBag.stream().filter(it -> it.isNotNullItem() && it.template.id == GIAP_CAP_5).toList();
        int have = giap5.stream().mapToInt(it -> it.quantity).sum();
        String err = have < NEED ? "Cậu cần " + NEED + " Giáp tập luyện cấp 5 trong hành trang (đang có " + have + ")"
                : player.inventory.gem < GEM ? "Cậu không đủ " + GEM / 1000 + " k ngọc"
                : InventoryService.gI().getCountEmptyBag(player) < 1 ? "Hành trang đã đầy" : null;
        if (err != null) {
            this.createOtherMenu(player, ConstNpc.IGNORE_MENU, err, "Đóng");
            return;
        }
        int left = NEED;
        for (Item it : giap5) {
            int n = Math.min(left, it.quantity);
            InventoryService.gI().subQuantityItemsBag(player, it, n);
            if ((left -= n) == 0) {
                break;
            }
        }
        player.inventory.gem -= GEM;
        boolean ok = Util.isTrue(RATE, 100);
        if (ok) {
            Item giap6 = ItemService.gI().createNewItem((short) GIAP_CAP_6);
            giap6.itemOptions.addAll(ItemService.gI().getMaxOptions((short) GIAP_CAP_6));
            InventoryService.gI().addItemBag(player, giap6);
        }
        InventoryService.gI().sendItemBags(player);
        Service.gI().sendMoney(player);
        this.createOtherMenu(player, ConstNpc.IGNORE_MENU, ok ? "Chế tạo thành công Giáp tập luyện cấp 6" : "Chế tạo thất bại, nguyên liệu đã mất", "Đóng");
    }
}
