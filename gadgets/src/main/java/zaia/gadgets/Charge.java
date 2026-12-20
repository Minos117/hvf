package zaia.gadgets;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;

/** energy kept inside items (Fusion Core, Drone Battery) in NBT, 1 unit = 1 FE */
public final class Charge {
    public static boolean is(ItemStack s) { return s.getItem() instanceof FusionCoreItem || s.getItem() instanceof BatteryItem; }

    public static int cap(ItemStack s) {
        CompoundTag t = s.getTag();
        if (s.getItem() instanceof BatteryItem b) return GConfig.BAT_CAP.get() * b.mult();
        return t != null && t.contains("Cap") ? t.getInt("Cap") : GConfig.CORE_CAP.get();
    }

    public static int get(ItemStack s) {
        if (s.getItem() instanceof BatteryItem b && b.infinite()) return cap(s);
        CompoundTag t = s.getTag();
        if (t != null && t.contains("Charge")) return Math.min(t.getInt("Charge"), cap(s));
        return s.getItem() instanceof FusionCoreItem ? cap(s) : 0; // a new core is full, a new battery is empty
    }

    public static void set(ItemStack s, int v) { s.getOrCreateTag().putInt("Charge", Math.max(0, Math.min(v, cap(s)))); }

    /** returns how much was accepted */
    public static int receive(ItemStack s, int amount, boolean sim) {
        if (!is(s) || amount <= 0) return 0;
        if (s.getItem() instanceof BatteryItem b && b.infinite()) return 0;
        int cap = cap(s), ch = get(s);
        if (s.getItem() instanceof FusionCoreItem && ch <= 0) {
            int max = GConfig.CORE_CAP.get();
            cap = (int) Math.max(max * GConfig.MIN_CAP.get(), cap * (1.0 - GConfig.RECHARGE_PENALTY.get()));
        }
        int ok = Math.min(amount, cap - ch);
        if (ok <= 0) return 0;
        if (!sim) {
            if (s.getItem() instanceof FusionCoreItem) s.getOrCreateTag().putInt("Cap", cap);
            set(s, ch + ok);
        }
        return ok;
    }

    public static int extract(ItemStack s, int amount, boolean sim) {
        if (s.getItem() instanceof BatteryItem b && b.infinite()) return Math.max(0, amount);
        int ch = get(s), ok = Math.min(ch, amount);
        if (ok > 0 && !sim) set(s, ch - ok);
        return Math.max(ok, 0);
    }

    public static int percent(ItemStack s) { int c = cap(s); return c <= 0 ? 0 : (int) (100L * get(s) / c); }

    private Charge() { }
}
