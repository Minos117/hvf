package zaia.aim;

import com.tacz.guns.api.event.common.EntityHurtByGunEvent;
import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

public final class Homing {
    /**
     * Locked shot (ZAIA laser/scope): bullet goes to the target's head.
     * ZAIA bullet without lock: bullet goes to the first mob on the crosshair ray, blocks ignored.
     * In both cases the bullet is placed just in front of the target, so walls never stop it.
     */
    @SubscribeEvent
    public void onJoin(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide() || !(e.getEntity() instanceof EntityKineticBullet b)) return;
        if (!(b.getOwner() instanceof Player p)) return;
        boolean lockOn = Lock.active(p), bullet = Lock.hasBullet(p.getMainHandItem());
        if (!lockOn && !bullet) return;
        Vec3 aim = null;
        if (lockOn) {
            LivingEntity t = Lock.find(p);
            if (t != null) aim = t.getEyePosition();
        }
        if (aim == null && bullet) aim = Lock.onRay(p, Lock.RANGE);
        if (aim == null) return;
        Vec3 eye = p.getEyePosition();
        double speed = Math.max(b.getDeltaMovement().length(), 1.0);
        Vec3 dir = aim.subtract(eye).normalize();
        double back = Math.min(speed * 0.5, aim.distanceTo(eye) * 0.5);
        Vec3 start = aim.subtract(dir.scale(back));
        b.setPos(start.x, start.y, start.z);
        b.setDeltaMovement(dir.scale(speed));
        b.hasImpulse = true;
    }

    /** Hit marker as early as possible so it never gets missed. */
    @SubscribeEvent
    public void onHitPre(EntityHurtByGunEvent.Pre e) {
        if (e.getLogicalSide().isClient()) return;
        if (e.getAttacker() instanceof ServerPlayer p
                && (Lock.hasBullet(p.getMainHandItem()) || Lock.hasSight(p.getMainHandItem()))) Net.sendHit(p);
    }

    /** ZAIA bullet: every mob hit dies, whatever its health or damage cap. */
    @SubscribeEvent
    public void onHit(EntityHurtByGunEvent.Post e) {
        if (e.getLogicalSide().isClient()) return;
        if (!(e.getAttacker() instanceof ServerPlayer p)) return;
        boolean bullet = Lock.hasBullet(p.getMainHandItem());
        if (!bullet && !Lock.hasSight(p.getMainHandItem())) return;
        if (bullet && e.getHurtEntity() instanceof LivingEntity t && !(t instanceof Player)) {
            DamageSource src = t.level().damageSources().genericKill();
            if (!t.isDeadOrDying()) t.hurt(src, Float.MAX_VALUE);
            if (!t.isDeadOrDying()) { t.setHealth(0f); t.die(src); }
        }
        Net.sendHit(p);
    }
}
