package zaia.lock;

import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod("zaialock")
public class ZaiaLock {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, "zaialock");
    public static final RegistryObject<Item> PICK = ITEMS.register("lockpick", PickItem::new);
    public static final RegistryObject<Item> LOCK = ITEMS.register("lock", () -> new LockItem(2));
    public static final RegistryObject<Item> LOCK_MASTER = ITEMS.register("master_lock", () -> new LockItem(5));

    public ZaiaLock() {
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, LockConfig.SPEC);
        ITEMS.register(bus);
        LockNet.init();
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) { e.accept(PICK); e.accept(LOCK); e.accept(LOCK_MASTER); }
        });
    }
}
