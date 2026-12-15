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
    // ---- Fallout 4 key layout: read from the raw keyboard each tick, nothing is written to options.txt (remove the mod and the keys are the old ones) ----
    private static boolean eWas, tabWas, hWas;

    @SubscribeEvent
    public static void fo4Keys(net.minecraftforge.event.TickEvent.ClientTickEvent ev) {
        if (ev.phase != net.minecraftforge.event.TickEvent.Phase.START) return;
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.options == null || !PipConfig.FO4_KEYS.get()) return;
        long w = mc.getWindow().getWindow();
        boolean e = com.mojang.blaze3d.platform.InputConstants.isKeyDown(w, 69), tab = com.mojang.blaze3d.platform.InputConstants.isKeyDown(w, 258), h = com.mojang.blaze3d.platform.InputConstants.isKeyDown(w, 72);
        var o = mc.options;
        if (mc.screen != null) { eWas = e; tabWas = tab; hWas = h; return; }
        // Tab = Pip-Boy (the old E and the player list are switched off)
        if (o.keyInventory.isDefault()) {
            while (o.keyInventory.consumeClick()) { }
            if (tab && !tabWas && !mc.player.isSpectator()) mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
        }
        if (o.keyPlayerList.isDefault()) { while (o.keyPlayerList.consumeClick()) { } o.keyPlayerList.setDown(false); }
        // E = activate / use (right click no longer uses)
        if (o.keyUse.isDefault()) {
            while (o.keyUse.consumeClick()) { }
            o.keyUse.setDown(e);
            if (e && !eWas) net.minecraft.client.KeyMapping.click(com.mojang.blaze3d.platform.InputConstants.Type.MOUSE.getOrCreate(1));
        }
        // Shift = sprint, Ctrl = sneak
        if (o.keySprint.isDefault() && o.keyShift.isDefault()) {
            o.keyShift.setDown(com.mojang.blaze3d.platform.InputConstants.isKeyDown(w, 341));
            o.keySprint.setDown(com.mojang.blaze3d.platform.InputConstants.isKeyDown(w, 340));
        }
        // F opens favourites, so swap-hands moves to H
        if (o.keySwapOffhand.isDefault()) {
            while (o.keySwapOffhand.consumeClick()) { }
            if (h && !hWas && !mc.player.isSpectator() && mc.getConnection() != null)
                mc.getConnection().send(new net.minecraft.network.protocol.game.ServerboundPlayerActionPacket(net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND, net.minecraft.core.BlockPos.ZERO, net.minecraft.core.Direction.DOWN));
        }
        eWas = e; tabWas = tab; hWas = h;
    }

    @SubscribeEvent
    public static void favKey(net.minecraftforge.client.event.InputEvent.Key e) {
        var mc = Minecraft.getInstance();
        if (e.getKey() == com.mojang.blaze3d.platform.InputConstants.KEY_F && e.getAction() == 1 && mc.screen == null && mc.player != null && PipConfig.FO4_KEYS.get()
                && mc.options.keySwapOffhand.isDefault() && !mc.player.isSpectator()) mc.setScreen(new FavScreen(null, null));
    }

    @SubscribeEvent
    public static void fo4Keys(net.minecraftforge.event.TickEvent.ClientTickEvent e) {
        if (e.phase != net.minecraftforge.event.TickEvent.Phase.END) return;
        var mc = Minecraft.getInstance();
        var lk = lookup();
        if (lk == null || mc.options == null) return;
        var o = mc.options;
        if (!PipConfig.FO4_KEYS.get()) return;
        // Tab = Pip-Boy, E = activate, Shift = sprint, Ctrl = sneak; a key the player rebound by hand is left alone
        Object[][] map = {
            {o.keyInventory, com.mojang.blaze3d.platform.InputConstants.KEY_TAB},
            {o.keyUse, com.mojang.blaze3d.platform.InputConstants.KEY_E},
            {o.keySprint, com.mojang.blaze3d.platform.InputConstants.KEY_LSHIFT},
            {o.keyShift, com.mojang.blaze3d.platform.InputConstants.KEY_LCONTROL},
            {o.keySwapOffhand, com.mojang.blaze3d.platform.InputConstants.KEY_H}};      // F now opens the favourites menu
        for (Object[] m : map) {
            var km = (net.minecraft.client.KeyMapping) m[0];
            var to = com.mojang.blaze3d.platform.InputConstants.Type.KEYSYM.getOrCreate((Integer) m[1]);
            if (!km.isDefault() || lk.getAll(to).contains(km)) continue;
            lk.remove(km);
            if (km == o.keyInventory) lk.remove(o.keyPlayerList);      // Tab no longer shows the player list
            lk.put(to, km);
        }
    }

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
