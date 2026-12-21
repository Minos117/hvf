package zaia.pipboy;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;
import zaia.bench.Net;
import zaia.bench.Vault;
import zaia.bench.VaultMenu;

import java.util.ArrayList;
import java.util.List;

/** Vault as two Pip-Boy lists: what is stored (count, or a durability bar for tools/weapons) and what you carry. */
public class PipVaultScreen extends AbstractContainerScreen<VaultMenu> {
    /** never pause: the vault list is synced by server ticks, a paused server would only update after reopening */
    @Override public boolean isPauseScreen() { return false; }

    private final Inventory inv;
    private int side, px, py, pw, ph, rows, cw, cat;
    private final int[] sel = new int[2], scroll = new int[2];
    private final int[] catX = new int[Cat.values().length + 1];
    private boolean stash() { return getTitle().getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t && t.getKey().equals("gui.zaiabench.stash"); }

    private double stashWeight() {
        if (!stash()) return zaia.pipboy.Net.stashWeight;
        double t = 0;
        for (int i = 0; i < Vault.SLOTS; i++) if (menu.counts[i] > 0 && menu.keys[i] != null) t += Weights.unit(menu.keys[i]) * menu.counts[i];
        return t;
    }

    private static final String HINT = "Space move  R take all  T store all  Q/E type";

    public PipVaultScreen(VaultMenu m, Inventory inv, Component title) { super(m, inv, title); this.inv = inv; }

    @Override
    protected void init() {
        super.init();
        pw = Math.min(width - 12, 420); ph = Math.min(height - 12, 250);
        px = (width - pw) / 2; py = (height - ph) / 2;
        leftPos = px; topPos = py; imageWidth = pw; imageHeight = ph;
        cw = (pw - 28) / 2;
        rows = Math.max(3, (ph - 47 - 30) / Ui.ROW);
    }

    private ItemStack stackOf(int s, int i) { return s == 0 ? menu.keys[i] : menu.slots.get(i).getItem(); }

    /** s=0: vault cell indices, s=1: player menu slot indices */
    private List<Integer> list(int s) {
        List<Integer> l = new ArrayList<>();
        Cat c = Cat.values()[cat];
        int n = s == 0 ? Vault.SLOTS : 36;
        for (int i = 0; i < n; i++) {
            ItemStack st = stackOf(s, i);
            if (st == null || st.isEmpty() || (s == 0 && menu.counts[i] <= 0) || !c.match(st)) continue;
            l.add(i);
        }
        l.sort(java.util.Comparator.<Integer>comparingInt(i -> Cat.group(stackOf(s, i))).thenComparing(i -> stackOf(s, i).getHoverName().getString()));
        return l;
    }

    private static String fmt(int n) {
        if (n < 1000) return Integer.toString(n);
        if (n < 1_000_000) return n % 1000 < 50 ? (n / 1000) + "K" : n >= 999_950 ? "1.0M" : String.format(java.util.Locale.ROOT, "%.1fK", n / 1000.0);
        return String.format(java.util.Locale.ROOT, "%.1fM", n / 1_000_000.0);
    }

    private void transfer(int s, int i) {
        if (s == 0) { Net.CH.sendToServer(new Net.VClick(i, 0, true)); return; }
        if (Lock.isMenuSlot(menu.slots.get(i))) { ClientEvents.lockBlocked(); return; }
        if (Fav.is(menu.slots.get(i).getItem())) { ClientEvents.favBlocked(); return; }
        Minecraft.getInstance().gameMode.handleInventoryMouseClick(menu.containerId, i, 0, ClickType.QUICK_MOVE, inv.player);
    }

    private void enter() { List<Integer> l = list(side); if (!l.isEmpty()) transfer(side, l.get(Math.min(sel[side], l.size() - 1))); }
    private void takeAll() {
        for (int i : list(0)) {
            int n = Math.min(64, (menu.counts[i] + Math.max(1, menu.keys[i].getMaxStackSize()) - 1) / Math.max(1, menu.keys[i].getMaxStackSize()));
            for (int k = 0; k < n; k++) transfer(0, i);
        }
    }
    private void storeAll() { for (int i : list(1)) transfer(1, i); }
    private void setCat(int d) { cat = Math.floorMod(cat + d, Cat.values().length); sel[0] = sel[1] = scroll[0] = scroll[1] = 0; }

