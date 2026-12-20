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
        Gui.panel(g, leftPos, topPos, imageWidth, imageHeight);
        for (net.minecraft.world.inventory.Slot s : menu.slots) Gui.slot(g, leftPos + s.x, topPos + s.y);
    }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        super.renderLabels(g, mx, my);
        if (menu.data.get(2) == 9999) {
            Gui.label(g, font, Component.translatable("gui.zaiagadgets.p.core"), 80, 25);
            boolean on = menu.data.get(1) > 0;
            g.drawString(font, Component.translatable(on ? "gui.zaiagadgets.fusion.on" : "gui.zaiagadgets.fusion.off"), 8, 58, on ? 0x2E7D32 : 0xA03030, false);
            if (on) g.drawString(font, Component.translatable("gui.zaiagadgets.fusion.fed", menu.data.get(0)), 100, 58, 0x404040, false);
            return;
        }
        String fe = "FE " + menu.data.get(0);
        g.drawString(font, fe, 8, 58, 0x404040, false);
        if (menu.slots() == 1) {
            Gui.label(g, font, Component.translatable("gui.zaiagadgets.p.core"), 80, 25);
            Gui.label(g, font, Component.literal(menu.data.get(1) + "%"), 80, 56);
        } else {
            Gui.label(g, font, Component.translatable("gui.zaiagadgets.p.core"), 44, 25);
            Gui.label(g, font, Component.translatable("gui.zaiagadgets.p.battery"), 114, 25);
            Gui.label(g, font, Component.literal(menu.data.get(1) + "%"), 44, 56);
            Gui.label(g, font, Component.literal(menu.data.get(2) + "%"), 114, 56);
        }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        super.render(g, mx, my, pt);
        renderTooltip(g, mx, my);
    }
}
