package zaia.gadgets;

import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/**
 * iDroid scanner screen: dark tactical panel with scanlines, a sweeping radar, a searchable list of every structure and
 * biome of the world, and the list of marked locations. Original artwork drawn in code (no copied game assets).
 */
public class IdroidScreen extends Screen {
    private static final int W = 340, H = 232;
    private static final int LIST_X = 10, LIST_Y = 62, LIST_W = 160, ROWS = 8, ROW_H = 14;
    private static final int RX = 252, RY = 92, RR = 58;                      // radar centre and radius (panel relative)
    private static final int GREEN = 0xFF3CFFB4, MID = 0xFF22B383, DIM = 0xFF145C44, AMBER = 0xFFFFC040, BG = 0xF0040C0A;

    private int left, top, tab, scroll, sel = -1;
    private EditBox search;
    private final List<IdroidClient.Entry> all = new ArrayList<>(), view = new ArrayList<>();
    private long open = System.currentTimeMillis();

    public IdroidScreen() { super(Component.literal("iDROID")); }

    @Override
    protected void init() {
        left = (width - W) / 2; top = (height - H) / 2;
        search = new EditBox(font, left + LIST_X + 3, top + 46, LIST_W - 6, 10, Component.empty());
        search.setBordered(false);
        search.setTextColor(0xFF7CFFD4);
        search.setMaxLength(40);
        search.setHint(Component.literal("SEARCH..."));
        search.setResponder(s -> refilter());
        addWidget(search);
        loadTab(tab);
    }

    private void loadTab(int t) {
        tab = t; sel = -1; scroll = 0;
        all.clear(); all.addAll(IdroidClient.catalog(t));
        search.setValue("");
        refilter();
    }

