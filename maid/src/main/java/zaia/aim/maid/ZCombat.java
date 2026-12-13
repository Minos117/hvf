package zaia.aim.maid;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.google.common.collect.ImmutableMap;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.entity.ShootResult;
import com.tacz.guns.api.item.IGun;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** One combat behaviour for every ZAIA combat task: shoots with TACZ guns, swings melee weapons, switches by range. */
public class ZCombat extends Behavior<EntityMaid> {
    public enum Mode { GUN, MELEE, AUTO }

    private final Mode mode;
    private static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();
    private int meleeCd, switchCd, moveCd, logCd, redrawCd;

    public ZCombat(Mode mode) {
        super(ImmutableMap.of(MemoryModuleType.ATTACK_TARGET, MemoryStatus.VALUE_PRESENT), 1200);
        this.mode = mode;
    }

    static LivingEntity target(EntityMaid m) {
        return m.getBrain().getMemory(MemoryModuleType.ATTACK_TARGET).filter(LivingEntity::isAlive).orElse(null);
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, EntityMaid m) {
        return target(m) != null;
    }

    @Override
    protected boolean canStillUse(ServerLevel level, EntityMaid m, long time) {
        return target(m) != null;
    }

    @Override
    protected void start(ServerLevel level, EntityMaid m, long time) {
        LivingEntity t = target(m);
        if (t != null) {
            pickWeapon(m, m.distanceTo(t), true);
            if (MaidUtil.isGun(m.getMainHandItem())) IGunOperator.fromLivingEntity(m).draw(m::getMainHandItem);
            redrawCd = 30;
        }
    }

    @Override
    protected void stop(ServerLevel level, EntityMaid m, long time) {
        if (MaidUtil.isGun(m.getMainHandItem())) {
            IGunOperator op = IGunOperator.fromLivingEntity(m);
            if (op.getSynIsAiming()) op.aim(false);
        }
    }

    @Override
    protected void tick(ServerLevel level, EntityMaid m, long time) {
        LivingEntity t = target(m);
        if (t == null) return;
        if (switchCd > 0) switchCd--;
        if (meleeCd > 0) meleeCd--;
        if (moveCd > 0) moveCd--;
        if (redrawCd > 0) redrawCd--;
        double d = m.distanceTo(t);
        pickWeapon(m, d, false);
        m.getLookControl().setLookAt(t, 30f, 30f);
        if (MaidUtil.isGun(m.getMainHandItem())) gunTick(m, t, d); else meleeTick(m, t, d);
    }

    private void pickWeapon(EntityMaid m, double d, boolean force) {
        boolean gun = MaidUtil.isGun(m.getMainHandItem());
        switch (mode) {
            case GUN -> MaidUtil.hold(m, MaidUtil::isGun);
            case MELEE -> MaidUtil.hold(m, MaidUtil::isMelee);
            case AUTO -> {
                if (!force && switchCd > 0) return;
                boolean hasGun = MaidUtil.has(m, MaidUtil::isGun);
                boolean hasMelee = MaidUtil.has(m, MaidUtil::isMelee);
                if (gun && d < 3 && hasMelee) { MaidUtil.hold(m, MaidUtil::isMelee); switchCd = 40; }
                else if (!gun && (d > 6 || !hasMelee) && hasGun) { MaidUtil.hold(m, MaidUtil::isGun); switchCd = 40; }
                else if (!gun && !MaidUtil.isMelee(m.getMainHandItem())) {
                    if (!MaidUtil.hold(m, MaidUtil::isMelee)) MaidUtil.hold(m, MaidUtil::isGun);
                }
            }
        }
    }

    private void gunTick(EntityMaid m, LivingEntity t, double d) {
        ItemStack gun = m.getMainHandItem();
        IGun ig = IGun.getIGunOrNull(gun);
        if (ig == null) return;
        IGunOperator op = IGunOperator.fromLivingEntity(m);

        if (MaidUtil.FREE_AMMO && ig.getCurrentAmmoCount(gun) <= 0) refill(ig, gun);

        double dx = t.getX() - m.getX(), dz = t.getZ() - m.getZ();
        double dy = (t.getEyeY() - 0.15) - m.getEyeY();
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        m.setYRot(yaw);
        m.setYHeadRot(yaw);
        m.setXRot(pitch);

        if (d > 12 && !op.getSynIsAiming()) op.aim(true);
        else if (d <= 9 && op.getSynIsAiming()) op.aim(false);

        ShootResult r = op.shoot(() -> pitch, () -> yaw);
        if (!r.name().equals("SUCCESS") && !r.name().equals("COOL_DOWN") && !r.name().equals("IS_BOLTING") && !r.name().equals("IS_RELOADING") && !r.name().equals("IS_DRAWING") && logCd-- <= 0) {
            logCd = 100;
            LOG.warn("[ZAIA maid] shoot result {} gun={} ammo={}", r.name(), ig.getGunId(gun), ig.getCurrentAmmoCount(gun));
        }
        switch (r.name()) {
            case "NOT_DRAW" -> { if (redrawCd == 0) { redrawCd = 30; op.draw(m::getMainHandItem); } }
            case "NEED_BOLT" -> op.bolt();
            case "UNKNOWN_FAIL" -> { if (redrawCd == 0) { redrawCd = 30; op.draw(m::getMainHandItem); } if (MaidUtil.FREE_AMMO) refill(ig, gun); }
            case "NO_AMMO" -> { if (MaidUtil.FREE_AMMO) refill(ig, gun); else op.reload(); }
            default -> { }
        }

        if (moveCd == 0) {
            moveCd = 10;
            if (d > 18) BehaviorUtils.setWalkAndLookTargetMemories(m, t, 0.7f, 12);
            else if (d < 5) {
                Vec3 away = DefaultRandomPos.getPosAway(m, 8, 4, t.position());
                if (away != null) BehaviorUtils.setWalkAndLookTargetMemories(m, net.minecraft.core.BlockPos.containing(away), 0.8f, 1);
            }
        }
    }

    private static void refill(IGun ig, ItemStack gun) {
        TimelessAPI.getCommonGunIndex(ig.getGunId(gun)).ifPresent(idx -> {
            ig.setCurrentAmmoCount(gun, idx.getGunData().getAmmoAmount());
            ig.setBulletInBarrel(gun, true);
        });
    }

    private void meleeTick(EntityMaid m, LivingEntity t, double d) {
        if (d > 2.3) {
            if (moveCd == 0) { moveCd = 5; BehaviorUtils.setWalkAndLookTargetMemories(m, t, 0.8f, 1); }
        } else if (meleeCd == 0) {
            m.swing(InteractionHand.MAIN_HAND);
            m.doHurtTarget(t);
            meleeCd = 14;
        }
    }
}
