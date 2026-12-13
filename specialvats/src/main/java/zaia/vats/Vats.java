package zaia.vats;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Server side lock-on state: which target and body part each player has locked. */
public class Vats {
    public record Lock(int target, VatsPart part) { }

    private static final Map<UUID, Lock> LOCKS = new ConcurrentHashMap<>();

    public static Lock get(Player p) { return LOCKS.get(p.getUUID()); }

    public static void clear(ServerPlayer p) {
        if (LOCKS.remove(p.getUUID()) != null) Net.vatsAck(p, -1, 0);
    }

    public static void set(ServerPlayer p, int target, int part) {
        SpecialData d = SpecialData.of(p);
        if (d == null || !d.locked) return;
        if (target < 0) { clear(p); return; }
        Entity t = p.level().getEntity(target);
        if (!(t instanceof LivingEntity le) || !le.isAlive() || t instanceof Player || p.distanceTo(t) > d.vatsRange() + 2 || !p.hasLineOfSight(t)) {
            clear(p);
            return;
        }
        VatsPart vp = VatsPart.of(part);
        LOCKS.put(p.getUUID(), new Lock(target, vp));
        Net.vatsAck(p, target, vp.ordinal());
    }

    @SubscribeEvent
    public void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount % 10 != 0) return;
        Lock l = LOCKS.get(p.getUUID());
        if (l == null) return;
        SpecialData d = SpecialData.of(p);
        Entity t = p.level().getEntity(l.target());
        if (d == null || t == null || !t.isAlive() || p.distanceTo(t) > d.vatsRange() * 1.3 + 2 || !p.hasLineOfSight(t)) clear(p);
    }

    @SubscribeEvent
    public void out(PlayerEvent.PlayerLoggedOutEvent e) { LOCKS.remove(e.getEntity().getUUID()); }

    public static void msg(ServerPlayer p, String key) { p.displayClientMessage(Component.translatable(key), true); }
}
