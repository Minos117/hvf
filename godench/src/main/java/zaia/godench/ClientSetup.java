package zaia.godench;

import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = GodEnchanted.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    @SubscribeEvent
    public static void client(FMLClientSetupEvent e) {
        e.enqueueWork(() -> {
            MenuScreens.register(GodEnchanted.ALTAR_MENU.get(), GodEnchantedScreen::new);
            MenuScreens.register(GodEnchanted.POOR_MENU.get(), GodEnchantedScreen::new);
        });
    }

    @SubscribeEvent
    public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
        e.registerBlockEntityRenderer(GodEnchanted.ALTAR_BE.get(), GodEnchantedRenderer::new);
    }
}
