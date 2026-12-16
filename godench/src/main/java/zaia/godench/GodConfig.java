package zaia.godench;

import net.minecraftforge.common.ForgeConfigSpec;

/** config/godench-common.toml */
public final class GodConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue MAX_LEVEL;
    public static final ForgeConfigSpec.BooleanValue ALLOW_CONFLICTS;
    public static final ForgeConfigSpec.IntValue POOR_XP_PER_LEVEL;
    public static final ForgeConfigSpec.DoubleValue XP_MULT, BOOK_MULT;
    public static final ForgeConfigSpec.IntValue BOOK_CAP;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        MAX_LEVEL = b.comment("Highest level the altar can apply (255 is the most Minecraft 1.20.1 can read from an item).")
                .defineInRange("maxLevel", 255, 1, 255);
        ALLOW_CONFLICTS = b.comment("Allow enchantments that normally exclude each other (Sharpness + Smite, Fortune + Silk Touch ...) on one item.")
                .define("allowConflicts", true);
        POOR_XP_PER_LEVEL = b.comment("Poor Enchant table: experience levels paid for each enchantment level added (levels are capped at the vanilla maximum, no treasure enchantments, no conflicts). 0 = free.")
                .defineInRange("poorXpPerLevel", 1, 0, 10);
        XP_MULT = b.comment("Experience multiplier for everything that gives XP orbs (mining, kills, smelting, breeding...). 1.0 = vanilla.")
                .defineInRange("xpMultiplier", 2.0, 1.0, 20.0);
        BOOK_MULT = b.comment("Enchanted books found as loot (chests, fishing, mob drops) get their enchantment levels multiplied by this (2.0 = 200%). 1.0 = vanilla.")
                .defineInRange("bookLevelMultiplier", 2.0, 1.0, 10.0);
        BOOK_CAP = b.comment("Loot books are never boosted above this level (enchantments whose vanilla maximum is 1 stay at 1, levels already higher are left alone).")
                .defineInRange("bookLevelCap", 5, 1, 255);
        SPEC = b.build();
    }

    private GodConfig() { }
}
