package zaia.survival;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** server side: body temperature and thirst of every survival player, stored in the player's persistent data */
public class Body {
    static final String TAG = "zaiaSurv";
    private static final Map<UUID, Long> LAST_SIP = new HashMap<>();

    static CompoundTag tag(ServerPlayer p) {
        CompoundTag d = p.getPersistentData();
        if (!d.contains(TAG)) {
            CompoundTag t = new CompoundTag();
            t.putFloat("temp", 37f);
            t.putFloat("thirst", 80f);
            d.put(TAG, t);
        }
        return d.getCompound(TAG);
    }

    @SubscribeEvent
    public void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || !p.isAlive() || p.tickCount % 20 != 0) return;
        CompoundTag t = tag(p);
        if (p.isCreative() || p.isSpectator()) {
            t.putFloat("temp", 37f);
            t.putFloat("thirst", 100f);
            t.remove("dmax"); t.remove("dts");
            Net.CH.send(PacketDistributor.PLAYER.with(() -> p), new Net.Sync(37f, Climate.ambient(p), 100f, "", Pressure.depth(p)));
            return;
        }
        float temp = t.getFloat("temp"), thirst = t.getFloat("thirst");
        float amb = Climate.ambient(p);
        if (Cfg.TEMPERATURE) {
            float ins = Math.min(1f, Climate.insulation(p));
            float target = 37f;
            if (amb < 18f) target = 37f - (18f - amb) * 0.15f * (1f - 0.8f * ins);
            else if (amb > 28f) target = 37f + (amb - 28f) * 0.12f * (1f - 0.3f * ins);
            temp += (target - temp) * (float) Cfg.TEMP_SPEED;
            temp = Math.max(25f, Math.min(45f, temp));
            if (temp < 35f) effect(p, MobEffects.MOVEMENT_SLOWDOWN, 0);
            if (temp < 33f) {
                effect(p, MobEffects.MOVEMENT_SLOWDOWN, 1);
                effect(p, MobEffects.WEAKNESS, 0);
                if (p.tickCount % 100 == 0) hurt(p, p.damageSources().freeze(), 1f);
            }
            if (temp > 39.5f) { effect(p, MobEffects.WEAKNESS, 0); effect(p, MobEffects.DIG_SLOWDOWN, 0); }
            if (temp > 41f && p.tickCount % 100 == 0) hurt(p, p.damageSources().generic(), 1f);
        } else temp = 37f;
        if (Cfg.THIRST) {
            float base = 100f / ((float) Cfg.THIRST_MINUTES * 60f), drain = base;
            if (temp > 38.5f) drain *= 2f;
            if (p.isSprinting()) drain *= 1.8f;
            drain = Math.min(base * 3f, drain * Illness.thirstMul(p)); // never faster than 3x
            thirst = Math.max(0f, thirst - drain);
            if (thirst < 20f) effect(p, MobEffects.MOVEMENT_SLOWDOWN, 0);
            if (thirst < 10f) { effect(p, MobEffects.WEAKNESS, 0); effect(p, MobEffects.MOVEMENT_SLOWDOWN, 0); }
            if (thirst <= 0f && p.tickCount % 80 == 0) hurt(p, p.damageSources().starve(), 1f);
        } else thirst = 100f;
        t.putFloat("temp", temp);
        t.putFloat("thirst", thirst);
        if (Cfg.ILLNESS) Illness.tick(p, temp, amb);
        int depth = Pressure.tick(p);
        Net.CH.send(PacketDistributor.PLAYER.with(() -> p), new Net.Sync(temp, amb, thirst, Cfg.ILLNESS ? Illness.label(p) : "", depth));
    }

    static void effect(ServerPlayer p, MobEffect eff, int amp) {
        p.addEffect(new MobEffectInstance(eff, 60, amp, true, false, true));
    }

    /** like starvation: never kills on easy/normal, can kill on hard */
    static void hurt(ServerPlayer p, DamageSource src, float amt) {
        if (p.level().getDifficulty() == Difficulty.HARD) p.hurt(src, amt);
        else if (p.getHealth() > 2f) p.hurt(src, Math.min(amt, p.getHealth() - 1f));
    }

    static void addThirst(ServerPlayer p, float n) {
        CompoundTag t = tag(p);
        t.putFloat("thirst", Math.max(0f, Math.min(100f, t.getFloat("thirst") + n)));
    }

    /** coming back from the End keeps body and illness (Forge only copies its own sub-tag on its own) */
    @SubscribeEvent
    public void clone(PlayerEvent.Clone e) {
        if (e.isWasDeath() || !(e.getEntity() instanceof ServerPlayer np)) return;
        CompoundTag o = e.getOriginal().getPersistentData();
        if (o.contains(TAG)) np.getPersistentData().put(TAG, o.getCompound(TAG).copy());
    }

    @SubscribeEvent
    public void respawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.isEndConquered()) return;
        if (e.getEntity() instanceof ServerPlayer p) {
            CompoundTag t = tag(p);
            t.putFloat("temp", 37f);
            t.putFloat("thirst", 70f);
            t.remove("ill"); t.remove("chill"); t.remove("hot"); t.remove("dmax"); t.remove("dts");
        }
    }

    @SubscribeEvent
    public void drinkItem(LivingEntityUseItemEvent.Finish e) {
        if (!Cfg.THIRST || !(e.getEntity() instanceof ServerPlayer p)) return;
        ItemStack s = e.getItem();
        Item it = s.getItem();
        float n = 0;
        if (it == Items.POTION) n = PotionUtils.getPotion(s) == Potions.WATER ? 35f : 10f;
        else if (it == Items.MILK_BUCKET) n = 25f;
        else if (it == Items.HONEY_BOTTLE) n = 15f;
        else if (it == Items.MELON_SLICE) n = 10f;
        else if (it == Items.BEETROOT_SOUP || it == Items.MUSHROOM_STEW || it == Items.RABBIT_STEW || it == Items.SUSPICIOUS_STEW) n = 15f;
        else if (it == Items.APPLE) n = 4f;
        else if (it == Items.SWEET_BERRIES || it == Items.GLOW_BERRIES) n = 3f;
        if (n > 0) addThirst(p, n);
    }

    /** sneak + right-click with empty hands on water: a sip. Salt water makes it worse. */
    static void drink(ServerPlayer p, BlockPos pos) {
        if (!Cfg.THIRST || p.isSpectator()) return;
        if (!p.getMainHandItem().isEmpty() || !p.getOffhandItem().isEmpty()) return;
        if (p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) > 36) return;
        if (!p.level().getFluidState(pos).is(FluidTags.WATER)) return;
        long now = p.level().getGameTime();
        Long last = LAST_SIP.get(p.getUUID());
        if (last != null && now >= last && now - last < 10) return;
        LAST_SIP.put(p.getUUID(), now);
        String id = p.level().getBiome(pos).unwrapKey().map(k -> k.location().getPath()).orElse("");
        boolean salty = id.contains("ocean");
        addThirst(p, salty ? -4f : id.contains("swamp") ? 4f : 9f);
        if (!salty && Cfg.ILLNESS) Illness.waterRisk(p, id);
        p.level().playSound(null, p.blockPosition(), SoundEvents.GENERIC_DRINK, SoundSource.PLAYERS, 0.6f, 1f);
        p.swing(InteractionHand.MAIN_HAND, true);
        if (salty) p.displayClientMessage(Component.literal("Salt water - it makes you thirstier"), true);
    }
}
