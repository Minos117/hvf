package zaia.pipboy;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Quick menu (F): plus-shaped, 3 favourites on each arm. Number keys 1-9, 0, -, = use slot 1-12 at once; W/A/S/D or arrows move, Space/Enter/click use it. */
public class FavScreen extends Screen {
    private final ItemStack assign;       // set when opened from the inventory to choose where an item goes
    private final Screen back;
    private int sel = 0;

    public FavScreen(ItemStack assign, Screen back) {
        super(Component.literal("Favorites"));
        this.assign = assign == null ? ItemStack.EMPTY : assign.copy();
        this.back = back;
        Fav.load();
    }

    @Override public boolean isPauseScreen() { return false; }

    private static final int B = 28, GAP = 4;

    /** plus-shaped layout: 4 arms (top, right, bottom, left) of 3 boxes each, box 0 of an arm next to the centre. Returns the top-left corner of box i. */
    private int[] pos(int i) {
        int g = i / 3, k = i % 3, cx = width / 2, cy = height / 2, d = B / 2 + 4 + k * (B + GAP);
        return switch (g) {
            case 0 -> new int[]{cx - B / 2, cy - d - B};
            case 1 -> new int[]{cx + d, cy - B / 2};
            case 2 -> new int[]{cx - B / 2, cy + d};
            default -> new int[]{cx - d - B, cy - B / 2};
        };
    }

    /** hotkey label of slot i: 1-9, 0, -, = */
    private static String label(int i) { return i < 9 ? String.valueOf(i + 1) : i == 9 ? "0" : i == 10 ? "-" : "="; }

    private static int slotOfKey(int key) {
        if (key >= 49 && key <= 57) return key - 49;
        return switch (key) { case 48 -> 9; case 45 -> 10; case 61 -> 11; default -> -1; };
    }

    private void side(int g) {
        if (sel / 3 == g) sel = g * 3 + (sel % 3 + 1) % 3; else sel = g * 3;
    }

    private void pick() {
        if (!assign.isEmpty()) { Fav.set(sel, assign); minecraft.setScreen(back); return; }
        if (Fav.SLOT[sel].isEmpty()) return;
        if (Fav.use(sel)) onClose();
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        ClientEvents.swallow();
        switch (key) {
            case 265, 87 -> side(0);
            case 262, 68 -> side(1);
            case 264, 83 -> side(2);
            case 263, 65 -> side(3);
            case 257, 335, 32 -> pick();
            case 88, 261 -> { if (assign.isEmpty()) Fav.clear(sel); }
            case 90 -> { if (assign.isEmpty()) { ClientEvents.swapOff(minecraft); onClose(); } }
            case 70, 258 -> onClose();
            default -> {
                int n = slotOfKey(key);
                if (n < 0) return super.keyPressed(key, scan, mods);
                sel = n; pick();
            }
        }
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        if (assign.isEmpty() && inHand(mx, my)) { ClientEvents.swapOff(minecraft); onClose(); return true; }
        for (int i = 0; i < 12; i++) {
            int[] p = pos(i);
            if (mx >= p[0] && mx < p[0] + B && my >= p[1] && my < p[1] + B) { sel = i; pick(); return true; }
        }
        return super.mouseClicked(mx, my, b);
    }

    private boolean inHand(double mx, double my) { return mx >= width / 2 - B / 2 && mx < width / 2 + B / 2 && my >= height / 2 - B / 2 && my < height / 2 + B / 2; }

    @Override
    public void mouseMoved(double mx, double my) {
        for (int i = 0; i < 12; i++) {
            int[] p = pos(i);
            if (mx >= p[0] && mx < p[0] + B && my >= p[1] && my < p[1] + B) sel = i;
        }
    }

