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

    private static java.lang.reflect.Method jadeInst; private static java.lang.reflect.Field jadeTip; private static boolean jadeTried;
    /** Jade's tooltip overlaps the target bar: clear Jade's tooltip renderer every frame (reflection, no dependency) */
    private static void killJade() {
        if (!jadeTried) {
            jadeTried = true;
            try {
                if (net.minecraftforge.fml.ModList.get().isLoaded("jade")) {
                    Class<?> c = Class.forName("snownee.jade.overlay.WailaTickHandler");
                    jadeInst = c.getMethod("instance"); jadeTip = c.getField("tooltipRenderer");
                }
            } catch (Throwable t) { jadeInst = null; jadeTip = null; }
        }
        if (jadeInst != null) try { jadeTip.set(jadeInst.invoke(null), null); } catch (Throwable t) { jadeInst = null; }
    }

    /** hide the rows of hearts and drumsticks; they are drawn as bars below */
    @SubscribeEvent
    public static void hideVanilla(RenderGuiOverlayEvent.Pre e) {
        Minecraft mc = Minecraft.getInstance();
        var id = e.getOverlay();
        killJade();
        if (mc.player != null && id.id().equals(TACZ_HUD)) { e.setCanceled(true); return; }
        if (!survival(mc)) return;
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


    private static String dir(float yaw) {
        String[] n = {"S", "SW", "W", "NW", "N", "NE", "E", "SE"};
        return n[Math.floorMod(Math.round(yaw / 45f), 8)];
    }

    private static final net.minecraft.resources.ResourceLocation TACZ_HUD = new net.minecraft.resources.ResourceLocation("tacz", "tac_gun_hud_overlay");

    /** text drawn at scale k, right edge at xr */
    private static void big(GuiGraphics g, net.minecraft.client.gui.Font font, String t, int xr, int y, float k, int col) {
        g.pose().pushPose();
        g.pose().translate(xr, y, 0);
        g.pose().scale(k, k, 1f);
        g.drawString(font, t, -font.width(t), 0, col, false);
        g.pose().popPose();
    }

    /** bar with a small notch at each end, Fallout 4 style */
    private static void fbar(GuiGraphics g, int x, int y, int w, int hh, float frac, int col, boolean rightToLeft) {
        g.fill(x, y, x + w, y + hh, 0x80000000);
        int f = (int) (w * Math.min(1f, Math.max(0f, frac)));
        if (rightToLeft) g.fill(x + w - f, y, x + w, y + hh, col); else g.fill(x, y, x + f, y + hh, col);
        g.fill(x, y + hh, x + w, y + hh + 1, PIPD);
        g.fill(x, y - 2, x + 1, y + hh + 1, PIPD);
        g.fill(x + w - 1, y - 2, x + w, y + hh + 1, PIPD);
    }

    /** {top, bottom, color} for the counter above the AP bar: gun magazine/reserve, tool durability, or stack in hand/in inventory */
    private static String[] counter(Minecraft mc) {
        var pl = mc.player;
        if (net.minecraftforge.fml.ModList.get().isLoaded("tacz")) {
            int[] c = FalloutAmmo.count(pl);
            if (c != null) return new String[] {String.format("%03d", c[0]), c[1] < 0 ? "INF" : String.format("%03d", c[1]), c[0] <= 0 ? "R" : "G"};
        }
        var st = pl.getMainHandItem();
        if (st.isEmpty()) return null;
        if (st.isDamageableItem()) {
            int left = st.getMaxDamage() - st.getDamageValue();
            return new String[] {null, String.valueOf((float) left / st.getMaxDamage()), left * 5 <= st.getMaxDamage() ? "R" : "G"};
        }
        if (st.getMaxStackSize() > 1) {
            int n = 0;
            for (var s : pl.getInventory().items) if (net.minecraft.world.item.ItemStack.isSameItemSameTags(s, st)) n += s.getCount();
            for (var s : pl.getInventory().offhand) if (net.minecraft.world.item.ItemStack.isSameItemSameTags(s, st)) n += s.getCount();
            return new String[] {String.valueOf(n), null, "G"};
        }
        return null;
    }

    /** Fallout 4 style HUD: HP bar bottom left, AP bar bottom right with the ammo counter above it, compass at the bottom centre, target health on top */
    private static void fo4(GuiGraphics g, net.minecraft.client.gui.Font font, Minecraft mc, SpecialData d, int w, int h) {
        var pl = mc.player;
        int bw = Math.max(50, Math.min(150, (int) (w * 0.2f)));
        bw = Math.min(bw, w / 2 - 110 - 36);
        int by = h - 22;
        if (survival(mc)) {
            float hp = pl.getHealth(), max = Math.max(1f, pl.getMaxHealth());
            int col = pl.hasEffect(MobEffects.WITHER) ? 0xFF8A7A7A : pl.hasEffect(MobEffects.POISON) ? 0xFF9AC02B : hp / max < 0.25f ? 0xFFFF5A4A : PIP;
            big(g, font, "HP", 12 + font.width("HP") * 2, by - 5, 2f, col);
            double pen = d.radPenalty();
            int hx = 12 + font.width("HP") * 2 + 4;
            fbar(g, hx, by, bw, 6, (float) (hp / max * (1 - pen)), col, false);
            if (pen > 0) { int rw = Math.max(1, (int) (bw * pen)); g.fill(hx + bw - rw, by, hx + bw, by + 6, 0xFFC03828); }
            if (!(pl.getVehicle() instanceof LivingEntity)) {
                var fd = pl.getFoodData();
                int x0 = 12 + font.width("HP") * 2 + 4;
                g.fill(x0, by + 9, x0 + bw, by + 11, 0x80000000);
                g.fill(x0, by + 9, x0 + (int) (bw * fd.getFoodLevel() / 20f), by + 11, pl.hasEffect(MobEffects.HUNGER) ? 0xFF9AC02B : PIPD);
            }
        }
        int ax = w - 12 - font.width("AP") * 2 - 4;
        if (d.locked) {
            float apMax = Math.max(1f, d.maxAp());
            fbar(g, ax - bw, by, bw, 6, d.ap / apMax, PIP, true);
            if (ClientHooks.vats && !ClientHooks.queue.isEmpty()) {
                int c = Math.min((int) d.ap, ClientHooks.queuedCost());
                int x2 = ax - (int) (bw * (1 - d.ap / apMax)), x1 = x2 - (int) (bw * c / apMax);
                g.fill(x1, by, x2, by + 6, 0xFFE8A030);
            }
            big(g, font, "AP", w - 12, by - 5, 2f, PIP);
            if (d.level < SpecialData.MAX_LEVEL) { g.fill(ax - bw, by + 9, ax, by + 11, 0x80000000); g.fill(ax - (int) (bw * (float) d.xp / Math.max(1, d.xpNeed())), by + 9, ax, by + 11, PIPD); }
            String lv = "LV " + d.level;
            g.drawString(font, lv, ax - font.width(lv), by - 12, PIPD, true);
        }
        // ammo / durability / stack counter above the AP bar: 012 over a line over 106
        String[] c = counter(mc);
        if (c != null) {
            int col = c[2].equals("R") ? 0xFFFF5A4A : PIP, xr = w - 14;
            if (c[0] == null) fbar(g, xr - 80, h - 62, 80, 6, Float.parseFloat(c[1]), col, false);      // durability: a bar, no numbers
            else if (c[1] == null) big(g, font, c[0], xr, h - 66, 2f, col);                              // stack: total in inventory only
            else {
                int w2 = Math.max(font.width(c[0]), font.width(c[1])) * 2;
                big(g, font, c[0], xr, h - 78, 2f, col);
                g.fill(xr - Math.max(w2, 36), h - 59, xr, h - 58, col);
                big(g, font, c[1], xr, h - 55, 2f, col);
            }
        }
        // compass at the bottom centre: ticks every 15 degrees, letters every 45, hostile mobs as red marks
        int cw = 190, cx = w / 2 - cw / 2, cy = h - 22;
        g.fill(cx, cy, cx + cw, cy + 1, PIPD);
        g.fill(cx, cy - 3, cx + 1, cy + 1, PIPD);
        g.fill(cx + cw - 1, cy - 3, cx + cw, cy + 1, PIPD);
        float yaw = net.minecraft.util.Mth.wrapDegrees(pl.getYRot());
        for (int a = -90; a <= 90; a += 15) {
            float ang = Math.round(yaw / 15f) * 15f + a;
            int px = (int) (w / 2 + (ang - yaw) * (cw / 180f));
            if (px < cx + 3 || px > cx + cw - 3) continue;
            boolean card = Math.floorMod(Math.round(ang), 45) == 0;
            g.fill(px, cy - (card ? 5 : 3), px + 1, cy, card ? PIP : PIPD);
            if (card) g.drawCenteredString(font, dir(ang), px, cy - 15, PIP);
        }
        g.fill(w / 2 - 1, cy + 2, w / 2 + 2, cy + 3, PIP);
        g.fill(w / 2, cy + 3, w / 2 + 1, cy + 4, PIP);
        g.drawCenteredString(font, dir(yaw), w / 2, cy + 6, PIP);
        if (mc.level != null) {
            for (LivingEntity e : mc.level.getEntitiesOfClass(LivingEntity.class, pl.getBoundingBox().inflate(40), x -> x instanceof net.minecraft.world.entity.monster.Enemy && x.isAlive())) {
                double dx = e.getX() - pl.getX(), dz = e.getZ() - pl.getZ();
                float rel = net.minecraft.util.Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-dx, dz)) - yaw);
                if (Math.abs(rel) > 90) continue;
                int px = (int) (w / 2 + rel * (cw / 180f));
                g.fill(px - 1, cy - 8, px + 2, cy - 5, 0xFFFF5A4A);
            }
        }
        for (var mk : zaia.pipboy.Marks.here()) {
            double mdx = mk.x + 0.5 - pl.getX(), mdz = mk.z + 0.5 - pl.getZ();
            float mrel = net.minecraft.util.Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-mdx, mdz)) - yaw);
            if (Math.abs(mrel) > 90) continue;
            int mpx = (int) (w / 2 + mrel * (cw / 180f));
            g.fill(mpx - 1, cy - 9, mpx + 2, cy - 6, PIP);
            g.fill(mpx, cy - 10, mpx + 1, cy - 9, PIP);
        }
        var nav = zaia.pipboy.Marks.active();
        if (nav != null) {
            double dx = nav.x + 0.5 - pl.getX(), dz = nav.z + 0.5 - pl.getZ();
            float rel = net.minecraft.util.Mth.wrapDegrees((float) Math.toDegrees(Math.atan2(-dx, dz)) - yaw);
            int dpx = (int) (w / 2 + Math.max(-90, Math.min(90, rel)) * (cw / 180f));
            g.fill(dpx - 2, cy - 7, dpx + 3, cy - 5, 0xFFFFD84A);
            g.fill(dpx - 1, cy - 9, dpx + 2, cy - 7, 0xFFFFD84A);
            g.drawCenteredString(font, nav.name + "  " + (int) Math.hypot(dx, dz) + " m", w / 2, cy - 28, 0xFFFFD84A);
        }
        // target under the crosshair: name and a red health bar on top, like Fallout 4
        if (!ClientHooks.vats && mc.crosshairPickEntity instanceof LivingEntity t && t != pl && t.isAlive() && !t.isInvisible()) {
            String n = t.getDisplayName().getString().toUpperCase(java.util.Locale.ROOT);
            g.drawCenteredString(font, n, w / 2, 12, 0xFFFF5A4A);
            int tw = 120, tx = w / 2 - tw / 2;
            g.fill(tx, 24, tx + tw, 28, 0x80000000);
            g.fill(tx, 24, tx + (int) (tw * Math.min(1f, t.getHealth() / Math.max(1f, t.getMaxHealth()))), 28, 0xFFFF5A4A);
            g.fill(tx, 28, tx + tw, 29, 0xFFFF5A4A);
        }
    }

    public static void render(ForgeGui gui, GuiGraphics g, float pt, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || mc.player.isSpectator()) return;
        var font = mc.font;
        SpecialData d = ClientHooks.data;
        fo4(g, font, mc, d, w, h);
        if (mc.level != null && mc.level.dimension() == net.minecraft.world.level.Level.OVERWORLD) {   // clock, top right
            String ck = SleepClient.clock(mc.level.getDayTime());
            g.drawString(font, ck, w - 8 - font.width(ck), 8, 0xFF3CF06A, true);
        }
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
