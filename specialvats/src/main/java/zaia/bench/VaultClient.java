package zaia.bench;

import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = Bench.ID, value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
public final class VaultClient {
    @SubscribeEvent
    public static void setup(FMLClientSetupEvent e) {
        e.enqueueWork(() -> { MenuScreens.register(Bench.VAULT_MENU.get(), VaultScreen::new); MenuScreens.register(Bench.COOK_MENU.get(), CookScreen::new); });
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(Bench.VAULT_BE.get(), VaultRenderer::new);
        e.registerBlockEntityRenderer(Bench.COOK_BE.get(), CookRenderer::new);
    }

    private VaultClient() { }
}
