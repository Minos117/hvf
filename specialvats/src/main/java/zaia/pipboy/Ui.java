package zaia.pipboy;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.Locale;

/** Shared Pip-Boy drawing helpers: green on black, thin lines, a selected row is inverted. */
final class Ui {
    static final int G = 0xFF3CF06A, DIM = 0xFF1F9A40, BG = 0xF4050D06, LINE = 0xFF1D5A2A, RED = 0xFFFF5A4A, ROW = 11;

    private Ui() { }

    static void panel(GuiGraphics g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, BG);
        for (int yy = y + 2; yy < y + h - 1; yy += 3) g.fill(x + 1, yy, x + w - 1, yy + 1, 0x14000000);
        g.renderOutline(x, y, w, h, LINE);
    }

    static int tab(GuiGraphics g, Font f, String t, int x, int y, boolean on) {
        int w = f.width(t) + 10;
        if (on) { g.fill(x, y - 2, x + w, y + 10, G); g.drawString(f, t, x + 5, y, 0xFF050D06, false); }
        else g.drawString(f, t, x + 5, y, DIM, false);
        return w;
    }

    static void row(GuiGraphics g, Font f, int x, int y, int w, String l, String r, boolean sel, boolean dim) {
        int fg = sel ? 0xFF050D06 : dim ? DIM : G;
        if (sel) g.fill(x, y - 1, x + w, y + ROW - 1, G);
        int rw = r == null ? 0 : f.width(r);
        g.drawString(f, f.plainSubstrByWidth(l, w - rw - 10), x + 3, y, fg, false);
        if (r != null) g.drawString(f, r, x + w - rw - 3, y, fg, false);
    }

    static void line(GuiGraphics g, int x1, int y, int x2) { g.fill(x1, y, x2, y + 1, LINE); }

    static String num(double v) { return String.format(Locale.ROOT, "%.1f", v); }

    static String weight(double cur, double max) { return "WEIGHT " + Math.round(cur) + " / " + Math.round(max); }

    static double maxWeight() { return Net.maxWeight > 0 ? Net.maxWeight : 250; }
}
