package zaia.vats;

import com.mojang.serialization.Codec;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.common.capabilities.RegisterCapabilitiesEvent;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;

@Mod("specialvats")
public class SpecialVats {
    public static final DeferredRegister<Codec<? extends IGlobalLootModifier>> LOOT =
            DeferredRegister.create(ForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, "specialvats");
    static { LOOT.register("luck", () -> LuckModifier.CODEC); }

    public SpecialVats() {
        Net.init();
        MinecraftForge.EVENT_BUS.register(new SpecialEvents());
        MinecraftForge.EVENT_BUS.register(new Progress());
        MinecraftForge.EVENT_BUS.register(new MorePerks());
        MinecraftForge.EVENT_BUS.register(new Vats());
        MinecraftForge.EVENT_BUS.register(new Rad());
        if (ModList.get().isLoaded("tacz")) MinecraftForge.EVENT_BUS.register(new TaczHooks());
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        bus.addListener((RegisterCapabilitiesEvent e) -> e.register(SpecialData.class));
        LOOT.register(bus);
        Snd.S.register(bus);
    }
}
