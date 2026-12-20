package zaia.pokeball;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.monster.AbstractSkeleton;
import net.minecraft.world.entity.monster.CrossbowAttackMob;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;

import java.util.EnumSet;

/** non-gun weapons an ally can hold: melee weapons, bows and crossbows */
final class Weapons {
    static boolean isBow(ItemStack s) { return s.getItem() instanceof ProjectileWeaponItem; }

    static double meleeDamage(ItemStack s) {
        return s.getAttributeModifiers(EquipmentSlot.MAINHAND).get(Attributes.ATTACK_DAMAGE).stream().mapToDouble(a -> a.getAmount()).sum();
    }
    static boolean isMelee(ItemStack s) { return !s.isEmpty() && !isBow(s) && !Guns.isGun(s) && meleeDamage(s) > 0; }

    /** anything the weapon slot takes */
    static boolean isWeapon(ItemStack s) { return Guns.isGun(s) || isBow(s) || isMelee(s); }

    static boolean isArrow(ItemStack s) { return s.is(ItemTags.ARROWS); }

    private static boolean freeArrows(ItemStack bow) { return bow.getEnchantmentLevel(Enchantments.INFINITY_ARROWS) > 0; }

    /** next arrow from the ammo slot (a copy of one), or empty */
    static ItemStack arrow(Mob m, ItemStack bow, boolean take) {
        SimpleContainer c = Guns.bag(m);
        for (int i = 0; i < c.getContainerSize(); i++) {
            ItemStack a = c.getItem(i);
            if (!isArrow(a)) continue;
            ItemStack one = a.copyWithCount(1);
            if (take && !(freeArrows(bow) && a.is(Items.ARROW))) { a.shrink(1); c.setChanged(); }
            return one;
        }
        return freeArrows(bow) ? new ItemStack(Items.ARROW) : ItemStack.EMPTY;
    }

    /** mobs that already use this bow or crossbow on their own (skeletons, pillagers) keep their own goal */
    static boolean nativeShooter(Mob m, ItemStack s) {
        return (m instanceof AbstractSkeleton && s.getItem() instanceof BowItem) || (m instanceof CrossbowAttackMob && s.getItem() instanceof CrossbowItem);
    }

    /** mobs with their own melee attack already use the held weapon (vanilla adds its damage and enchantments) */
    static boolean nativeMelee(Mob m) {
        return m.getAttribute(Attributes.ATTACK_DAMAGE) != null
                && m.goalSelector.getAvailableGoals().stream().anyMatch(w -> w.getGoal() instanceof MeleeAttackGoal);
    }

