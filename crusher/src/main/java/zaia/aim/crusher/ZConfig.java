package zaia.aim.crusher;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

/** config/zaiacrusher-common.toml */
public final class ZConfig {
    public static final ForgeConfigSpec SPEC;
    private static final ForgeConfigSpec.ConfigValue<List<? extends String>> BLACKLIST, FUELS;
    private static final ForgeConfigSpec.IntValue HAMMER_TICKS, SIEVE_TICKS, COAL_TICKS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        BLACKLIST = b.comment("Ore chunks the crusher will NOT accept. Write the item id (exdeorum:tin_ore_chunk) or just the metal (tin).")
                .defineListAllowEmpty("blacklist", List.of(), o -> o instanceof String);
        FUELS = b.comment("Extra fuel items besides coal and charcoal (item ids). Each gives 8 crushes.")
                .defineListAllowEmpty("extra_fuels", List.of(), o -> o instanceof String);
        HAMMER_TICKS = b.comment("Auto Hammer: ticks per hit (Ex Deorum's electric hammer needs 100, this is 30% slower); Efficiency speeds it up").defineInRange("hammer_ticks", 130, 20, 100000);
        SIEVE_TICKS = b.comment("Auto Sieve: ticks per sift (Ex Deorum's electric sieve needs 100, this is 30% slower); Efficiency speeds it up").defineInRange("sieve_ticks", 130, 20, 100000);
        COAL_TICKS = b.comment("Burn time of one coal or charcoal in the Auto Hammer / Auto Sieve").defineInRange("auto_coal_ticks", 1600, 20, 100000);
        SPEC = b.build();
    }

    public static int hammerTicks() { return HAMMER_TICKS.get(); }
    public static int sieveTicks() { return SIEVE_TICKS.get(); }
    public static int coalTicks() { return COAL_TICKS.get(); }

    public static boolean blocked(ResourceLocation id) {
        String metal = id.getPath().replace("_ore_chunk", "");
        for (String s : BLACKLIST.get()) if (s.equals(id.toString()) || s.equals(metal)) return true;
        return false;
    }

    public static boolean extraFuel(ResourceLocation id) { return FUELS.get().contains(id.toString()); }
}
