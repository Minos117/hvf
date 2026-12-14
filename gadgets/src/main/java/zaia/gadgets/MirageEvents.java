package zaia.gadgets;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Server side auto-fire: while held, swords shoot the nearest hostile mob within 10 blocks. */
public final class MirageEvents {
    public static final int ORBIT = 6;

    public static boolean holding(Player p) {
        return p.getMainHandItem().is(Reg.MIRAGE.get()) || p.getOffhandItem().is(Reg.MIRAGE.get());
    }

    /** Orbit slot position relative to the player's feet (same formula the client uses to draw them). */
    public static Vec3 orbitPos(float time, int i) {
        double a = Math.toRadians(time * 8f + i * (360f / ORBIT));
        return new Vec3(Math.cos(a) * 1.7, 1.0 + 0.25 * Math.sin(time * 0.1 + i), Math.sin(a) * 1.7);
    }

    @SubscribeEvent
    public void onTick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || e.side.isClient()) return;
        Player p = e.player;
        if (!holding(p) || p.tickCount % 8 != 0 || p.isSpectator()) return;
        LivingEntity best = null;
        double bd = 100.0; // 10 blocks squared
        for (LivingEntity t : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(10),
                x -> x instanceof Enemy && x.isAlive())) {
            double d = t.distanceToSqr(p);
            if (d < bd) { bd = d; best = t; }
        }
        if (best == null) return;
        ItemStack st = p.getMainHandItem().is(Reg.MIRAGE.get()) ? p.getMainHandItem() : p.getOffhandItem();
        int slot = (p.tickCount / 8) % ORBIT;
        Vec3 from = p.position().add(MirageEvents.orbitPos(p.tickCount, slot));
        Vec3 dir = best.getBoundingBox().getCenter().subtract(from).normalize();
        MirageEdge.launch(p.level(), p, st, from, dir, 3.5f);
    }
}
