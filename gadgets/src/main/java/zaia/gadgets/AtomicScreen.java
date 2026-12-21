package zaia.gadgets;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public class AtomicScreen extends AbstractContainerScreen<AtomicMenu> {
    private final Button[] pre = new Button[AtomicBomb.DELAYS.length];
    private Button go;
    private int confirm;

    public AtomicScreen(AtomicMenu m, Inventory inv, Component title) {
        super(m, inv, title);
        imageWidth = 176; imageHeight = 200;
        inventoryLabelY = 1000;
    }

    private static String time(int sec) { return String.format("%02d:%02d", sec / 60, sec % 60); }
    private static String name(int s) { return s < 60 ? s + " s" : (s / 60) + " min"; }
    private void press(int id) { minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id); }

    @Override
    protected void init() {
        super.init();
        for (int i = 0; i < pre.length; i++) {
            int id = i;
            pre[i] = addRenderableWidget(Button.builder(Component.literal(name(AtomicBomb.DELAYS[i])), b -> press(id))
                .bounds(leftPos + 8 + (i % 3) * 54, topPos + 52 + (i / 3) * 20, 52, 18).build());
        }
        go = addRenderableWidget(Button.builder(Component.literal("ARM"), b -> {
            if (menu.data.get(1) >= 0) { press(11); return; }
            if (confirm > 0) { press(10); confirm = 0; } else confirm = 60;
        }).bounds(leftPos + 8, topPos + 94, 160, 20).build());
    }

    @Override
    protected void containerTick() {
        boolean armed = menu.data.get(1) >= 0;
        for (int i = 0; i < pre.length; i++) pre[i].active = !armed && menu.data.get(0) != i;
        if (confirm > 0) confirm--;
        go.active = !armed || menu.data.get(1) > 60;
        go.setMessage(Component.literal(armed ? "DISARM" : confirm > 0 ? "CLICK AGAIN TO CONFIRM ARMING!" : "ARM  (Fusion Atomic X)"));
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        Gui.panel(g, leftPos, topPos, imageWidth, imageHeight);
        for (net.minecraft.world.inventory.Slot s : menu.slots) Gui.slot(g, leftPos + s.x, topPos + s.y);
        g.fill(leftPos + 8, topPos + 18, leftPos + 168, topPos + 48, 0xFF101010);
        boolean armed = menu.data.get(1) >= 0;
        String t = armed ? time((menu.data.get(1) + 19) / 20) : time(AtomicBomb.DELAYS[Math.max(0, Math.min(AtomicBomb.DELAYS.length - 1, menu.data.get(0)))]);
        int col = armed ? (menu.data.get(1) < 400 && (menu.data.get(1) / 5) % 2 == 0 ? 0xFFFFFFFF : 0xFFFF3030) : 0xFF3CF06A;
        g.pose().pushPose();
        g.pose().translate(leftPos + 88, topPos + 24, 0);
        g.pose().scale(2.5f, 2.5f, 1);
        g.drawString(font, t, -font.width(t) / 2, 0, col, false);
        g.pose().popPose();
        String sub = armed ? "DETONATION COUNTDOWN" : "TIMER (not armed)";
        g.drawString(font, sub, leftPos + 88 - font.width(sub) / 2, topPos + 39, armed ? 0xFFFF7070 : 0xFF1F9A40, false);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        super.render(g, mx, my, pt);
        renderTooltip(g, mx, my);
    }
}
