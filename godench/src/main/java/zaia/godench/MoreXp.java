package zaia.godench;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerXpEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Every XP gain is multiplied (config xpMultiplier, default x2) so levels for the Poor Enchant table come faster. */
public class MoreXp {
    @SubscribeEvent
    public void gain(PlayerXpEvent.XpChange e) {
        if (!(e.getEntity() instanceof ServerPlayer) || e.getAmount() <= 0) return;
        double m = GodConfig.XP_MULT.get();
        if (m > 1.0) e.setAmount((int) Math.ceil(e.getAmount() * m));
    }
}
