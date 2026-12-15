package zaia.vats;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.gui.overlay.ForgeGui;
import net.minecraftforge.client.gui.overlay.VanillaGuiOverlay;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Single health bar + food bar with numbers, AP bar, VATS panel and shot queue. */
@Mod.EventBusSubscriber(modid = "specialvats", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Hud {
    private static boolean survival(Minecraft mc) {
        return mc.player != null && mc.gameMode != null && mc.gameMode.canHurtPlayer();
    }

    /** hide the rows of hearts and drumsticks; they are drawn as bars below */
    @SubscribeEvent
    public static void hideVanilla(RenderGuiOverlayEvent.Pre e) {
        Minecraft mc = Minecraft.getInstance();
        if (!survival(mc)) return;
        var id = e.getOverlay();
        if (id == VanillaGuiOverlay.PLAYER_HEALTH.type()) e.setCanceled(true);
        else if (id == VanillaGuiOverlay.FOOD_LEVEL.type() && !(mc.player.getVehicle() instanceof LivingEntity)) e.setCanceled(true);
    }

    private static void bar(GuiGraphics g, net.minecraft.client.gui.Font font, int x, int y, int w, float frac, int color, String text) {
        g.fill(x - 1, y - 1, x + w + 1, y + 10, 0xFF000000);
        g.fill(x, y, x + w, y + 9, 0xFF3A3A3A);
        g.fill(x, y, x + (int) (w * Math.min(1f, Math.max(0f, frac))), y + 9, color);
        g.drawCenteredString(font, text, x + w / 2, y + 1, 0xFFFFFF);
    }

    public static void render(ForgeGui gui, GuiGraphics g, float pt, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.player.isSpectator()) return;
        var font = mc.font;
        if (survival(mc)) {
            var pl = mc.player;
            float hp = pl.getHealth(), max = Math.max(1f, pl.getMaxHealth()), abs = pl.getAbsorptionAmount();
            int col = pl.hasEffect(MobEffects.WITHER) ? 0xFF4A3B3B : pl.hasEffect(MobEffects.POISON) ? 0xFF8A9A2B : 0xFFD83A3A;
            bar(g, font, w / 2 - 91, h - 54, 81, hp / max, col,
                    (int) Math.ceil(hp) + " / " + (int) max + (abs > 0 ? " +" + (int) Math.ceil(abs) : ""));
            if (!(pl.getVehicle() instanceof LivingEntity)) {
                var fd = pl.getFoodData();
                bar(g, font, w / 2 + 10, h - 54, 81, fd.getFoodLevel() / 20f, pl.hasEffect(MobEffects.HUNGER) ? 0xFF6E8B3D : 0xFFD88A2B, fd.getFoodLevel() + " / 20");
            }
        }
        SpecialData d = ClientHooks.data;
        if (!d.locked) return;
        // AP bar right above the food bar (all bars sit above the XP bar / level number), level just over it
        int bx = w / 2 + 10, by = h - 67;
        float apMax = Math.max(1f, d.maxAp());
        bar(g, font, bx, by, 81, d.ap / apMax, 0xFF3FA3E0, "AP " + (int) d.ap + " / " + (int) apMax);
        g.drawString(font, "Lv " + d.level, bx, by - 10, 0xFFFFFF, true);

        if (!ClientHooks.vats) return;
        // Fallout 4 look: cold blue-green tint with a dark vignette
        g.fill(0, 0, w, h, 0x38306F78);
        for (int i = 0; i < 28; i++) {
            int a = (int) (0xA0 * (1 - i / 28f) * (1 - i / 28f)) << 24;
            g.fill(i * 3, 0, i * 3 + 3, h, a); g.fill(w - i * 3 - 3, 0, w - i * 3, h, a);
            g.fill(0, i * 3, w, i * 3 + 3, a); g.fill(0, h - i * 3 - 3, w, h - i * 3, a);
        }
        if (ClientHooks.firing) { g.fill(0, 0, w, h / 12, 0xCC000000); g.fill(0, h - h / 12, w, h, 0xCC000000); }

        // AP bar bottom left with the cost of the queue shown as a dark section
        int apx = 14, apy = h - 28, apw = 150;
        float apMax2 = Math.max(1f, d.maxAp());
        g.drawString(font, "AP", apx, apy - 11, 0x9FE8F0, true);
        g.fill(apx - 1, apy - 1, apx + apw + 1, apy + 9, 0xFF0A2428);
        g.fill(apx, apy, apx + apw, apy + 8, 0xFF16383E);
        int full = (int) (apw * Math.min(1f, d.ap / apMax2)), spend = (int) (apw * Math.min(1f, ClientHooks.queuedCost() / apMax2));
        g.fill(apx, apy, apx + full, apy + 8, 0xFF7FE6F2);
        if (spend > 0) g.fill(Math.max(apx, apx + full - spend), apy, apx + full, apy + 8, 0xFFE0A030);
        g.drawString(font, (int) d.ap + " / " + (int) apMax2, apx + apw + 6, apy, 0x9FE8F0, true);

        g.fill(w / 2 - 50, 2, w / 2 + 50, 13, 0xAA000000);
        g.drawCenteredString(font, "V.A.T.S.", w / 2, 4, 0x9FE8F0);
        // queue on the left
        int qx = 8, qy = h / 2 - 40;
        g.drawString(font, Component.translatable("specialvats.hud.queue", ClientHooks.queue.size(), ClientHooks.queuedCost(), (int) d.ap), qx, qy - 12, 0xFFD35A, true);
        for (int i = 0; i < ClientHooks.queue.size(); i++) {
            int[] q = ClientHooks.queue.get(i);
            VatsPart part = VatsPart.of(q[1]);
            Entity t = mc.level == null ? null : mc.level.getEntity(q[0]);
            String name = t == null ? "?" : t.getName().getString();
            boolean done = ClientHooks.firing && i < ClientHooks.stepIdx, now = ClientHooks.firing && i == ClientHooks.stepIdx;
            double dist = t == null ? 0 : mc.player.distanceTo(t);
            String line = (i + 1) + ". " + name + " - " + Component.translatable(part.key()).getString() + " " + Math.round(d.vatsHit(part, dist) * 100) + "%";
            g.drawString(font, line, qx, qy + i * 10, done ? 0x666666 : now ? 0x55FF55 : 0xFFFFFF, true);
        }
        if (ClientHooks.firing) { g.drawCenteredString(font, Component.translatable("specialvats.hud.firing"), w / 2, h / 12 + 6, 0x55FF55); return; }

        if (ClientHooks.lockTarget < 0 || mc.level == null) {
            g.drawCenteredString(font, Component.translatable("specialvats.hud.help"), w / 2, h - 100, 0x9AA0A6);
            return;
        }
        if (!(mc.level.getEntity(ClientHooks.lockTarget) instanceof LivingEntity le)) return;
        double dist = mc.player.distanceTo(le);
        // target name and health bar at the top
        g.drawCenteredString(font, le.getDisplayName(), w / 2, 18, 0xFFFFFF);
        int bw = 130, bx2 = w / 2 - bw / 2;
        g.fill(bx2 - 1, 29, bx2 + bw + 1, 40, 0xFF0A2428);
        g.fill(bx2, 30, bx2 + bw, 39, 0xFF3A1E1E);
        g.fill(bx2, 30, bx2 + (int) (bw * Math.min(1f, le.getHealth() / Math.max(1f, le.getMaxHealth()))), 39, 0xFFE0E8E8);
        g.drawCenteredString(font, String.format("%.0f / %.0f   %.0fm", le.getHealth(), le.getMaxHealth(), dist), w / 2, 41, 0x9FE8F0);
        // virtual cursor: move the mouse over a body part to select it, click to queue the shot
        var win = mc.getWindow();
        double mx = mc.mouseHandler.xpos(), my = mc.mouseHandler.ypos();
        if (Double.isNaN(ClientHooks.lastMx) || ClientHooks.curX < 0) { ClientHooks.curX = w / 2.0; ClientHooks.curY = h / 2.0; }
        else {
            double k = (double) w / win.getScreenWidth();
            double dx = (mx - ClientHooks.lastMx) * k, dy = (my - ClientHooks.lastMy) * k;
            ClientHooks.curMoved = Math.abs(dx) + Math.abs(dy) > 0.5;
            ClientHooks.curX = Math.max(0, Math.min(w, ClientHooks.curX + dx));
            ClientHooks.curY = Math.max(0, Math.min(h, ClientHooks.curY + dy));
        }
        ClientHooks.lastMx = mx; ClientHooks.lastMy = my;
        if (ClientHooks.curMoved && !ClientHooks.firing) {
            VatsPart near = null; double bd = 34 * 34;
            for (VatsPart vp : VatsPart.values()) {
                int[] sp = VatsRender.project(vp.point(le, mc.getFrameTime()), w, h);
                if (sp == null) continue;
                double dd = (sp[0] - ClientHooks.curX) * (sp[0] - ClientHooks.curX) + (sp[1] - ClientHooks.curY) * (sp[1] - ClientHooks.curY);
                if (dd < bd) { bd = dd; near = vp; }
            }
            if (near != null && near != ClientHooks.lockPart) { ClientHooks.lockPart = near; ClientHooks.sound(Snd.LOCK.get(), 1.4f); }
        }
        // hit chance floats on every body part
        for (VatsPart vp : VatsPart.values()) {
            int[] sp = VatsRender.project(vp.point(le, mc.getFrameTime()), w, h);
            if (sp == null) continue;
            boolean on = vp == ClientHooks.lockPart;
            String t = Math.round(d.vatsHit(vp, dist) * 100) + "%";
            int tw = font.width(t) + 8, x = sp[0] - tw / 2, y = sp[1] - 6;
            g.fill(x - 1, y - 1, x + tw + 1, y + 12, on ? 0xFFFFFFFF : 0xFF0A2428);
            g.fill(x, y, x + tw, y + 11, on ? 0xFFE8C14A : 0xCC12484F);
            g.drawCenteredString(font, t, sp[0], y + 2, on ? 0x000000 : 0xBFF4FA);
            if (on) g.drawCenteredString(font, Component.translatable(vp.key()), sp[0], y - 11, 0xFFE8C14A);
        }
        int cx = (int) ClientHooks.curX, cy = (int) ClientHooks.curY;
        g.fill(cx - 5, cy, cx + 6, cy + 1, 0xFFFFFFFF); g.fill(cx, cy - 5, cx + 1, cy + 6, 0xFFFFFFFF);
        g.drawCenteredString(font, Component.translatable("specialvats.cost.hud", d.vatsCost(ClientHooks.lockPart), Math.round(d.vatsDmg(ClientHooks.lockPart) * 100)), w / 2, h - 60, 0xFFE8C14A);
        g.drawCenteredString(font, Component.translatable("specialvats.hud.help"), w / 2, h - 48, 0x9AB8BC);
    }
}
