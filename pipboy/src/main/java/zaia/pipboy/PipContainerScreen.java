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
        rows = Math.max(3, (ph - 40 - 40) / Ui.ROW);
    }

    private List<Integer> slots(int s) {
        List<Integer> l = new ArrayList<>();
        int from = s == 0 ? 0 : chestSlots, to = s == 0 ? chestSlots : menu.slots.size();
        for (int i = from; i < to; i++) if (!menu.slots.get(i).getItem().isEmpty()) l.add(i);
        return l;
    }

    private void transfer(int slot) {
        Minecraft.getInstance().gameMode.handleInventoryMouseClick(menu.containerId, slot, 0, ClickType.QUICK_MOVE, inv.player);
    }

    private void takeAll() { for (int i : slots(0)) transfer(i); }

    private void storeAll() { for (int i : slots(1)) if (i < chestSlots + 27) transfer(i); }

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
        switch (key) {
            case 265, 87 -> move(-1);
            case 264, 83 -> move(1);
            case 263, 65 -> side = 0;
            case 262, 68 -> side = 1;
            case 257, 335, 32 -> enter();
            case 82 -> takeAll();
            case 84 -> storeAll();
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
            String[] bt = {"[Slots view]", "[Store all]", "[Take all]"};
            for (int i = 0; i < bt.length; i++) {
                int w = font.width(bt[i]);
                x -= w;
                if (mx >= x && mx < x + w) {
                    if (i == 0) ClientEvents.original(() -> mc.setScreen(new ContainerScreen(menu, inv, getTitle())));
                    else if (i == 1) storeAll(); else takeAll();
                    return true;
                }
                x -= 10;
            }
        }
        int ly = py + 40;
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
        renderBackground(g);
        Ui.panel(g, px, py, pw, ph);
        int ty = py + 6;
        g.drawString(font, "CONTAINER", px + 8, ty, Ui.G, false);
        int x = px + pw - 8;
        String[] bt = {"[Slots view]", "[Store all]", "[Take all]"};
        for (String s : bt) { x -= font.width(s); g.drawString(font, s, x, ty, Ui.DIM, false); x -= 10; }
        Ui.line(g, px + 4, py + 18, px + pw - 4);

        ItemStack hover = ItemStack.EMPTY;
        double chestW = 0;
        for (int s = 0; s < 2; s++) {
            int lx = px + 8 + s * (cw + 12), ly = py + 40;
            g.drawString(font, s == 0 ? getTitle().getString().toUpperCase() : "YOU", lx + 3, py + 24, side == s ? Ui.G : Ui.DIM, false);
            g.drawString(font, "WG", lx + cw - 16, py + 24, Ui.DIM, false);
            List<Integer> l = slots(s);
            sel[s] = Math.max(0, Math.min(sel[s], Math.max(0, l.size() - 1)));
            scroll[s] = Math.max(0, Math.min(scroll[s], Math.max(0, l.size() - rows)));
            for (int r = 0; r < rows; r++) {
                int idx = scroll[s] + r;
                if (idx >= l.size()) break;
                ItemStack st = menu.slots.get(l.get(idx)).getItem();
                String name = st.getHoverName().getString() + (st.getCount() > 1 ? " (" + st.getCount() + ")" : "");
                Ui.row(g, font, lx, ly + r * Ui.ROW, cw, name, Ui.num(Weights.of(st)), side == s && idx == sel[s], side != s);
                if (mx >= lx && mx < lx + cw && my >= ly + r * Ui.ROW && my < ly + (r + 1) * Ui.ROW) hover = st;
            }
            if (l.isEmpty()) g.drawString(font, "(empty)", lx + 3, ly, Ui.DIM, false);
            if (s == 0) for (int i : slots(0)) chestW += Weights.of(menu.slots.get(i).getItem());
        }
        int fy = py + ph - 16;
        Ui.line(g, px + 4, fy - 3, px + pw - 4);
        g.drawString(font, "CONTAINER " + Ui.num(chestW), px + 8, fy, Ui.G, false);
        double cur = Weights.total(inv), max = Ui.maxWeight();
        String c = Ui.weight(cur, max);
        g.drawString(font, c, px + 8 + cw + 12, fy, cur > max ? Ui.RED : Ui.G, false);
        String hint = "Enter move  R take  T store";
        g.drawString(font, hint, px + pw - font.width(hint) - 8, fy, Ui.DIM, false);
        if (!hover.isEmpty()) g.renderTooltip(font, hover, mx, my);
    }
}
