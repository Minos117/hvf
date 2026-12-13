package zaia.aim.crusher;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

/** Vanilla hopper texture cut in two, with a Filter row between the hopper slots and the inventory. */
public class ZHopperScreen extends AbstractContainerScreen<ZHopperMenu> {
    private static final ResourceLocation TEX = new ResourceLocation("textures/gui/container/hopper.png");
    private static final int SPLIT = 38, STRIP = 26;

    public ZHopperScreen(ZHopperMenu m, Inventory inv, Component title) {
        super(m, inv, title);
        imageHeight = 133 + STRIP;
        inventoryLabelY = imageHeight - 94;
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos;
        g.blit(TEX, x, y, 0, 0, imageWidth, SPLIT);
        g.blit(TEX, x, y + SPLIT + STRIP, 0, SPLIT, imageWidth, 133 - SPLIT);
        g.fill(x, y + SPLIT, x + 176, y + SPLIT + STRIP, 0xFFC6C6C6);
        g.fill(x, y + SPLIT, x + 1, y + SPLIT + STRIP, 0xFFFFFFFF);
        g.fill(x + 175, y + SPLIT, x + 176, y + SPLIT + STRIP, 0xFF555555);
        for (int c = 0; c < 5; c++) {
            int sx = x + 44 + c * 18, sy = y + 44;
            g.fill(sx - 1, sy - 1, sx + 17, sy + 17, 0xFF373737);
            g.fill(sx, sy, sx + 16, sy + 16, 0xFF8B8B8B);
        }
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        super.renderLabels(g, mx, my);
        g.drawString(font, "Filter", 8, 48, 0x404040, false);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        super.render(g, mx, my, pt);
        renderTooltip(g, mx, my);
    }
}
