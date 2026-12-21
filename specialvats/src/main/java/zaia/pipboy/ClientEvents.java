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
    private static boolean eWas, tabWas, rWas;
    static void swapOff(net.minecraft.client.Minecraft mc) { if (mc.getConnection() != null) mc.getConnection().send(new net.minecraft.network.protocol.game.ServerboundPlayerActionPacket(net.minecraft.network.protocol.game.ServerboundPlayerActionPacket.Action.SWAP_ITEM_WITH_OFFHAND, net.minecraft.core.BlockPos.ZERO, net.minecraft.core.Direction.DOWN)); }

    /** a key pressed inside a Pip-Boy screen must not also trigger the in-game action once the screen has closed */
    static void openPip() {
        var mc = Minecraft.getInstance();
        if (mc.player != null) mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
    }

    static void swallow() { eWas = true; tabWas = true; }

    /** Tab closes crafting table, furnace, chests, anvil, the altars and the workbench, not only the Pip-Boy screens */
    @SubscribeEvent
    public static void tabClose(net.minecraftforge.client.event.ScreenEvent.KeyPressed.Pre ev) {
        if (!PipConfig.FO4_KEYS.get() || ev.getKeyCode() != 258) return;
        var s = ev.getScreen();
        String cn = s.getClass().getName();
        if (!(s instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) && !cn.startsWith("zaia.bench.") && !cn.startsWith("zaia.godench.")) return;
        if (Wrist.isPip(s) || s instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen) return;
        if (s.getFocused() instanceof net.minecraft.client.gui.components.EditBox eb && eb.isFocused() && !cn.startsWith("zaia.bench.")) return;
        var mc = Minecraft.getInstance();
        if (mc.player == null) return;
        if (s instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?>) mc.player.closeContainer(); else s.onClose();
        swallow();
        ev.setCanceled(true);
    }

    @SubscribeEvent
    public static void fo4Keys(net.minecraftforge.event.TickEvent.ClientTickEvent ev) {
        if (ev.phase != net.minecraftforge.event.TickEvent.Phase.START) return;
        var mc = Minecraft.getInstance();
        if (mc.player == null || mc.options == null || !PipConfig.FO4_KEYS.get()) return;
        long w = mc.getWindow().getWindow();
        boolean e = com.mojang.blaze3d.platform.InputConstants.isKeyDown(w, 69), tab = com.mojang.blaze3d.platform.InputConstants.isKeyDown(w, 258);
        var o = mc.options;
        if (mc.screen != null) { eWas = e; tabWas = tab; rWas = com.mojang.blaze3d.platform.InputConstants.isKeyDown(w, 82); return; }
        Peek.tick(mc);
        boolean r = com.mojang.blaze3d.platform.InputConstants.isKeyDown(w, 82);
        if (Peek.pos != null) {
            if (e && !eWas) Peek.takeSelected();
            if (r && !rWas) Peek.openLooked();
        }
        rWas = r;
        // Tab = Pip-Boy (the old E and the player list are switched off)
        if (o.keyInventory.isDefault()) {
            while (o.keyInventory.consumeClick()) { }
            if (tab && !tabWas && !mc.player.isSpectator()) mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player));
        }
        if (o.keyPlayerList.isDefault()) { while (o.keyPlayerList.consumeClick()) { } o.keyPlayerList.setDown(false); }
        // Shift = sprint, Ctrl = sneak
        if (o.keySprint.isDefault() && o.keyShift.isDefault()) {
            o.keyShift.setDown(com.mojang.blaze3d.platform.InputConstants.isKeyDown(w, 341));
            o.keySprint.setDown(com.mojang.blaze3d.platform.InputConstants.isKeyDown(w, 340));
        }
        // F opens favourites, so swap-hands moves to H (handled in handKeys)
        if (o.keySwapOffhand.isDefault()) while (o.keySwapOffhand.consumeClick()) { }
        eWas = e; tabWas = tab;
    }

    private static int scrKey;
    private static long scrKeyAt;

    /** remembers the key a screen just received, so the same press is not also taken as an in-game key once the screen has closed */
    @SubscribeEvent
    public static void noteScreenKey(ScreenEvent.KeyPressed.Pre e) { scrKey = e.getKeyCode(); scrKeyAt = System.nanoTime(); }

    /**
     * Z / H = swap main hand and left hand, C = holster both hands, J = recipe browser.
     * These come from the key event, not from polling the keyboard once per tick: a quick tap came and went between two ticks and was lost.
     */
    @SubscribeEvent
    public static void handKeys(net.minecraftforge.client.event.InputEvent.Key e) {
        var mc = Minecraft.getInstance();
        if (e.getAction() != 1 || mc.player == null || mc.screen != null || mc.options == null || !PipConfig.FO4_KEYS.get()) return;
        int k = e.getKey();
        if (k == scrKey && System.nanoTime() - scrKeyAt < 50_000_000L) return;
        var o = mc.options;
        if (k == 90) { if (!mc.player.isSpectator()) swapOff(mc); }
        else if (k == 72) { if (o.keySwapOffhand.isDefault() && !mc.player.isSpectator()) swapOff(mc); }
        else if (k == 67) zaia.vats.Net.holster();
        else if (k == 74) { mc.setScreen(new RecipeScreen()); }
    }

    @SubscribeEvent
    public static void favKey(net.minecraftforge.client.event.InputEvent.Key e) {
        var mc = Minecraft.getInstance();
        if (e.getKey() == com.mojang.blaze3d.platform.InputConstants.KEY_F && e.getAction() == 1 && mc.screen == null && mc.player != null && PipConfig.FO4_KEYS.get()
                && mc.options.keySwapOffhand.isDefault() && !mc.player.isSpectator()) mc.setScreen(new FavScreen(null, null));
    }


    /** true only in a private single player world: opening a LAN world or joining a server never pauses */
    static boolean solo() {
        var m = net.minecraft.client.Minecraft.getInstance();
        return m.getSingleplayerServer() != null && !m.getSingleplayerServer().isPublished();
    }

    static void favBlocked() {
        var mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.displayClientMessage(net.minecraft.network.chat.Component.literal("FAVORITE - cannot be stored in a container"), true);
    }

    static void lockBlocked() {
        var mc = Minecraft.getInstance();
        if (mc.player != null) mc.player.displayClientMessage(net.minecraft.network.chat.Component.literal("LOCKED - press L in the list to unlock"), true);
    }

    /** other container screens (furnace, crafting, modded): a locked item cannot be shift-clicked out of the inventory, and Q does not drop it */
    @SubscribeEvent
    public static void lockClick(ScreenEvent.MouseButtonPressed.Pre e) {
        if (!(e.getScreen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> cs) || cs instanceof PipContainerScreen || cs instanceof PipVaultScreen || cs instanceof net.minecraft.client.gui.screens.inventory.ContainerScreen) return;
        if (cs instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen || cs instanceof net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen) return;
        var slot = cs.getSlotUnderMouse();
        if (slot != null && Screen.hasShiftDown() && Lock.isMenuSlot(slot)) { e.setCanceled(true); lockBlocked(); }
    }

    @SubscribeEvent
    public static void lockKey(ScreenEvent.KeyPressed.Pre e) {
        if (!(e.getScreen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> cs) || cs instanceof PipContainerScreen || cs instanceof PipVaultScreen) return;
        var slot = cs.getSlotUnderMouse();
        var mc = Minecraft.getInstance();
        if (slot == null || mc.player == null) return;
        boolean hit = Lock.isMenuSlot(slot) && mc.options.keyDrop.matches(e.getKeyCode(), e.getScanCode());
        for (int i = 0; i < 9 && !hit; i++)   // number key over a container slot swaps with that hotbar slot
            hit = mc.options.keyHotbarSlots[i].matches(e.getKeyCode(), e.getScanCode()) && Lock.is(i, mc.player.getInventory().items.get(i));
        if (hit) { e.setCanceled(true); lockBlocked(); }
    }

    /** vanilla chest / shulker screens: a favourite cannot be shift-clicked or dropped into the container side; a locked slot cannot be touched at all */
    @SubscribeEvent
    public static void favGuard(ScreenEvent.MouseButtonPressed.Pre e) {
        if (!(e.getScreen() instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen<?> cs) || cs instanceof PipContainerScreen || cs instanceof PipVaultScreen) return;
        var menu = cs.getMenu();
        if (!(menu instanceof net.minecraft.world.inventory.ChestMenu) && !(menu instanceof net.minecraft.world.inventory.ShulkerBoxMenu)) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        var slot = cs.getSlotUnderMouse();
        if (slot == null) return;
        boolean mine = slot.container == mc.player.getInventory();
        if (mine && Lock.isMenuSlot(slot)) { e.setCanceled(true); lockBlocked(); return; }
        if (mine && Screen.hasShiftDown() && Fav.is(slot.getItem())) { e.setCanceled(true); favBlocked(); }
        else if (!mine && Fav.is(menu.getCarried())) { e.setCanceled(true); favBlocked(); }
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
        } else if (s.getClass() == zaia.bench.VaultScreen.class && PipConfig.LIST_CONTAINERS.get()) {
            var v = (zaia.bench.VaultScreen) s;
            e.setNewScreen(new PipVaultScreen(v.getMenu(), mc.player.getInventory(), v.getTitle()));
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
        if (mc.screen == null && mc.player != null && Peek.active()) { Peek.scroll(e.getScrollDelta()); e.setCanceled(true); return; }
        if (PipConfig.HIDE_HOTBAR.get() && mc.screen == null && mc.player != null) e.setCanceled(true);
    }

    /** number keys 1-9 would still change the held slot while the hotbar is hidden */
    @SubscribeEvent
    public static void noNumberKeys(net.minecraftforge.event.TickEvent.ClientTickEvent ev) {
        var mc = Minecraft.getInstance();
        if (ev.phase != net.minecraftforge.event.TickEvent.Phase.START || mc.player == null || mc.options == null || !PipConfig.HIDE_HOTBAR.get()) return;
        for (var k : mc.options.keyHotbarSlots) { if (k.isDefault()) { while (k.consumeClick()) { } k.setDown(false); } }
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
        double cur = Weights.carried(mc.player.getInventory()), max = Ui.maxWeight();
        String t = "WG " + Math.round(cur) + "/" + Math.round(max);
        g.drawString(mc.font, t, 12, g.guiHeight() - 56, cur > max ? Ui.RED : Ui.G, true);
    }

    /** "[RMB] Open Chest" prompt under the crosshair, like Fallout 4 */
    @SubscribeEvent
    public static void prompt(RenderGuiOverlayEvent.Post e) {
        if (e.getOverlay() != VanillaGuiOverlay.CROSSHAIR.type()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.options.hideGui || mc.screen != null || mc.player.isSpectator() || mc.hitResult == null) return;
        String verb = null, name = null;
        boolean peek = false, lockedPeek = false;
        if (mc.hitResult instanceof net.minecraft.world.phys.BlockHitResult b && b.getType() == net.minecraft.world.phys.HitResult.Type.BLOCK) {
            var st = mc.level.getBlockState(b.getBlockPos());
            var bl = st.getBlock();
            if (bl instanceof net.minecraft.world.level.block.DoorBlock || bl instanceof net.minecraft.world.level.block.TrapDoorBlock || bl instanceof net.minecraft.world.level.block.FenceGateBlock) verb = "Open / Close";
            else if (bl instanceof net.minecraft.world.level.block.ButtonBlock) verb = "Press";
            else if (bl instanceof net.minecraft.world.level.block.LeverBlock) verb = "Flip";
            else if (bl instanceof net.minecraft.world.level.block.BedBlock) verb = "Sleep";
            else if (st.getMenuProvider(mc.level, b.getBlockPos()) != null || bl instanceof net.minecraft.world.level.block.BaseEntityBlock) verb = "Open";
            else if (bl instanceof net.minecraft.world.level.block.CraftingTableBlock || bl instanceof net.minecraft.world.level.block.AnvilBlock || bl instanceof net.minecraft.world.level.block.NoteBlock || bl instanceof net.minecraft.world.level.block.CakeBlock) verb = "Use";
            if (verb != null) name = bl.getName().getString();
            peek = "Open".equals(verb) && (Peek.active() || Peek.locked) && b.getBlockPos().equals(Peek.pos);
            lockedPeek = peek && Peek.locked;
        } else if (mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult er && er.getEntity() != mc.player) {
            var en = er.getEntity();
            if (en instanceof net.minecraft.world.entity.item.ItemEntity ie) { verb = "Take"; name = ie.getItem().getHoverName().getString(); }
            else if (en instanceof net.minecraft.world.entity.npc.Villager || en instanceof net.minecraft.world.entity.npc.WanderingTrader) { verb = "Talk"; name = en.getDisplayName().getString(); }
            else if (en instanceof net.minecraft.world.entity.LivingEntity le && !(le instanceof net.minecraft.world.entity.monster.Enemy) && !(le instanceof net.minecraft.world.entity.decoration.ArmorStand)) { verb = "Interact"; name = en.getDisplayName().getString(); }
            else if (en instanceof net.minecraft.world.entity.vehicle.AbstractMinecart || en instanceof net.minecraft.world.entity.vehicle.Boat) { verb = "Ride"; name = en.getDisplayName().getString(); }
        }
        if (verb == null) return;
        String key = mc.options.keyUse.isDefault() ? "RMB" : mc.options.keyUse.getTranslatedKeyMessage().getString();
        GuiGraphics g = e.getGuiGraphics();
        String title = name.toUpperCase(java.util.Locale.ROOT), act = key + ") " + verb.toUpperCase(java.util.Locale.ROOT);
        int w = g.guiWidth(), h = g.guiHeight(), bw = Math.max(110, mc.font.width(title) + 24), x = w / 2 + 30, y = h / 2 - 14;
        g.drawString(mc.font, title, x + (bw - mc.font.width(title)) / 2, y, Ui.G, true);
        int by = y + 12;
        int rows = peek ? (lockedPeek ? 1 : Peek.items.size()) : 0, bh = peek ? rows * 11 + 6 : 15;
        g.fill(x, by, x + bw, by + 1, Ui.G); g.fill(x, by + bh - 1, x + bw, by + bh, Ui.G);
        g.fill(x, by, x + 1, by + 4, Ui.G); g.fill(x + bw - 1, by, x + bw, by + 4, Ui.G);
        g.fill(x, by + bh - 4, x + 1, by + bh, Ui.G); g.fill(x + bw - 1, by + bh - 4, x + bw, by + bh, Ui.G);
        g.fill(x + 1, by + 1, x + bw - 1, by + bh - 1, 0x66000000);
        if (peek && lockedPeek) {
            String lt = "LOCKED";
            g.drawString(mc.font, lt, x + (bw - mc.font.width(lt)) / 2, by + 4, 0xFFFF6A4A, false);
            act = "R) OPEN";
        } else if (peek) {
            for (int i = 0; i < rows; i++) {
                var sl = Peek.items.get(i).stack();
                boolean on = i == Math.min(Peek.sel, rows - 1);
                int ry = by + 3 + i * 11;
                if (on) g.fill(x + 3, ry - 1, x + bw - 3, ry + 10, Ui.G);
                String cnt = sl.getCount() > 1 ? "x" + sl.getCount() : "";
                String nm = mc.font.plainSubstrByWidth(sl.getHoverName().getString(), bw - 12 - mc.font.width(cnt) - 6);
                g.drawString(mc.font, nm, x + 6, ry + 1, on ? 0xFF050D06 : Ui.G, false);
                if (!cnt.isEmpty()) g.drawString(mc.font, cnt, x + bw - 6 - mc.font.width(cnt), ry + 1, on ? 0xFF050D06 : Ui.G, false);
            }
            act = "E) TAKE   R) OPEN";
        }
        g.drawString(mc.font, act, x + (bw - mc.font.width(act)) / 2, by + bh + 4, Ui.G, true);
    }
}
