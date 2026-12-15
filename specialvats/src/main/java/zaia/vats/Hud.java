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
        if (id == VanillaGuiOverlay.PLAYER_HEALTH.type() || id == VanillaGuiOverlay.EXPERIENCE_BAR.type() || id == VanillaGuiOverlay.ARMOR_LEVEL.type()) e.setCanceled(true);
        else if (id == VanillaGuiOverlay.FOOD_LEVEL.type() && !(mc.player.getVehicle() instanceof LivingEntity)) e.setCanceled(true);
    }

    private static void bar(GuiGraphics g, net.minecraft.client.gui.Font font, int x, int y, int w, float frac, int color, String text) {
        g.fill(x - 1, y - 1, x + w + 1, y + 10, 0xFF000000);
        g.fill(x, y, x + w, y + 9, 0xFF3A3A3A);
        g.fill(x, y, x + (int) (w * Math.min(1f, Math.max(0f, frac))), y + 9, color);
        g.drawCenteredString(font, text, x + w / 2, y + 1, 0xFFFFFF);
    }

    private static final int PIP = 0xFF3CF06A, PIPD = 0xFF1F9A40, FRAME = 0xFF0A2410;

    private static void fbar(GuiGraphics g, int x, int y, int w, int hh, float frac, int col) {
        g.fill(x - 1, y - 1, x + w + 1, y + hh + 1, FRAME);
        g.renderOutline(x - 1, y - 1, w + 2, hh + 2, PIPD);
        g.fill(x, y, x + w, y + hh, 0xFF06150A);
        g.fill(x, y, x + (int) (w * Math.min(1f, Math.max(0f, frac))), y + hh, col);
    }

    private static String dir(float yaw) {
        String[] n = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
        return n[Math.floorMod(Math.round(yaw / 45f), 8)];
    }

    /** Fallout 4 style HUD: health and AP bottom left, compass with enemy dots on top. TACZ's own ammo HUD (bottom right) is left alone. */
    private static void fo4(GuiGraphics g, net.minecraft.client.gui.Font font, Minecraft mc, SpecialData d, int w, int h) {
        var pl = mc.player;
        int bw = Math.max(40, Math.min(120, (w / 2 - 91 - 12 - 8 - 14) / 2));      // both bars must end left of the hotbar
        if (survival(mc)) {
            float hp = pl.getHealth(), max = Math.max(1f, pl.getMaxHealth()), abs = pl.getAbsorptionAmount();
            int x = 12, y = h - 30;
            int col = pl.hasEffect(MobEffects.WITHER) ? 0xFF8A7A7A : pl.hasEffect(MobEffects.POISON) ? 0xFF9AC02B : hp / max < 0.25f ? 0xFFFF5A4A : PIP;
            g.drawString(font, "HP " + (int) Math.ceil(hp) + " / " + (int) max + (abs > 0 ? " +" + (int) Math.ceil(abs) : ""), x, y - 10, col, true);
            fbar(g, x, y, bw, 8, hp / max, col);
            int ar = pl.getArmorValue();
            if (ar > 0) { String dr = "DR " + ar; g.drawString(font, dr, x + bw - font.width(dr), y - 10, PIPD, true); }      // armor as a number, the armor icons are hidden
            if (!(pl.getVehicle() instanceof LivingEntity)) {
                var fd = pl.getFoodData();
                fbar(g, x, y + 13, bw, 3, fd.getFoodLevel() / 20f, pl.hasEffect(MobEffects.HUNGER) ? 0xFF9AC02B : PIPD);
            }
        }
        if (d.locked) {
            float apMax = Math.max(1f, d.maxAp());
            int x = 12 + bw + 14, y = h - 30;
            g.drawString(font, "AP " + (int) d.ap + " / " + (int) apMax, x, y - 10, PIP, true);
            fbar(g, x, y, bw, 8, d.ap / apMax, PIP);
            if (ClientHooks.vats && !ClientHooks.queue.isEmpty()) {      // AP the queued shots will use, shown as an orange slice at the end of the bar
                int c = Math.min((int) d.ap, ClientHooks.queuedCost());
                int x1 = x + (int) (bw * (d.ap - c) / apMax), x2 = x + (int) (bw * d.ap / apMax);
                g.fill(x1, y, x2, y + 8, 0xFFE8A030);
            }
            int spend = ClientHooks.vats ? (int) (bw * Math.min(1f, ClientHooks.queuedCost() / apMax)) : 0, full = (int) (bw * Math.min(1f, d.ap / apMax));
            if (spend > 0) g.fill(Math.max(x, x + full - spend), y, x + full, y + 8, 0xFFE0A030);
            g.drawString(font, "LV " + d.level, x + bw - font.width("LV " + d.level), y - 10, PIPD, true);
            if (d.level < SpecialData.MAX_LEVEL) fbar(g, x, y + 13, bw, 3, (float) d.xp / Math.max(1, d.xpNeed()), PIPD);
        }
        // compass: heading strip with the nearest hostile mobs as red marks
        int cw = 220, cx = w / 2 - cw / 2, cy = 8;
        g.fill(cx, cy, cx + cw, cy + 13, 0x88000000);
        g.fill(cx, cy + 13, cx + cw, cy + 14, PIPD);
        float yaw = net.minecraft.util.Mth.wrapDegrees(pl.getYRot());
        for (int a = -90; a <= 90; a += 15) {
            float ang = Math.round(yaw / 15f) * 15f + a;
            int px = (int) (w / 2 + (ang - yaw) * (cw / 180f));
            if (px < cx + 2 || px > cx + cw - 2) continue;
            boolean card = Math.floorMod(Math.round(ang), 45) == 0;
            if (card) g.drawCenteredString(font, dir(ang), px, cy + 3, PIP);
            else g.fill(px, cy + 8, px + 1, cy + 12, PIPD);
        }
        g.fill(w / 2, cy + 14, w / 2 + 1, cy + 18, PIP);
        if (mc.level != null) {
            for (LivingEntity e : mc.level.getEntitiesOfClass(LivingEntity.class, pl.getBoundingBox().inflate(40), x -> x instanceof net.minecraft.world.entity.monster.Enemy && x.isAlive())) {
                double dx = e.getX() - pl.getX(), dz = e.getZ() - pl.getZ();
                float bearing = (float) Math.toDegrees(Math.atan2(-dx, dz));
                float rel = net.minecraft.util.Mth.wrapDegrees(bearing - yaw);
                if (Math.abs(rel) > 90) continue;
                int px = (int) (w / 2 + rel * (cw / 180f));
                g.fill(px - 1, cy + 14, px + 2, cy + 17, 0xFFFF5A4A);
            }
        }
        var nav = zaia.pipboy.Marks.active();
        if (nav != null) {          // navigation target: yellow diamond on the compass (at the edge when it is behind), name and distance below
            double dx = nav.x + 0.5 - pl.getX(), dz = nav.z + 0.5 - pl.getZ();
            float rel = net.minecraft.util.Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-dx, dz)) - yaw);
            int dpx = (int) (w / 2 + Math.max(-90, Math.min(90, rel)) * (cw / 180f));
            g.fill(dpx - 1, cy + 14, dpx + 2, cy + 20, 0xFFFFD84A);
            g.fill(dpx - 2, cy + 16, dpx + 3, cy + 18, 0xFFFFD84A);
            g.drawCenteredString(font, nav.name + "  " + (int) Math.hypot(dx, dz) + " m", w / 2, cy + 24, 0xFFFFD84A);
        }
        zaia.pipboy.MapHud.draw(g, font, mc, w, h);
    }

    public static void render(ForgeGui gui, GuiGraphics g, float pt, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.player.isSpectator()) return;
        var font = mc.font;
        SpecialData d = ClientHooks.data;
        fo4(g, font, mc, d, w, h);
        if (!d.locked) return;
        float apMax = Math.max(1f, d.maxAp());

        if (!ClientHooks.vats) return;
        // Fallout 4 look: cold blue-green tint with a dark vignette
        g.fill(0, 0, w, h, 0x38306F78);
        for (int i = 0; i < 28; i++) {
            int a = (int) (0xA0 * (1 - i / 28f) * (1 - i / 28f)) << 24;
            g.fill(i * 3, 0, i * 3 + 3, h, a); g.fill(w - i * 3 - 3, 0, w - i * 3, h, a);
            g.fill(0, i * 3, w, i * 3 + 3, a); g.fill(0, h - i * 3 - 3, w, h - i * 3, a);
        }
        if (ClientHooks.firing) { g.fill(0, 0, w, h / 12, 0xCC000000); g.fill(0, h - h / 12, w, h, 0xCC000000); }

        g.drawCenteredString(font, "V.A.T.S.", w / 2, 30, 0x9FE8F0);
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
            int hy0 = h - 100;
            for (var line : font.split(Component.translatable("specialvats.hud.help"), Math.max(120, w - 300))) { g.drawCenteredString(font, line, w / 2, hy0, 0x9AA0A6); hy0 += 10; }
            return;
        }
        if (!(mc.level.getEntity(ClientHooks.lockTarget) instanceof LivingEntity le)) return;
        double dist = mc.player.distanceTo(le);
        // target name and health bar at the top
        g.drawCenteredString(font, le.getDisplayName(), w / 2, 42, 0xFFFFFF);
        int bw = 130, bx2 = w / 2 - bw / 2;
        g.fill(bx2 - 1, 53, bx2 + bw + 1, 64, 0xFF0A2428);
        g.fill(bx2, 54, bx2 + bw, 63, 0xFF3A1E1E);
        g.fill(bx2, 54, bx2 + (int) (bw * Math.min(1f, le.getHealth() / Math.max(1f, le.getMaxHealth()))), 63, 0xFFE0E8E8);
        g.drawCenteredString(font, String.format("%.0f / %.0f   %.0fm", le.getHealth(), le.getMaxHealth(), dist), w / 2, 65, 0x9FE8F0);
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
        g.drawCenteredString(font, Component.translatable("specialvats.cost.hud", d.vatsCost(ClientHooks.lockPart), Math.round(d.vatsDmg(ClientHooks.lockPart) * 100)), w / 2, h - 112, 0xFFE8C14A);
        int hy = h - 98;
        for (var line : font.split(Component.translatable("specialvats.hud.help"), Math.max(120, w - 300))) { g.drawCenteredString(font, line, w / 2, hy, 0x9AB8BC); hy += 10; }
    }
}
