package zaia.gadgets;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod("zaiagadgets")
public class ZaiaGadgets {
    public ZaiaGadgets() {
        MinecraftForge.EVENT_BUS.register(new MirageEvents());
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        Reg.ITEMS.register(bus);
        Reg.ENTITIES.register(bus);
        bus.addListener(Reg::tab);
    }
}
