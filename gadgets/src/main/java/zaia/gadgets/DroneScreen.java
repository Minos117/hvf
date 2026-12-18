package zaia.gadgets;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;

public class DroneScreen extends AbstractContainerScreen<DroneMenu> {
    private static final ResourceLocation BG = new ResourceLocation("textures/gui/container/hopper.png");
    private Button modeBtn;

    public DroneScreen(DroneMenu m, Inventory inv, Component title) {
        super(m, inv, title);
        imageHeight = 133;
        inventoryLabelY = imageHeight - 94;
    }

    @Override
    protected void init() {
        super.init();
        addRenderableWidget(Button.builder(Component.translatable("gui.zaiagadgets.deploy"), b -> press(0)).bounds(leftPos, topPos - 22, 70, 20).build());
        modeBtn = addRenderableWidget(Button.builder(modeText(), b -> press(1)).bounds(leftPos + 74, topPos - 22, 102, 20).build());
    }

    private void press(int id) { if (minecraft != null && minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id); }
    private Component modeText() { return Component.translatable("gui.zaiagadgets.mode." + DroneMenu.MODES[Math.floorMod(menu.mode(), DroneMenu.MODES.length)]); }

    @Override
    protected void containerTick() { super.containerTick(); if (modeBtn != null) modeBtn.setMessage(modeText()); }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) { g.blit(BG, leftPos, topPos, 0, 0, imageWidth, imageHeight); }

    @Override
    protected void renderLabels(GuiGraphics g, int mx, int my) {
        super.renderLabels(g, mx, my);
        g.drawString(font, Component.translatable("gui.zaiagadgets.slots"), 44, 10, 0x404040, false);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        super.render(g, mx, my, pt);
        renderTooltip(g, mx, my);
    }
}
