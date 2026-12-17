package zaia.aim.crusher;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/** Furnace texture, cut in two so a Filter strip fits between the machine and the inventory. */
public class ZCrusherScreen extends AbstractContainerScreen<ZCrusherMenu> {
    private static final ResourceLocation TEX = new ResourceLocation("textures/gui/container/furnace.png");
    private static final int SPLIT = 70, STRIP = 34;
    private Button mode;

    public ZCrusherScreen(ZCrusherMenu m, Inventory inv, Component title) {
        super(m, inv, title);
        imageHeight = 166 + STRIP;
        inventoryLabelY = 106;
    }

    @Override
    protected void init() {
        super.init();
        mode = addRenderableWidget(Button.builder(Component.literal("Blacklist"),
                b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0))
                .bounds(leftPos + 62, topPos + 70, 106, 12).build());
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        mode.setMessage(Component.literal(menu.data.get(4) == 1 ? "Mode: Whitelist" : "Mode: Blacklist"));
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos;
        g.blit(TEX, x, y, 0, 0, imageWidth, SPLIT);                                  // machine part
        g.blit(TEX, x, y + SPLIT + STRIP, 0, SPLIT, imageWidth, 166 - SPLIT);        // inventory part
        g.fill(x + 3, y + SPLIT, x + 173, y + SPLIT + STRIP, 0xFFC6C6C6);            // strip panel
        g.blit(TEX, x, y + SPLIT, 0, 40, 3, STRIP);
        g.blit(TEX, x + 173, y + SPLIT, 173, 40, 3, STRIP);
        for (int c = 0; c < 9; c++) g.blit(TEX, x + 7 + c * 18, y + 82, 55, 16, 18, 18);   // filter frames
        g.blit(TEX, x + 25, y + 34, 55, 16, 18, 18);                                 // Fortune frame
        int prog = menu.data.get(0), burn = menu.data.get(1), rf = menu.data.get(2), work = menu.data.get(3);
        int flame = work == 1 ? 13 : Math.min(13, burn * 13 / ZCrusherBE.CRUSHES_PER_COAL);
        if (flame > 0) g.blit(TEX, x + 56, y + 36 + 12 - flame, 176, 12 - flame, 14, flame + 1);
        g.blit(TEX, x + 79, y + 34, 176, 14, prog * 24 / ZCrusherBE.TIME + 1, 16);
        g.fill(x + 8, y + 17, x + 14, y + 69, 0xFF373737);
        int h = 52 * rf / ZCrusherBE.CAP;
        g.fill(x + 9, y + 68 - h, x + 13, y + 68, 0xFFD02828);
        int tm = menu.data.get(5), tc = Math.max(1, menu.data.get(6)), kind = menu.data.get(7);
        g.fill(x + 16, y + 17, x + 22, y + 69, 0xFF373737);
        int th = 50 * tm / tc;
        if (th > 0) g.fill(x + 17, y + 68 - th, x + 21, y + 68, kind == 1 ? 0xFFE8601C : 0xFF3A2A14);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        super.renderLabels(g, mx, my);
        g.drawString(font, "Filter", 8, 73, 0x404040, false);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        super.render(g, mx, my, pt);
        if (mx >= leftPos + 8 && mx < leftPos + 14 && my >= topPos + 17 && my < topPos + 69)
            g.renderTooltip(font, Component.literal(menu.data.get(2) + " / " + ZCrusherBE.CAP + " RF"), mx, my);
        else if (mx >= leftPos + 16 && mx < leftPos + 22 && my >= topPos + 17 && my < topPos + 69)
            g.renderTooltip(font, Component.literal(menu.data.get(5) + " / " + menu.data.get(6) + " mB fuel"), mx, my);
        else renderTooltip(g, mx, my);
    }
}
