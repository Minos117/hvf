package zaia.vats;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.client.gui.overlay.ForgeGui;

/** AP bar + level, and the VATS panel while a target is locked. */
public final class Hud {
    public static void render(ForgeGui gui, GuiGraphics g, float pt, int w, int h) {
        Minecraft mc = Minecraft.getInstance();
        SpecialData d = ClientHooks.data;
        if (mc.player == null || mc.options.hideGui || !d.locked || mc.player.isSpectator()) return;
        var font = mc.font;
        // AP bar above the hearts
        int bx = w / 2 - 91, by = h - 64, bw = 81;
        float max = Math.max(1f, d.maxAp());
        g.fill(bx - 1, by - 1, bx + bw + 1, by + 7, 0xFF000000);
        g.fill(bx, by, bx + (int) (bw * Math.min(1f, Math.max(0f, d.ap) / max)), by + 6, 0xFF3FA3E0);
        g.drawString(font, "AP " + (int) d.ap + "/" + (int) max + "   Lv " + d.level, bx, by - 10, 0xFFFFFF, true);

        if (ClientHooks.lockTarget < 0 || mc.level == null) return;
        Entity t = mc.level.getEntity(ClientHooks.lockTarget);
        if (!(t instanceof LivingEntity le)) return;
        double dist = mc.player.distanceTo(le);
        Component name = le.getDisplayName();
        String hp = String.format("%.0f / %.0f", le.getHealth(), le.getMaxHealth());
        g.drawCenteredString(font, name, w / 2, 14, 0xFFFFFF);
        g.drawCenteredString(font, hp, w / 2, 25, 0xFF6060);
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
        g.drawCenteredString(font, Component.translatable("specialvats.cost.hud", d.vatsCost(ClientHooks.lockPart), Math.round(d.vatsDmg(ClientHooks.lockPart) * 100)),
                w / 2, y0 + 34, 0xFFD35A);
        g.drawCenteredString(font, Component.translatable("specialvats.hud.help"), w / 2, y0 + 46, 0x9AA0A6);
    }
}
