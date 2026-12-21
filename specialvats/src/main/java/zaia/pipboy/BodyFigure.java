package zaia.pipboy;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** Original green "dweller" body diagram (no licensed art): one box per part, filled from the bottom by its condition; crippled = red with a cross. */
final class BodyFigure {
    private BodyFigure() { }

    // x, y, w, h in figure units (30 x 52); parts in Limb order: head, torso, L arm, R arm, L leg, R leg. The figure faces the viewer, so its left side is on the right.
    private static final int[][] BOX = {{10, 0, 10, 10}, {8, 12, 14, 17}, {23, 12, 6, 17}, {1, 12, 6, 17}, {16, 31, 6, 21}, {8, 31, 6, 21}};
    static final int UW = 30, UH = 52;

    static int color(float v) { return Limb.crippled(v) ? Ui.RED : v < 30 ? 0xFFFF9A3C : v < 60 ? 0xFFE6D04A : Ui.G; }

    static void draw(GuiGraphics g, Font f, int x, int y, int s, float[] c, int sel, boolean pct) {
        for (int i = 0; i < Limb.N; i++) {
            int[] b = BOX[i];
            int bx = x + b[0] * s, by = y + b[1] * s, bw = b[2] * s, bh = b[3] * s;
            int col = color(c[i]);
            g.fill(bx, by, bx + bw, by + bh, col);
            g.fill(bx + 1, by + 1, bx + bw - 1, by + bh - 1, 0xFF06120A);
            int fh = Math.round((bh - 2) * Math.max(0, Math.min(100, c[i])) / 100f);
            if (fh > 0) g.fill(bx + 1, by + bh - 1 - fh, bx + bw - 1, by + bh - 1, (col & 0x00FFFFFF) | 0x90000000);
            if (Limb.crippled(c[i])) for (int k = 0; k < Math.min(bw, bh) - 4; k++) {
                g.fill(bx + 2 + k, by + 2 + k, bx + 3 + k, by + 3 + k, Ui.RED);
                g.fill(bx + bw - 3 - k, by + 2 + k, bx + bw - 2 - k, by + 3 + k, Ui.RED);
            }
            if (i == sel) {
                g.renderOutline(bx - 2, by - 2, bw + 4, bh + 4, 0xFFFFFFFF);
            }
        }
        // face and a small cross on the chest
        int[] h = BOX[0], t = BOX[1];
        g.fill(x + (h[0] + 2) * s, y + (h[1] + 4) * s, x + (h[0] + 4) * s, y + (h[1] + 5) * s + 1, Ui.G);
        g.fill(x + (h[0] + 6) * s, y + (h[1] + 4) * s, x + (h[0] + 8) * s, y + (h[1] + 5) * s + 1, Ui.G);
        g.fill(x + (h[0] + 3) * s, y + (h[1] + 7) * s, x + (h[0] + 7) * s, y + (h[1] + 7) * s + 1, Ui.G);
        int cx = x + (t[0] + 7) * s, cy = y + (t[1] + 8) * s;
        g.fill(cx - s, cy - 3 * s, cx + s, cy + 3 * s, Ui.DIM);
        g.fill(cx - 3 * s, cy - s, cx + 3 * s, cy + s, Ui.DIM);
        if (pct) for (int i = 0; i < Limb.N; i++) {
            int[] b = BOX[i];
            String r = Limb.crippled(c[i]) ? "X" : Math.round(c[i]) + "%";
            int tx = (i == 3 || i == 5) ? x + b[0] * s - f.width(r) - 4 : x + (b[0] + b[2]) * s + 4;
            if (i == 4) tx = x + (b[0] + b[2]) * s + 4;
            int ty = y + (b[1] + b[3] / 2) * s - 4;
            g.drawString(f, r, tx, ty, color(c[i]), false);
        }
    }

    // 12 x 12 icons for the SPECIAL stats (S P E C I A L) and one for perks
    private static final String[][] ICON = {
        {"............", "............", "..##....##..", ".####..####.", "############", "############", ".####..####.", "..##....##..", "............", "............", "............", "............"},
        {"............", "............", "...######...", "..#......#..", ".#...##...#.", "#...####...#", "#...####...#", ".#...##...#.", "..#......#..", "...######...", "............", "............"},
        {"............", ".###....###.", "#####..#####", "############", "############", ".##########.", "..########..", "...######...", "....####....", ".....##.....", "............", "............"},
        {".##########.", "############", "############", "############", "############", "############", ".##########.", "....####....", "...###......", "..##........", "............", "............"},
        {"....####....", "...######...", "..########..", "..########..", "..########..", "...######...", "....####....", "....####....", "....####....", "....####....", "............", "............"},
        {"......###...", ".....###....", "....###.....", "...###......", "..########..", "....####....", "...###......", "..###.......", ".###........", "###.........", "............", "............"},
        {"..###..###..", ".####..####.", ".####..####.", "..###..###..", "....####....", "..########..", ".####..####.", ".####..####.", "..###..###..", ".....##.....", ".....##.....", "............"},
        {".....##.....", ".....##.....", "....####....", "############", ".##########.", "..########..", "..########..", ".####..####.", ".###....###.", "###......###", "............", "............"}};

    static void icon(GuiGraphics g, int i, int x, int y, int s, int col) {
        String[] r = ICON[Math.max(0, Math.min(ICON.length - 1, i))];
        for (int yy = 0; yy < r.length; yy++) for (int xx = 0; xx < r[yy].length(); xx++)
            if (r[yy].charAt(xx) == '#') g.fill(x + xx * s, y + yy * s, x + (xx + 1) * s, y + (yy + 1) * s, col);
    }
}
