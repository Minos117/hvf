package zaia.pipboy;

import net.minecraftforge.common.ForgeConfigSpec;

public final class PipConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue LIST_INVENTORY, LIST_CONTAINERS;
    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        LIST_INVENTORY = b.comment("Show the inventory (E) as a Pip-Boy list").define("listInventory", true);
        LIST_CONTAINERS = b.comment("Show chests and barrels as a two column list").define("listContainers", true);
        SPEC = b.build();
    }
}
