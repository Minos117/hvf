package zaia.aim;

import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public final class Lock {
    public static final ResourceLocation BULLET = new ResourceLocation("zaia", "god_bullet_killer");
    public static final double RANGE = 160, CONE_DEG = 12;

    public static boolean hasBullet(ItemStack s) {
        IGun gun = IGun.getIGunOrNull(s);
        return gun != null && BULLET.equals(gun.getAttachmentId(s, AttachmentType.EXTENDED_MAG));
    }

    public static final ResourceLocation LASER = new ResourceLocation("zaia", "aim_laser");
    public static final ResourceLocation THERMAL = new ResourceLocation("zaia", "aim_thermal");

    /** ZAIA laser or ZAIA thermal sight installed (lock-on works only with one of them). */
    /** Any laser (ZAIA or TACZ's own, e.g. NGAL) or the ZAIA night scope installed: lock-on works with either. */
    public static boolean hasSight(ItemStack s) {
        IGun gun = IGun.getIGunOrNull(s);
        if (gun == null) return false;
        ResourceLocation l = gun.getAttachmentId(s, AttachmentType.LASER);
        boolean laser = l != null && !l.getPath().isEmpty() && !l.getPath().equals("empty");
        return laser || THERMAL.equals(gun.getAttachmentId(s, AttachmentType.SCOPE));
    }

    /** Player is aiming (ADS) a gun with a ZAIA laser and/or ZAIA scope (bullet not required). */
    public static boolean active(Player p) {
        ItemStack s = p.getMainHandItem();
        return IGunOperator.fromLivingEntity(p).getSynIsAiming() && hasSight(s);
    }

    /** Living entity closest to the crosshair inside the cone (no line-of-sight check, so walls do not block locking). */
    public static LivingEntity find(Player p) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        double best = Math.cos(Math.toRadians(CONE_DEG));
        LivingEntity pick = null;
        AABB box = p.getBoundingBox().inflate(RANGE);
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, box, x -> x != p && x.isAlive() && !(x instanceof Player) && !(x instanceof net.minecraft.world.entity.decoration.ArmorStand))) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double d = to.length();
            if (d < 1 || d > RANGE) continue;
            double dot = to.scale(1 / d).dot(look);
            if (dot > best) { best = dot; pick = e; }
        }
        return pick;
    }

    public static boolean hasScope(ItemStack s) {
        IGun gun = IGun.getIGunOrNull(s);
        return gun != null && THERMAL.equals(gun.getAttachmentId(s, AttachmentType.SCOPE));
    }

    /** Nearest living entity on the crosshair ray, ignoring blocks. Returns the entry point of the ray into its hitbox. */
    public static Vec3 onRay(Player p, double range) {
        Vec3 eye = p.getEyePosition(), end = eye.add(p.getLookAngle().scale(range));
        AABB box = new AABB(eye, end).inflate(1);
        double best = Double.MAX_VALUE;
        Vec3 pick = null;
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, box, x -> x != p && x.isAlive()
                && !(x instanceof Player) && !(x instanceof net.minecraft.world.entity.decoration.ArmorStand))) {
            var hit = e.getBoundingBox().inflate(0.3).clip(eye, end);
            if (hit.isPresent()) {
                double d = hit.get().distanceToSqr(eye);
                if (d < best) { best = d; pick = hit.get(); }
            }
        }
        return pick;
    }
}
