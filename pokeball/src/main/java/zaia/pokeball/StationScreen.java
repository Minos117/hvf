package zaia.pokeball;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

public class StationScreen extends AbstractContainerScreen<StationMenu> {
    public StationScreen(StationMenu m, Inventory inv, Component t) {
        super(m, inv, t);
        imageWidth = 176; imageHeight = 186; inventoryLabelY = 93;
    }

    private void frame(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xFF373737);
        g.fill(x + 1, y + 1, x + w, y + h, 0xFFFFFFFF);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFF8B8B8B);
    }

    @Override protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos, w = imageWidth, h = imageHeight;
        g.fill(x, y, x + w, y + h, 0xFF000000);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFFFFFFFF);
        g.fill(x + 3, y + 3, x + w - 1, y + h - 1, 0xFF555555);
        g.fill(x + 3, y + 3, x + w - 3, y + h - 3, 0xFFC6C6C6);
        for (Slot s : menu.slots) frame(g, x + s.x - 1, y + s.y - 1, 18, 18);
        Item[] ch = menu.kind.choices();
        int sel = menu.data.get(3);
        for (int i = 0; i < ch.length; i++) {
            int bx = x + 32 + (i % 4) * 20, by = y + 16 + (i / 4) * 20;
            g.fill(bx, by, bx + 20, by + 20, i == sel ? 0xFFFFFFFF : 0xFF373737);
            g.fill(bx + 1, by + 1, bx + 19, by + 19, i == sel ? 0xFF6FA35A : 0xFF8B8B8B);
            g.renderItem(new ItemStack(ch[i]), bx + 2, by + 2);
        }
        int life = menu.data.get(2), prog = menu.data.get(0), total = Math.max(1, menu.data.get(1));
        bar(g, x + 32, y + 60, 78, life, Ally.MAX_LIFE / 20, life < Ally.DAY / 20 ? 0xFFD04040 : life < 2 * Ally.DAY / 20 ? 0xFFE8A020 : 0xFF4CAF50);
        bar(g, x + 32, y + 70, 78, prog, total, 0xFFE8A020);
    }

    private void bar(GuiGraphics g, int x, int y, int w, int v, int max, int col) {
        g.fill(x, y, x + w, y + 7, 0xFF000000);
        g.fill(x + 1, y + 1, x + 1 + (w - 2) * Math.max(0, Math.min(v, max)) / Math.max(1, max), y + 6, col);
    }

    @Override protected void renderLabels(GuiGraphics g, int mx, int my) {
        super.renderLabels(g, mx, my);
        int st = menu.data.get(4);
        int col = st == StationBE.ST_OK ? 0x2E7D32 : 0xA03030;
        g.drawString(font, Component.translatable("gui.zaiapokeball.status." + st), 32, 80, col, false);
        g.drawString(font, Component.translatable("gui.zaiapokeball.chips"), 116, 8, 0x404040, false);
    }

    @Override public boolean mouseClicked(double mx, double my, int b) {
        Item[] ch = menu.kind.choices();
        for (int i = 0; i < ch.length; i++) {
            int bx = leftPos + 32 + (i % 4) * 20, by = topPos + 16 + (i / 4) * 20;
            if (mx >= bx && mx < bx + 20 && my >= by && my < by + 20) {
                minecraft.gameMode.handleInventoryButtonClick(menu.containerId, i);
                return true;
            }
        }
        return super.mouseClicked(mx, my, b);
    }

    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        super.render(g, mx, my, pt);
        int life = menu.data.get(2);
        Item[] ch = menu.kind.choices();
        boolean tip = false;
        for (int i = 0; i < ch.length && !tip; i++) {
            int bx = leftPos + 32 + (i % 4) * 20, by = topPos + 16 + (i / 4) * 20;
            if (mx >= bx && mx < bx + 20 && my >= by && my < by + 20) { g.renderTooltip(font, new ItemStack(ch[i]), mx, my); tip = true; }
        }
        if (!tip && mx >= leftPos + 32 && mx < leftPos + 110 && my >= topPos + 60 && my < topPos + 67) {
            g.renderTooltip(font, Component.translatable("gui.zaiapokeball.life", String.format("%.1f", life * 20.0 / Ally.DAY)), mx, my); tip = true;
        }
        if (!tip && hoveredSlot != null && !hoveredSlot.hasItem() && hoveredSlot.index < 5 + menu.kind.cfgSlots()) {
            int i = hoveredSlot.index;
            String key = i == 0 ? "ball" : i == 1 ? "food" : i < 5 ? "chip" : menu.kind == Kind.ORE ? "ore" : "seed";
            g.renderTooltip(font, Component.translatable("gui.zaiapokeball.slot." + key), mx, my); tip = true;
        }
        if (!tip) renderTooltip(g, mx, my);
    }
}
