package zaia.lock;

import net.minecraftforge.common.ForgeConfigSpec;

public final class LockConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.DoubleValue CHANCE;
    public static final ForgeConfigSpec.IntValue MAX_LEVEL;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        CHANCE = b.comment("chance that a natural loot container (dungeon, village, ...) is locked when first opened").defineInRange("lockChance", 0.4, 0.0, 1.0);
        MAX_LEVEL = b.comment("highest lock level that can appear naturally (1 novice ... 5 master)").defineInRange("maxNaturalLevel", 4, 1, 5);
        SPEC = b.build();
    }

    private LockConfig() { }
}
