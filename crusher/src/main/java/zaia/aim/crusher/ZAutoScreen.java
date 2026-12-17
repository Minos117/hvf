package zaia.aim.crusher;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

/** Grey panel in the Ex Deorum machine style (drawn here, vanilla furnace sprites for slot frames, flame and arrow). */
public class ZAutoScreen extends AbstractContainerScreen<ZAutoMenu> {
    private static final ResourceLocation TEX = new ResourceLocation("textures/gui/container/furnace.png");

    public ZAutoScreen(ZAutoMenu m, Inventory inv, Component title) {
        super(m, inv, title);
        imageWidth = m.sieve ? 212 : 176;
        imageHeight = m.sieve ? 184 : 166;
        inventoryLabelX = m.sieve ? 26 : 8;
        inventoryLabelY = m.sieve ? 91 : 73;
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos, w = imageWidth, h = imageHeight;
        g.fill(x, y, x + w, y + h, 0xFF000000);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFFFFFFFF);
        g.fill(x + 3, y + 3, x + w - 1, y + h - 1, 0xFF555555);
        g.fill(x + 3, y + 3, x + w - 3, y + h - 3, 0xFFC6C6C6);
        for (Slot s : menu.slots) g.blit(TEX, x + s.x - 1, y + s.y - 1, 55, 16, 18, 18);
        int prog = menu.data.get(0), total = Math.max(1, menu.data.get(1)), burn = menu.data.get(2), max = Math.max(1, menu.data.get(3));
        // fuel bar (left)
        int bx = x + 8, by = y + 17, bh = menu.sieve ? 80 : 56;
        g.fill(bx, by, bx + 10, by + bh, 0xFF373737);
        int fh = (bh - 2) * burn / max;
        g.fill(bx + 1, by + bh - 1 - fh, bx + 9, by + bh - 1, 0xFFF08014);
        // liquid fuel tank (next to the burn bar)
        int tx = x + 20, tcap = Math.max(1, menu.data.get(5)), tamt = menu.data.get(4), kind = menu.data.get(6);
        g.fill(tx, by, tx + 10, by + bh, 0xFF373737);
        int th = (bh - 2) * tamt / tcap;
        g.fill(tx + 1, by + bh - 1 - th, tx + 9, by + bh - 1, kind == 1 ? 0xFFE8601C : 0xFF3A2A14);
        // arrow + flame
        int ax = menu.sieve ? x + 62 : x + 98, ay = menu.sieve ? y + 40 : y + 26;
        g.blit(TEX, ax, ay, 79, 34, 24, 17);                      // empty arrow
        g.blit(TEX, ax, ay, 176, 14, prog * 24 / total + 1, 17);   // progress
        int fx = menu.sieve ? x + 58 : x + 82, fy = menu.sieve ? y + 76 : y + 58;
        g.blit(TEX, fx, fy, 56, 36, 14, 14);                      // dark flame
        if (burn > 0) { int f = 13 * burn / max + 1; g.blit(TEX, fx, fy + 14 - f, 176, 14 - f, 14, f); }
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        super.render(g, mx, my, pt);
        int bx = leftPos + 8, by = topPos + 17, bh = menu.sieve ? 80 : 56;
        if (mx >= bx && mx < bx + 10 && my >= by && my < by + bh)
            g.renderTooltip(font, Component.literal(menu.data.get(2) / 20 + " s"), mx, my);
        else if (mx >= leftPos + 20 && mx < leftPos + 30 && my >= by && my < by + bh)
            g.renderTooltip(font, Component.literal(menu.data.get(4) + " / " + menu.data.get(5) + " mB"), mx, my);
        else renderTooltip(g, mx, my);
    }
}
