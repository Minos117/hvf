package zaia.pipboy;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;

/** Small map in the top right corner of the HUD: terrain, your marks, the navigation target and where you are looking. */
public final class MapHud {
    private static MapTex tex;
    private static final int N = 96;

    private MapHud() { }

    public static void draw(GuiGraphics g, Font font, Minecraft mc, int w, int h) {
        if (!PipConfig.MINIMAP.get() || mc.player == null || mc.level == null) return;
        if (tex == null) tex = new MapTex(N, "hud");
        int px = mc.player.getBlockX(), pz = mc.player.getBlockZ();
        tex.update(mc, px, pz, 1, 1500);
        int x = w - N - 10, y = 10;
        g.fill(x - 2, y - 2, x + N + 2, y + N + 2, 0xFF0A2410);
        g.blit(tex.rl, x, y, N, N, 0f, 0f, N, N, N, N);
        g.renderOutline(x - 2, y - 2, N + 4, N + 4, 0xFF1F9A40);
        for (var m : Marks.here()) {
            int mx = x + N / 2 + (m.x - tex.centerX()), my = y + N / 2 + (m.z - tex.centerZ());
            boolean nav = Marks.isActive(m);
            if (mx < x + 2 || mx > x + N - 3 || my < y + 2 || my > y + N - 3) {
                if (!nav) continue;
                mx = Math.max(x + 3, Math.min(x + N - 4, mx)); my = Math.max(y + 3, Math.min(y + N - 4, my));
            }
            g.fill(mx - 2, my - 2, mx + 3, my + 3, nav ? 0xFFFFD84A : 0xFF3CF06A);
            g.renderOutline(mx - 3, my - 3, 7, 7, 0xFF000000);
        }
        // you: a dot with a short line where you look
        int cx = x + N / 2 + (px - tex.centerX()), cy = y + N / 2 + (pz - tex.centerZ());
        double a = Math.toRadians(mc.player.getYRot());
        for (int i = 1; i <= 6; i++) g.fill((int) (cx - Math.sin(a) * i), (int) (cy + Math.cos(a) * i), (int) (cx - Math.sin(a) * i) + 1, (int) (cy + Math.cos(a) * i) + 1, 0xFFFFFFFF);
        g.fill(cx - 1, cy - 1, cx + 2, cy + 2, 0xFFFF5A4A);
        g.drawString(font, "N", x + N / 2 - 2, y + 1, 0xFFFFFFFF, true);
        var nav = Marks.active();
        if (nav != null) {
            int dist = (int) Math.hypot(nav.x + 0.5 - mc.player.getX(), nav.z + 0.5 - mc.player.getZ());
            String t = nav.name + "  " + dist + " m";
            g.drawString(font, t, x + N - font.width(t), y + N + 5, 0xFFFFD84A, true);
        }
    }
}
