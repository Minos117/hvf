package zaia.vats;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;

import java.util.Arrays;

/** Per-player SPECIAL, level, perks and AP. Stored in the player's data (per player per world); shared formulas live here. */
public class SpecialData {
    public static final int TOTAL = 28, MIN = 1, MAX = 10, COUNT = Special.values().length, MAX_LEVEL = 50;
    public static final Capability<SpecialData> CAP = CapabilityManager.get(new CapabilityToken<>() { });

    public final int[] v = new int[COUNT];
    public final int[] ranks = new int[Perk.values().length];
    public boolean locked;
    public int level = 1, xp, points;
    public float ap = -1;
    public transient float sentAp = -999;
    public static final int MAX_RAD = 1000;
    public int rad;
    public transient int sentRad = -1;
    /** share of the maximum health that radiation takes away (up to 90 %) */
    public double radPenalty() { return 0.9 * Mth.clamp(rad, 0, MAX_RAD) / MAX_RAD; }

    public SpecialData() { reset(); }

    /** resets only the SPECIAL values and the lock */
    public void reset() { Arrays.fill(v, MIN); locked = false; }

    public static boolean valid(int[] a) {
        if (a == null || a.length != COUNT) return false;
        int sum = 0;
        for (int x : a) { if (x < MIN || x > MAX) return false; sum += x; }
        return sum == TOTAL;
    }

    public void copyFrom(SpecialData o) {
        System.arraycopy(o.v, 0, v, 0, COUNT);
        System.arraycopy(o.ranks, 0, ranks, 0, ranks.length);
        rad = o.rad; locked = o.locked; level = o.level; xp = o.xp; points = o.points; ap = o.ap;
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putIntArray("V", v);
        t.putBoolean("Locked", locked);
        t.putInt("Lv", level); t.putInt("Xp", xp); t.putInt("Pts", points);
        t.putIntArray("Ranks", ranks);
        t.putFloat("Ap", ap);
        t.putInt("Rad", rad);
        return t;
    }

    public void load(CompoundTag t) {
        int[] a = t.getIntArray("V");
        boolean ok = a.length == COUNT;
        if (ok) for (int x : a) if (x < MIN || x > MAX) ok = false;
        if (ok) System.arraycopy(a, 0, v, 0, COUNT); else Arrays.fill(v, MIN);
        locked = t.getBoolean("Locked") && valid(v);
        level = t.contains("Lv") ? Mth.clamp(t.getInt("Lv"), 1, MAX_LEVEL) : 1;
        xp = Math.max(0, t.getInt("Xp"));
        points = Math.max(0, t.getInt("Pts"));
        int[] r = t.getIntArray("Ranks");
        for (int i = 0; i < ranks.length; i++) ranks[i] = i < r.length ? Mth.clamp(r[i], 0, Perk.MAX_RANK) : 0;
        ap = t.contains("Ap") ? t.getFloat("Ap") : -1;
        rad = Mth.clamp(t.getInt("Rad"), 0, MAX_RAD);
    }

    public static SpecialData of(Player p) { return p.getCapability(CAP).resolve().orElse(null); }

    // ---------------- formulas (same on client and server) ----------------
    public int rank(Perk p) { return ranks[p.ordinal()]; }

    /** SPECIAL value including perk ranks, capped at 10 */
    public int eff(Special s) {
        int r = 0;
        for (Perk p : Perk.values()) if (p.special == s) r += ranks[p.ordinal()];
        return Math.min(MAX, v[s.ordinal()] + r);
    }

    public int xpNeed() { return level >= MAX_LEVEL ? Integer.MAX_VALUE : 100 + 60 * (level - 1); }

    public float maxAp() { return 50 + 10 * (eff(Special.AGILITY) - 1) + 10 * rank(Perk.ACTION_BOY); }
    public float apRegenPerTick() { return (3f + 0.5f * (eff(Special.AGILITY) - 1)) / 20f * (1f + 0.15f * rank(Perk.QUICK_RECOVERY)); }
    public float meleeMult() { return 1f + 0.05f * (eff(Special.STRENGTH) - 1) + 0.10f * rank(Perk.HEAVY_HITTER); }
    public double hpBonus() { return 2.0 * (eff(Special.ENDURANCE) - 1) + 4.0 * rank(Perk.TOUGHNESS); }
    public double armorBonus() { return rank(Perk.PLATING); }
    public double kbRes() { return 0.1 * rank(Perk.STONE_SKIN); }
    public float xpMult() { return 1f + 0.05f * (eff(Special.INTELLIGENCE) - 1) + 0.10f * rank(Perk.SCHOLAR); }
    public float discount() { return Math.min(0.5f, 0.03f * (eff(Special.CHARISMA) - 1) + 0.05f * rank(Perk.HAGGLER)); }
    public float luckChance() { return 0.04f * (eff(Special.LUCK) - 1); }

    public double vatsRange() { return 40 + 3.0 * (eff(Special.PERCEPTION) - 1) + 4.0 * rank(Perk.STEADY_AIM); }

    public float vatsHit(VatsPart part, double dist) {
        // like Fallout 4: point blank is nearly certain, the chance falls steadily with distance, the head is the hardest, the torso the easiest
        float base = 0.88f + 0.02f * (eff(Special.PERCEPTION) - 1) + 0.05f * rank(Perk.SHARPSHOOTER);
        float mod = switch (part) { case HEAD -> -0.22f; case TORSO -> 0.07f; case LARM, RARM -> -0.12f; case LLEG, RLEG -> -0.06f; };
        float falloff = 0.014f * (float) Math.max(0, dist - 2);
        return Mth.clamp(base + mod - falloff, 0.03f, 0.95f);
    }

    public int vatsCost(VatsPart part) {
        int base = part == VatsPart.HEAD ? 20 : 15;
        return Math.max(1, (int) Math.ceil(base * (1.0 - 0.10 * rank(Perk.CAPACITOR))));
    }

    public float vatsDmg(VatsPart part) {
        return switch (part) {
            case HEAD -> 2.0f * (1f + 0.15f * rank(Perk.CRITICAL_EYE));
            case TORSO -> 1.25f;
            case LARM, RARM -> 0.75f;
            case LLEG, RLEG -> 0.6f;
        };
    }
}
