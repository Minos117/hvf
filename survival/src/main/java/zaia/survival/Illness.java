package zaia.survival;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * Six illnesses in the spirit of Project Zomboid: cold (long chill), food poisoning (raw food, dirty water),
 * wound that turns into an infection if not bandaged, heatstroke (long overheating), pain (big hits, hard falls) and decompression sickness (surfacing too fast from deep water).
 * Each has a timer in seconds, stored under "ill" in the player's persistent data. Medicines are crafted items (see Med).
 */
public final class Illness {
    public static final String COLD = "cold", POISON = "poison", WOUND = "wound", INFECTION = "infection", HEAT = "heat", PAIN = "pain", BENDS = "bends";
    private static final String[] ALL = {COLD, POISON, WOUND, INFECTION, HEAT, PAIN, BENDS};
    private static final Map<String, String> NAME = Map.of(COLD, "Cold", POISON, "Food poisoning", WOUND, "Wound",
            INFECTION, "Infection", HEAT, "Heatstroke", PAIN, "Pain", BENDS, "Decompression sickness");
    private static final Map<String, Integer> SECONDS = Map.of(COLD, 600, POISON, 300, WOUND, 600, INFECTION, 1200, HEAT, 400, PAIN, 120, BENDS, 600);
    /** chance of food poisoning from eating these */
    private static final Map<Item, Float> RAW = Map.ofEntries(
            Map.entry(Items.ROTTEN_FLESH, 0.7f), Map.entry(Items.CHICKEN, 0.45f), Map.entry(Items.SPIDER_EYE, 0.5f),
            Map.entry(Items.POISONOUS_POTATO, 0.5f), Map.entry(Items.BEEF, 0.2f), Map.entry(Items.PORKCHOP, 0.2f),
            Map.entry(Items.MUTTON, 0.2f), Map.entry(Items.RABBIT, 0.2f), Map.entry(Items.COD, 0.15f), Map.entry(Items.SALMON, 0.15f));

    private static CompoundTag ill(ServerPlayer p) {
        CompoundTag t = Body.tag(p);
        if (!t.contains("ill")) t.put("ill", new CompoundTag());
        return t.getCompound("ill");
    }

    public static boolean has(ServerPlayer p, String id) { return ill(p).getInt(id) > 0; }

    public static void infect(ServerPlayer p, String id) {
        if (p.isCreative() || p.isSpectator() || has(p, id)) return;
        ill(p).putInt(id, SECONDS.get(id));
        p.displayClientMessage(Component.literal("You are sick: " + NAME.get(id)), true);
    }

    /** true when the player had it */
    public static boolean cure(ServerPlayer p, String id) {
        boolean had = has(p, id);
        ill(p).remove(id);
        if (had && id.equals(COLD)) Body.tag(p).putInt("chill", 0);
        if (had && id.equals(HEAT)) Body.tag(p).putInt("hot", 0);
        return had;
    }

    /** "Cold, Wound" for the HUD and the Pip-Boy, empty when healthy */
    public static String label(ServerPlayer p) {
        List<String> l = new ArrayList<>();
        for (String id : ALL) if (has(p, id)) l.add(NAME.get(id));
        return String.join(", ", l);
    }

    /** icon ids for a HUD label such as "Cold, Wound" */
    public static List<String> idsOf(String label) {
        List<String> r = new ArrayList<>();
        if (label == null || label.isEmpty()) return r;
        for (String id : ALL) if (label.contains(NAME.get(id))) r.add(id);
        return r;
    }

    public static String nameOf(String id) { return NAME.get(id); }

    static float thirstMul(ServerPlayer p) {
        float m = 1f;
        if (has(p, COLD)) m *= 1.3f;
        if (has(p, POISON)) m *= 1.5f;
        if (has(p, INFECTION)) m *= 1.2f;
        if (has(p, HEAT)) m *= 2f;
        return m;
    }

