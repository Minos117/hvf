package zaia.aim.maid;

import com.github.tartaricacid.touhoulittlemaid.api.task.IAttackTask;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.google.common.collect.Lists;
import com.mojang.datafixers.util.Pair;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.StartAttacking;
import net.minecraft.world.entity.ai.behavior.StopAttackingIfTargetInvalid;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

import java.util.List;
import java.util.Optional;

/** Gun / melee / bodyguard / hunter tasks. They differ only in weapon choice and in who counts as a target. */
public class ZCombatTask implements IAttackTask {
    public enum Kind { GUN, MELEE, GUARD, HUNT, ALL }

    private final Kind kind;
    private final ResourceLocation uid;
    private final Item icon;

    public ZCombatTask(Kind kind, String path, Item icon) {
        this.kind = kind;
        this.uid = new ResourceLocation("zaiaaim", path);
        this.icon = icon;
    }

    @Override public ResourceLocation getUid() { return uid; }
    @Override public ItemStack getIcon() { return new ItemStack(icon); }
    @Override public SoundEvent getAmbientSound(EntityMaid maid) { return SoundEvents.PLAYER_ATTACK_SWEEP; }

    private ZCombat.Mode mode() {
        return switch (kind) {
            case GUN -> ZCombat.Mode.GUN;
            case MELEE -> ZCombat.Mode.MELEE;
            default -> ZCombat.Mode.AUTO;
        };
    }

    /** TLM scans for targets only inside this box (default = small restrict radius). Widen it unless a home is set. */
    @Override
    public net.minecraft.world.phys.AABB searchDimension(EntityMaid m) {
        if (m.isHomeModeEnable()) return IAttackTask.super.searchDimension(m);
        double r = kind == Kind.MELEE ? 16 : 32;
        return m.getBoundingBox().inflate(r, 10, r);
    }

    private static final org.slf4j.Logger LOG = com.mojang.logging.LogUtils.getLogger();

    private boolean ready(EntityMaid m) {
        boolean r = ready0(m);
        if (m.tickCount % 100 == 0) {
            LOG.info("[ZAIA maid] task={} ready={} hand={} sitting={} home={} activities={}", uid.getPath(), r,
                    m.getMainHandItem().getItem(), m.isMaidInSittingPose(), m.isHomeModeEnable(), m.getBrain().getActiveActivities());
        }
        return r;
    }

    private boolean ready0(EntityMaid m) {
        return switch (kind) {
            case GUN -> MaidUtil.hold(m, MaidUtil::isGun);
            case MELEE -> MaidUtil.hold(m, MaidUtil::isMelee);
            default -> MaidUtil.isGun(m.getMainHandItem()) || MaidUtil.isMelee(m.getMainHandItem())
                    || MaidUtil.hold(m, MaidUtil::isGun) || MaidUtil.hold(m, MaidUtil::isMelee);
        };
    }

    private static boolean huntable(EntityMaid m, LivingEntity t) {
        if (!(t instanceof Animal a) || a.isBaby() || a.hasCustomName()) return false;
        return !(a instanceof TamableAnimal ta && ta.isTame());
    }

    @Override
    public boolean canAttack(EntityMaid maid, LivingEntity target) {
        if (kind == Kind.HUNT && huntable(maid, target)) return true;
        return IAttackTask.super.canAttack(maid, target);
    }

    private Optional<? extends LivingEntity> findTarget(EntityMaid m) {
        Optional<? extends LivingEntity> res = findTarget0(m);
        if (m.tickCount % 100 == 0) LOG.info("[ZAIA maid] task={} target={}", uid.getPath(), res.map(e -> e.getType().toString()).orElse("none"));
        return res;
    }

    private Optional<? extends LivingEntity> findTarget0(EntityMaid m) {
        if ((kind == Kind.GUARD || kind == Kind.ALL) && !m.isHomeModeEnable()) {
            LivingEntity owner = m.getOwner();
            if (owner != null) {
                LivingEntity a = owner.getLastHurtByMob();
                if (a != null && a.isAlive() && a != m && canAttack(m, a)) return Optional.of(a);
                LivingEntity b = owner.getLastHurtMob();
                if (b != null && b.isAlive() && owner.tickCount - owner.getLastHurtMobTimestamp() < 100 && canAttack(m, b)) return Optional.of(b);
            }
        }
        Optional<? extends LivingEntity> hostile = IAttackTask.findFirstValidAttackTarget(m);
        if (hostile.isPresent() || kind != Kind.HUNT) return hostile;
        LivingEntity best = null;
        double bd = Double.MAX_VALUE;
        for (Animal a : m.level().getEntitiesOfClass(Animal.class, m.getBoundingBox().inflate(20, 8, 20), e -> e.isAlive() && canAttack(m, e) && m.hasLineOfSight(e))) {
            double d = a.distanceToSqr(m);
            if (d < bd) { bd = d; best = a; }
        }
        return Optional.ofNullable(best);
    }

    @Override
    public List<Pair<Integer, BehaviorControl<? super EntityMaid>>> createBrainTasks(EntityMaid maid) {
        double far = kind == Kind.MELEE ? 24 : 40;
        BehaviorControl<EntityMaid> start = StartAttacking.create(this::ready, this::findTarget);
        BehaviorControl<EntityMaid> stop = StopAttackingIfTargetInvalid.create(
                (LivingEntity t) -> !canAttack(maid, t) || t.distanceToSqr(maid) > far * far);
        List<Pair<Integer, BehaviorControl<? super EntityMaid>>> list = Lists.newArrayList(
                Pair.of(5, start), Pair.of(5, stop), Pair.of(5, new ZCombat(mode())));
        if (kind == Kind.HUNT) list.add(Pair.of(6, new ZCollect()));
        if (kind == Kind.GUARD || kind == Kind.ALL) list.add(Pair.of(6, new ZFollow()));
        if (kind == Kind.ALL) {
            list.add(Pair.of(6, new ZWork(ZWork.Mode.BOTH)));
            list.add(Pair.of(7, new ZCollect()));
        }
        return list;
    }

    @Override
    public boolean isWeapon(EntityMaid maid, ItemStack stack) {
        return switch (kind) {
            case GUN -> MaidUtil.isGun(stack);
            case MELEE -> MaidUtil.isMelee(stack);
            default -> MaidUtil.isGun(stack) || MaidUtil.isMelee(stack);
        };
    }
}
