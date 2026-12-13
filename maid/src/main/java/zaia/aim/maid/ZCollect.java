package zaia.aim.maid;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.google.common.collect.ImmutableMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.item.ItemEntity;

/** Walks to dropped items nearby (loot from hunting, logs, ore) so the maid's normal pickup can take them. */
public class ZCollect extends Behavior<EntityMaid> {
    static final String KEY = "zaia_collect_until";
    private ItemEntity item;
    private int cd;

    public ZCollect() {
        super(ImmutableMap.of(MemoryModuleType.ATTACK_TARGET, MemoryStatus.VALUE_ABSENT), 200);
    }

    private ItemEntity find(EntityMaid m) {
        ItemEntity best = null;
        double bd = Double.MAX_VALUE;
        for (ItemEntity e : m.level().getEntitiesOfClass(ItemEntity.class, m.getBoundingBox().inflate(10, 4, 10),
                e -> e.isAlive() && !e.hasPickUpDelay())) {
            double d = e.distanceToSqr(m);
            if (d < bd) { bd = d; best = e; }
        }
        return best;
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, EntityMaid m) {
        if (!m.isPickup() || m.isMaidInSittingPose()) return false;
        if (m.getPersistentData().getLong(ZWork.KEY) > level.getGameTime()) return false;
        if (cd > 0) { cd--; return false; }
        cd = 20;
        item = find(m);
        return item != null;
    }

    @Override
    protected boolean canStillUse(ServerLevel level, EntityMaid m, long time) {
        return item != null && item.isAlive() && m.distanceToSqr(item) > 1.5;
    }

    @Override
    protected void tick(ServerLevel level, EntityMaid m, long time) {
        m.getPersistentData().putLong(KEY, time + 10);
        if (item != null) BehaviorUtils.setWalkAndLookTargetMemories(m, item, 0.85f, 1);
    }

    @Override
    protected void stop(ServerLevel level, EntityMaid m, long time) {
        item = null;
        m.getPersistentData().putLong(KEY, 0);
    }
}
