package zaia.aim.crusher;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

/** config/zaiacrusher-common.toml */
public final class ZConfig {
    public static final ForgeConfigSpec SPEC;
    private static final ForgeConfigSpec.ConfigValue<List<? extends String>> BLACKLIST, FUELS;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        BLACKLIST = b.comment("Ore chunks the crusher will NOT accept. Write the item id (exdeorum:tin_ore_chunk) or just the metal (tin).")
                .defineListAllowEmpty("blacklist", List.of(), o -> o instanceof String);
        FUELS = b.comment("Extra fuel items besides coal and charcoal (item ids). Each gives 8 crushes.")
                .defineListAllowEmpty("extra_fuels", List.of(), o -> o instanceof String);
        SPEC = b.build();
    }

    public static boolean blocked(ResourceLocation id) {
        String metal = id.getPath().replace("_ore_chunk", "");
        for (String s : BLACKLIST.get()) if (s.equals(id.toString()) || s.equals(metal)) return true;
        return false;
    }

    public static boolean extraFuel(ResourceLocation id) { return FUELS.get().contains(id.toString()); }
}
