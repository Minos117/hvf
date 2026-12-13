package zaia.vats;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.RegisterCapabilitiesEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod("specialvats")
public class SpecialVats {
    public SpecialVats() {
        Net.init();
        MinecraftForge.EVENT_BUS.register(new SpecialEvents());
        FMLJavaModLoadingContext.get().getModEventBus().addListener((RegisterCapabilitiesEvent e) -> e.register(SpecialData.class));
    }
}
