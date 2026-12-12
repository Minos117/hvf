package zaia.aim;

import com.tacz.guns.entity.EntityKineticBullet;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import com.tacz.guns.api.event.common.EntityHurtByGunEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.Iterator;
import java.util.Map;
import java.util.WeakHashMap;

/** Server side: bullets fired while locked steer toward the target each tick. */
public final class Homing {
    private static final Map<EntityKineticBullet, LivingEntity> TRACKED = new WeakHashMap<>();

    @SubscribeEvent
    public void onJoin(EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide() || !(e.getEntity() instanceof EntityKineticBullet b)) return;
        if (!(b.getOwner() instanceof Player p) || !Lock.active(p)) return;
        LivingEntity t = Lock.find(p);
        if (t != null) TRACKED.put(b, t);
    }

    @SubscribeEvent
    public void onHit(EntityHurtByGunEvent.Post e) {
        if (e.getLogicalSide().isClient()) return;
        if (e.getAttacker() instanceof ServerPlayer p && Lock.hasBullet(p.getMainHandItem())) Net.sendHit(p);
    }

    @SubscribeEvent
    public void onTick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Iterator<Map.Entry<EntityKineticBullet, LivingEntity>> it = TRACKED.entrySet().iterator();
        while (it.hasNext()) {
            var en = it.next();
            EntityKineticBullet b = en.getKey();
            LivingEntity t = en.getValue();
            if (!b.isAlive() || t == null || !t.isAlive() || b.level() != t.level()) { it.remove(); continue; }
            Vec3 v = b.getDeltaMovement();
            double speed = v.length();
            if (speed < 1e-4) continue;
            Vec3 want = t.getBoundingBox().getCenter().subtract(b.position()).normalize();
            Vec3 dir = v.scale(1 / speed).scale(0.35).add(want.scale(0.65)).normalize(); // strong turn rate
            b.setDeltaMovement(dir.scale(speed));
            b.hasImpulse = true;
        }
    }
}
