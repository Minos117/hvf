package zaia.vats;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.CapabilityManager;
import net.minecraftforge.common.capabilities.CapabilityToken;

import java.util.Arrays;

/** Per-player SPECIAL values. Stored in the player's data, so it is per player per world. */
public class SpecialData {
    public static final int TOTAL = 28, MIN = 1, MAX = 10, COUNT = Special.values().length;
    public static final Capability<SpecialData> CAP = CapabilityManager.get(new CapabilityToken<>() { });

    public final int[] v = new int[COUNT];
    public boolean locked;

    public SpecialData() { reset(); }

    public void reset() { Arrays.fill(v, MIN); locked = false; }

    public int get(Special s) { return v[s.ordinal()]; }

    public static boolean valid(int[] a) {
        if (a == null || a.length != COUNT) return false;
        int sum = 0;
        for (int x : a) { if (x < MIN || x > MAX) return false; sum += x; }
        return sum == TOTAL;
    }

    public void copyFrom(SpecialData o) { System.arraycopy(o.v, 0, v, 0, COUNT); locked = o.locked; }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putIntArray("V", v);
        t.putBoolean("Locked", locked);
        return t;
    }

    public void load(CompoundTag t) {
        int[] a = t.getIntArray("V");
        if (valid(a) || (a.length == COUNT && t.getBoolean("Locked") == false)) System.arraycopy(a, 0, v, 0, COUNT); else reset();
        locked = t.getBoolean("Locked") && valid(v);
    }

    public static SpecialData of(Player p) { return p.getCapability(CAP).resolve().orElse(null); }
}
