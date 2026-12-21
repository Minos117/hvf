package zaia.pipboy;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

/** Chest / barrel as two columns: what is inside, and what you carry. Enter or a click moves the row to the other side. */
public class PipContainerScreen extends AbstractContainerScreen<ChestMenu> {
    @Override public boolean isPauseScreen() { return PipConfig.PAUSE.get() && ClientEvents.solo(); }

    private final Inventory inv;
    private final int chestSlots;
    private int side, px, py, pw, ph, rows, cw;
    private final int[] sel = new int[2], scroll = new int[2];
    private int cat;                      // item type filter shared by both lists (ALL, WEAPONS, APPAREL, AID, AMMO, MISC)
    private final int[] catX = new int[Cat.values().length + 1];

    public PipContainerScreen(ChestMenu m, Inventory inv, Component title) {
        super(m, inv, title);
        this.inv = inv;
        chestSlots = m.getRowCount() * 9;
    }

    @Override
    protected void init() {
        super.init();
        pw = Math.min(width - 12, 420); ph = Math.min(height - 12, 250);
        px = (width - pw) / 2; py = (height - ph) / 2;
        leftPos = px; topPos = py; imageWidth = pw; imageHeight = ph;      // tell JEI where the panel really is so its lists stay out of it
        cw = (pw - 28) / 2;
        rows = Math.max(3, (ph - 47 - 40) / Ui.ROW);
    }

    private List<Integer> slots(int s) {
        List<Integer> l = new ArrayList<>();
        int from = s == 0 ? 0 : chestSlots, to = s == 0 ? chestSlots : menu.slots.size();
        Cat c = Cat.values()[cat];
        for (int i = from; i < to; i++) { ItemStack st = menu.slots.get(i).getItem(); if (!st.isEmpty() && c.match(st)) l.add(i); }
        // grouped by type (weapons, apparel, aid, ammo, misc), then by name
        l.sort(java.util.Comparator.<Integer>comparingInt(i -> Cat.group(menu.slots.get(i).getItem())).thenComparing(i -> menu.slots.get(i).getItem().getHoverName().getString()));
        return l;
    }

    private static final String[] BT = {"[Slots view]", "[Store hand]", "[Store all]", "[Take all]"};

    private void transfer(int slot) {
        if (slot >= chestSlots && Lock.isMenuSlot(menu.slots.get(slot))) { ClientEvents.lockBlocked(); return; }
        if (slot >= chestSlots && Fav.is(menu.slots.get(slot).getItem())) { ClientEvents.favBlocked(); return; }
        Minecraft.getInstance().gameMode.handleInventoryMouseClick(menu.containerId, slot, 0, ClickType.QUICK_MOVE, inv.player);
    }

    private void setCat(int d) { cat = Math.floorMod(cat + d, Cat.values().length); sel[0] = sel[1] = scroll[0] = scroll[1] = 0; }

    private void takeAll() { for (int i : slots(0)) transfer(i); }

    /** everything that is not a favourite or locked goes into the container */
    private void storeAll() { for (int i : slots(1)) if (!Fav.is(menu.slots.get(i).getItem()) && !Lock.isMenuSlot(menu.slots.get(i))) transfer(i); }

    /** the item in the main hand (selected hotbar slot) goes into the container; in a chest menu the hotbar follows the 27 backpack slots */
    private void storeHand() {
        int slot = chestSlots + 27 + inv.selected;
        if (slot < menu.slots.size() && !menu.slots.get(slot).getItem().isEmpty()) transfer(slot);
    }

    /** width of the HAND strip: it ends before the right-aligned hint */
    private int handW() { return Math.max(40, Math.min(cw, pw - font.width(HINT) - 24)); }

    private static final String HINT = "Space move  R take  T store  L lock  Q/E type";

