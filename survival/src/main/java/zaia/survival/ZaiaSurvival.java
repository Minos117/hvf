package zaia.survival;

import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

import java.util.ArrayList;
import java.util.List;

/** Body temperature, thirst and illnesses (ARK / Project Zomboid style). The Pip-Boy STAT page shows them when pipboy is installed. Config: config/zaiasurvival.txt */
@Mod("zaiasurvival")
public class ZaiaSurvival {
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, "zaiasurvival");
    public static final List<RegistryObject<Item>> MEDS = new ArrayList<>();
    static {
        for (String k : new String[]{"bandage", "cold_medicine", "charcoal_tablet", "antibiotic", "painkiller", "rehydration_salts"})
            MEDS.add(ITEMS.register(k, () -> new Med(k)));
    }

    public ZaiaSurvival() {
        Cfg.load();
        Net.init();
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) MEDS.forEach(e::accept);
        });
        MinecraftForge.EVENT_BUS.register(new Body());
        MinecraftForge.EVENT_BUS.register(new Illness());
    }
}
