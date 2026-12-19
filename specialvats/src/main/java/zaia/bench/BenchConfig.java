package zaia.bench;

import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

public final class BenchConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue RADIUS, MAX_UNITS, COOK_INTERVAL, COOK_COST;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> EXTRA;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        RADIUS = b.comment("Radius (blocks) in which chests / barrels / shulker boxes are used as material source").defineInRange("radius", 10, 1, 32);
        MAX_UNITS = b.comment("Most items made by one click").defineInRange("maxPerClick", 512, 1, 4096);
        EXTRA = b.comment("Extra storage blocks (modded) read through the item-handler capability; a trailing * matches a whole mod, e.g. sophisticatedstorage:*")
            .defineList("extraStorage", List.of("sophisticatedstorage:*", "ironchest:*", "functionalstorage:*", "storagedrawers:*"), o -> o instanceof String);
        COOK_INTERVAL = b.comment("Cooking station: ticks between two auto-cooked items").defineInRange("cookInterval", 20, 1, 1200);
        COOK_COST = b.comment("Cooking station: fuel burn-time units used per cooked item (a coal is 1600, a smoker needs 100 per item)").defineInRange("cookCost", 100, 1, 10000);
        SPEC = b.build();
    }

    private BenchConfig() { }
}
