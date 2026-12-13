package zaia.aim;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiOverlayEvent;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.joml.Matrix4f;
import org.joml.Vector4f;

import java.util.ArrayList;
import java.util.List;

/** Small modern lock reticle that follows the locked mob, HIT!! text, and mob glow while using the ZAIA night scope. */
@Mod.EventBusSubscriber(modid = "zaiaaim", value = Dist.CLIENT)
public final class ClientHud {
    private static boolean locked;
    private static float sx, sy, half;
    private static int dist, hitTicks;
    private static final List<LivingEntity> GLOWED = new ArrayList<>();

    public static void showHit() { hitTicks = 25; }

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
        Vec3 c = t.getEyePosition(pt).subtract(cam); // lock the head
        Vec3 top = c.add(0, t.getBbHeight() * 0.25, 0);
        int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
        float[] a = project(c, e.getPoseStack(), e.getProjectionMatrix(), w, h);
        float[] b = project(top, e.getPoseStack(), e.getProjectionMatrix(), w, h);
        if (a == null || b == null) return;
        sx = a[0]; sy = a[1];
        half = Math.max(6f, Math.min(26f, Math.abs(b[1] - a[1])));
        dist = (int) mc.player.distanceTo(t);
        locked = true;
    }

    private static void corner(GuiGraphics g, int x, int y, int dx, int dy, int len, int c) {
        g.fill(Math.min(x, x + dx * len), y, Math.max(x, x + dx * len) + 1, y + 1, c);
        g.fill(x, Math.min(y, y + dy * len), x + 1, Math.max(y, y + dy * len) + 1, c);
    }

    @SubscribeEvent
    public static void onHud(RenderGuiOverlayEvent.Post e) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.options.hideGui) return;
        GuiGraphics g = e.getGuiGraphics();
        int w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
        int red = 0xFFFF3A3A;
        if (locked && Lock.active(mc.player)) {
            int x = Math.round(sx), y = Math.round(sy), r = Math.round(half), len = Math.max(3, r / 2);
            corner(g, x - r, y - r, 1, 1, len, red);
            corner(g, x + r, y - r, -1, 1, len, red);
            corner(g, x - r, y + r, 1, -1, len, red);
            corner(g, x + r, y + r, -1, -1, len, red);
            g.fill(x, y, x + 1, y + 1, red);          // centre dot
            g.fill(x - 2, y, x - 1, y + 1, red);
            g.fill(x + 2, y, x + 3, y + 1, red);
            g.pose().pushPose();
            g.pose().translate(x, y + r + 3, 0);
            g.pose().scale(0.6f, 0.6f, 1f);
            g.drawCenteredString(mc.font, "LOCK " + dist + "m", 0, 0, red);
            g.pose().popPose();
        }
        else if (Lock.active(mc.player)) {
            g.pose().pushPose();
            g.pose().translate(w / 2f, h / 2f + 22, 0);
            g.pose().scale(0.6f, 0.6f, 1f);
            g.drawCenteredString(mc.font, "ZAIA LOCK READY", 0, 0, 0xFF80FF80);
            g.pose().popPose();
        }
        if (hitTicks > 0) {
            g.pose().pushPose();
            g.pose().translate(w / 2f + 40, h / 2f - 4, 0);
            g.pose().scale(1.5f, 1.5f, 1f);
            g.drawString(mc.font, "HIT!!", 0, 0, 0xFFFFD020, true);
            g.pose().popPose();
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        if (hitTicks > 0) hitTicks--;
        Minecraft mc = Minecraft.getInstance();
        boolean on = mc.player != null && mc.level != null
                && Lock.hasScope(mc.player.getMainHandItem())
                && com.tacz.guns.api.entity.IGunOperator.fromLivingEntity(mc.player).getSynIsAiming();
        if (on) {
            for (LivingEntity l : mc.level.getEntitiesOfClass(LivingEntity.class, mc.player.getBoundingBox().inflate(96),
                    x -> x != mc.player && x.isAlive() && !(x instanceof Player) && !(x instanceof ArmorStand))) {
                if (!l.isCurrentlyGlowing()) { l.setGlowingTag(true); GLOWED.add(l); }
                else if (GLOWED.contains(l)) l.setGlowingTag(true); // server data may reset the flag
            }
        } else if (!GLOWED.isEmpty()) {
            for (LivingEntity l : GLOWED) l.setGlowingTag(false);
            GLOWED.clear();
        }
    }
}
