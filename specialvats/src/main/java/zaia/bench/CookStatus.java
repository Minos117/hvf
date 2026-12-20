package zaia.bench;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

/** "Now cooking" strip: what is on the grill (raw -> result) with a progress bar. Drawn on the cooking station's two screens. 26 pixels high. */
final class CookStatus {
    private CookStatus() { }

    static void draw(GuiGraphics g, Font f, BlockPos pos, int x, int y, int w, float pt, int ink, int barBg, int barFg) {
        var mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.level.getBlockEntity(pos) instanceof CookBE be)) return;
        boolean on = !be.cur.isEmpty() && be.total > 0;
        if (!on) {
            boolean noFuel = be.pool < BenchConfig.COOK_COST.get() && be.fuel.getItem(0).isEmpty();
            g.drawString(f, Component.translatable(noFuel ? "gui.zaiabench.cook.nofuel" : "gui.zaiabench.cook.idle"), x, y + 9, noFuel ? 0xFFFF6A4A : ink, false);
            return;
        }
        float p = Math.max(0f, Math.min(1f, (mc.level.getGameTime() - be.clientStart + pt) / be.total));
        String pc = Math.round(p * 100) + "%";
        g.drawString(f, Component.translatable("gui.zaiabench.cook.now"), x, y, ink, false);
        g.drawString(f, pc, x + w - f.width(pc), y, ink, false);
        g.renderItem(be.cur, x, y + 9);
        g.drawString(f, ">", x + 18, y + 14, ink, false);
        g.renderItem(be.out, x + 26, y + 9);
        int tx = x + 48;
        g.drawString(f, f.plainSubstrByWidth(be.cur.getHoverName().getString() + " > " + be.out.getHoverName().getString(), w - 48), tx, y + 9, ink, false);
        g.fill(tx, y + 20, x + w, y + 24, barBg);
        g.fill(tx + 1, y + 21, tx + 1 + Math.round((x + w - tx - 2) * p), y + 23, barFg);
    }
}
