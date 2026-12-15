package zaia.pipboy;

import net.minecraftforge.common.ForgeConfigSpec;

public final class PipConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue LIST_INVENTORY, LIST_CONTAINERS, PAUSE, HIDE_HOTBAR, FO4_KEYS;
    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        LIST_INVENTORY = b.comment("Show the inventory (E) as a Pip-Boy list").define("listInventory", true);
        LIST_CONTAINERS = b.comment("Show chests and barrels as a two column list").define("listContainers", true);
        PAUSE = b.comment("Pause the game while the Pip-Boy screens are open (single player only, never on a server)").define("pauseInSingleplayer", true);
        HIDE_HOTBAR = b.comment("Hide the vanilla 9 slot hotbar").define("hideHotbar", true);
        FO4_KEYS = b.comment("Fallout 4 keys: Tab = Pip-Boy, E = activate, Shift = sprint, Ctrl = sneak. Nothing is saved to options.txt").define("fallout4Keys", true);
        SPEC = b.build();
    }
}
