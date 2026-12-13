package zaia.aim.maid;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.google.common.collect.ImmutableMap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;

/** Bodyguard: stay near the owner when nothing is being fought. */
public class ZFollow extends Behavior<EntityMaid> {
    public ZFollow() {
        super(ImmutableMap.of(MemoryModuleType.ATTACK_TARGET, MemoryStatus.VALUE_ABSENT), 400);
    }

    private static LivingEntity owner(EntityMaid m) {
        return m.isHomeModeEnable() ? null : m.getOwner();
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, EntityMaid m) {
        LivingEntity o = owner(m);
        return o != null && !m.isMaidInSittingPose() && o.level() == m.level() && m.distanceToSqr(o) > 64;
    }

    @Override
    protected boolean canStillUse(ServerLevel level, EntityMaid m, long time) {
        LivingEntity o = owner(m);
        return o != null && o.level() == m.level() && m.distanceToSqr(o) > 16;
    }

    @Override
    protected void tick(ServerLevel level, EntityMaid m, long time) {
        LivingEntity o = owner(m);
        if (o != null) BehaviorUtils.setWalkAndLookTargetMemories(m, o, 0.85f, 3);
    }
}