    private void move(int d) {
        List<Integer> l = list(side);
        if (l.isEmpty()) return;
        sel[side] = Math.floorMod(sel[side] + d, l.size());
        if (sel[side] < scroll[side]) scroll[side] = sel[side];
        if (sel[side] >= scroll[side] + rows) scroll[side] = sel[side] - rows + 1;
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        ClientEvents.swallow();
        switch (key) {
            case 265, 87 -> move(-1);
            case 264, 83 -> move(1);
            case 263, 65 -> side = 0;
            case 262, 68 -> side = 1;
            case 257, 335, 32 -> enter();
            case 258 -> onClose();
            case 81 -> setCat(-1);
            case 69 -> setCat(1);
            case 82 -> takeAll();
            case 84 -> storeAll();
            default -> { return super.keyPressed(key, scan, mods); }
        }
        return true;
    }

    @Override public boolean mouseScrolled(double x, double y, double d) { move(d > 0 ? -1 : 1); return true; }

    private static final String BTN = "[Slots view]";

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        int bx = px + pw - 8 - font.width(BTN);
        if (my >= py + 4 && my < py + 16 && mx >= bx && mx < bx + font.width(BTN)) {
            ClientEvents.original(() -> Minecraft.getInstance().setScreen(new zaia.bench.VaultScreen(menu, inv, getTitle())));
            return true;
        }
        if (my >= py + 20 && my < py + 32) {
            for (int i = 0; i < Cat.values().length; i++) if (mx >= catX[i] && mx < catX[i + 1]) { cat = i; sel[0] = sel[1] = scroll[0] = scroll[1] = 0; return true; }
        }
        int ly = py + 47;
        for (int s = 0; s < 2; s++) {
            int lx = px + 8 + s * (cw + 12);
            if (mx >= lx && mx < lx + cw && my >= ly && my < ly + rows * Ui.ROW) {
                List<Integer> l = list(s);
                int idx = scroll[s] + (int) ((my - ly) / Ui.ROW);
                if (idx < l.size()) {
                    if (side == s && sel[s] == idx) transfer(s, l.get(idx));
                    side = s; sel[s] = idx;
                }
                return true;
            }
        }
        return false;
    }

    @Override protected void renderBg(GuiGraphics g, float pt, int mx, int my) { }
    @Override protected void renderLabels(GuiGraphics g, int mx, int my) { }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        boolean a = Ui.begin(g, px, py, pw, ph);
        inner(g, mx, my);
        Ui.end(g, a, px, py, pw, ph);
    }

    /** durability bar, 22px wide, green to red */
    private static void bar(GuiGraphics g, int x, int y, ItemStack st, boolean on) {
        float f = 1f - (float) st.getDamageValue() / st.getMaxDamage();
        int col = f > 0.5f ? 0xFF3CF06A : f > 0.2f ? 0xFFFFD84A : 0xFFFF5A4A;
        g.fill(x, y + 2, x + 22, y + 7, on ? 0xFF050D06 : 0xFF0B2A12);
        g.fill(x + 1, y + 3, x + 1 + Math.max(1, Math.round(20 * f)), y + 6, col);
    }

    private void inner(GuiGraphics g, int mx, int my) {
        renderBackground(g);
        Ui.panel(g, px, py, pw, ph);
        int ty = py + 6;
        g.drawString(font, stash() ? "PIP-BOY STASH" : "VAULT", px + 8, ty, Ui.G, false);
        int bx = px + pw - 8 - font.width(BTN);
        boolean hot = mx >= bx - 2 && mx < bx + font.width(BTN) + 2 && my >= ty - 2 && my < ty + 10;
        if (hot) g.fill(bx - 2, ty - 2, bx + font.width(BTN) + 2, ty + 9, Ui.G);
        g.drawString(font, BTN, bx, ty, hot ? 0xFF050D06 : Ui.G, false);
        Ui.line(g, px + 4, py + 18, px + pw - 4);
        int tx = px + 8;
        for (int i = 0; i < Cat.values().length; i++) { catX[i] = tx; tx += Ui.tab(g, font, Cat.values()[i].name(), tx, py + 22, i == cat) + 2; }
        catX[Cat.values().length] = tx;

        ItemStack hover = ItemStack.EMPTY; int hoverCnt = 0;
        long total = 0; int used = 0;
        for (int i = 0; i < Vault.SLOTS; i++) if (menu.counts[i] > 0) { used++; total += menu.counts[i]; }
        for (int s = 0; s < 2; s++) {
            int lx = px + 8 + s * (cw + 12), ly = py + 47;
            g.drawString(font, s == 0 ? "STORED" : "YOU", lx + 3, py + 35, side == s ? Ui.G : Ui.DIM, false);
            g.drawString(font, s == 0 ? "QTY / DUR" : "QTY", lx + cw - font.width(s == 0 ? "QTY / DUR" : "QTY") - 3, py + 35, Ui.DIM, false);
            List<Integer> l = list(s);
            sel[s] = Math.max(0, Math.min(sel[s], Math.max(0, l.size() - 1)));
            scroll[s] = Math.max(0, Math.min(scroll[s], Math.max(0, l.size() - rows)));
            for (int r = 0; r < rows; r++) {
                int idx = scroll[s] + r;
                if (idx >= l.size()) break;
                int ci = l.get(idx);
                ItemStack st = stackOf(s, ci);
                int cnt = s == 0 ? menu.counts[ci] : st.getCount();
                boolean on = side == s && idx == sel[s], dur = st.isDamageableItem();
                String q = dur ? (cnt > 1 ? "x" + fmt(cnt) : "") : fmt(cnt);
                int y = ly + r * Ui.ROW;
                int rw = dur ? 22 + (q.isEmpty() ? 0 : font.width(q) + 4) : 0;
                Ui.row(g, font, lx + 11, y, cw - 11, dur ? font.plainSubstrByWidth(st.getHoverName().getString(), cw - 11 - rw - 14) : st.getHoverName().getString(), dur ? null : q, on, side != s);
                if (dur) {
                    bar(g, lx + cw - 25, y - 1, st, on);
                    if (!q.isEmpty()) g.drawString(font, q, lx + cw - 25 - font.width(q) - 3, y, on ? 0xFF050D06 : side == s ? Ui.G : Ui.DIM, false);
                }
                if (s == 1) {
                    int mk = on ? 0xFF050D06 : 0xFFFFD84A;
                    if (Fav.is(st)) Ui.star(g, lx + cw - 12, y + 1, mk);
                    if (Lock.isMenuSlot(menu.slots.get(ci))) Ui.lock(g, lx + cw - 20, y + 1, on ? 0xFF050D06 : 0xFFFF6A4A);
                }
                g.pose().pushPose();
                g.pose().translate(lx + 1, y + 0.5f, 0);
                g.pose().scale(0.62f, 0.62f, 0.62f);
                g.renderItem(st, 0, 0);
                g.pose().popPose();
                if (mx >= lx && mx < lx + cw && my >= y && my < y + Ui.ROW) { hover = st; hoverCnt = s == 0 ? cnt : 0; }
            }
            if (l.isEmpty()) g.drawString(font, "(empty)", lx + 3, ly, Ui.DIM, false);
        }
        int fy = py + ph - 16;
        Ui.line(g, px + 4, fy - 3, px + pw - 4);
        g.drawString(font, (stash() ? "STASH " : "VAULT ") + used + " / " + Vault.SLOTS + " TYPES   ITEMS " + String.format("%,d", total), px + 8, fy, used >= Vault.SLOTS ? Ui.RED : Ui.G, false);
        double cur = Weights.total(inv) + stashWeight(), max = Ui.maxWeight();
        String c = Ui.weight(cur, max);
        g.drawString(font, c, px + 8 + cw + 12, fy, cur > max ? Ui.RED : Ui.G, false);
        g.drawString(font, HINT, px + pw - font.width(HINT) - 8, fy - 14, Ui.DIM, false);
        if (!hover.isEmpty()) {
            List<Component> tip = new ArrayList<>(getTooltipFromContainerItem(hover));
            if (hoverCnt > 0) tip.add(Component.translatable("gui.zaiabench.vault.count", String.format("%,d", hoverCnt)).withStyle(net.minecraft.ChatFormatting.GRAY));
            g.renderTooltip(font, tip, java.util.Optional.empty(), mx, my);
        }
    }
}