    /** L: lock / unlock the selected item of the YOU list */
    private void toggleLock() {
        List<Integer> l = slots(1);
        if (side != 1 || l.isEmpty()) return;
        var sl = menu.slots.get(l.get(Math.min(sel[1], l.size() - 1)));
        if (sl.container instanceof Inventory) Lock.toggle(sl.getContainerSlot(), sl.getItem());
    }

    private void move(int d) {
        List<Integer> l = slots(side);
        if (l.isEmpty()) return;
        sel[side] = Math.floorMod(sel[side] + d, l.size());
        if (sel[side] < scroll[side]) scroll[side] = sel[side];
        if (sel[side] >= scroll[side] + rows) scroll[side] = sel[side] - rows + 1;
    }

    private void enter() {
        List<Integer> l = slots(side);
        if (!l.isEmpty()) transfer(l.get(Math.min(sel[side], l.size() - 1)));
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
            case 72 -> storeHand();
            case 76 -> toggleLock();
            default -> { return super.keyPressed(key, scan, mods); }
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double d) { move(d > 0 ? -1 : 1); return true; }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        var mc = Minecraft.getInstance();
        int ty = py + 6;
        if (my >= ty - 2 && my < ty + 10) {
            int x = px + pw - 8;
            for (int i = BT.length - 1; i >= 0; i--) {
                int w = font.width(BT[i]);
                x -= w;
                if (mx >= x && mx < x + w) {
                    if (i == 0) ClientEvents.original(() -> mc.setScreen(new ContainerScreen(menu, inv, getTitle())));
                    else if (i == 1) storeHand(); else if (i == 2) storeAll(); else takeAll();
                    return true;
                }
                x -= 10;
            }
        }
        int hy = py + ph - 30;
        if (mx >= px + 8 && mx < px + 8 + handW() && my >= hy && my < hy + 12) { storeHand(); return true; }
        if (my >= py + 20 && my < py + 32) {
            for (int i = 0; i < Cat.values().length; i++) if (mx >= catX[i] && mx < catX[i + 1]) { cat = i; sel[0] = sel[1] = scroll[0] = scroll[1] = 0; return true; }
        }
        int ly = py + 47;
        for (int s = 0; s < 2; s++) {
            int lx = px + 8 + s * (cw + 12);
            if (mx >= lx && mx < lx + cw && my >= ly && my < ly + rows * Ui.ROW) {
                List<Integer> l = slots(s);
                int idx = scroll[s] + (int) ((my - ly) / Ui.ROW);
                if (idx < l.size()) {
                    if (side == s && sel[s] == idx) transfer(l.get(idx));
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
        renderInner(g, mx, my, pt);
        Ui.end(g, a, px, py, pw, ph);
    }

    private void renderInner(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        Ui.panel(g, px, py, pw, ph);
        int ty = py + 6;
        int x = px + pw - 8;
        for (String b : BT) x -= font.width(b) + 10;
        if (x > px + 8 + font.width("CONTAINER") + 6) g.drawString(font, "CONTAINER", px + 8, ty, Ui.G, false);
        x = px + pw - 8;
        for (int bi = BT.length - 1; bi >= 0; bi--) {
            String s = BT[bi];
            x -= font.width(s);
            boolean hot = mx >= x - 2 && mx < x + font.width(s) + 2 && my >= ty - 2 && my < ty + 10;
            if (hot) g.fill(x - 2, ty - 2, x + font.width(s) + 2, ty + 9, Ui.G);
            g.drawString(font, s, x, ty, hot ? 0xFF050D06 : Ui.G, false);
            x -= 10;
        }
        Ui.line(g, px + 4, py + 18, px + pw - 4);
        int tx = px + 8;
        for (int i = 0; i < Cat.values().length; i++) { catX[i] = tx; tx += Ui.tab(g, font, Cat.values()[i].name(), tx, py + 22, i == cat) + 2; }
        catX[Cat.values().length] = tx;

        ItemStack hover = ItemStack.EMPTY;
        double chestW = 0;
        for (int s = 0; s < 2; s++) {
            int lx = px + 8 + s * (cw + 12), ly = py + 47;
            g.drawString(font, s == 0 ? getTitle().getString().toUpperCase() : "YOU", lx + 3, py + 35, side == s ? Ui.G : Ui.DIM, false);
            g.drawString(font, "WG", lx + cw - 16, py + 35, Ui.DIM, false);
            List<Integer> l = slots(s);
            sel[s] = Math.max(0, Math.min(sel[s], Math.max(0, l.size() - 1)));
            scroll[s] = Math.max(0, Math.min(scroll[s], Math.max(0, l.size() - rows)));
            for (int r = 0; r < rows; r++) {
                int idx = scroll[s] + r;
                if (idx >= l.size()) break;
                ItemStack st = menu.slots.get(l.get(idx)).getItem();
                String name = st.getHoverName().getString() + (st.getCount() > 1 ? " (" + st.getCount() + ")" : "");
                Ui.row(g, font, lx + 11, ly + r * Ui.ROW, cw - 11, name, Ui.num(Weights.of(st)), side == s && idx == sel[s], side != s);
                int mark = side == s && idx == sel[s] ? 0xFF050D06 : 0xFFFFD84A;
                int mx0 = lx + cw - 6 - font.width(Ui.num(Weights.of(st))) - 8;
                if (Fav.is(st)) Ui.star(g, mx0, ly + r * Ui.ROW + 1, mark);
                if (s == 1 && Lock.isMenuSlot(menu.slots.get(l.get(idx)))) Ui.lock(g, mx0 - (Fav.is(st) ? 8 : 0), ly + r * Ui.ROW + 1, side == s && idx == sel[s] ? 0xFF050D06 : 0xFFFF6A4A);
                g.pose().pushPose();
                g.pose().translate(lx + 1, ly + r * Ui.ROW + 0.5f, 0);
                g.pose().scale(0.62f, 0.62f, 0.62f);
                g.renderItem(st, 0, 0);
                g.pose().popPose();
                if (mx >= lx && mx < lx + cw && my >= ly + r * Ui.ROW && my < ly + (r + 1) * Ui.ROW) hover = st;
            }
            if (l.isEmpty()) g.drawString(font, "(empty)", lx + 3, ly, Ui.DIM, false);
            if (s == 0) for (int i : slots(0)) chestW += Weights.of(menu.slots.get(i).getItem());
        }
        int fy = py + ph - 16;
        Ui.line(g, px + 4, fy - 3, px + pw - 4);
        g.drawString(font, "CONTAINER " + Ui.num(chestW), px + 8, fy, Ui.G, false);
        String lvs = "LV " + inv.player.experienceLevel; g.drawString(font, lvs, px + pw - font.width(lvs) - 8, fy, Ui.G, false);
        double cur = Weights.carried(inv), max = Ui.maxWeight();
        String c = Ui.weight(cur, max);
        g.drawString(font, c, px + 8 + cw + 12, fy, cur > max ? Ui.RED : Ui.G, false);
        String hint = HINT;
        g.drawString(font, hint, px + pw - font.width(hint) - 8, fy - 14, Ui.DIM, false);
        ItemStack held = inv.getSelected();
        boolean hh = mx >= px + 8 && mx < px + 8 + handW() && my >= fy - 14 && my < fy - 2;
        String hs = "HAND: " + (held.isEmpty() ? "empty" : held.getHoverName().getString()) + (held.getCount() > 1 ? " (" + held.getCount() + ")" : "") + "  [H] store";
        g.drawString(font, font.plainSubstrByWidth(hs, handW()), px + 8, fy - 14, held.isEmpty() ? Ui.DIM : hh ? 0xFFFFFFFF : Ui.G, false);
        if (!hover.isEmpty()) g.renderTooltip(font, hover, mx, my);
    }
}
