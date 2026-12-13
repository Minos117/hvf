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
            bar(g, font, w / 2 - 91, h - 38, 81, hp / max, col,
                    (int) Math.ceil(hp) + " / " + (int) max + (abs > 0 ? " +" + (int) Math.ceil(abs) : ""));
            if (!(pl.getVehicle() instanceof LivingEntity)) {
                var fd = pl.getFoodData();
                bar(g, font, w / 2 + 10, h - 38, 81, fd.getFoodLevel() / 20f, pl.hasEffect(MobEffects.HUNGER) ? 0xFF6E8B3D : 0xFFD88A2B, fd.getFoodLevel() + " / 20");
            }
        }
        SpecialData d = ClientHooks.data;
        if (!d.locked) return;
        // AP bar above the armor row
        int bx = w / 2 - 91, by = h - 66, bw = 81;
        float apMax = Math.max(1f, d.maxAp());
        g.fill(bx - 1, by - 1, bx + bw + 1, by + 7, 0xFF000000);
        g.fill(bx, by, bx + (int) (bw * Math.min(1f, Math.max(0f, d.ap) / apMax)), by + 6, 0xFF3FA3E0);
        g.drawString(font, "AP " + (int) d.ap + "/" + (int) apMax + "   Lv " + d.level, bx, by - 10, 0xFFFFFF, true);

        if (!ClientHooks.vats) return;
        g.fill(0, 0, w, h, 0x2400C060);                       // green tint
        if (ClientHooks.firing) { g.fill(0, 0, w, h / 12, 0xCC000000); g.fill(0, h - h / 12, w, h, 0xCC000000); }

        g.fill(w / 2 - 50, 2, w / 2 + 50, 13, 0xAA000000);
        g.drawCenteredString(font, "V.A.T.S.", w / 2, 4, 0x55FF55);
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
        g.drawCenteredString(font, le.getDisplayName(), w / 2, 18, 0xFFFFFF);
        g.drawCenteredString(font, String.format("%.0f / %.0f   %.0fm", le.getHealth(), le.getMaxHealth(), dist), w / 2, 29, 0xFF6060);
        VatsPart[] parts = VatsPart.values();
        int cw = 58, x0 = w / 2 - cw * 2, y0 = h - 100;
        for (int i = 0; i < parts.length; i++) {
            VatsPart p = parts[i];
            boolean on = p == ClientHooks.lockPart;
            int x = x0 + i * cw;
            g.fill(x, y0, x + cw - 4, y0 + 30, on ? 0xCC2B6B2B : 0x99000000);
            if (on) g.renderOutline(x, y0, cw - 4, 30, 0xFF55FF55);
            g.drawCenteredString(font, Component.translatable(p.key()), x + (cw - 4) / 2, y0 + 5, on ? 0xFFFFFF : 0xBBBBBB);
            g.drawCenteredString(font, Math.round(d.vatsHit(p, dist) * 100) + "%", x + (cw - 4) / 2, y0 + 17, on ? 0x55FF55 : 0xAAAAAA);
        }
        g.drawCenteredString(font, Component.translatable("specialvats.cost.hud", d.vatsCost(ClientHooks.lockPart), Math.round(d.vatsDmg(ClientHooks.lockPart) * 100)), w / 2, y0 + 34, 0xFFD35A);
        g.drawCenteredString(font, Component.translatable("specialvats.hud.help"), w / 2, y0 + 46, 0x9AA0A6);
    }
}
