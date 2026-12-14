package zaia.godench;

import net.minecraftforge.common.ForgeConfigSpec;

/** config/godench-common.toml */
public final class GodConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue MAX_LEVEL;
    public static final ForgeConfigSpec.BooleanValue ALLOW_CONFLICTS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        MAX_LEVEL = b.comment("Highest level the altar can apply (255 is the most Minecraft 1.20.1 can read from an item).")
                .defineInRange("maxLevel", 255, 1, 255);
        ALLOW_CONFLICTS = b.comment("Allow enchantments that normally exclude each other (Sharpness + Smite, Fortune + Silk Touch ...) on one item.")
                .define("allowConflicts", true);
        SPEC = b.build();
    }

    private GodConfig() { }
}
