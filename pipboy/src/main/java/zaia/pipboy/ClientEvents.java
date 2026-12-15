package zaia.pipboy;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Swaps the vanilla inventory and chest screens for the list views, and draws the carry weight. */
@Mod.EventBusSubscriber(modid = "pipboy", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientEvents {
    /** true only in a private single player world: opening a LAN world or joining a server never pauses */
    static boolean solo() {
        var m = net.minecraft.client.Minecraft.getInstance();
        return m.getSingleplayerServer() != null && !m.getSingleplayerServer().isPublished();
    }

    /** true while the "Slots view" button opens the original screen */
    static boolean bypass;

    @SubscribeEvent
    public static void open(ScreenEvent.Opening e) {
        Minecraft mc = Minecraft.getInstance();
        Screen s = e.getNewScreen();
        if (bypass || s == null || mc.player == null) return;
        if (s.getClass() == InventoryScreen.class && PipConfig.LIST_INVENTORY.get()) e.setNewScreen(new PipInventoryScreen());
        else if (s.getClass() == ContainerScreen.class && PipConfig.LIST_CONTAINERS.get()) {
            ContainerScreen c = (ContainerScreen) s;
            e.setNewScreen(new PipContainerScreen(c.getMenu(), mc.player.getInventory(), c.getTitle()));
        }
    }

    static void original(Runnable open) {
        bypass = true;
        try { open.run(); } finally { bypass = false; }
    }

    /** the 9 slot hotbar is hidden: everything is in the Pip-Boy list (number keys and the wheel still pick the held item) */
    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.HIGH)
    public static void noWheel(net.minecraftforge.client.event.InputEvent.MouseScrollingEvent e) {
        var mc = Minecraft.getInstance();
        if (PipConfig.HIDE_HOTBAR.get() && mc.screen == null && mc.player != null) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void noHotbar(RenderGuiOverlayEvent.Pre e) {
        if (PipConfig.HIDE_HOTBAR.get() && e.getOverlay() == VanillaGuiOverlay.HOTBAR.type()) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void hud(RenderGuiOverlayEvent.Post e) {
        if (e.getOverlay() != VanillaGuiOverlay.CROSSHAIR.type()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.player.isCreative() || mc.player.isSpectator()) return;
        GuiGraphics g = e.getGuiGraphics();
        double cur = Weights.total(mc.player.getInventory()), max = Ui.maxWeight();
        String t = "WG " + Math.round(cur) + "/" + Math.round(max);
        g.drawString(mc.font, t, 12, g.guiHeight() - 56, cur > max ? Ui.RED : Ui.G, true);
    }
}
