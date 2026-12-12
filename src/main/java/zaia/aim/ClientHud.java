package zaia.aim;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Draws a lock-on square at the screen centre while a target is locked. */
@Mod.EventBusSubscriber(modid = "zaiaaim", value = Dist.CLIENT)
public final class ClientHud {
    @SubscribeEvent
    public static void onHud(RenderGuiOverlayEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui || !Lock.active(mc.player)) return;
        LivingEntity t = Lock.find(mc.player);
        if (t == null) return;
        GuiGraphics g = e.getGuiGraphics();
        int cx = mc.getWindow().getGuiScaledWidth() / 2, cy = mc.getWindow().getGuiScaledHeight() / 2;
        double dist = mc.player.distanceTo(t);
        int r = (int) Math.max(10, Math.min(36, 600 / Math.max(dist, 1)));
        int c = 0xFFFF2020;
        g.fill(cx - r, cy - r, cx + r, cy - r + 2, c);
        g.fill(cx - r, cy + r - 2, cx + r, cy + r, c);
        g.fill(cx - r, cy - r, cx - r + 2, cy + r, c);
        g.fill(cx + r - 2, cy - r, cx + r, cy + r, c);
        g.drawCenteredString(mc.font, "LOCK  " + (int) dist + "m", cx, cy + r + 4, c);
    }
}
