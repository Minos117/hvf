package zaia.gadgets;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public class PowerScreen extends AbstractContainerScreen<PowerMenu> {
    private static final ResourceLocation BG = new ResourceLocation("textures/gui/container/generic_54.png");

    public PowerScreen(PowerMenu m, Inventory inv, Component title) {
        super(m, inv, title);
        imageHeight = 167;
        inventoryLabelY = 73;
    }

    @Override protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        g.blit(BG, leftPos, topPos, 0, 0, imageWidth, 71);
        g.blit(BG, leftPos, topPos + 71, 0, 126, imageWidth, 96);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        super.renderLabels(g, mx, my);
        g.drawString(font, "FE: " + menu.data.get(0), 8, 40, 0x404040, false);
        if (menu.slots() == 1) {
            g.drawString(font, Component.translatable("gui.zaiagadgets.p.core"), 80, 25, 0x404040, false);
            g.drawString(font, menu.data.get(1) + "%", 80, 56, 0x206020, false);
        } else {
            g.drawString(font, Component.translatable("gui.zaiagadgets.p.core"), 62, 25, 0x404040, false);
            g.drawString(font, Component.translatable("gui.zaiagadgets.p.battery"), 98, 25, 0x404040, false);
            g.drawString(font, menu.data.get(1) + "%", 62, 56, 0x206020, false);
            g.drawString(font, menu.data.get(2) + "%", 98, 56, 0x206020, false);
        }
    }
        g.drawString(font, Component.translatable("gui.zaiagadgets.p.buffer", menu.data.get(0)), 8, 40, 0x404040, false);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        super.render(g, mx, my, pt);
        renderTooltip(g, mx, my);
    }
}
