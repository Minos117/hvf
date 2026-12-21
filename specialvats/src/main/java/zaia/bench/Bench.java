package zaia.bench;

import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(Bench.ID)
public class Bench {
    public static final String ID = "zaiabench";
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    public static final RegistryObject<Block> BLOCK = BLOCKS.register("workbench", BenchBlock::new);
    public static final RegistryObject<Item> ITEM = ITEMS.register("workbench", () -> new BlockItem(BLOCK.get(), new Item.Properties()));

    public static final RegistryObject<Block> ARMOR = BLOCKS.register("armor_bench", () -> new BenchBlock(1));
    public static final RegistryObject<Item> ARMOR_ITEM = ITEMS.register("armor_bench", () -> new BlockItem(ARMOR.get(), new Item.Properties()));
    public static final RegistryObject<Block> TOOLS = BLOCKS.register("tool_bench", () -> new BenchBlock(2));
    public static final RegistryObject<Item> TOOLS_ITEM = ITEMS.register("tool_bench", () -> new BlockItem(TOOLS.get(), new Item.Properties()));
    public static final RegistryObject<Block> BUILD = BLOCKS.register("block_bench", () -> new BenchBlock(3));
    public static final RegistryObject<Item> BUILD_ITEM = ITEMS.register("block_bench", () -> new BlockItem(BUILD.get(), new Item.Properties()));

    public static final RegistryObject<Block> COOK = BLOCKS.register("cooking_station", CookBlock::new);
    public static final RegistryObject<Item> COOK_ITEM = ITEMS.register("cooking_station", () -> new BlockItem(COOK.get(), new Item.Properties()));

    public static final RegistryObject<Block> GROW1 = BLOCKS.register("growth_1", () -> new GrowthBlock(0));
    public static final RegistryObject<Item> GROW1_ITEM = ITEMS.register("growth_1", () -> new BlockItem(GROW1.get(), new Item.Properties()));
    public static final RegistryObject<Block> GROW2 = BLOCKS.register("growth_2", () -> new GrowthBlock(1));
    public static final RegistryObject<Item> GROW2_ITEM = ITEMS.register("growth_2", () -> new BlockItem(GROW2.get(), new Item.Properties()));
    public static final RegistryObject<Block> GROW3 = BLOCKS.register("growth_3", () -> new GrowthBlock(2));
    public static final RegistryObject<Item> GROW3_ITEM = ITEMS.register("growth_3", () -> new BlockItem(GROW3.get(), new Item.Properties()));

    public static final DeferredRegister<BlockEntityType<?>> BES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, ID);
    public static final RegistryObject<Block> VAULT = BLOCKS.register("vault", VaultBlock::new);
    public static final RegistryObject<Item> VAULT_ITEM = ITEMS.register("vault", () -> new BlockItem(VAULT.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<VaultBE>> VAULT_BE = BES.register("vault", () -> BlockEntityType.Builder.of(VaultBE::new, VAULT.get()).build(null));
    public static final RegistryObject<MenuType<VaultMenu>> VAULT_MENU = MENUS.register("vault", () -> IForgeMenuType.create((id, inv, buf) -> new VaultMenu(id, inv, buf.readBlockPos())));

    public static final RegistryObject<BlockEntityType<CookBE>> COOK_BE = BES.register("cooking_station", () -> BlockEntityType.Builder.of(CookBE::new, COOK.get()).build(null));
    public static final RegistryObject<MenuType<CookMenu>> COOK_MENU = MENUS.register("cooking_station", () -> IForgeMenuType.create((id, inv, buf) -> new CookMenu(id, inv, buf.readBlockPos())));

    /** client: open the Pip-Boy CRAFT page (2x2 recipes, materials from the chests around you) */
    public static void openPip() { Net.CH.sendToServer(new Net.PipOpen()); }

    public Bench() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, BenchConfig.SPEC);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BES.register(bus);
        MENUS.register(bus);
        Net.init();
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) { e.accept(ITEM); e.accept(ARMOR_ITEM); e.accept(TOOLS_ITEM); e.accept(BUILD_ITEM); e.accept(VAULT_ITEM); e.accept(COOK_ITEM); e.accept(GROW1_ITEM); e.accept(GROW2_ITEM); e.accept(GROW3_ITEM); }
        });
    }
}
