package zaia.gadgets;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class Reg {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, "zaiagadgets");
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, "zaiagadgets");

    public static final RegistryObject<Item> MIRAGE = ITEMS.register("mirage_edge", MirageEdge::new);
    /** Hidden item whose model is the 3D sword; only used to draw the orbiting / flying swords. */
    public static final RegistryObject<Item> MIRAGE_MODEL = ITEMS.register("mirage_edge_model", () -> new Item(new Item.Properties()));
    public static final RegistryObject<Item> IDROID = ITEMS.register("idroid", IdroidItem::new);
    public static final RegistryObject<EntityType<SummonedSword>> SWORD = ENTITIES.register("summoned_sword",
            () -> EntityType.Builder.<SummonedSword>of(SummonedSword::new, MobCategory.MISC)
                    .sized(0.5f, 0.5f).clientTrackingRange(16).updateInterval(1).build("summoned_sword"));

    public static void tab(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.COMBAT) e.accept(MIRAGE);
        if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(IDROID);
    }
}
