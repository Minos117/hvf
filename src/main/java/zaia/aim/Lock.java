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
    public static final ResourceLocation THERMAL_HOT = new ResourceLocation("zaia", "aim_thermal_hot");

    /** ZAIA laser or ZAIA thermal sight installed (lock-on works only with one of them). */
    /** Any laser (ZAIA or TACZ's own, e.g. NGAL) or the ZAIA night scope installed: lock-on works with either. */
    public static boolean hasSight(ItemStack s) {
        IGun gun = IGun.getIGunOrNull(s);
        if (gun == null) return false;
        ResourceLocation l = gun.getAttachmentId(s, AttachmentType.LASER);
        boolean laser = l != null && !l.getPath().isEmpty() && !l.getPath().equals("empty");
        ResourceLocation sc = gun.getAttachmentId(s, AttachmentType.SCOPE);
        return laser || THERMAL.equals(sc) || THERMAL_HOT.equals(sc);
    }

    public static boolean hasZaiaLaser(ItemStack s) {
        IGun gun = IGun.getIGunOrNull(s);
        return gun != null && LASER.equals(gun.getAttachmentId(s, AttachmentType.LASER));
    }

    /** ZAIA laser: lock is always on (hip-fire too). Any other laser / ZAIA scope: lock while aiming. */
    public static boolean active(Player p) {
        ItemStack s = p.getMainHandItem();
        if (hasZaiaLaser(s)) return true;
        return IGunOperator.fromLivingEntity(p).getSynIsAiming() && hasSight(s);
    }

    /** True when no block is between the eye and the entity's head or body. */
    public static boolean visible(Player p, LivingEntity e) {
        Vec3 eye = p.getEyePosition();
        for (Vec3 t : new Vec3[]{e.getEyePosition(), e.getBoundingBox().getCenter()}) {
            var r = p.level().clip(new net.minecraft.world.level.ClipContext(eye, t,
                    net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, p));
            if (r.getType() == net.minecraft.world.phys.HitResult.Type.MISS) return true;
        }
        return false;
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
            if (d < 1 || d > RANGE || !visible(p, e)) continue;
            double dot = to.scale(1 / d).dot(look);
            if (dot > best && visible(p, e)) { best = dot; pick = e; }
        }
        return pick;
    }

    public static boolean hasScope(ItemStack s) {
        IGun gun = IGun.getIGunOrNull(s);
        if (gun == null) return false;
        ResourceLocation sc = gun.getAttachmentId(s, AttachmentType.SCOPE);
        return THERMAL.equals(sc) || THERMAL_HOT.equals(sc);
    }
}
