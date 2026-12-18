package zaia.lock;

import net.minecraftforge.common.ForgeConfigSpec;

public final class LockConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.DoubleValue CHANCE;
    public static final ForgeConfigSpec.IntValue MAX_LEVEL;
    public static final ForgeConfigSpec.DoubleValue PICK_CHANCE;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        CHANCE = b.comment("chance that a natural chest or door is locked when its chunk is generated").defineInRange("naturalLockChance", 1.0, 0.0, 1.0);
        MAX_LEVEL = b.comment("highest lock level that can appear naturally (1 novice ... 5 master)").defineInRange("maxNaturalLevel", 4, 1, 5);
        PICK_CHANCE = b.comment("base chance that a loot chest holds 1-3 lockpicks (+10% per point of Luck)").defineInRange("pickChance", 0.5, 0.0, 1.0);
        SPEC = b.build();
    }

    private LockConfig() { }
}
