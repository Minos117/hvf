package zaia.vats;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Server side effects of the 12 later perks. Ranks come from the player's SpecialData; nothing happens until the SPECIAL stats are locked. */
public class MorePerks {
    private static final UUID SPD = UUID.fromString("5a1a0000-0000-4000-8000-0000000b0011"), ATK = UUID.fromString("5a1a0000-0000-4000-8000-0000000b0012");
    private static final Map<UUID, Long> WIND = new HashMap<>();

    private static SpecialData data(Player p) {
        SpecialData d = SpecialData.of(p);
        return d != null && d.locked ? d : null;
    }

    private static void mult(ServerPlayer p, Attribute a, UUID id, double v) {
        AttributeInstance i = p.getAttribute(a);
        if (i == null) return;
        AttributeModifier m = i.getModifier(id);
        if (m != null && m.getAmount() == v) return;
        if (m != null) i.removeModifier(id);
        if (v != 0) i.addTransientModifier(new AttributeModifier(id, "specialvats", v, AttributeModifier.Operation.MULTIPLY_BASE));
    }

    @SubscribeEvent
    public void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        SpecialData d = data(p);
        if (d == null) return;
        if (p.tickCount % 20 == 0) {
            mult(p, Attributes.MOVEMENT_SPEED, SPD, 0.05 * d.rank(Perk.FLEET_STEP));
            mult(p, Attributes.ATTACK_SPEED, ATK, 0.05 * d.rank(Perk.QUICK_HANDS));
        }
        int lg = d.rank(Perk.LIFEGIVER);
        if (lg > 0 && p.tickCount % 100 == 0 && p.isAlive() && p.getHealth() < p.getMaxHealth()) p.heal(0.5f * lg);
    }

    /** damage the player deals */
    @SubscribeEvent
    public void dealt(LivingHurtEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getEntity() == p) return;
        SpecialData d = data(p);
        if (d == null) return;
        float a = e.getAmount();
        boolean melee = e.getSource().getDirectEntity() == p && !e.getSource().is(DamageTypeTags.IS_PROJECTILE);
        if (!melee) a *= 1f + 0.08f * d.rank(Perk.GUNSLINGER);
        int ex = d.rank(Perk.EXECUTIONER);
        if (ex > 0 && e.getEntity().getHealth() < e.getEntity().getMaxHealth() * 0.3f) a *= 1f + 0.10f * ex;
        e.setAmount(a);
        int vp = d.rank(Perk.VAMPIRE);
        if (vp > 0 && melee) p.heal(a * 0.04f * vp);
    }

    /** damage the player takes */
    @SubscribeEvent
    public void taken(LivingHurtEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        SpecialData d = data(p);
        if (d == null) return;
        float a = e.getAmount();
        if (e.getSource().is(DamageTypeTags.IS_FALL)) a *= Math.max(0f, 1f - 0.15f * d.rank(Perk.FEATHERFALL));
        if (e.getSource().is(DamageTypeTags.IS_EXPLOSION)) a *= Math.max(0f, 1f - 0.15f * d.rank(Perk.BLAST_SHIELD));
        if (e.getSource().is(DamageTypeTags.IS_FIRE)) a *= Math.max(0f, 1f - 0.15f * d.rank(Perk.FIREPROOF));
        e.setAmount(a);
        int sw = d.rank(Perk.SECOND_WIND);
        long now = p.level().getGameTime();
        Long last = WIND.get(p.getUUID());
        if (sw > 0 && p.getHealth() - a <= p.getMaxHealth() * 0.3f && (last == null || now - last >= 1200)) {
            WIND.put(p.getUUID(), now);
            p.setAbsorptionAmount(Math.max(p.getAbsorptionAmount(), 2f * sw));
        }
    }

    @SubscribeEvent
    public void dodge(LivingAttackEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        SpecialData d = data(p);
        if (d != null && d.rank(Perk.EVASION) > 0 && p.getRandom().nextFloat() < 0.04f * d.rank(Perk.EVASION)) e.setCanceled(true);
    }

    @SubscribeEvent
    public void meal(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !e.getItem().isEdible()) return;
        SpecialData d = data(p);
        if (d != null && d.rank(Perk.HEARTY_MEAL) > 0) p.heal(1f * d.rank(Perk.HEARTY_MEAL));
    }
}
