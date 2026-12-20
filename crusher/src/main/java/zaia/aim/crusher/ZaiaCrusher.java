package zaia.aim.crusher;

import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod("zaiacrusher")
public class ZaiaCrusher {
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, "zaiacrusher");
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, "zaiacrusher");
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, "zaiacrusher");

    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, "zaiacrusher");
    public static final RegistryObject<MenuType<ZCrusherMenu>> CRUSHER_MENU = MENUS.register("ore_crusher", () -> new MenuType<>(ZCrusherMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final RegistryObject<Block> CRUSHER = BLOCKS.register("ore_crusher", ZCrusherBlock::new);
    public static final RegistryObject<Item> CRUSHER_ITEM = ITEMS.register("ore_crusher", () -> new BlockItem(CRUSHER.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<ZCrusherBE>> CRUSHER_BE = BLOCK_ENTITIES.register("ore_crusher",
            () -> BlockEntityType.Builder.of(ZCrusherBE::new, CRUSHER.get()).build(null));

    public static final RegistryObject<MenuType<ZHopperMenu>> FHOPPER_MENU = MENUS.register("filter_hopper", () -> new MenuType<>(ZHopperMenu::new, FeatureFlags.DEFAULT_FLAGS));
    public static final RegistryObject<Block> FHOPPER = BLOCKS.register("filter_hopper", ZFilterHopperBlock::new);
    public static final RegistryObject<Item> FHOPPER_ITEM = ITEMS.register("filter_hopper", () -> new BlockItem(FHOPPER.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<ZFilterHopperBE>> FHOPPER_BE = BLOCK_ENTITIES.register("filter_hopper",
            () -> BlockEntityType.Builder.of(ZFilterHopperBE::new, FHOPPER.get()).build(null));

    public static final RegistryObject<MenuType<ZAutoMenu>> HAMMER_MENU = MENUS.register("auto_hammer", () -> new MenuType<>((id, inv) -> ZAutoMenu.client(ZaiaCrusher.HAMMER_MENU.get(), id, inv, false), FeatureFlags.DEFAULT_FLAGS));
    public static final RegistryObject<MenuType<ZAutoMenu>> SIEVE_MENU = MENUS.register("auto_sieve", () -> new MenuType<>((id, inv) -> ZAutoMenu.client(ZaiaCrusher.SIEVE_MENU.get(), id, inv, true), FeatureFlags.DEFAULT_FLAGS));
    public static final RegistryObject<Block> HAMMER = BLOCKS.register("auto_hammer", ZAutoBlock.AutoHammer::new);
    public static final RegistryObject<Item> HAMMER_ITEM = ITEMS.register("auto_hammer", () -> new BlockItem(HAMMER.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<ZAutoBE.Hammer>> HAMMER_BE = BLOCK_ENTITIES.register("auto_hammer",
            () -> BlockEntityType.Builder.of(ZAutoBE.Hammer::new, HAMMER.get()).build(null));
    public static final RegistryObject<Block> SIEVE = BLOCKS.register("auto_sieve", ZAutoBlock.AutoSieve::new);
    public static final RegistryObject<Item> SIEVE_ITEM = ITEMS.register("auto_sieve", () -> new BlockItem(SIEVE.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<ZAutoBE.Sieve>> SIEVE_BE = BLOCK_ENTITIES.register("auto_sieve",
            () -> BlockEntityType.Builder.of(ZAutoBE.Sieve::new, SIEVE.get()).build(null));

    public static final RegistryObject<Block> FURNACE = BLOCKS.register("lava_furnace", ZAutoBlock.LavaFurnace::new);
    public static final RegistryObject<Item> FURNACE_ITEM = ITEMS.register("lava_furnace", () -> new BlockItem(FURNACE.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<ZAutoBE.LavaFurnace>> FURNACE_BE = BLOCK_ENTITIES.register("lava_furnace",
            () -> BlockEntityType.Builder.of(ZAutoBE.LavaFurnace::new, FURNACE.get()).build(null));

    public static final RegistryObject<Block> FPIPE = BLOCKS.register("fluid_pipe", ZFluidPipeBlock::new);
    public static final RegistryObject<Item> FPIPE_ITEM = ITEMS.register("fluid_pipe", () -> new BlockItem(FPIPE.get(), new Item.Properties()));
    public static final RegistryObject<Block> FVALVE = BLOCKS.register("fluid_valve", ZFluidValveBlock::new);
    public static final RegistryObject<Item> FVALVE_ITEM = ITEMS.register("fluid_valve", () -> new BlockItem(FVALVE.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<ZFluidPipeBE>> FPIPE_BE = BLOCK_ENTITIES.register("fluid_pipe",
            () -> BlockEntityType.Builder.of(ZFluidPipeBE::new, FPIPE.get()).build(null));

    public static final RegistryObject<Block> PIPE = BLOCKS.register("item_pipe", ZPipeBlock::new);
    public static final RegistryObject<Item> PIPE_ITEM = ITEMS.register("item_pipe", () -> new BlockItem(PIPE.get(), new Item.Properties()));
    public static final RegistryObject<Block> EXTRACTOR = BLOCKS.register("pipe_extractor", ZPipeBlock.Extractor::new);
    public static final RegistryObject<Item> EXTRACTOR_ITEM = ITEMS.register("pipe_extractor", () -> new BlockItem(EXTRACTOR.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<ZExtractorBE>> EXTRACTOR_BE = BLOCK_ENTITIES.register("pipe_extractor",
            () -> BlockEntityType.Builder.of(ZExtractorBE::new, EXTRACTOR.get(), PIPE.get()).build(null));
    public static final RegistryObject<MenuType<ZPipeMenu>> PIPE_MENU = MENUS.register("pipe_filter", () -> new MenuType<>((id, inv) -> ZPipeMenu.client(ZaiaCrusher.PIPE_MENU.get(), id, inv), FeatureFlags.DEFAULT_FLAGS));
    public static final RegistryObject<Item> WRENCH = ITEMS.register("pipe_wrench", ZWrenchItem::new);

    public static final RegistryObject<Block> MELTER = BLOCKS.register("cobble_melter", MelterBlock::new);
    public static final RegistryObject<Block> MELTER_PART = BLOCKS.register("cobble_melter_part", MelterBlock.Part::new);
    public static final RegistryObject<Item> MELTER_ITEM = ITEMS.register("cobble_melter", () -> new MelterItem(MELTER.get(), new Item.Properties()));
    public static final RegistryObject<Item> MELTER_UPGRADE = ITEMS.register("melter_upgrade", () -> new Item(new Item.Properties()));
    public static final RegistryObject<BlockEntityType<MelterBE>> MELTER_BE = BLOCK_ENTITIES.register("cobble_melter",
            () -> BlockEntityType.Builder.of(MelterBE::new, MELTER.get()).build(null));
    public static final RegistryObject<BlockEntityType<MelterPartBE>> MELTER_PART_BE = BLOCK_ENTITIES.register("cobble_melter_part",
            () -> BlockEntityType.Builder.of(MelterPartBE::new, MELTER_PART.get()).build(null));
    public static final RegistryObject<MenuType<MelterMenu>> MELTER_MENU = MENUS.register("cobble_melter", () -> new MenuType<>(MelterMenu::client, FeatureFlags.DEFAULT_FLAGS));

    public ZaiaCrusher() {
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.AddReloadListenerEvent e) -> ZAutoRecipes.clear());
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        net.minecraftforge.fml.ModLoadingContext.get().registerConfig(net.minecraftforge.fml.config.ModConfig.Type.COMMON, ZConfig.SPEC);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        MENUS.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) { e.accept(CRUSHER_ITEM); e.accept(FHOPPER_ITEM); e.accept(HAMMER_ITEM); e.accept(SIEVE_ITEM); e.accept(PIPE_ITEM); e.accept(EXTRACTOR_ITEM); e.accept(WRENCH); e.accept(FURNACE_ITEM); e.accept(FPIPE_ITEM); e.accept(FVALVE_ITEM); e.accept(MELTER_ITEM); e.accept(MELTER_UPGRADE); }
        });
    }
}
