package zaia.pipboy;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

/** Quick menu (F): 3 favourites on each side of the centre. W/A/S/D or arrows pick a side (press again to go to the next of its 3), 1-3 pick within the side, Space/Enter/click use it. */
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

    /** top-left corner of box i */
    private int[] pos(int i) {
        int g = i / 3, k = i % 3, cx = width / 2, cy = height / 2, step = B + GAP, off = B + B / 2 + 8;
        return switch (g) {
            case 0 -> new int[]{cx + (k - 1) * step - B / 2, cy - off - B};
            case 1 -> new int[]{cx + off, cy + (k - 1) * step - B / 2};
            case 2 -> new int[]{cx + (k - 1) * step - B / 2, cy + off};
            default -> new int[]{cx - off - B, cy + (k - 1) * step - B / 2};
        };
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
            case 49, 50, 51 -> sel = sel / 3 * 3 + (key - 49);
            case 257, 335, 32 -> pick();
            case 88, 261 -> { if (assign.isEmpty()) Fav.clear(sel); }
            case 70, 258 -> onClose();
            default -> { return super.keyPressed(key, scan, mods); }
        }
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        for (int i = 0; i < 12; i++) {
            int[] p = pos(i);
            if (mx >= p[0] && mx < p[0] + B && my >= p[1] && my < p[1] + B) { sel = i; pick(); return true; }
        }
        return super.mouseClicked(mx, my, b);
    }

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
            } else g.drawCenteredString(font, String.valueOf(i % 3 + 1), p[0] + B / 2, p[1] + B / 2 - 4, on ? 0xFF050D06 : 0xFF1F9A40);
        }
        ItemStack s = Fav.SLOT[sel];
        String head = !assign.isEmpty() ? "Put " + assign.getHoverName().getString() + " here" : s.isEmpty() ? "Empty" : s.getHoverName().getString() + (Fav.find(inv, s) < 0 ? " (not in inventory)" : "");
        g.drawCenteredString(font, head, width / 2, height / 2 - 4, 0xFF3CF06A);
        String hint = !assign.isEmpty() ? "W/A/S/D side   1-3 slot   Space/click put here   Esc cancel" : "W/A/S/D side   1-3 slot   Space/click use   X clear   F/Esc close";
        g.drawCenteredString(font, hint, width / 2, height - 24, 0xFF1F9A40);
    }
}
