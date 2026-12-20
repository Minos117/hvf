package zaia.gadgets;

import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** the drone's own explosions never hurt players, tame pets or Poke Ball allies */
@Mod.EventBusSubscriber(modid = "zaiagadgets")
public final class DroneGuard {
    @SubscribeEvent
    public static void attack(LivingAttackEvent e) {
        if (e.getSource().getDirectEntity() instanceof DroneEntity d && d.friend(e.getEntity(), null)) e.setCanceled(true);
    }
    private DroneGuard() { }
}
