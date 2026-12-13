package zaia.vats;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ArrowItem;
import net.minecraft.world.item.BowItem;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.phys.Vec3;

/** VATS with the vanilla bow and crossbow: the mod loads/fires the arrow itself, aiming above the target to cancel arrow drop. */
final class VanillaShot {
    static boolean holds(ServerPlayer p) {
        var i = p.getMainHandItem().getItem();
        return i instanceof BowItem || i instanceof CrossbowItem;
    }

    /** arrow flight per tick, same order as AbstractArrow: move, drag 0.99, gravity 0.05 */
    private static double heightAt(double angle, double dh, double v0) {
        double vx = v0 * Math.cos(angle), vy = v0 * Math.sin(angle), x = 0, y = 0;
        for (int i = 0; i < 300; i++) {
            x += vx; y += vy;
            if (x >= dh) return y;
            vx *= 0.99; vy *= 0.99; vy -= 0.05;
            if (vx < 0.01) break;
        }
        return -1e9;
    }

    /** launch angle (radians, up positive) that makes the arrow reach height dy at horizontal distance dh */
    static double lift(double dh, double dy, double v0) {
        double lo = -0.6, hi = 1.2;
        for (int i = 0; i < 30; i++) {
            double mid = (lo + hi) / 2;
            if (heightAt(mid, dh, v0) < dy) lo = mid; else hi = mid;
        }
        return (lo + hi) / 2;
    }

    /** returns SUCCESS, LOADED (crossbow just loaded: wait) or NO_AMMO */
    static String fire(ServerPlayer p, Vec3 aim, float yaw, int target, int part, boolean[] spent) {
        ItemStack st = p.getMainHandItem();
        boolean creative = p.getAbilities().instabuild;
        Vec3 eye = p.getEyePosition();
        double dh = Math.hypot(aim.x - eye.x, aim.z - eye.z), v0 = st.getItem() instanceof CrossbowItem ? 3.15 : 3.0;
        float xRot = (float) -Math.toDegrees(lift(dh, aim.y - eye.y + 0.1, v0));

        if (st.getItem() instanceof CrossbowItem) {
            if (!CrossbowItem.isCharged(st)) {
                ItemStack ammo = p.getProjectile(st);
                if (ammo.isEmpty() && !creative) return "NO_AMMO";
                ItemStack proj = ammo.isEmpty() ? new ItemStack(Items.ARROW) : ammo.copyWithCount(1);
                if (!creative && !ammo.isEmpty()) { ammo.shrink(1); if (ammo.isEmpty()) p.getInventory().removeItem(ammo); }
                ListTag list = new ListTag();
                list.add(proj.save(new CompoundTag()));
                st.getOrCreateTag().put("ChargedProjectiles", list);
                CrossbowItem.setCharged(st, true);
                return "LOADED";
            }
            p.setXRot(xRot); p.setYRot(yaw); p.setYHeadRot(yaw);
            CrossbowItem.performShooting(p.level(), p, InteractionHand.MAIN_HAND, st, 3.15f, 0f);
            for (AbstractArrow a : p.level().getEntitiesOfClass(AbstractArrow.class, p.getBoundingBox().inflate(4), a -> a.getOwner() == p && a.tickCount <= 2)) tag(a, target, part);
            spent[0] = true;
            return "SUCCESS";
        }

        ItemStack ammo = p.getProjectile(st);
        if (ammo.isEmpty() && !creative) return "NO_AMMO";
        ItemStack proj = ammo.isEmpty() ? new ItemStack(Items.ARROW) : ammo;
        ArrowItem ai = proj.getItem() instanceof ArrowItem a ? a : (ArrowItem) Items.ARROW;
        boolean free = creative || ai.isInfinite(proj, st, p);
        AbstractArrow arrow = ai.createArrow(p.level(), proj, p);
        arrow.shootFromRotation(p, xRot, yaw, 0f, 3.0f, 0f);
        arrow.setCritArrow(true);
        int power = EnchantmentHelper.getTagEnchantmentLevel(Enchantments.POWER_ARROWS, st);
        if (power > 0) arrow.setBaseDamage(arrow.getBaseDamage() + power * 0.5 + 0.5);
        int punch = EnchantmentHelper.getTagEnchantmentLevel(Enchantments.PUNCH_ARROWS, st);
        if (punch > 0) arrow.setKnockback(punch);
        if (EnchantmentHelper.getTagEnchantmentLevel(Enchantments.FLAMING_ARROWS, st) > 0) arrow.setSecondsOnFire(100);
        arrow.pickup = free ? AbstractArrow.Pickup.CREATIVE_ONLY : AbstractArrow.Pickup.ALLOWED;
        tag(arrow, target, part);
        p.level().addFreshEntity(arrow);
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.ARROW_SHOOT, SoundSource.PLAYERS, 1f, 1f);
        if (!free) { proj.shrink(1); if (proj.isEmpty()) p.getInventory().removeItem(proj); }
        st.hurtAndBreak(1, p, e -> e.broadcastBreakEvent(InteractionHand.MAIN_HAND));
        spent[0] = true;
        return "SUCCESS";
    }

    private static void tag(AbstractArrow a, int target, int part) {
        a.getPersistentData().putInt("vats_tgt", target);
        a.getPersistentData().putInt("vats_part", part);
    }
}