    static void waterRisk(ServerPlayer p, String biomeId) {
        float c = biomeId.contains("swamp") ? 0.12f : biomeId.contains("river") ? 0.03f : 0.02f;
        if (p.getRandom().nextFloat() < c) infect(p, POISON);
    }

    /** once per second from Body.tick */
    static void tick(ServerPlayer p, float temp, float amb) {
        CompoundTag t = Body.tag(p);
        CompoundTag il = ill(p);
        int chill = t.getInt("chill");
        if (temp < 35.5f || (p.isInWater() && amb < 15f)) chill++; else chill = Math.max(0, chill - 1);
        if (chill >= 60) { infect(p, COLD); chill = 0; }
        t.putInt("chill", chill);
        int hot = t.getInt("hot");
        if (temp > 39.5f) hot++; else hot = Math.max(0, hot - 2);
        if (hot >= 30) { infect(p, HEAT); hot = 0; }
        t.putInt("hot", hot);
        for (String id : ALL) {
            int v = il.getInt(id);
            if (v <= 0) continue;
            v -= id.equals(HEAT) && temp < 38f ? 3 : 1;
            if (v > 0) { il.putInt(id, v); continue; }
            il.remove(id);
            if (id.equals(WOUND)) { il.putInt(INFECTION, SECONDS.get(INFECTION)); p.displayClientMessage(Component.literal("Your wound is infected! You need an antibiotic"), true); }
            else p.displayClientMessage(Component.literal("You recovered: " + NAME.get(id)), true);
        }
        long n = p.tickCount;
        if (has(p, COLD)) {
            Body.effect(p, MobEffects.WEAKNESS, 0);
            if (n % 900 == 0) p.displayClientMessage(Component.literal("*cough*"), true);
        }
        if (has(p, POISON)) {
            Body.effect(p, MobEffects.HUNGER, 0);
            if (n % 1200 == 0) {
                p.getFoodData().setFoodLevel(Math.max(0, p.getFoodData().getFoodLevel() - 2));
                p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 100, 0, true, false, true));
            }
        }
        if (has(p, INFECTION)) {
            Body.effect(p, MobEffects.WEAKNESS, 0);
            if (n % 600 == 0) Body.hurt(p, p.damageSources().magic(), 1f);
        }
        if (has(p, HEAT)) {
            Body.effect(p, MobEffects.WEAKNESS, 1);
            Body.effect(p, MobEffects.DIG_SLOWDOWN, 0);
            if (n % 600 == 0) p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 80, 0, true, false, true));
        }
        if (has(p, PAIN)) {
            Body.effect(p, MobEffects.MOVEMENT_SLOWDOWN, 0);
        }
        if (has(p, BENDS)) {
            Body.effect(p, MobEffects.WEAKNESS, 0);
            Body.effect(p, MobEffects.MOVEMENT_SLOWDOWN, 0);
            if (n % 300 == 0) p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 100, 0, true, false, true));
            if (n % 600 == 0) Body.hurt(p, p.damageSources().magic(), 1f);
        }
    }

    @SubscribeEvent
    public void eat(LivingEntityUseItemEvent.Finish e) {
        if (!Cfg.ILLNESS || !(e.getEntity() instanceof ServerPlayer p)) return;
        Float c = RAW.get(e.getItem().getItem());
        if (c != null && p.getRandom().nextFloat() < c) infect(p, POISON);
    }

    @SubscribeEvent
    public void hit(LivingDamageEvent e) {
        if (!Cfg.ILLNESS || !(e.getEntity() instanceof ServerPlayer p) || p.isCreative() || p.isSpectator()) return;
        float a = e.getAmount();
        if (a <= 0) return;
        if (e.getSource().getEntity() instanceof LivingEntity && a >= 3f && p.getRandom().nextFloat() < 0.10f && !has(p, WOUND) && !has(p, INFECTION)) infect(p, WOUND);
        if (a >= 6f || (a >= 5f && e.getSource().is(DamageTypeTags.IS_FALL))) infect(p, PAIN);
    }
}
