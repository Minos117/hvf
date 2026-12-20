package zaia.pokeball;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

@Mod(ZaiaPokeball.ID)
public class ZaiaPokeball {
    public static final String ID = "zaiapokeball";
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, ID);
    public static final DeferredRegister<BlockEntityType<?>> BES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, ID);
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, ID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ID);

    public static final RegistryObject<Item> BALL = ITEMS.register("pokeball", () -> new BallItem(new Item.Properties().stacksTo(16), false));
    public static final RegistryObject<Item> FULL = ITEMS.register("pokeball_full", () -> new BallItem(new Item.Properties().stacksTo(1), true));
    public static final RegistryObject<Item> MASTER = ITEMS.register("master_ball", () -> new BallItem(new Item.Properties().stacksTo(16).rarity(net.minecraft.world.item.Rarity.EPIC), false));
    public static final RegistryObject<Item> MASTER_FULL = ITEMS.register("master_ball_full", () -> new BallItem(new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC), true));
    public static final RegistryObject<EntityType<PokeballEntity>> THROWN = ENTITIES.register("pokeball",
            () -> EntityType.Builder.<PokeballEntity>of(PokeballEntity::new, MobCategory.MISC).sized(0.25f, 0.25f).clientTrackingRange(4).updateInterval(10).build("pokeball"));

    public static final Map<Kind, RegistryObject<Block>> STATIONS = new EnumMap<>(Kind.class);
    public static final List<RegistryObject<Item>> STATION_ITEMS = new ArrayList<>();
    static {
        for (Kind k : Kind.values()) {
            RegistryObject<Block> b = BLOCKS.register(k.id, () -> new StationBlock(k));
            STATIONS.put(k, b);
            STATION_ITEMS.add(ITEMS.register(k.id, () -> new StationItem(b.get(), new Item.Properties().stacksTo(1))));
        }
    }
    public static final RegistryObject<Block> STATION_PART = BLOCKS.register("station_part", StationPart::new);
    public static final RegistryObject<BlockEntityType<StationBE>> STATION_BE = BES.register("station",
            () -> BlockEntityType.Builder.of(StationBE::new, STATIONS.values().stream().map(Supplier::get).toArray(Block[]::new)).build(null));
    public static final RegistryObject<BlockEntityType<StationPart.PartBE>> PART_BE = BES.register("station_part",
            () -> BlockEntityType.Builder.of(StationPart.PartBE::new, STATION_PART.get()).build(null));
    public static final RegistryObject<MenuType<AllyMenu>> ALLY_MENU = MENUS.register("ally", () -> IForgeMenuType.create(AllyMenu::client));
    public static final RegistryObject<MenuType<StationMenu>> STATION_MENU = MENUS.register("station", () -> IForgeMenuType.create(StationMenu::client));

    public static final RegistryObject<Item> SENTRY_MOUNT = ITEMS.register("sentry_mount", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> CHIP_BLANK = ITEMS.register("chip_blank", () -> new ChipItem(ChipItem.Type.BLANK, () -> Items.AIR, 1));
    public static final RegistryObject<Item> CHIP_SPEED = ITEMS.register("chip_speed", () -> new ChipItem(ChipItem.Type.SPEED, () -> Items.AIR, 1));
    public static final RegistryObject<Item> CHIP_YIELD = ITEMS.register("chip_yield", () -> new ChipItem(ChipItem.Type.YIELD, () -> Items.AIR, 1));
    public static final RegistryObject<Item> CHIP_LIFE = ITEMS.register("chip_life", () -> new ChipItem(ChipItem.Type.LIFE, () -> Items.AIR, 1));
    public static final String[][] ORES = {{"coal", "coal", "1"}, {"iron", "raw_iron", "2"}, {"copper", "raw_copper", "2"}, {"gold", "raw_gold", "3"},
            {"redstone", "redstone", "2"}, {"lapis", "lapis_lazuli", "2"}, {"diamond", "diamond", "6"}, {"emerald", "emerald", "6"},
            {"quartz", "quartz", "2"}, {"netherite", "ancient_debris", "10"}};
    public static final List<RegistryObject<Item>> ORE_CHIPS = new ArrayList<>();
    static {
        for (String[] o : ORES)
            ORE_CHIPS.add(ITEMS.register("ore_chip_" + o[0], () -> new ChipItem(ChipItem.Type.ORE,
                    () -> ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation(o[1])), Integer.parseInt(o[2]))));
    }

    public static final RegistryObject<CreativeModeTab> TAB = TABS.register("main", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.zaiapokeball")).icon(() -> new ItemStack(MASTER.get()))
            .displayItems((p, out) -> {
                out.accept(BALL.get()); out.accept(MASTER.get());
                for (var s : STATION_ITEMS) out.accept(s.get());
                out.accept(CHIP_BLANK.get()); out.accept(CHIP_SPEED.get()); out.accept(CHIP_YIELD.get()); out.accept(CHIP_LIFE.get());
                for (var c : ORE_CHIPS) out.accept(c.get());
            }).build());

    public ZaiaPokeball() {
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus); BLOCKS.register(bus); BES.register(bus); MENUS.register(bus); ENTITIES.register(bus); TABS.register(bus);
        if (net.minecraftforge.fml.loading.FMLEnvironment.dist == Dist.CLIENT) bus.addListener(ZaiaPokeball::client);
        AutoTest.init();
    }

    private static void client(FMLClientSetupEvent e) {
        e.enqueueWork(() -> {
            net.minecraft.client.renderer.entity.EntityRenderers.register(THROWN.get(), net.minecraft.client.renderer.entity.ThrownItemRenderer::new);
            net.minecraft.client.gui.screens.MenuScreens.register(STATION_MENU.get(), StationScreen::new);
            net.minecraft.client.gui.screens.MenuScreens.register(ALLY_MENU.get(), AllyScreen::new);
            net.minecraft.client.renderer.blockentity.BlockEntityRenderers.register(STATION_BE.get(), StationRenderer::new);
        });
    }
}
