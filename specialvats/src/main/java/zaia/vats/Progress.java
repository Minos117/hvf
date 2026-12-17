package zaia.vats;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.MerchantMenu;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerContainerEvent;
import net.minecraftforge.event.entity.player.PlayerXpEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.UUID;

/** Server side: XP and levels, perk buying, AP, and the SPECIAL effects on the world. */
public class Progress {
    private static final UUID HP = UUID.fromString("5a1a0000-0000-4000-8000-0000000b0001"),
            AR = UUID.fromString("5a1a0000-0000-4000-8000-0000000b0002"),
            KB = UUID.fromString("5a1a0000-0000-4000-8000-0000000b0003"),
            RAD = UUID.fromString("5a1a0000-0000-4000-8000-0000000b0004");

    // ---------- XP / level ----------
    public static void addXp(ServerPlayer p, int base) {
        SpecialData d = SpecialData.of(p);
        if (d == null || !d.locked || base <= 0) return;
        d.xp += Math.max(1, Math.round(base * d.xpMult()));
        boolean up = false;
        while (d.level < SpecialData.MAX_LEVEL && d.xp >= d.xpNeed()) {
            d.xp -= d.xpNeed();
            d.level++;
            d.points++;
            up = true;
        }
        if (d.level >= SpecialData.MAX_LEVEL) d.xp = 0;
        if (up) {
            p.displayClientMessage(Component.translatable("specialvats.levelup", d.level, d.points), false);
            p.playNotifySound(SoundEvents.PLAYER_LEVELUP, SoundSource.PLAYERS, 1f, 1f);
        }
        Net.sync(p, false);
    }

    @SubscribeEvent
    public void kill(LivingDeathEvent e) {
        if (e.getSource().getEntity() instanceof ServerPlayer p && e.getEntity() != p && !(e.getEntity() instanceof Player)) {
            addXp(p, (int) (5 + e.getEntity().getMaxHealth() * 1.5));
        }
    }

    /** Intelligence/Scholar also boost vanilla XP orbs; orbs feed SPECIAL XP too */
    @SubscribeEvent
    public void orb(PlayerXpEvent.XpChange e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getAmount() <= 0) return;
        SpecialData d = SpecialData.of(p);
        if (d == null || !d.locked) return;
        int raw = e.getAmount();
        e.setAmount((int) Math.ceil(raw * d.xpMult()));
        addXp(p, raw * 3);
    }

    // ---------- perks ----------
    public static void buy(ServerPlayer p, int idx) {
        SpecialData d = SpecialData.of(p);
        Perk[] all = Perk.values();
        if (d == null || !d.locked || idx < 0 || idx >= all.length) return;
        Perk perk = all[idx];
        int r = d.rank(perk);
        if (r >= Perk.MAX_RANK || d.points <= 0 || d.level < Perk.reqLevel(r + 1)) { Net.sync(p, false); return; }
        if (perk.special != null && d.eff(perk.special) >= SpecialData.MAX) { Net.sync(p, false); return; }   // already 10
        d.ranks[idx]++;
        d.points--;
        apply(p);
        Net.sync(p, false);
    }

    // ---------- attributes ----------
    public static void apply(ServerPlayer p) {
        SpecialData d = SpecialData.of(p);
        if (d == null) return;
        set(p, Attributes.MAX_HEALTH, HP, d.hpBonus());
        set(p, Attributes.MAX_HEALTH, RAD, -d.radPenalty() * (20.0 + d.hpBonus()));
        set(p, Attributes.ARMOR, AR, d.armorBonus());
        set(p, Attributes.KNOCKBACK_RESISTANCE, KB, d.kbRes());
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
        if (d.ap < 0 || d.ap > d.maxAp()) d.ap = d.maxAp();
    }

    private static void set(ServerPlayer p, Attribute a, UUID id, double v) {
        AttributeInstance i = p.getAttribute(a);
        if (i == null) return;
        AttributeModifier m = i.getModifier(id);
        if (m != null && m.getAmount() == v) return;
        if (m != null) i.removeModifier(id);
        if (v != 0) i.addTransientModifier(new AttributeModifier(id, "specialvats", v, AttributeModifier.Operation.ADDITION));
    }

    // ---------- AP regen / refresh ----------
    @SubscribeEvent
    public void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        SpecialData d = SpecialData.of(p);
        if (d == null) return;
        if (d.ap < 0) apply(p);
        if (d.rad != d.sentRad) { d.sentRad = d.rad; Net.sendRad(p, d.rad); }
        float max = d.maxAp();
        d.ap = Math.min(max, d.ap + d.apRegenPerTick());
        if (p.tickCount % 100 == 0) apply(p);
        if (Math.abs(d.ap - d.sentAp) >= 1f || (d.ap != d.sentAp && p.tickCount % 10 == 0)) Net.sendAp(p, d);
    }

    // ---------- Strength: melee damage, multiplied on top of enchantments ----------
    @SubscribeEvent
    public void melee(LivingHurtEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p)) return;
        if (e.getSource().getDirectEntity() != p || e.getSource().is(DamageTypeTags.IS_PROJECTILE)) return;
        SpecialData d = SpecialData.of(p);
        if (d != null && d.locked) e.setAmount(e.getAmount() * d.meleeMult());
    }

    // ---------- Charisma: cheaper trades (recomputed on every trade start, so it never stacks) ----------
    @SubscribeEvent
    public void trade(PlayerContainerEvent.Open e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(e.getContainer() instanceof MerchantMenu m)) return;
        SpecialData d = SpecialData.of(p);
        if (d == null || !d.locked || d.discount() <= 0) return;
        for (MerchantOffer o : m.getOffers()) {
            int cut = (int) Math.floor(o.getBaseCostA().getCount() * d.discount());
            if (cut > 0) o.addToSpecialPriceDiff(-cut);
        }
    }
}