    /** shoots real arrows with a bow or crossbow, enchantments included */
    static class Archer extends Goal {
        private final Mob m;
        private int cool, wait, seen;
        Archer(Mob m) { this.m = m; setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        private LivingEntity t() { LivingEntity t = m.getTarget(); return t != null && t.isAlive() ? t : null; }
        private boolean armed() { ItemStack b = m.getMainHandItem(); return isBow(b) && !nativeShooter(m, b) && !arrow(m, b, false).isEmpty(); }
        @Override public boolean canUse() { if (t() == null || ++wait < 3) return false; wait = 0; return armed(); }
        @Override public boolean canContinueToUse() { return t() != null && armed() && m.distanceToSqr(t()) < 40 * 40; }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void stop() { m.getNavigation().stop(); }
        @Override public void tick() {
            LivingEntity t = t();
            if (t == null) return;
            double d = m.distanceToSqr(t);
            boolean see = m.getSensing().hasLineOfSight(t);
            seen = see ? seen + 1 : 0;
            m.getLookControl().setLookAt(t, 30f, 30f);
            if (m instanceof PathfinderMob) { if (!see || d > 12 * 12) m.getNavigation().moveTo(t, 1.1); else m.getNavigation().stop(); }
            if (--cool > 0 || !see || seen < 5 || d > 30 * 30) return;
            ItemStack bow = m.getMainHandItem();
            boolean xbow = bow.getItem() instanceof CrossbowItem;
            int shots = xbow && bow.getEnchantmentLevel(Enchantments.MULTISHOT) > 0 ? 3 : 1;
            ItemStack a = arrow(m, bow, true);
            if (a.isEmpty()) return;
            cool = xbow ? Math.max(10, 25 - 5 * bow.getEnchantmentLevel(Enchantments.QUICK_CHARGE)) : 30;
            for (int i = 0; i < shots; i++) {
                AbstractArrow ar = ProjectileUtil.getMobArrow(m, a, 1f);
                if (xbow) { ar.setShotFromCrossbow(true); int p = bow.getEnchantmentLevel(Enchantments.PIERCING); if (p > 0) ar.setPierceLevel((byte) p); }
                if (i > 0 || freeArrows(bow)) ar.pickup = AbstractArrow.Pickup.CREATIVE_ONLY;
                double dx = t.getX() - m.getX(), dz = t.getZ() - m.getZ(), dy = t.getY(0.33) - ar.getY();
                double h = Math.sqrt(dx * dx + dz * dz);
                ar.shoot(dx, dy + h * 0.2, dz, xbow ? 3.15f : 1.6f, 2f + (i == 0 ? 0 : 6f));
                if (i == 1) ar.setYRot(ar.getYRot() + 10); else if (i == 2) ar.setYRot(ar.getYRot() - 10);
                m.level().addFreshEntity(ar);
            }
            m.swing(InteractionHand.MAIN_HAND);
            m.level().playSound(null, m.getX(), m.getY(), m.getZ(), xbow ? SoundEvents.CROSSBOW_SHOOT : SoundEvents.ARROW_SHOOT, SoundSource.HOSTILE, 1f, 1f / (m.getRandom().nextFloat() * 0.4f + 0.8f));
        }
    }

    /** for mobs that have no melee attack of their own (cows, villagers' kin...): hits with the held weapon */
    static class Melee extends Goal {
        private final PathfinderMob m;
        private int cool, wait;
        Melee(PathfinderMob m) { this.m = m; setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }
        private LivingEntity t() { LivingEntity t = m.getTarget(); return t != null && t.isAlive() ? t : null; }
        private boolean armed() { return isMelee(m.getMainHandItem()) && !nativeMelee(m); }
        @Override public boolean canUse() { if (t() == null || ++wait < 3) return false; wait = 0; return armed(); }
        @Override public boolean canContinueToUse() { return t() != null && armed(); }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void stop() { m.getNavigation().stop(); }
        @Override public void tick() {
            LivingEntity t = t();
            if (t == null) return;
            m.getLookControl().setLookAt(t, 30f, 30f);
            double reach = m.getBbWidth() * 2 * m.getBbWidth() * 2 + t.getBbWidth() + 1.5;
            double d = m.distanceToSqr(t);
            if (d > reach) { if (m.tickCount % 5 == 0) m.getNavigation().moveTo(t, 1.2); return; }
            m.getNavigation().stop();
            if (--cool > 0) return;
            cool = 20;
            ItemStack w = m.getMainHandItem();
            float dmg = (float) (1 + meleeDamage(w) + 2 * m.getPersistentData().getInt(Ally.DMG)) + EnchantmentHelper.getDamageBonus(w, t.getMobType());
            m.swing(InteractionHand.MAIN_HAND);
            if (t.hurt(m.damageSources().mobAttack(m), dmg)) {
                int fa = w.getEnchantmentLevel(Enchantments.FIRE_ASPECT);
                if (fa > 0) t.setSecondsOnFire(fa * 4);
                int kb = w.getEnchantmentLevel(Enchantments.KNOCKBACK);
                if (kb > 0) t.knockback(kb * 0.5f, Math.sin(Math.toRadians(m.getYRot())), -Math.cos(Math.toRadians(m.getYRot())));
                EnchantmentHelper.doPostDamageEffects(m, t);
                if (m.level() instanceof ServerLevel sl) sl.sendParticles(net.minecraft.core.particles.ParticleTypes.SWEEP_ATTACK, t.getX(), t.getY(0.5), t.getZ(), 1, 0, 0, 0, 0);
            }
        }
    }

    private Weapons() { }
}
