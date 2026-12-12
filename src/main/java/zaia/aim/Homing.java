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
    /** Locked shot: put the bullet just in front of the target's head, flying at it (skips blocks, always hits). */
    @SubscribeEvent
    public void onJoin(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide() || !(e.getEntity() instanceof EntityKineticBullet b)) return;
        if (!(b.getOwner() instanceof Player p) || !Lock.active(p)) return;
        LivingEntity t = Lock.find(p);
        if (t == null) return;
        Vec3 head = t.getEyePosition();
        double speed = Math.max(b.getDeltaMovement().length(), 1.0);
        Vec3 dir = head.subtract(p.getEyePosition()).normalize();
        double back = Math.min(speed * 0.5, head.distanceTo(p.getEyePosition()) * 0.5);
        Vec3 start = head.subtract(dir.scale(back));
        b.setPos(start.x, start.y, start.z);
        b.setDeltaMovement(dir.scale(speed));
        b.hasImpulse = true;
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
