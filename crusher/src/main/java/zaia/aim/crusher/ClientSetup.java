package zaia.aim.crusher;

import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = "zaiacrusher", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    @SubscribeEvent
    public static void onClient(FMLClientSetupEvent e) {
        e.enqueueWork(() -> MenuScreens.register(ZaiaCrusher.CRUSHER_MENU.get(), ZCrusherScreen::new));
        e.enqueueWork(() -> MenuScreens.register(ZaiaCrusher.FHOPPER_MENU.get(), ZHopperScreen::new));
        e.enqueueWork(() -> MenuScreens.register(ZaiaCrusher.HAMMER_MENU.get(), ZAutoScreen::new));
        e.enqueueWork(() -> MenuScreens.register(ZaiaCrusher.SIEVE_MENU.get(), ZAutoScreen::new));
        e.enqueueWork(() -> MenuScreens.register(ZaiaCrusher.PIPE_MENU.get(), ZPipeScreen::new));
        e.enqueueWork(() -> MenuScreens.register(ZaiaCrusher.MELTER_MENU.get(), MelterScreen::new));
    }
}