    @Override
    public void onClose() { minecraft.setScreen(assign.isEmpty() ? null : back); }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, 0x88000000);
        var inv = minecraft.player.getInventory();
        for (int i = 0; i < 12; i++) {
            int[] p = pos(i);
            boolean on = i == sel;
            ItemStack s = Fav.SLOT[i];
            boolean have = !s.isEmpty() && Fav.find(inv, s) >= 0;
            g.fill(p[0], p[1], p[0] + B, p[1] + B, on ? 0xFF3CF06A : 0xE0050D06);
            g.renderOutline(p[0], p[1], B, B, on ? 0xFFFFFFFF : 0xFF1D5A2A);
            if (!s.isEmpty()) {
                g.pose().pushPose();
                g.pose().translate(p[0] + (B - 16) / 2f, p[1] + (B - 16) / 2f, 0);
                g.renderItem(s, 0, 0);
                g.pose().popPose();
                if (!have) g.fill(p[0] + 1, p[1] + 1, p[0] + B - 1, p[1] + B - 1, 0xAA000000);
                else if (s.isStackable()) g.drawString(font, String.valueOf(Fav.count(inv, s)), p[0] + B - 2 - font.width(String.valueOf(Fav.count(inv, s))), p[1] + B - 9, on ? 0xFF050D06 : 0xFF3CF06A, false);
            }
        }
        for (int i = 0; i < 12; i++) {
            int[] p = pos(i);
            String lb = label(i);
            g.drawString(font, lb, p[0] + B - 3 - font.width(lb), p[1] + 3, i == sel ? 0xFF050D06 : 0xFF3CF06A, false);
        }
        {   // centre box = left hand (empty slot); click or Z swaps it with the main hand
            int x = width / 2 - B / 2, y = height / 2 - B / 2;
            boolean hv = assign.isEmpty() && inHand(mx, my);
            ItemStack oh = inv.offhand.get(0);
            g.fill(x, y, x + B, y + B, hv ? 0xFF3CF06A : 0xE0050D06);
            g.renderOutline(x, y, B, B, hv ? 0xFFFFFFFF : 0xFFFFD84A);
            if (!oh.isEmpty()) g.renderItem(oh, x + (B - 16) / 2, y + (B - 16) / 2);
            g.drawString(font, "Z", x + B - 3 - font.width("Z"), y + 3, hv ? 0xFF050D06 : 0xFFFFD84A, false);
            if (hv) g.drawCenteredString(font, "Left hand: " + (oh.isEmpty() ? "empty" : oh.getHoverName().getString()) + " - swap with main hand", width / 2, height / 2 - B / 2 - 2 * (B + GAP) - B - 14, 0xFFFFD84A);
        }
        int hov = -1;
        for (int i = 0; i < 12; i++) { int[] p = pos(i); if (mx >= p[0] && mx < p[0] + B && my >= p[1] && my < p[1] + B) hov = i; }
        if (hov >= 0 && !Fav.SLOT[hov].isEmpty()) {
            boolean have = Fav.find(inv, Fav.SLOT[hov]) >= 0;
            var tip = new java.util.ArrayList<>(Screen.getTooltipFromItem(minecraft, Fav.actual(inv, Fav.SLOT[hov])));
            if (!have) tip.add(Component.literal("Not in inventory").withStyle(net.minecraft.ChatFormatting.RED));
            g.renderComponentTooltip(font, tip, mx, my);
        } else if (assign.isEmpty() && inHand(mx, my) && !inv.offhand.get(0).isEmpty()) g.renderTooltip(font, inv.offhand.get(0), mx, my);
        ItemStack s = Fav.SLOT[sel];
        String head = !assign.isEmpty() ? "Put " + assign.getHoverName().getString() + " here" : s.isEmpty() ? "Empty" : s.getHoverName().getString() + (Fav.find(inv, s) < 0 ? " (not in inventory)" : "");
        g.drawCenteredString(font, head, width / 2, height / 2 + B / 2 + 4 + 2 * (B + GAP) + B + 8, 0xFF3CF06A);
        String hint = !assign.isEmpty() ? "1-9 0 - =  put in slot   click put here   Esc cancel" : "1-9 0 - =  use slot   W/A/S/D move   Space/click use   X clear   Z swap hands   F/Esc close";
        g.drawCenteredString(font, hint, width / 2, height - 24, 0xFF1F9A40);
    }
}
