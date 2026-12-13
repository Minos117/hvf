package zaia.vats;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderLevelStageEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Green box around the locked target, with a brighter box on the selected body part. */
@Mod.EventBusSubscriber(modid = "specialvats", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class VatsRender {
    @SubscribeEvent
    public static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || ClientHooks.lockTarget < 0) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || !(mc.level.getEntity(ClientHooks.lockTarget) instanceof LivingEntity le) || !le.isAlive()) return;
        Vec3 cam = e.getCamera().getPosition();
        Vec3 pos = le.getPosition(e.getPartialTick());
        double w = le.getBbWidth() / 2, h = le.getBbHeight();
        PoseStack ps = e.getPoseStack();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        var vc = buf.getBuffer(RenderType.lines());
        AABB body = new AABB(pos.x - w, pos.y, pos.z - w, pos.x + w, pos.y + h, pos.z + w).inflate(0.05).move(-cam.x, -cam.y, -cam.z);
        LevelRenderer.renderLineBox(ps, vc, body, 0.2f, 1f, 0.3f, 0.9f);
        double lo, hi, grow = 0.03;
        switch (ClientHooks.lockPart) {
            case HEAD -> { lo = 0.78; hi = 1.0; }
            case TORSO -> { lo = 0.40; hi = 0.78; }
            case ARMS -> { lo = 0.42; hi = 0.80; grow = 0.14; }
            default -> { lo = 0.0; hi = 0.40; }
        }
        AABB part = new AABB(pos.x - w, pos.y + h * lo, pos.z - w, pos.x + w, pos.y + h * hi, pos.z + w).inflate(0.08 + grow).move(-cam.x, -cam.y, -cam.z);
        LevelRenderer.renderLineBox(ps, vc, part, 0.8f, 1f, 0.1f, 1f);
        buf.endBatch(RenderType.lines());
    }
}
