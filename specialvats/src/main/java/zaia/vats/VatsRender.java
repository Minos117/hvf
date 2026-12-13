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
    private static void box(PoseStack ps, com.mojang.blaze3d.vertex.VertexConsumer vc, LivingEntity le, VatsPart part, float pt, Vec3 cam, float r, float g, float b) {
        Vec3 pos = le.getPosition(pt);
        double w = le.getBbWidth() / 2, h = le.getBbHeight(), lo, hi, grow = 0.03;
        switch (part) {
            case HEAD -> { lo = 0.78; hi = 1.0; }
            case TORSO -> { lo = 0.40; hi = 0.78; }
            case ARMS -> { lo = 0.42; hi = 0.80; grow = 0.14; }
            default -> { lo = 0.0; hi = 0.40; }
        }
        AABB bb = new AABB(pos.x - w, pos.y + h * lo, pos.z - w, pos.x + w, pos.y + h * hi, pos.z + w).inflate(0.08 + grow).move(-cam.x, -cam.y, -cam.z);
        LevelRenderer.renderLineBox(ps, vc, bb, r, g, b, 1f);
    }

    @SubscribeEvent
    public static void render(RenderLevelStageEvent e) {
        if (e.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || !ClientHooks.vats) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        Vec3 cam = e.getCamera().getPosition();
        float pt = e.getPartialTick();
        PoseStack ps = e.getPoseStack();
        MultiBufferSource.BufferSource buf = mc.renderBuffers().bufferSource();
        var vc = buf.getBuffer(RenderType.lines());
        // every possible target gets a dim box, so it is clear which ones can be picked with V
        var me = mc.player;
        if (me != null) {
            double range = ClientHooks.data.vatsRange();
            int n = 0;
            for (LivingEntity o : mc.level.getEntitiesOfClass(LivingEntity.class, me.getBoundingBox().inflate(range), x -> x != me && x.isAlive() && !(x instanceof net.minecraft.world.entity.player.Player))) {
                if (o.getId() == ClientHooks.lockTarget || me.distanceTo(o) > range || n++ > 40) continue;
                Vec3 po = o.getPosition(pt);
                double w2 = o.getBbWidth() / 2, h2 = o.getBbHeight();
                LevelRenderer.renderLineBox(ps, vc, new AABB(po.x - w2, po.y, po.z - w2, po.x + w2, po.y + h2, po.z + w2).inflate(0.03).move(-cam.x, -cam.y, -cam.z), 0.3f, 0.7f, 0.4f, 0.5f);
            }
        }
        for (int[] q : ClientHooks.queue)
            if (mc.level.getEntity(q[0]) instanceof LivingEntity t && t.isAlive()) box(ps, vc, t, VatsPart.of(q[1]), pt, cam, 1f, 0.6f, 0.1f);
        if (ClientHooks.lockTarget >= 0 && mc.level.getEntity(ClientHooks.lockTarget) instanceof LivingEntity le && le.isAlive()) {
            Vec3 pos = le.getPosition(pt);
            double w = le.getBbWidth() / 2, h = le.getBbHeight();
            AABB body = new AABB(pos.x - w, pos.y, pos.z - w, pos.x + w, pos.y + h, pos.z + w).inflate(0.05).move(-cam.x, -cam.y, -cam.z);
            LevelRenderer.renderLineBox(ps, vc, body, 0.2f, 1f, 0.3f, 0.9f);
            box(ps, vc, le, ClientHooks.lockPart, pt, cam, 0.8f, 1f, 0.1f);
        }
        buf.endBatch(RenderType.lines());
    }
}
