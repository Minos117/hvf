package zaia.pokeball;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;

/** the four work stations; positions are in the model's own frame (x 0..2 wide, z 0..3 long, controller at 0,0) */
public enum Kind {
    WOOD("logging_station", "station_wood", Items.IRON_AXE, 1.1, 1.95, 1.45, 1.15),
    STONE("stone_station", "station_stone", Items.IRON_PICKAXE, 0.95, 1.95, 1.35, 0.85),
    ORE("ore_station", "station_ore", Items.DIAMOND_PICKAXE, 0.95, 1.95, 1.35, 0.85),
    FARM("farm_station", "station_farm", Items.IRON_HOE, 0.78, 1.55, 1.35, 1.0);

    public final String id, model;
    public final Item tool;
    public final double mobX, mobZ, lookX, lookZ;

    Kind(String id, String model, Item tool, double mx, double mz, double lx, double lz) {
        this.id = id; this.model = model; this.tool = tool; mobX = mx; mobZ = mz; lookX = lx; lookZ = lz;
    }

    public static final Item[] LOGS = {Items.OAK_LOG, Items.SPRUCE_LOG, Items.BIRCH_LOG, Items.JUNGLE_LOG, Items.ACACIA_LOG, Items.DARK_OAK_LOG, Items.MANGROVE_LOG, Items.CHERRY_LOG};
    public static final Item[] SAPLINGS = {Items.OAK_SAPLING, Items.SPRUCE_SAPLING, Items.BIRCH_SAPLING, Items.JUNGLE_SAPLING, Items.ACACIA_SAPLING, Items.DARK_OAK_SAPLING, Items.MANGROVE_PROPAGULE, Items.CHERRY_SAPLING};
    public static final Item[] STONES = {Items.COBBLESTONE, Items.STONE, Items.GRANITE, Items.DIORITE, Items.ANDESITE, Items.COBBLED_DEEPSLATE, Items.TUFF, Items.BLACKSTONE};

    public Item[] choices() { return this == WOOD ? LOGS : this == STONE ? STONES : new Item[0]; }
    public int cfgSlots() { return this == ORE ? 1 : this == FARM ? 3 : 0; }

    /** rotates a point of the model frame (block units, controller block = 0..1) by k quarter turns around the controller centre */
    public static double[] rot(int k, double x, double z) {
        double a = x - 0.5, b = z - 0.5;
        for (int i = 0; i < k; i++) { double t = a; a = -b; b = t; }
        return new double[]{a + 0.5, b + 0.5};
    }
    /** same for whole-block offsets */
    public static int[] rotI(int k, int x, int z) {
        for (int i = 0; i < k; i++) { int t = x; x = -z; z = t; }
        return new int[]{x, z};
    }
}
