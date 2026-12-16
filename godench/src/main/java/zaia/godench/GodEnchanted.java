package zaia.godench;

import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(GodEnchanted.ID)
public class GodEnchanted {
    public static final String ID = "godench";

    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ID);
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, ID);

    public static final RegistryObject<Block> ALTAR = BLOCKS.register("god_enchanted", GodEnchantedBlock::new);
    public static final RegistryObject<Item> ALTAR_ITEM = ITEMS.register("god_enchanted", () -> new BlockItem(ALTAR.get(), new Item.Properties().rarity(net.minecraft.world.item.Rarity.EPIC)));
    public static final RegistryObject<BlockEntityType<GodEnchantedBE>> ALTAR_BE = BLOCK_ENTITIES.register("god_enchanted",
            () -> BlockEntityType.Builder.of(GodEnchantedBE::new, ALTAR.get()).build(null));
    public static final RegistryObject<MenuType<GodEnchantedMenu>> ALTAR_MENU = MENUS.register("god_enchanted",
            () -> new MenuType<>(GodEnchantedMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final RegistryObject<Block> POOR_ALTAR = BLOCKS.register("poor_enchanted", PoorEnchantedBlock::new);
    public static final RegistryObject<Item> POOR_ITEM = ITEMS.register("poor_enchanted", () -> new BlockItem(POOR_ALTAR.get(), new Item.Properties()));
    public static final RegistryObject<MenuType<PoorEnchantedMenu>> POOR_MENU = MENUS.register("poor_enchanted",
            () -> new MenuType<>(PoorEnchantedMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final DeferredRegister<com.mojang.serialization.Codec<? extends net.minecraftforge.common.loot.IGlobalLootModifier>> GLM =
            DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, ID);
    public static final RegistryObject<com.mojang.serialization.Codec<? extends net.minecraftforge.common.loot.IGlobalLootModifier>> BOOK_BOOST =
            GLM.register("book_boost", () -> BookBoost.CODEC);

    public GodEnchanted() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, GodConfig.SPEC);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        BLOCK_ENTITIES.register(bus);
        MENUS.register(bus);
        GLM.register(bus);
        Net.init();
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new MoreXp());
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) { e.accept(ALTAR_ITEM); e.accept(POOR_ITEM); }
        });
    }
}
