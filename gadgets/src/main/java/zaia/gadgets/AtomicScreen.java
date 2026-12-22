package zaia.gadgets;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public class AtomicScreen extends AbstractContainerScreen<AtomicMenu> {
    private final Button[] pre = new Button[AtomicBomb.DELAYS.length];
    private Button go, less, more;
    private int confirm;

    public AtomicScreen(AtomicMenu m, Inventory inv, Component title) {
        super(m, inv, title);
        imageWidth = 176; imageHeight = 228;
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
                .bounds(leftPos + 8 + (i % 3) * 54, topPos + 58 + (i / 3) * 20, 52, 18).build());
        }
        less = addRenderableWidget(Button.builder(Component.literal("-"), b -> press(20)).bounds(leftPos + 8, topPos + 124, 24, 18).build());
        more = addRenderableWidget(Button.builder(Component.literal("+"), b -> press(21)).bounds(leftPos + 144, topPos + 124, 24, 18).build());
        go = addRenderableWidget(Button.builder(Component.literal("ARM"), b -> {
            if (menu.data.get(1) >= 0) { press(11); return; }
            if (confirm > 0) { press(10); confirm = 0; } else confirm = 60;
        }).bounds(leftPos + 8, topPos + 100, 160, 20).build());
    }

    @Override
    protected void containerTick() {
        boolean armed = menu.data.get(1) >= 0;
        for (int i = 0; i < pre.length; i++) pre[i].active = !armed && menu.data.get(0) != i;
        less.active = !armed && menu.data.get(2) > 32;
        more.active = !armed && menu.data.get(2) < 250;
        if (confirm > 0) confirm--;
        go.active = !armed || menu.data.get(1) > 60;
        go.setMessage(Component.literal(armed ? "DISARM" : confirm > 0 ? "CONFIRM? CLICK AGAIN" : "ARM  (Fusion Atomic X)"));
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        Gui.panel(g, leftPos, topPos, imageWidth, imageHeight);
        for (net.minecraft.world.inventory.Slot s : menu.slots) Gui.slot(g, leftPos + s.x, topPos + s.y);
        g.fill(leftPos + 8, topPos + 18, leftPos + 168, topPos + 54, 0xFF101010);
        boolean armed = menu.data.get(1) >= 0;
        String t = armed ? time((menu.data.get(1) + 19) / 20) : time(AtomicBomb.DELAYS[Math.max(0, Math.min(AtomicBomb.DELAYS.length - 1, menu.data.get(0)))]);
        int col = armed ? (menu.data.get(1) < 400 && (menu.data.get(1) / 5) % 2 == 0 ? 0xFFFFFFFF : 0xFFFF3030) : 0xFF3CF06A;
        g.pose().pushPose();
        g.pose().translate(leftPos + 88, topPos + 22, 0);
        g.pose().scale(2f, 2f, 1);
        g.drawString(font, t, -font.width(t) / 2, 0, col, false);
        g.pose().popPose();
        String rt = "RADIUS " + menu.data.get(2) + " m";
        g.drawString(font, rt, leftPos + 88 - font.width(rt) / 2, topPos + 129, 0xFF1F9A40, false);
        String sub = armed ? "DETONATION COUNTDOWN" : "TIMER (not armed)";
        g.drawString(font, sub, leftPos + 88 - font.width(sub) / 2, topPos + 42, armed ? 0xFFFF7070 : 0xFF1F9A40, false);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        super.render(g, mx, my, pt);
        renderTooltip(g, mx, my);
    }
}
