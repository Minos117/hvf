package zaia.aim.crusher;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

public class MelterScreen extends AbstractContainerScreen<MelterMenu> {
    private static final ResourceLocation TEX = new ResourceLocation("textures/gui/container/furnace.png");

    public MelterScreen(MelterMenu m, Inventory inv, Component title) {
        super(m, inv, title);
        imageWidth = 176; imageHeight = 190;
        inventoryLabelY = 97;
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos, w = imageWidth, h = imageHeight;
        g.fill(x, y, x + w, y + h, 0xFF000000);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFFFFFFFF);
        g.fill(x + 3, y + 3, x + w - 1, y + h - 1, 0xFF555555);
        g.fill(x + 3, y + 3, x + w - 3, y + h - 3, 0xFFC6C6C6);
        for (Slot s : menu.slots) g.blit(TEX, x + s.x - 1, y + s.y - 1, 55, 16, 18, 18);
        bar(g, x + 62, y + 46, 100, 12, menu.data.get(1), menu.data.get(2), 0xFFE8601C);
        bar(g, x + 62, y + 62, 100, 12, menu.data.get(3), menu.data.get(4), 0xFFD02020);
    }

    private void bar(GuiGraphics g, int x, int y, int w, int h, int v, int cap, int col) {
        g.fill(x, y, x + w, y + h, 0xFF373737);
        g.fill(x + 1, y + 1, x + 1 + (w - 2) * Math.min(v, Math.max(1, cap)) / Math.max(1, cap), y + h - 1, col);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        super.renderLabels(g, mx, my);
        g.drawString(font, Component.translatable("gui.zaiacrusher.melter.upgrades"), 62, 10, 0x404040, false);
        g.drawString(font, Component.translatable("gui.zaiacrusher.melter.stats", menu.data.get(5), menu.data.get(7) * 20, menu.data.get(8)), 8, 78, 0x404040, false);
        g.drawString(font, Component.translatable("gui.zaiacrusher.melter.cobble", menu.data.get(0)), 8, 87, 0x404040, false);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        super.render(g, mx, my, pt);
        int x = leftPos + 62;
        if (mx >= x && mx < x + 100 && my >= topPos + 46 && my < topPos + 58)
            g.renderTooltip(font, Component.literal(menu.data.get(1) * 10 + " / " + menu.data.get(2) * 10 + " mB"), mx, my);
        else if (mx >= x && mx < x + 100 && my >= topPos + 62 && my < topPos + 74)
            g.renderTooltip(font, Component.literal(menu.data.get(3) * 100 + " / " + menu.data.get(4) * 100 + " FE"), mx, my);
        else if (mx >= leftPos + 25 && mx < leftPos + 45 && my >= topPos + 49 && my < topPos + 69)
            g.renderTooltip(font, menu.data.get(6) < 0 ? Component.translatable("gui.zaiacrusher.melter.nocore") : Component.literal("Fusion Core " + menu.data.get(6) + " kFE"), mx, my);
        else renderTooltip(g, mx, my);
    }
}