    private void refilter() {
        String q = search.getValue().trim().toLowerCase();
        view.clear();
        for (var e : all) if (q.isEmpty() || e.name().toLowerCase().contains(q) || e.id().toLowerCase().contains(q)) view.add(e);
        sel = -1;
        scroll = Mth.clamp(scroll, 0, Math.max(0, view.size() - ROWS));
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public boolean keyPressed(int key, int sc, int mod) {
        if (key == 256) { onClose(); return true; }
        if (!search.isFocused() && minecraft.options.keyInventory.matches(key, sc)) { onClose(); return true; }
        return super.keyPressed(key, sc, mod);
    }

    private boolean in(double mx, double my, int x, int y, int w, int h) { return mx >= left + x && mx < left + x + w && my >= top + y && my < top + y + h; }

    // ------------------------------------------------------------------ input

    @Override
    public boolean mouseClicked(double mx, double my, int btn) {
        if (btn == 0) {
            if (in(mx, my, W - 20, 4, 14, 14)) { onClose(); return true; }
            if (in(mx, my, 10, 24, 90, 14)) { click(); loadTab(0); return true; }
            if (in(mx, my, 104, 24, 66, 14)) { click(); loadTab(1); return true; }
            if (in(mx, my, LIST_X, LIST_Y, LIST_W, ROWS * ROW_H)) {
                int i = (int) ((my - top - LIST_Y) / ROW_H) + scroll;
                if (i >= 0 && i < view.size()) { sel = i; click(); }
                return true;
            }
            if (in(mx, my, 10, 182, LIST_W, 20) && sel >= 0 && !IdroidClient.scanning) {
                IdroidClient.scanning = true; IdroidClient.scanStart = System.currentTimeMillis(); IdroidClient.statusCode = -1;
                Net.CH.sendToServer(new Net.Search(tab, view.get(sel).id()));
                minecraft.player.playSound(SoundEvents.UI_BUTTON_CLICK.get(), 0.6f, 0.6f);
                return true;
            }
            List<Mark> here = marksHere();
            for (int i = 0; i < Math.min(4, here.size()); i++) {
                if (in(mx, my, 322, 176 + i * 12, 10, 10)) {
                    Mark m = here.get(i); click();
                    Net.CH.sendToServer(new Net.Remove(m.kind(), m.id(), m.dim()));
                    return true;
                }
            }
            if (in(mx, my, 262, 160, 68, 11)) { click(); Net.CH.sendToServer(new Net.Remove(0, "", "")); return true; }
        }
        return super.mouseClicked(mx, my, btn);
    }

    private void click() { minecraft.player.playSound(SoundEvents.UI_BUTTON_CLICK.get(), 0.5f, 1.6f); }

    @Override
    public boolean mouseScrolled(double mx, double my, double d) {
        if (in(mx, my, LIST_X, LIST_Y, LIST_W, ROWS * ROW_H)) { scroll = Mth.clamp(scroll - (int) Math.signum(d), 0, Math.max(0, view.size() - ROWS)); return true; }
        return super.mouseScrolled(mx, my, d);
    }

    private List<Mark> marksHere() {
        List<Mark> l = new ArrayList<>(); String dim = IdroidClient.dimNow();
        for (Mark m : IdroidClient.marks) if (m.dim().equals(dim)) l.add(m);
        return l;
    }

    // ------------------------------------------------------------------ drawing

    private static void dot(GuiGraphics g, int x, int y, int c) { g.fill(x, y, x + 1, y + 1, c); }

    private void ring(GuiGraphics g, int cx, int cy, int r, int c) {
        int n = Math.max(24, r * 5);
        for (int i = 0; i < n; i++) { double a = i * Math.PI * 2 / n; dot(g, cx + (int) Math.round(Math.cos(a) * r), cy + (int) Math.round(Math.sin(a) * r), c); }
    }

    private void bracket(GuiGraphics g, int x, int y, int w, int h, int c) {
        int l = 8;
        g.fill(x, y, x + l, y + 1, c); g.fill(x, y, x + 1, y + l, c);
        g.fill(x + w - l, y, x + w, y + 1, c); g.fill(x + w - 1, y, x + w, y + l, c);
        g.fill(x, y + h - 1, x + l, y + h, c); g.fill(x, y + h - l, x + 1, y + h, c);
        g.fill(x + w - l, y + h - 1, x + w, y + h, c); g.fill(x + w - 1, y + h - l, x + w, y + h, c);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        long now = System.currentTimeMillis();
        float t = (now - open) / 1000f;
        float boot = Mth.clamp(t / 0.45f, 0f, 1f);                      // power-on: the panel opens vertically
        int hh = (int) (H * (0.04f + 0.96f * boot * boot));
        int x = left, y = top + (H - hh) / 2;
        g.fill(x, y, x + W, y + hh, BG);
        if (boot < 1f) { g.renderOutline(x, y, W, hh, GREEN); return; }
        // hex-ish dot grid
        for (int gy = 6; gy < H; gy += 8) for (int gx = 6 + (gy / 8 % 2) * 4; gx < W; gx += 8) dot(g, x + gx, y + gy, 0xFF0A2A22);
        bracket(g, x, y, W, H, GREEN);
        g.renderOutline(x + 3, y + 3, W - 6, H - 6, DIM);

        boolean xh = mx >= x + W - 20 && mx < x + W - 6 && my >= y + 4 && my < y + 18;
        g.fill(x + W - 20, y + 4, x + W - 6, y + 18, xh ? 0xFF7A1F18 : 0xFF03100C);
        g.renderOutline(x + W - 20, y + 4, 14, 14, xh ? 0xFFFF6A5A : DIM);
        g.drawCenteredString(font, "x", x + W - 13, y + 7, xh ? 0xFFFFFFFF : MID);
        // header
        g.drawString(font, "iDROID", x + 10, y + 8, GREEN, false);
        g.drawString(font, "// LOCATION SCANNER", x + 52, y + 8, MID, false);
        var p = minecraft.player;
        String pos = String.format("X %d  Y %d  Z %d", (int) p.getX(), (int) p.getY(), (int) p.getZ());
        g.drawString(font, pos, x + W - 26 - font.width(pos), y + 8, MID, false);
        g.fill(x + 10, y + 19, x + W - 10, y + 20, DIM);

        // tabs
        tab(g, x + 10, y + 24, 90, "STRUCTURE", tab == 0, mx, my);
        tab(g, x + 104, y + 24, 66, "BIOME", tab == 1, mx, my);

        // search + list
        g.fill(x + LIST_X, y + 42, x + LIST_X + LIST_W, y + 56, 0xFF020806);
        g.renderOutline(x + LIST_X, y + 42, LIST_W, 14, DIM);
        search.setX(x + LIST_X + 3); search.setY(y + 46); search.setWidth(LIST_W - 50);
        search.render(g, mx, my, pt);
        g.fill(x + LIST_X, y + LIST_Y, x + LIST_X + LIST_W, y + LIST_Y + ROWS * ROW_H, 0xFF020806);
        g.renderOutline(x + LIST_X, y + LIST_Y, LIST_W, ROWS * ROW_H, DIM);
        g.enableScissor(x + LIST_X + 1, y + LIST_Y + 1, x + LIST_X + LIST_W - 1, y + LIST_Y + ROWS * ROW_H - 1);
        for (int r = 0; r < ROWS && r + scroll < view.size(); r++) {
            int i = r + scroll, ry = y + LIST_Y + r * ROW_H;
            boolean hov = in(mx, my, LIST_X, LIST_Y + r * ROW_H, LIST_W - 6, ROW_H), s = i == sel;
            if (s) { g.fill(x + LIST_X + 1, ry, x + LIST_X + LIST_W - 7, ry + ROW_H, 0xFF0B4D3A); g.renderOutline(x + LIST_X + 1, ry, LIST_W - 8, ROW_H, GREEN); }
            else if (hov) g.fill(x + LIST_X + 1, ry, x + LIST_X + LIST_W - 7, ry + ROW_H, 0xFF08281F);
            g.drawString(font, font.plainSubstrByWidth(view.get(i).name(), LIST_W - 22), x + LIST_X + 6, ry + 3, s ? 0xFFFFFFFF : hov ? GREEN : MID, false);
        }
        g.disableScissor();
        if (view.size() > ROWS) {                                         // scroll bar
            int th = ROWS * ROW_H - 2, bh = Math.max(8, th * ROWS / view.size()), by = y + LIST_Y + 1 + (th - bh) * scroll / (view.size() - ROWS);
            g.fill(x + LIST_X + LIST_W - 5, y + LIST_Y + 1, x + LIST_X + LIST_W - 2, y + LIST_Y + 1 + th, 0xFF0A2A22);
            g.fill(x + LIST_X + LIST_W - 5, by, x + LIST_X + LIST_W - 2, by + bh, MID);
        }
        String cnt = view.size() + "/" + all.size();
        g.drawString(font, cnt, x + LIST_X + LIST_W - 4 - font.width(cnt), y + 46, DIM, false);

        // scan button with progress / pulse
        boolean can = sel >= 0 && !IdroidClient.scanning, hov = in(mx, my, 10, 182, LIST_W, 20) && can;
        int bc = can ? (hov ? 0xFF11805F : 0xFF0B5A44) : 0xFF0A2A22;
        g.fill(x + 10, y + 182, x + 10 + LIST_W, y + 202, bc);
        g.renderOutline(x + 10, y + 182, LIST_W, 20, can ? GREEN : DIM);
        if (IdroidClient.scanning) {
            float k = ((now - IdroidClient.scanStart) % 1500) / 1500f;
            g.fill(x + 11, y + 183, x + 11 + (int) ((LIST_W - 2) * k), y + 201, 0xFF16A77A);
            g.drawCenteredString(font, "SCANNING" + ".".repeat(1 + (int) ((now / 300) % 3)), x + 10 + LIST_W / 2, y + 188, 0xFFFFFFFF);
            if (now - IdroidClient.scanStart > 30000) IdroidClient.scanning = false;
        } else {
            g.drawCenteredString(font, "SCAN", x + 10 + LIST_W / 2, y + 188, can ? 0xFFFFFFFF : DIM);
        }
        // status line
        String st = ""; int sc = MID;
        if (IdroidClient.scanning) st = "Searching the world... may take a few seconds";
        else if (IdroidClient.statusCode == Locator.FOUND) { st = "TARGET MARKED: " + IdroidClient.nameOf(tab, IdroidClient.statusId); sc = AMBER; }
        else if (IdroidClient.statusCode == Locator.NOT_FOUND) { st = "Nothing found in range"; sc = 0xFFFF6A5A; }
        else if (IdroidClient.statusCode == Locator.COOLDOWN) { st = "Scanner recharging"; sc = 0xFFFF6A5A; }
        else if (IdroidClient.statusCode == Locator.UNKNOWN) { st = "Not available in this dimension"; sc = 0xFFFF6A5A; }
        else st = sel >= 0 ? "Press SCAN to locate" : "Select a target from the list";
        g.drawString(font, font.plainSubstrByWidth(st, LIST_W + 5), x + 10, y + 208, sc, false);
        g.drawString(font, "Range: " + (tab == 0 ? Locator.STRUCT_RADIUS * 16 : Locator.BIOME_RADIUS) + " blocks", x + 10, y + 219, DIM, false);

        radar(g, x, y, t, now);
        markList(g, x, y, mx, my);

        // scanlines + flicker
        for (int sy = y + 2; sy < y + H - 2; sy += 3) g.fill(x + 2, sy, x + W - 2, sy + 1, 0x16000000);
        int sweepY = y + (int) ((now / 12) % (H + 40)) - 20;
        if (sweepY > y && sweepY < y + H - 6) g.fill(x + 2, sweepY, x + W - 2, sweepY + 5, 0x0C3CFFB4);
    }

    private void tab(GuiGraphics g, int x, int y, int w, String label, boolean on, int mx, int my) {
        boolean hov = mx >= x && mx < x + w && my >= y && my < y + 14;
        g.fill(x, y, x + w, y + 14, on ? 0xFF0B5A44 : hov ? 0xFF08281F : 0xFF03100C);
        g.renderOutline(x, y, w, 14, on ? GREEN : DIM);
        g.drawCenteredString(font, label, x + w / 2, y + 3, on ? 0xFFFFFFFF : MID);
    }

    private void radar(GuiGraphics g, int x, int y, float t, long now) {
        int cx = x + RX, cy = y + RY;
        g.fill(cx - RR - 6, cy - RR - 6, cx + RR + 6, cy + RR + 6, 0xFF020806);
        g.renderOutline(cx - RR - 6, cy - RR - 6, RR * 2 + 12, RR * 2 + 12, DIM);
        for (int r = RR / 3; r <= RR; r += RR / 3) ring(g, cx, cy, r, r == RR ? MID : DIM);
        g.fill(cx - RR, cy, cx + RR + 1, cy + 1, DIM); g.fill(cx, cy - RR, cx + 1, cy + RR + 1, DIM);
        for (int a = 0; a < 360; a += 30) {                               // bearing ticks
            double r = Math.toRadians(a);
            for (int k = 0; k < 4; k++) dot(g, cx + (int) Math.round(Math.sin(r) * (RR + 1 + k)), cy - (int) Math.round(Math.cos(r) * (RR + 1 + k)), MID);
        }
        g.drawCenteredString(font, "N", cx, cy - RR - 15, GREEN);
        // sweep: a bright line followed by a fading wake; faster while scanning
        float speed = IdroidClient.scanning ? 360f : 120f;
        float ang = (now % 100000L) / 1000f * speed;
        g.pose().pushPose();
        g.pose().translate(cx, cy, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees(ang - 90f));
        for (int i = 0; i < 28; i++) {
            g.pose().pushPose();
            g.pose().mulPose(Axis.ZP.rotationDegrees(-i * 1.6f));
            g.fill(0, 0, RR, 1, (Math.max(4, 150 - i * 6) << 24) | 0x3CFFB4);
            g.pose().popPose();
        }
        g.pose().popPose();
        if (IdroidClient.scanning) {                                      // expanding ping rings
            for (int k = 0; k < 2; k++) {
                float f = (((now - IdroidClient.scanStart) / 900f) + k * 0.5f) % 1f;
                ring(g, cx, cy, Math.max(2, (int) (f * RR)), ((int) (200 * (1f - f)) << 24) | 0x3CFFB4);
            }
        }
        // blips: north up, square-root distance so near and far marks both stay readable
        List<Mark> here = marksHere();
        double maxD = 200;
        for (Mark m : here) maxD = Math.max(maxD, IdroidClient.dist(m));
        for (Mark m : here) {
            double d = IdroidClient.dist(m);
            float yaw = IdroidClient.yawTo(m);
            double rr = Math.min(1.0, Math.sqrt(d / maxD)) * (RR - 3);
            double a = Math.toRadians(yaw);
            // north up: yaw 0 (south) is down, yaw 90 (west) is left, yaw 180 (north) is up
            int bx = cx - (int) Math.round(Math.sin(a) * rr), by = cy + (int) Math.round(Math.cos(a) * rr);
            float pulse = 0.5f + 0.5f * Mth.sin(now / 250f);
            g.fill(bx - 2, by - 2, bx + 3, by + 3, AMBER);
            g.renderOutline(bx - 4, by - 4, 9, 9, ((int) (60 + 150 * pulse) << 24) | 0xFFC040);
        }
        g.fill(cx - 1, cy - 1, cx + 2, cy + 2, 0xFFFFFFFF);                // you
        // view direction wedge
        float vy = minecraft.player.getYRot(); double va = Math.toRadians(vy);
        for (int k = 4; k < 16; k++) dot(g, cx - (int) Math.round(Math.sin(va) * k), cy + (int) Math.round(Math.cos(va) * k), 0xFFFFFFFF);
    }

    private void markList(GuiGraphics g, int x, int y, int mx, int my) {
        g.drawString(font, "MARKS", x + 180, y + 162, GREEN, false);
        g.fill(x + 180, y + 172, x + W - 10, y + 173, DIM);
        List<Mark> here = marksHere();
        if (here.isEmpty()) g.drawString(font, "none", x + 184, y + 176, DIM, false);
        for (int i = 0; i < Math.min(4, here.size()); i++) {
            Mark m = here.get(i); int ry = y + 176 + i * 12;
            double d = IdroidClient.dist(m);
            String dist = d >= 1000 ? String.format("%.1fkm", d / 1000) : (int) d + "m";
            g.fill(x + 183, ry + 3, x + 187, ry + 7, AMBER);
            g.drawString(font, font.plainSubstrByWidth(IdroidClient.nameOf(m.kind(), m.id()), 84), x + 191, ry + 1, 0xFFE8FFF6, false);
            g.drawString(font, dist, x + 322 - font.width(dist) - 4, ry + 1, MID, false);
            boolean hov = in(mx, my, 322, 176 + i * 12, 10, 10);
            g.drawString(font, "x", x + 325, ry + 1, hov ? 0xFFFF6A5A : DIM, false);
        }
        if (!here.isEmpty()) {
            boolean hov = in(mx, my, 262, 160, 68, 11);
            g.drawString(font, "CLEAR ALL", x + W - 10 - font.width("CLEAR ALL"), y + 162, hov ? 0xFFFF6A5A : DIM, false);
        }
    }
}
