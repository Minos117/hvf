package zaia.bench;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

public class VaultScreen extends AbstractContainerScreen<VaultMenu> {
    public VaultScreen(VaultMenu m, Inventory inv, Component title) {
        super(m, inv, title);
        imageWidth = 176; imageHeight = 222;
        inventoryLabelY = 128;
    }

    private static String fmt(int n) {
        if (n < 1000) return Integer.toString(n);
        if (n < 1_000_000) return n % 1000 < 50 ? (n / 1000) + "K" : String.format("%.1fK", n / 1000.0);
        if (n < 1_000_000_000) return String.format("%.1fM", n / 1_000_000.0);
        return String.format("%.1fB", n / 1_000_000_000.0);
    }

    private static void cell(GuiGraphics g, int x, int y) {
        g.fill(x, y, x + 18, y + 18, 0xFF373737);
        g.fill(x + 1, y + 1, x + 18, y + 18, 0xFFFFFFFF);
        g.fill(x + 1, y + 1, x + 17, y + 17, 0xFF8B8B8B);
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos;
        g.fill(x, y, x + imageWidth, y + imageHeight, 0xFF000000);
        g.fill(x + 1, y + 1, x + imageWidth - 1, y + imageHeight - 1, 0xFFC6C6C6);
        for (int r = 0; r < 6; r++) for (int c = 0; c < 9; c++) cell(g, x + 7 + c * 18, y + 17 + r * 18);
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) cell(g, x + 7 + c * 18, y + 139 + r * 18);
        for (int c = 0; c < 9; c++) cell(g, x + 7 + c * 18, y + 197);
    }

    private int cellAt(double mx, double my) {
        int c = (int) Math.floor((mx - (leftPos + 8)) / 18), r = (int) Math.floor((my - (topPos + 18)) / 18);
        if (mx < leftPos + 8 || my < topPos + 18 || c < 0 || c > 8 || r < 0 || r > 5) return -1;
        return r * 9 + c;
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        super.render(g, mx, my, pt);
        for (int i = 0; i < Vault.SLOTS; i++) {
            ItemStack k = menu.keys[i];
            if (k == null || k.isEmpty() || menu.counts[i] <= 0) continue;
            int x = leftPos + 8 + (i % 9) * 18, y = topPos + 18 + (i / 9) * 18;
            g.renderItem(k, x, y);
            String s = fmt(menu.counts[i]);
            float sc = menu.counts[i] > 1 ? 0.65f : 0f;
            if (sc > 0) {
                g.pose().pushPose();
                g.pose().translate(0, 0, 200);
                g.pose().scale(sc, sc, 1f);
                g.drawString(font, s, (int) ((x + 17) / sc - font.width(s)), (int) ((y + 17) / sc - 8), 0xFFFFFF, true);
                g.pose().popPose();
            }
        }
        int h = cellAt(mx, my);
        if (h >= 0) {
            int x = leftPos + 8 + (h % 9) * 18, y = topPos + 18 + (h / 9) * 18;
            g.fillGradient(x, y, x + 16, y + 16, 0x80FFFFFF, 0x80FFFFFF);
            ItemStack k = menu.keys[h];
            if (k != null && !k.isEmpty() && menu.counts[h] > 0) {
                List<Component> tip = new ArrayList<>(getTooltipFromContainerItem(k));
                tip.add(Component.translatable("gui.zaiabench.vault.count", String.format("%,d", menu.counts[h])).withStyle(net.minecraft.ChatFormatting.GRAY));
                g.renderTooltip(font, tip, java.util.Optional.empty(), mx, my);
            }
        } else renderTooltip(g, mx, my);
    }

    @Override
    public boolean mouseClicked(double mx, double my, int btn) {
        int h = cellAt(mx, my);
        if (h >= 0 && (btn == 0 || btn == 1)) {
            Net.CH.sendToServer(new Net.VClick(h, btn, hasShiftDown()));
            return true;
        }
        return super.mouseClicked(mx, my, btn);
    }
}
