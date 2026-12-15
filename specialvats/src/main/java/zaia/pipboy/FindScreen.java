package zaia.pipboy;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;

/** Finder page: search every structure / biome of the world; Enter asks the server for the nearest one and puts a navigation mark on the map. */
public class FindScreen extends Screen {
    private int px, py, pw, ph, tab, scroll, sel;
    private EditBox box;
    private final List<FindClient.Entry> all = new ArrayList<>(), view = new ArrayList<>();

    public FindScreen() { super(Component.literal("Find")); }

    @Override public boolean isPauseScreen() { return PipConfig.PAUSE.get() && ClientEvents.solo(); }

    @Override
    protected void init() {
        pw = Math.min(width - 12, 300); ph = Math.min(height - 12, 240);
        px = (width - pw) / 2; py = (height - ph) / 2;
        box = new EditBox(font, px + 12, py + 38, pw - 24, 10, Component.empty());
        box.setBordered(false);
        box.setTextColor(Ui.G);
        box.setMaxLength(40);
        box.setHint(Component.literal("SEARCH..."));
        box.setResponder(s -> refilter());
        addWidget(box);
        setInitialFocus(box);
        load(tab);
    }

    private void load(int t) {
        tab = t; scroll = 0; sel = 0;
        all.clear(); all.addAll(FindClient.catalog(t));
        if (box != null) box.setValue("");
        refilter();
    }

    private void refilter() {
        String q = box.getValue().trim().toLowerCase();
        view.clear();
        for (var e : all) if (q.isEmpty() || e.name().toLowerCase().contains(q) || e.id().toLowerCase().contains(q)) view.add(e);
        sel = 0; scroll = 0;
    }

    private int rows() { return Math.max(3, (ph - 84) / Ui.ROW); }

    private void go() {
        if (view.isEmpty() || FindClient.busy) return;
        var e = view.get(Mth.clamp(sel, 0, view.size() - 1));
        FindClient.busy = true;
        FindClient.statusText = "SEARCHING...";
        Net.CH.sendToServer(new Net.Find(tab, e.id()));
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        ClientEvents.swallow();
        if (key == 258 || key == 256) { minecraft.setScreen(new PipMapScreen()); return true; }   // Tab / Esc back to the map
        switch (key) {
            case 265 -> sel = Math.max(0, sel - 1);
            case 264 -> sel = Math.min(view.size() - 1, sel + 1);
            case 263 -> load(0);
            case 262 -> load(1);
            case 257, 335 -> go();
            default -> { return box.keyPressed(key, scan, mods) || super.keyPressed(key, scan, mods); }
        }
        sel = Math.max(0, sel);
        if (sel < scroll) scroll = sel;
        if (sel >= scroll + rows()) scroll = sel - rows() + 1;
        return true;
    }

    @Override public boolean charTyped(char c, int m) { return box.charTyped(c, m) || super.charTyped(c, m); }

    @Override
    public boolean mouseScrolled(double x, double y, double d) {
        scroll = Mth.clamp(scroll - (int) Math.signum(d), 0, Math.max(0, view.size() - rows()));
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        int ty = py + 22;
        if (my >= ty && my < ty + 12) {
            if (mx >= px + 8 && mx < px + 8 + pw / 2 - 8) { load(0); return true; }
            if (mx >= px + pw / 2 && mx < px + pw - 8) { load(1); return true; }
        }
        int y0 = py + 54;
        if (mx >= px + 8 && mx < px + pw - 8 && my >= y0 && my < y0 + rows() * Ui.ROW) {
            int i = scroll + (int) ((my - y0) / Ui.ROW);
            if (i < view.size()) { if (i == sel) go(); else sel = i; }
            return true;
        }
        return super.mouseClicked(mx, my, b);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        boolean a = Ui.begin(g, px, py, pw, ph);
        renderBackground(g);
        Ui.panel(g, px, py, pw, ph);
        g.drawString(font, "FIND PLACE", px + 8, py + 6, Ui.G, false);
        String st = FindClient.statusText;
        g.drawString(font, st, px + pw - 8 - font.width(st), py + 6, Ui.DIM, false);
        Ui.line(g, px + 4, py + 18, px + pw - 4);
        g.drawString(font, (tab == 0 ? "> " : "") + "STRUCTURES", px + 10, py + 24, tab == 0 ? Ui.G : Ui.DIM, false);
        g.drawString(font, (tab == 1 ? "> " : "") + "BIOMES", px + pw / 2 + 2, py + 24, tab == 1 ? Ui.G : Ui.DIM, false);
        g.fill(px + 8, py + 35, px + pw - 8, py + 49, 0x66000000);
        box.render(g, mx, my, pt);
        int y0 = py + 54;
        for (int r = 0; r < rows() && scroll + r < view.size(); r++) {
            var e = view.get(scroll + r);
            Ui.row(g, font, px + 8, y0 + r * Ui.ROW, pw - 16, e.name(), "", scroll + r == sel, false);
        }
        if (view.isEmpty()) g.drawString(font, all.isEmpty() && tab == 0 ? "(loading list...)" : "(none)", px + 12, y0 + 2, Ui.DIM, false);
        Ui.line(g, px + 4, py + ph - 19, px + pw - 4);
        g.drawString(font, "Up/Down pick  Enter search  Left/Right tab  Tab back", px + 8, py + ph - 14, Ui.DIM, false);
        Ui.end(g, a, px, py, pw, ph);
    }
}
