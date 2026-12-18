package zaia.gadgets;

import net.minecraft.client.gui.GuiGraphics;

/** plain vanilla-looking panel and slot frames, drawn only where a slot really exists */
final class Gui {
    private Gui() { }

    static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xFF000000);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFFFFFFFF);
        g.fill(x + 3, y + 3, x + w - 1, y + h - 1, 0xFF555555);
        g.fill(x + 3, y + 3, x + w - 3, y + h - 3, 0xFFC6C6C6);
    }

    static void slot(GuiGraphics g, int x, int y) {
        g.fill(x - 1, y - 1, x + 17, y + 17, 0xFF373737);
        g.fill(x, y, x + 18, y + 18, 0xFFFFFFFF);
        g.fill(x, y, x + 17, y + 17, 0xFF373737);
        g.fill(x + 1, y + 1, x + 17, y + 17, 0xFF8B8B8B);
    }

    static void label(GuiGraphics g, net.minecraft.client.gui.Font f, net.minecraft.network.chat.Component c, int slotX, int y) {
        g.drawString(f, c, slotX + 8 - f.width(c) / 2, y, 0x404040, false);
    }
}
