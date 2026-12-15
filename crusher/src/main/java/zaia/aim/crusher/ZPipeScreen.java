package zaia.aim.crusher;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

public class ZPipeScreen extends AbstractContainerScreen<ZPipeMenu> {
    private static final ResourceLocation TEX = new ResourceLocation("textures/gui/container/furnace.png");
    private Button mode;

    public ZPipeScreen(ZPipeMenu m, Inventory inv, Component title) {
        super(m, inv, title);
        imageWidth = 176; imageHeight = 150;
        inventoryLabelY = 56;
    }

    @Override
    protected void init() {
        super.init();
        mode = addRenderableWidget(Button.builder(Component.literal("Blacklist"),
                b -> minecraft.gameMode.handleInventoryButtonClick(menu.containerId, 0)).bounds(leftPos + 8, topPos + 43, 160, 12).build());
    }

    @Override
    protected void containerTick() {
        super.containerTick();
        mode.setMessage(Component.literal(menu.data.get(0) == 1 ? "Mode: Whitelist (only these)" : "Mode: Blacklist (all except these)"));
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos, w = imageWidth, h = imageHeight;
        g.fill(x, y, x + w, y + h, 0xFF000000);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFFFFFFFF);
        g.fill(x + 3, y + 3, x + w - 1, y + h - 1, 0xFF555555);
        g.fill(x + 3, y + 3, x + w - 3, y + h - 3, 0xFFC6C6C6);
        for (Slot s : menu.slots) g.blit(TEX, x + s.x - 1, y + s.y - 1, 55, 16, 18, 18);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        super.render(g, mx, my, pt);
        renderTooltip(g, mx, my);
    }
}
