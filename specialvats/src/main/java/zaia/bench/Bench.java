package zaia.bench;

import net.minecraft.world.item.BlockItem;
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

    /** client: open the Pip-Boy CRAFT page (2x2 recipes, materials from the chests around you) */
    public static void openPip() { Net.CH.sendToServer(new Net.PipOpen()); }

    public Bench() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, BenchConfig.SPEC);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        Net.init();
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.FUNCTIONAL_BLOCKS) e.accept(ITEM);
        });
    }
}
