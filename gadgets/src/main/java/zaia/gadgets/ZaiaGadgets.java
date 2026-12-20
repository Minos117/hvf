package zaia.gadgets;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod("zaiagadgets")
public class ZaiaGadgets {
    public ZaiaGadgets() {
        MinecraftForge.EVENT_BUS.register(new MirageEvents());
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ModLoadingContext.get().registerConfig(ModConfig.Type.COMMON, GConfig.SPEC);
        Reg.ITEMS.register(bus);
        Reg.BLOCKS.register(bus);
        Reg.BES.register(bus);
        Reg.MENUS.register(bus);
        Reg.ENTITIES.register(bus);
        Reg.SOUNDS.register(bus);
        bus.addListener(Reg::tab);
    }
}
