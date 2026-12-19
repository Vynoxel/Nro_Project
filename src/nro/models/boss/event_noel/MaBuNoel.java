package nro.models.boss.event_noel;

import nro.models.boss.Boss;
import nro.models.boss.BossID;
import nro.models.boss.BossesData;
import nro.models.player.Player;
import nro.models.utils.Util;

/**
 * Ma Bư Noel (Noel 2026, theo diễn đàn và video hướng dẫn): đi quậy các bản đồ Trái Đất, 500.000 HP, mỗi đòn trúng đúng 20.000.
 * Hạ được nhận Cacao nóng và 1 món ngẫu nhiên: Pet Bư Noel (7 ngày), Cờ cây thông (30 ngày) hoặc 1 Ngọc rồng băng.
 */
public class MaBuNoel extends Boss {

    static final int CACAO_NONG = 1959, PET_BU_NOEL = 1953, CO_CAY_THONG = 822, NGOC_BANG_1 = 925, NGOC_BANG_7 = 931;
    static final long DAME_PER_HIT = 20_000;

    public MaBuNoel() throws Exception {
        super(BossID.MA_BU_NOEL, BossesData.MA_BU_NOEL);
    }

    @Override
    public synchronized long injured(Player plAtt, long damage, boolean piercing, boolean isMobAttack) {
        return super.injured(plAtt, damage > 0 ? DAME_PER_HIT : 0, true, isMobAttack);
    }

    @Override
    public void reward(Player plKill) {
        NoelReward.give(plKill, CACAO_NONG, 1, 0);
        int r = Util.nextInt(1, 100);
        if (r <= 20) {
            NoelReward.give(plKill, PET_BU_NOEL, 1, 7);
        } else if (r <= 40) {
            NoelReward.give(plKill, CO_CAY_THONG, 1, 30);
        } else {
            NoelReward.give(plKill, Util.nextInt(NGOC_BANG_1, NGOC_BANG_7), 1, 0);
        }
    }
}
