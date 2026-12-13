package zaia.aim;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class Reg {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, "zaiaaim");
    public static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, "zaiaaim");
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, "zaiaaim");
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, "zaiaaim");

    public static final RegistryObject<Item> MIRAGE = ITEMS.register("mirage_edge", MirageEdge::new);
    public static final RegistryObject<Block> CRUSHER = BLOCKS.register("ore_crusher", zaia.aim.crusher.ZCrusherBlock::new);
    public static final RegistryObject<Item> CRUSHER_ITEM = ITEMS.register("ore_crusher", () -> new BlockItem(CRUSHER.get(), new Item.Properties()));
    public static final RegistryObject<BlockEntityType<zaia.aim.crusher.ZCrusherBE>> CRUSHER_BE = BLOCK_ENTITIES.register("ore_crusher",
            () -> BlockEntityType.Builder.of(zaia.aim.crusher.ZCrusherBE::new, CRUSHER.get()).build(null));
    public static final RegistryObject<EntityType<SummonedSword>> SWORD = ENTITIES.register("summoned_sword",
            () -> EntityType.Builder.<SummonedSword>of(SummonedSword::new, MobCategory.MISC)
                    .sized(0.5f, 0.5f).clientTrackingRange(16).updateInterval(1).build("summoned_sword"));

    public static void tab(BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == CreativeModeTabs.COMBAT) e.accept(MIRAGE);
        if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) e.accept(CRUSHER_ITEM);
    }
}
