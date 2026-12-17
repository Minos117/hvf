package zaia.vats;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.Map;

/** Radiation: raw food and hits from hostile mobs add RAD, RAD takes away maximum health (up to 90 %). RadAway removes it. */
public class Rad {
    static final Map<Item, Integer> FOOD = Map.ofEntries(
        Map.entry(Items.BEEF, 20), Map.entry(Items.PORKCHOP, 20), Map.entry(Items.CHICKEN, 25), Map.entry(Items.MUTTON, 20),
        Map.entry(Items.RABBIT, 20), Map.entry(Items.COD, 15), Map.entry(Items.SALMON, 15), Map.entry(Items.TROPICAL_FISH, 15),
        Map.entry(Items.PUFFERFISH, 40), Map.entry(Items.ROTTEN_FLESH, 40), Map.entry(Items.SPIDER_EYE, 30), Map.entry(Items.POISONOUS_POTATO, 30));

    public static void add(ServerPlayer p, int n) {
        SpecialData d = SpecialData.of(p);
        if (d == null || n == 0 || p.isCreative() || p.isSpectator()) return;
        d.rad = Math.max(0, Math.min(SpecialData.MAX_RAD, d.rad + n));
        Progress.apply(p);
        p.displayClientMessage(Component.literal((n > 0 ? "+" : "") + n + " RAD"), true);
    }

    @SubscribeEvent
    public void eat(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        Integer n = FOOD.get(e.getItem().getItem());
        if (n != null) add(p, n);
    }

    @SubscribeEvent
    public void hit(LivingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getSource().getEntity() instanceof Enemy) || e.getAmount() <= 0) return;
        add(p, Math.max(4, Math.min(30, Math.round(e.getAmount() * 2))));
    }
}
