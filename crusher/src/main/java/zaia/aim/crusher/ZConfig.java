package zaia.aim.crusher;

import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.common.ForgeConfigSpec;

import java.util.List;

/** config/zaiacrusher-common.toml */
public final class ZConfig {
    public static final ForgeConfigSpec SPEC;
    private static final ForgeConfigSpec.ConfigValue<List<? extends String>> BLACKLIST, FUELS;
    private static final ForgeConfigSpec.IntValue HAMMER_TICKS, SIEVE_TICKS, COAL_TICKS, FURNACE_TICKS, TANK_MB, PUMP_MB, MELT_RATE, MELT_FE, MELT_FECAP, MELT_FEIN, MELT_TANK;
    private static final ForgeConfigSpec.ConfigValue<List<? extends String>> FLUID_FUELS;
    private static final ForgeConfigSpec.BooleanValue DETECT;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        BLACKLIST = b.comment("Ore chunks the crusher will NOT accept. Write the item id (exdeorum:tin_ore_chunk) or just the metal (tin).")
                .defineListAllowEmpty("blacklist", List.of(), o -> o instanceof String);
        FUELS = b.comment("Extra fuel items besides coal and charcoal (item ids). Each gives 8 crushes.")
                .defineListAllowEmpty("extra_fuels", List.of(), o -> o instanceof String);
        HAMMER_TICKS = b.comment("Auto Hammer: ticks per hit (Ex Deorum's electric hammer needs 100, this is 30% slower); Efficiency speeds it up").defineInRange("hammer_ticks", 130, 20, 100000);
        SIEVE_TICKS = b.comment("Auto Sieve: ticks per sift (Ex Deorum's electric sieve needs 100, this is 30% slower); Efficiency speeds it up").defineInRange("sieve_ticks", 130, 20, 100000);
        COAL_TICKS = b.comment("Burn time of one coal or charcoal in the Auto Hammer / Auto Sieve").defineInRange("auto_coal_ticks", 1600, 20, 100000);
        FLUID_FUELS = b.comment("Fluid fuels: \"fluid_id=burn ticks per bucket\". Lava is 20000 like in a vanilla furnace.")
                .defineListAllowEmpty("fluid_fuels", List.of("minecraft:lava=20000"), o -> o instanceof String);
        DETECT = b.comment("Also burn any fluid whose id contains oil, diesel, fuel, gasoline, creosote or ethanol (15000 ticks per bucket)").define("detect_oil_fluids", true);
        TANK_MB = b.comment("Fuel tank size of the Auto Hammer / Auto Sieve / Lava Furnace (mB)").defineInRange("fuel_tank_mb", 4000, 1000, 1000000);
        FURNACE_TICKS = b.comment("Lava Furnace: ticks per item at normal speed (vanilla furnace is 200); Efficiency book speeds it up").defineInRange("lava_furnace_ticks", 100, 10, 100000);
        PUMP_MB = b.comment("Suction pipe: mB moved per second").defineInRange("pump_mb_per_second", 4000, 100, 1000000);
        MELT_RATE = b.comment("Cobble Melter: mB of lava per tick at tier 0 (x1.5 per upgrade)").defineInRange("melter_mb_per_tick", 10, 1, 100000);
        MELT_FE = b.comment("Cobble Melter: FE per bucket (1000 mB) of lava at tier 0, 10% cheaper per upgrade tier (a Fusion Core or FE from pipes pays it)").defineInRange("melter_fe_per_bucket_v2", 1000, 0, 100000000);
        MELT_FECAP = b.comment("Cobble Melter: internal FE buffer").defineInRange("melter_fe_buffer", 1000000, 1000, 3000000);
        MELT_FEIN = b.comment("Cobble Melter: max FE accepted per tick").defineInRange("melter_fe_input", 20000, 1, 3000000);
        MELT_TANK = b.comment("Cobble Melter: lava tank at tier 0 (mB, doubles per upgrade)").defineInRange("melter_tank_mb", 8000, 1000, 8000);
        SPEC = b.build();
    }

    public static int hammerTicks() { return HAMMER_TICKS.get(); }
    public static int sieveTicks() { return SIEVE_TICKS.get(); }
    public static int furnaceTicks() { return FURNACE_TICKS.get(); }
    public static int melterRate() { return MELT_RATE.get(); }
    public static int melterFe() { return MELT_FE.get(); }
    public static int melterFeCap() { return MELT_FECAP.get(); }
    public static int melterFeIn() { return MELT_FEIN.get(); }
    public static int melterTankMb() { return MELT_TANK.get(); }
    public static int tankMb() { return TANK_MB.get(); }
    public static int pumpMb() { return PUMP_MB.get(); }

    /** burn ticks per bucket of this fluid, 0 when it is no fuel */
    public static int fluidFuel(net.minecraft.world.level.material.Fluid f) {
        var k = net.minecraftforge.registries.ForgeRegistries.FLUIDS.getKey(f);
        if (k == null || f == net.minecraft.world.level.material.Fluids.EMPTY) return 0;
        for (String e : FLUID_FUELS.get()) {
            int i = e.indexOf('=');
            if (i > 0 && e.substring(0, i).trim().equals(k.toString())) { try { return Integer.parseInt(e.substring(i + 1).trim()); } catch (NumberFormatException ex) { return 0; } }
        }
        if (DETECT.get()) { String p = k.getPath(); if (p.contains("oil") || p.contains("diesel") || p.contains("fuel") || p.contains("gasoline") || p.contains("creosote") || p.contains("ethanol")) return 15000; }
        return 0;
    }

    public static int coalTicks() { return COAL_TICKS.get(); }

    public static boolean blocked(ResourceLocation id) {
        String metal = id.getPath().replace("_ore_chunk", "");
        for (String s : BLACKLIST.get()) if (s.equals(id.toString()) || s.equals(metal)) return true;
        return false;
    }

    public static boolean extraFuel(ResourceLocation id) { return FUELS.get().contains(id.toString()); }
}
