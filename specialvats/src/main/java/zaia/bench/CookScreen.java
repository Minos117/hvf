package zaia.bench;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public class CookScreen extends AbstractContainerScreen<CookMenu> {
    public CookScreen(CookMenu m, Inventory inv, Component title) {
        super(m, inv, title);
        imageWidth = 176; imageHeight = 190;
        inventoryLabelY = 97;
    }

    @Override
    protected void init() {
        super.init();
        addRenderableWidget(net.minecraft.client.gui.components.Button.builder(Component.translatable("gui.zaiabench.tab.craft"), b -> Net.CH.sendToServer(new Net.Tab(menu.pos, false)))
            .bounds(leftPos + imageWidth - 8 - 70, topPos + 3, 70, 14).build());
    }

    private static void cell(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + 18, y + 18, 0xFF373737);
        g.fill(x + 1, y + 1, x + 18, y + 18, 0xFFFFFFFF);
        g.fill(x + 1, y + 1, x + 17, y + 17, 0xFF8B8B8B);
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF000000);
        g.fill(x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, 0xFFC6C6C6);
        cell(g, x + 25, y + 21);
        for (int i = 0; i < 9; i++) cell(g, x + 7 + i * 18, y + 75);
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) cell(g, x + 7 + c * 18, y + 107 + r * 18);
        for (int c = 0; c < 9; c++) cell(g, x + 7 + c * 18, y + 165);
        int pool = menu.data.get(0), max = Math.max(1, menu.data.get(1));
        int w = Math.min(100, pool * 100 / max);
        g.fill(x + 52, y + 27, x + 154, y + 35, 0xFF373737);
        g.fill(x + 53, y + 28, x + 153, y + 34, 0xFF555555);
        if (pool > 0) g.fill(x + 53, y + 28, x + 53 + Math.max(1, w), y + 34, 0xFFE8802A);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, title, 8, 6, 0x404040, false);
        g.drawString(font, Component.translatable("gui.zaiabench.cook.fuel"), 52, 17, 0x404040, false);
        g.drawString(font, Component.translatable("gui.zaiabench.cook.black"), 8, 64, 0x404040, false);
        g.drawString(font, playerInventoryTitle, 8, inventoryLabelY, 0x404040, false);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        super.render(g, mx, my, pt);
        CookStatus.draw(g, font, menu.pos, leftPos + 8, topPos + 38, imageWidth - 16, pt, 0xFF404040, 0xFF373737, 0xFFE8802A);
        renderTooltip(g, mx, my);
    }
}
