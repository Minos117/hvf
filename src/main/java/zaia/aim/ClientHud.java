package zaia.aim;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.client.event.ViewportEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/** Red lock square that follows the locked mob, and the HIT!! text on the right. */
@Mod.EventBusSubscriber(modid = "zaiaaim", value = Dist.CLIENT)
public final class ClientHud {
    private static boolean locked;
    private static float sx, sy, half;
    private static int dist, hitTicks;

    public static void showHit() { hitTicks = 25; }

    /** Projects a world point (relative to camera) to GUI-scaled screen coords; null if behind the camera. */
    private static float[] project(Vec3 rel, PoseStack ps, Matrix4f proj, int w, int h) {
        Vector4f v = new Vector4f((float) rel.x, (float) rel.y, (float) rel.z, 1f);
        ps.last().pose().transform(v);
        proj.transform(v);
        if (v.w <= 0.01f) return null;
        return new float[]{(v.x / v.w * 0.5f + 0.5f) * w, (1f - (v.y / v.w * 0.5f + 0.5f)) * h};
    }

    @SubscribeEvent
    public static void onLevel(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_PARTICLES) return;
        Minecraft mc = Minecraft.getInstance();
        locked = false;
        if (mc.player == null || !Lock.active(mc.player)) return;
        LivingEntity t = Lock.find(mc.player);
        if (t == null) return;
        float pt = e.getPartialTick();
        Vec3 cam = e.getCamera().getPosition();
        Vec3 c = t.getPosition(pt).add(0, t.getBbHeight() / 2, 0).subtract(cam);
        Vec3 top = c.add(0, t.getBbHeight() / 2, 0);
        int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
        float[] a = project(c, e.getPoseStack(), e.getProjectionMatrix(), w, h);
        float[] b = project(top, e.getPoseStack(), e.getProjectionMatrix(), w, h);
        if (a == null || b == null) return;
        sx = a[0]; sy = a[1];
        half = Math.max(10f, Math.min(90f, Math.abs(b[1] - a[1])));
        dist = (int) mc.player.distanceTo(t);
        locked = true;
    }

    @SubscribeEvent
    public static void onHud(RenderGuiOverlayEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        GuiGraphics g = e.getGuiGraphics();
        int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
        int red = 0xFFFF2020;
        if (locked && Lock.active(mc.player)) {
            int x = Math.round(sx), y = Math.round(sy), r = Math.round(half);
            g.fill(x - r, y - r, x + r, y - r + 2, red);
            g.fill(x - r, y + r - 2, x + r, y + r, red);
            g.fill(x - r, y - r, x - r + 2, y + r, red);
            g.fill(x + r - 2, y - r, x + r, y + r, red);
            g.drawCenteredString(mc.font, "LOCK " + dist + "m", x, y + r + 4, red);
        }
        if (hitTicks > 0) {
            g.pose().pushPose();
            g.pose().translate(w / 2f + 60, h / 2f - 4, 0);
            g.pose().scale(2f, 2f, 1f);
            g.drawString(mc.font, "HIT!!", 0, 0, 0xFFFFD020, true);
            g.pose().popPose();
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase == TickEvent.Phase.END && hitTicks > 0) hitTicks--;
    }

    /** While locking, keep the normal FOV (no zoom) so aiming feels like hip-fire. Best effort: TACZ may override it. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onFov(ViewportEvent.ComputeFov e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && Lock.active(mc.player)) e.setFOV(mc.options.fov().get());
    }
}
