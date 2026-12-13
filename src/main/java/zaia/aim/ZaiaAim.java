package zaia.aim;

import com.tacz.guns.api.resource.ResourceManager;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod("zaiaaim")
public class ZaiaAim {
    public ZaiaAim() {
        // Exports the bundled gunpack (assets/zaiaaim/custom/zaia_pack) to .minecraft/tacz
        ResourceManager.registerExportResource(ZaiaAim.class, "/assets/zaiaaim/custom/zaia_pack");
        Net.init();
        MinecraftForge.EVENT_BUS.register(new Homing());
        MinecraftForge.EVENT_BUS.register(new MirageEvents());
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        Reg.BLOCKS.register(bus);
        Reg.BLOCK_ENTITIES.register(bus);
        Reg.ITEMS.register(bus);
        Reg.ENTITIES.register(bus);
        bus.addListener(Reg::tab);
    }
}
