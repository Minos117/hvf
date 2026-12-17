package zaia.pipboy;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.List;

/** MAP page: terrain around you, click to put a mark, Enter to navigate to the selected mark (shown on the compass and the HUD map). */
public class PipMapScreen extends Screen {
    private static final int[] ZOOM = {1, 2, 4, 8};
    private static MapTex tex;
    private static int zoom = 1, panX, panZ;
    private int px, py, pw, ph, mapX, mapY, side, sel;
    private double mouseX, mouseY;

    public PipMapScreen() { super(Component.literal("Map")); }

    @Override public boolean isPauseScreen() { return PipConfig.PAUSE.get() && ClientEvents.solo(); }

    @Override
    protected void init() {
        pw = Math.min(width - 12, 420); ph = Math.min(height - 12, 250);
        px = (width - pw) / 2; py = (height - ph) / 2;
        side = Math.min(ph - 50, 190);
        mapX = px + 8; mapY = py + 30;
        if (tex == null) tex = new MapTex(192, "screen");
        Marks.load();
    }

    private int sc() { return ZOOM[zoom]; }

    /** screen position of a world point (blocks) */
    private int sx(double wx) { return (int) (mapX + side / 2.0 + (wx - (minecraft.player.getX() + panX)) / sc() * side / tex.n); }
    private int sz(double wz) { return (int) (mapY + side / 2.0 + (wz - (minecraft.player.getZ() + panZ)) / sc() * side / tex.n); }
    private double wx(double sx) { return minecraft.player.getX() + panX + (sx - mapX - side / 2.0) * tex.n / side * sc(); }
    private double wz(double sz) { return minecraft.player.getZ() + panZ + (sz - mapY - side / 2.0) * tex.n / side * sc(); }

