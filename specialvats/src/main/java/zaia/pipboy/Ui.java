package zaia.pipboy;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

import java.util.Locale;

/** Shared Pip-Boy drawing helpers: green on black, thin lines, a selected row is inverted. */
final class Ui {
    static final int G = 0xFF3CF06A, DIM = 0xFF1F9A40, BG = 0xF4050D06, LINE = 0xFF1D5A2A, RED = 0xFFFF5A4A, ROW = 11;

    private Ui() { }

    static void panel(GuiGraphics g, int x, int y, int w, int h) {
        Wrist.frame(g, x, y, w, h);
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

    static void row(GuiGraphics g, Font f, int x, int y, int w, String l, String r, boolean sel, boolean dim) { row(g, f, x, y, w, l, r, sel, dim, null); }

    /** same row with a small item icon in front of the name */
    static void row(GuiGraphics g, Font f, int x, int y, int w, String l, String r, boolean sel, boolean dim, net.minecraft.world.item.ItemStack ic) {
        if (ic != null && !ic.isEmpty()) {
            g.pose().pushPose();
            g.pose().translate(x + 2, y - 1, 0);
            g.pose().scale(0.65f, 0.65f, 1f);
            g.renderItem(ic, 0, 0);
            g.pose().popPose();
            x += 12; w -= 12;
        }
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

    // ---- opening animation: a bright line grows across, then the panel unfolds from the middle, like a screen turning on ----
    private static long t0, lastRender;

    /** call at the start of render(); returns true while the opening animation is playing (then call end() with the same value) */
    static boolean begin(GuiGraphics g, int x, int y, int w, int h) {
        long n = System.nanoTime();
        if (n - lastRender > 300_000_000L) t0 = n;
        lastRender = n;
        float t = Math.min(1f, (n - t0) / 260e6f);
        if (t >= 1f) return false;
        int cx = x + w / 2, cy = y + h / 2;
        int ww, hh;
        if (t < 0.35f) { ww = (int) (w * (t / 0.35f)); hh = 1; }
        else { ww = w; float k = (t - 0.35f) / 0.65f; hh = Math.max(1, (int) (h / 2 * (1 - (1 - k) * (1 - k)))); }
        g.enableScissor(cx - ww / 2, cy - hh, cx + ww / 2, cy + hh);
        return true;
    }

    static void end(GuiGraphics g, boolean on, int x, int y, int w, int h) {
        if (!on) return;
        g.disableScissor();
    }

    /** 5x5 pixel star, drawn left of the weight column to mark favourite items */
    static void star(GuiGraphics g, int x, int y, int col) {
        String[] p = {"  #  ", " ### ", "#####", " ### ", " # # "};
        for (int r = 0; r < 5; r++) for (int c = 0; c < 5; c++) if (p[r].charAt(c) == '#') g.fill(x + c, y + r, x + c + 1, y + r + 1, col);
    }

    /** 5x7 pixel padlock, drawn next to the star to mark locked items */
    static void lock(GuiGraphics g, int x, int y, int col) {
        String[] p = {" ### ", "#   #", "#   #", "#####", "#####", "#####", "#####"};
        for (int r = 0; r < 7; r++) for (int c = 0; c < 5; c++) if (p[r].charAt(c) == '#') g.fill(x + c, y + r, x + c + 1, y + r + 1, col);
    }

    /** Pip-Boy green button */
    static final class Btn extends net.minecraft.client.gui.components.Button {
        boolean on;
        Btn(int x, int y, int w, int h, net.minecraft.network.chat.Component t, OnPress p) { super(x, y, w, h, t, p, DEFAULT_NARRATION); }
        @Override
        public void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            boolean hot = isHoveredOrFocused() && active;
            g.fill(getX(), getY(), getX() + width, getY() + height, on || hot ? (active ? G : LINE) : 0xFF06150A);
            g.renderOutline(getX(), getY(), width, height, active ? G : LINE);
            var f = net.minecraft.client.Minecraft.getInstance().font;
            int fg = !active ? LINE : on || hot ? 0xFF050D06 : G;
            String t = f.plainSubstrByWidth(getMessage().getString(), width - 4);
            g.drawString(f, t, getX() + (width - f.width(t)) / 2, getY() + (height - 8) / 2, fg, false);
        }
    }
}
