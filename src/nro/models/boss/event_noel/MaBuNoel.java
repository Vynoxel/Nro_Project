package nro.models.boss.event_noel;

import nro.models.boss.Boss;
import nro.models.boss.BossID;
import nro.models.boss.BossesData;
import nro.models.player.Player;
import nro.models.utils.Util;

/** Ma Bư Noel (Noel 2026, theo diễn đàn): xuất hiện ở các bản đồ Trái Đất, hạ được nhận Cacao nóng. */
public class MaBuNoel extends Boss {

    static final int CACAO_NONG = 1959;

    public MaBuNoel() throws Exception {
        super(BossID.MA_BU_NOEL, BossesData.MA_BU_NOEL);
    }

    @Override
    public void reward(Player plKill) {
        NoelReward.give(plKill, CACAO_NONG, Util.nextInt(1, 3), 0);
    }
}