    private Marks.Mk near(double mx, double my) {
        for (var m : Marks.here()) if (Math.abs(sx(m.x + 0.5) - mx) <= 5 && Math.abs(sz(m.z + 0.5) - my) <= 5) return m;
        return null;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        ClientEvents.swallow();
        if (minecraft.options.keyInventory.matches(key, scan)) { onClose(); return true; }
        List<Marks.Mk> l = Marks.here();
        switch (key) {
            case 258 -> onClose();
            case 70 -> minecraft.setScreen(new FindScreen());
            case 67 -> zaia.bench.Bench.openPip();
            case 265 -> panZ -= 16 * sc();
            case 264 -> panZ += 16 * sc();
            case 263 -> panX -= 16 * sc();
            case 262 -> panX += 16 * sc();
            case 87 -> { if (!l.isEmpty()) sel = Math.floorMod(sel - 1, l.size()); }
            case 83 -> { if (!l.isEmpty()) sel = Math.floorMod(sel + 1, l.size()); }
            case 81 -> zoom = Math.max(0, zoom - 1);
            case 69 -> zoom = Math.min(ZOOM.length - 1, zoom + 1);
            case 82 -> { panX = 0; panZ = 0; }
            case 257, 335, 32 -> { if (!l.isEmpty()) Marks.navigate(l.get(Math.min(sel, l.size() - 1))); }
            case 88 -> { if (!l.isEmpty()) { Marks.remove(l.get(Math.min(sel, l.size() - 1))); sel = 0; } }
            case 77 -> { var m = Marks.add((int) Math.floor(minecraft.player.getX()), (int) Math.floor(minecraft.player.getZ())); sel = Marks.here().indexOf(m); }
            default -> { return super.keyPressed(key, scan, mods); }
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double d) {
        zoom = Math.max(0, Math.min(ZOOM.length - 1, zoom + (d > 0 ? -1 : 1)));
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        if (my >= py + 4 && my < py + 16) {
            int tx = px + 8, w1 = font.width("STAT") + 10, w2 = font.width("INV") + 10;
            if (mx >= tx && mx < tx + w1) { minecraft.setScreen(new PipStatScreen()); return true; }
            if (mx >= tx + w1 + 8 && mx < tx + w1 + 8 + w2) { minecraft.setScreen(new PipInventoryScreen()); return true; }
            int cx2 = tx + w1 + 8 + w2 + 8 + font.width("MAP") + 10 + 8;
            if (mx >= cx2 && mx < cx2 + font.width("CRAFT") + 10) { zaia.bench.Bench.openPip(); return true; }
        }
        int fx = mapX + side + 12, fy = py + ph - 40, fw = px + pw - 8 - fx;
        if (mx >= fx && mx < fx + fw && my >= fy && my < fy + 14) { minecraft.setScreen(new FindScreen()); return true; }
        if (mx >= mapX && mx < mapX + side && my >= mapY && my < mapY + side) {
            var m = near(mx, my);
            if (b == 1) { if (m != null) { Marks.remove(m); sel = 0; } return true; }
            if (m == null) m = Marks.add((int) Math.floor(wx(mx)), (int) Math.floor(wz(my)));
            sel = Math.max(0, Marks.here().indexOf(m));
            return true;
        }
        return super.mouseClicked(mx, my, b);
    }

    @Override public void mouseMoved(double mx, double my) { mouseX = mx; mouseY = my; }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        boolean a = Ui.begin(g, px, py, pw, ph);
        renderBackground(g);
        Ui.panel(g, px, py, pw, ph);
        var pl = minecraft.player;
        int tx = px + 8;
        tx += Ui.tab(g, font, "STAT", tx, py + 6, false) + 8;
        tx += Ui.tab(g, font, "INV", tx, py + 6, false) + 8;
        tx += Ui.tab(g, font, "MAP", tx, py + 6, true) + 8;
        Ui.tab(g, font, "CRAFT", tx, py + 6, false);
        String pos = (int) pl.getX() + ", " + (int) pl.getY() + ", " + (int) pl.getZ() + "   x" + sc();
        g.drawString(font, pos, px + pw - 8 - font.width(pos), py + 6, Ui.DIM, false);
        Ui.line(g, px + 4, py + 18, px + pw - 4);
        tex.update(minecraft, (int) pl.getX() + panX, (int) pl.getZ() + panZ, sc(), 1000);
        g.fill(mapX - 1, mapY - 1, mapX + side + 1, mapY + side + 1, Ui.LINE);
        g.blit(tex.rl, mapX, mapY, side, side, 0f, 0f, tex.n, tex.n, tex.n, tex.n);
        // the picture is centred where it was last drawn; keep marks aligned with that
        List<Marks.Mk> l = Marks.here();
        sel = Math.max(0, Math.min(sel, Math.max(0, l.size() - 1)));
        g.enableScissor(mapX, mapY, mapX + side, mapY + side);
        for (int i = 0; i < l.size(); i++) {
            var m = l.get(i);
            int x = sx(m.x + 0.5), y = sz(m.z + 0.5);
            boolean nav = Marks.isActive(m), on = i == sel;
            g.fill(x - 2, y - 2, x + 3, y + 3, nav ? 0xFFFFD84A : Ui.G);
            g.renderOutline(x - 3, y - 3, 7, 7, on ? 0xFFFFFFFF : 0xFF000000);
        }
        int cx = sx(pl.getX()), cy = sz(pl.getZ());
        double ang = Math.toRadians(pl.getYRot());
        for (int i = 1; i <= 8; i++) g.fill((int) (cx - Math.sin(ang) * i), (int) (cy + Math.cos(ang) * i), (int) (cx - Math.sin(ang) * i) + 1, (int) (cy + Math.cos(ang) * i) + 1, 0xFFFFFFFF);
        g.fill(cx - 1, cy - 1, cx + 2, cy + 2, 0xFFFF5A4A);
        g.disableScissor();
        // mark list
        int lx = mapX + side + 12, lw = px + pw - 8 - lx;
        g.drawString(font, "MARKS", lx + 3, py + 22, Ui.G, false);
        int rows = Math.max(3, (ph - 82) / Ui.ROW);
        int first = Math.max(0, Math.min(sel - rows / 2, Math.max(0, l.size() - rows)));
        for (int r = 0; r < rows && first + r < l.size(); r++) {
            var m = l.get(first + r);
            int d = (int) Math.hypot(m.x + 0.5 - pl.getX(), m.z + 0.5 - pl.getZ());
            Ui.row(g, font, lx, py + 36 + r * Ui.ROW, lw, (Marks.isActive(m) ? "> " : "") + m.name, d + "m", first + r == sel, false);
        }
        if (l.isEmpty()) g.drawString(font, "(click the map)", lx + 3, py + 36, Ui.DIM, false);
        int fx = lx, fy = py + ph - 40, fw = px + pw - 8 - lx;
        boolean fh = mx >= fx && mx < fx + fw && my >= fy && my < fy + 14;
        g.fill(fx, fy, fx + fw, fy + 14, fh ? Ui.G : Ui.BG);
        g.renderOutline(fx, fy, fw, 14, Ui.G);
        g.drawCenteredString(font, "FIND PLACE [F]", fx + fw / 2, fy + 3, fh ? 0xFF050D06 : Ui.G);
        var hover = near(mx, my);
        if (hover != null) g.renderTooltip(font, Component.literal(hover.name + "  " + hover.x + ", " + hover.z), mx, my);
        Ui.line(g, px + 4, py + ph - 19, px + pw - 4);
        String hint = "Enter go  X del  M here  F find place  Q/E zoom  arrows pan  C next  Tab close";
        if (font.width(hint) > pw - 16) hint = "Enter go  X del  F find  Q/E zoom  C next  Tab close";
        g.drawString(font, hint, px + 8, py + ph - 14, Ui.DIM, false);
        Ui.end(g, a, px, py, pw, ph);
    }
}
