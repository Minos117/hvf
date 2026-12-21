package zaia.gadgets;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class Reg {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, "zaiagadgets");
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, "zaiagadgets");
    public static final DeferredRegister<BlockEntityType<?>> BES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, "zaiagadgets");
    public static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, "zaiagadgets");
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, "zaiagadgets");
    public static final DeferredRegister<net.minecraft.sounds.SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, "zaiagadgets");
    public static final RegistryObject<net.minecraft.sounds.SoundEvent> LASER = SOUNDS.register("laser", () -> net.minecraft.sounds.SoundEvent.createVariableRangeEvent(new net.minecraft.resources.ResourceLocation("zaiagadgets", "laser")));

    public static final RegistryObject<Item> MIRAGE = ITEMS.register("mirage_edge", MirageEdge::new);
    /** Hidden item whose model is the 3D sword; only used to draw the orbiting / flying swords. */
    public static final RegistryObject<Item> MIRAGE_MODEL = ITEMS.register("mirage_edge_model", () -> new Item(new Item.Properties()));
    public static final RegistryObject<EntityType<SummonedSword>> SWORD = ENTITIES.register("summoned_sword",
            () -> EntityType.Builder.<SummonedSword>of(SummonedSword::new, MobCategory.MISC)
                    .sized(0.5f, 0.5f).clientTrackingRange(16).updateInterval(1).build("summoned_sword"));

    // Fusion Core Power
    public static final RegistryObject<Item> CORE = ITEMS.register("fusion_core", FusionCoreItem::new);
    public static final RegistryObject<Item> BATTERY = ITEMS.register("drone_battery", BatteryItem::new);
    public static final RegistryObject<Item> BATTERY2 = ITEMS.register("drone_battery_2", () -> new BatteryItem(2));
    public static final RegistryObject<Item> BATTERY3 = ITEMS.register("drone_battery_3", () -> new BatteryItem(3));
    public static final RegistryObject<Item> BATTERY_INF = ITEMS.register("drone_battery_infinity", () -> new BatteryItem(4));
    public static final RegistryObject<Block> GENERATOR = BLOCKS.register("generator", GeneratorBlock::new);
    public static final RegistryObject<Item> GENERATOR_ITEM = ITEMS.register("generator", () -> new BlockItem(GENERATOR.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<GeneratorBE>> GENERATOR_BE = BES.register("generator", () -> BlockEntityType.Builder.of(GeneratorBE::new, GENERATOR.get()).build(null));
    public static final RegistryObject<Block> INFINITY = BLOCKS.register("infinity_generator", InfinityBlock::new);
    public static final RegistryObject<Block> INFINITY_PART = BLOCKS.register("infinity_part", InfinityBlock.Part::new);
    public static final RegistryObject<Item> INFINITY_ITEM = ITEMS.register("infinity_generator", () -> new InfinityBlock.PlaceItem(INFINITY.get(), new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC)));
    public static final RegistryObject<BlockEntityType<InfinityBlock.BE>> INFINITY_BE = BES.register("infinity_generator", () -> BlockEntityType.Builder.of(InfinityBlock.BE::new, INFINITY.get()).build(null));
    public static final RegistryObject<BlockEntityType<InfinityBlock.PartBE>> INFINITY_PART_BE = BES.register("infinity_part", () -> BlockEntityType.Builder.of(InfinityBlock.PartBE::new, INFINITY_PART.get()).build(null));
    public static final RegistryObject<Block> CHARGER = BLOCKS.register("charger", ChargerBlock::new);
    public static final RegistryObject<Item> CHARGER_ITEM = ITEMS.register("charger", () -> new BlockItem(CHARGER.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<ChargerBE>> CHARGER_BE = BES.register("charger", () -> BlockEntityType.Builder.of(ChargerBE::new, CHARGER.get()).build(null));

    public static final RegistryObject<MenuType<PowerMenu>> GENERATOR_MENU = MENUS.register("generator", () -> IForgeMenuType.create((id, inv, buf) -> new PowerMenu(Reg.GENERATOR_MENU.get(), id, inv, new net.minecraft.world.SimpleContainer(1), new net.minecraft.world.inventory.SimpleContainerData(3))));
    public static final RegistryObject<MenuType<PowerMenu>> CHARGER_MENU = MENUS.register("charger", () -> IForgeMenuType.create((id, inv, buf) -> new PowerMenu(Reg.CHARGER_MENU.get(), id, inv, new net.minecraft.world.SimpleContainer(2), new net.minecraft.world.inventory.SimpleContainerData(3))));

    // Drone
    public static final RegistryObject<Block> DRONE_BLOCK = BLOCKS.register("drone", DroneBlock::new);
    public static final RegistryObject<Item> DRONE_ITEM = ITEMS.register("drone", () -> new BlockItem(DRONE_BLOCK.get(), new Item.Properties()));
    /** hidden item: its model is the drone, used by the entity renderer */
    public static final RegistryObject<Item> DRONE_MODEL = ITEMS.register("drone_model", () -> new Item(new Item.Properties()));
    public static final RegistryObject<BlockEntityType<DroneBE>> DRONE_BE = BES.register("drone", () -> BlockEntityType.Builder.of(DroneBE::new, DRONE_BLOCK.get()).build(null));
    public static final RegistryObject<MenuType<DroneMenu>> DRONE_MENU = MENUS.register("drone", () -> IForgeMenuType.create(DroneMenu::new));
    public static final RegistryObject<EntityType<DroneEntity>> DRONE = ENTITIES.register("drone",
            () -> EntityType.Builder.<DroneEntity>of(DroneEntity::new, MobCategory.MISC)
                    .sized(2.4f, 0.6f).clientTrackingRange(10).updateInterval(1).fireImmune().build("drone"));

    public static final RegistryObject<EntityType<FusionBomb>> FUSION_BOMB = ENTITIES.register("fusion_bomb",
            () -> EntityType.Builder.<FusionBomb>of(FusionBomb::new, MobCategory.MISC)
                    .sized(0.4f, 0.4f).clientTrackingRange(10).updateInterval(2).fireImmune().build("fusion_bomb"));

    // Fusion Atomic X
    public static final RegistryObject<Block> ATOMIC = BLOCKS.register("fusion_atomic_x", AtomicBomb::new);
    public static final RegistryObject<Item> ATOMIC_ITEM = ITEMS.register("fusion_atomic_x", () -> new AtomicBomb.PlaceItem(ATOMIC.get(), new Item.Properties().stacksTo(1).rarity(net.minecraft.world.item.Rarity.EPIC)));
    public static final RegistryObject<BlockEntityType<AtomicBomb.BE>> ATOMIC_BE = BES.register("fusion_atomic_x", () -> BlockEntityType.Builder.of(AtomicBomb.BE::new, ATOMIC.get()).build(null));

    public static final RegistryObject<MenuType<AtomicMenu>> ATOMIC_MENU = MENUS.register("fusion_atomic_x", () -> IForgeMenuType.create((id, inv, buf) -> new AtomicMenu(id, inv, buf.readBlockPos())));

    public static void tab(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.COMBAT) { e.accept(MIRAGE); e.accept(DRONE_ITEM); e.accept(BATTERY); e.accept(BATTERY2); e.accept(BATTERY3); e.accept(BATTERY_INF); }
        if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) { e.accept(CHARGER_ITEM); e.accept(CORE); e.accept(INFINITY_ITEM); e.accept(ATOMIC_ITEM); }
    }
}
