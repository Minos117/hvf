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

    /** Player is aiming (ADS) a gun that has the ZAIA bullet installed. */
    public static boolean active(Player p) {
        return IGunOperator.fromLivingEntity(p).getSynIsAiming() && hasBullet(p.getMainHandItem());
    }

    /** Living entity closest to the crosshair inside the cone (no line-of-sight check, so walls do not block locking). */
    public static LivingEntity find(Player p) {
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        double best = Math.cos(Math.toRadians(CONE_DEG));
        LivingEntity pick = null;
        AABB box = p.getBoundingBox().inflate(RANGE);
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, box, x -> x != p && x.isAlive())) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            double d = to.length();
            if (d < 1 || d > RANGE) continue;
            double dot = to.scale(1 / d).dot(look);
            if (dot > best) { best = dot; pick = e; }
        }
        return pick;
    }
}
