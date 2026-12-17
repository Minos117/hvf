package zaia.pipboy;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderHandEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Pip-Boy on the wrist: raised in first person while a Pip-Boy screen is open, and drawn on the arm in third person (F5). */
@Mod.EventBusSubscriber(modid = "pipboy", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class Wrist {
    private static float p;
    private static long last = System.nanoTime();
    private static ItemStack stack;

    private Wrist() { }

    private static ItemStack stack() { if (stack == null) stack = new ItemStack(PipBoy.PIP_BOY.get()); return stack; }

    /** which arm carries the Pip-Boy, null while undecided */
    public static HumanoidArm arm() {
        String h = PipConfig.HAND.get();
        return h.equalsIgnoreCase("RIGHT") ? HumanoidArm.RIGHT : HumanoidArm.LEFT;
    }

    static boolean isPip(Screen s) {
        return s instanceof PipInventoryScreen || s instanceof PipStatScreen || s instanceof PipMapScreen || s instanceof PipContainerScreen || s instanceof FindScreen;
    }

    private static void step() {
        long now = System.nanoTime();
        float dt = (now - last) / 1e9f;
        last = now;
        boolean up = PipConfig.WRIST.get() && arm() != null && isPip(Minecraft.getInstance().screen);
        p = Mth.clamp(p + (up ? dt : -dt) / 0.35f, 0f, 1f);
    }

    /** the Pip-Boy item sitting on the forearm; the pose stack is in the arm's model space (origin at the shoulder pivot) */
    public static void draw(PoseStack ps, MultiBufferSource buf, int light, boolean right, boolean faceCamera) {
        var mc = Minecraft.getInstance();
        ps.pushPose();
        ps.translate((right ? -1f : 1f) / 16f, 7.5f / 16f, 0);
        if (faceCamera) {
            // first person: whatever the arm pose is, turn the device so its top (the screen) looks at the camera
            var n = new org.joml.Matrix3f(ps.last().normal()).transpose();
            var t = n.transform(new org.joml.Vector3f(0, 0, 1)).normalize();
            ps.mulPose(new org.joml.Quaternionf().rotationTo(new org.joml.Vector3f(0, 1, 0), t));
        } else ps.mulPose(Axis.ZP.rotationDegrees(right ? 90f : -90f));
        ps.scale(0.55f, 0.55f, 0.55f);
        mc.getItemRenderer().renderStatic(stack(), ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY, ps, buf, mc.level, 0);
        ps.popPose();
    }

    /** The Pip screens cover the 3D hand, so the raised arm with the Pip-Boy is drawn again on top of the screen, bottom corner. */
    @SubscribeEvent
    public static void overGui(net.minecraftforge.client.event.ScreenEvent.Render.Post e) {
        var mc = Minecraft.getInstance();
        HumanoidArm w = arm();
        var pl = mc.player;
        if (pl == null || w == null || !PipConfig.WRIST.get() || !isPip(e.getScreen())) return;
        step();
        if (p <= 0f) return;
        boolean right = w == HumanoidArm.RIGHT;
        float eq = 1f - Mth.sin(p * Mth.HALF_PI);
        var g = e.getGuiGraphics();
        PoseStack ps = g.pose();
        float S = Math.max(70f, mc.getWindow().getGuiScaledHeight() * 0.28f);
        float x = right ? mc.getWindow().getGuiScaledWidth() - S * 0.35f : S * 0.35f;
        float y = mc.getWindow().getGuiScaledHeight() + S * 0.55f + eq * S * 1.4f;
        ps.pushPose();
        ps.translate(x, y, 400f);
        ps.scale(S, S, S);
        ps.mulPose(Axis.ZP.rotationDegrees(right ? 155f : 205f));
        com.mojang.blaze3d.platform.Lighting.setupForEntityInInventory();
        com.mojang.blaze3d.systems.RenderSystem.enableDepthTest();
        var bs = mc.renderBuffers().bufferSource();
        var r = (PlayerRenderer) mc.getEntityRenderDispatcher().getRenderer(pl);
        if (right) r.renderRightHand(ps, bs, 0xF000F0, pl); else r.renderLeftHand(ps, bs, 0xF000F0, pl);
        draw(ps, bs, 0xF000F0, right, false);
        bs.endBatch();
        ps.popPose();
        com.mojang.blaze3d.platform.Lighting.setupFor3DItems();
    }

    @SubscribeEvent
    public static void hand(RenderHandEvent e) {
        step();
        var mc = Minecraft.getInstance();
        HumanoidArm w = arm();
        var pl = mc.player;
        if (pl == null || w == null || p <= 0f || !PipConfig.WRIST.get()) return;
        HumanoidArm side = e.getHand() == net.minecraft.world.InteractionHand.MAIN_HAND ? pl.getMainArm() : pl.getMainArm().getOpposite();
        if (side != w) return;
        e.setCanceled(true);
        boolean right = w == HumanoidArm.RIGHT;
        float f = right ? 1f : -1f, eq = 1f - Mth.sin(p * Mth.HALF_PI);        // eased: 1 = lowered, 0 = raised
        PoseStack ps = e.getPoseStack();
        ps.pushPose();
        ps.translate(0f, -1.3f * eq, 0f);                                      // comes up from below
        ps.mulPose(Axis.YP.rotationDegrees(92f));                              // same pose the game uses for a held map: forearm across the view
        ps.mulPose(Axis.XP.rotationDegrees(45f));
        ps.mulPose(Axis.ZP.rotationDegrees(f * -41f));
        ps.translate(f * 0.3f, -1.1f, 0.45f);
        var r = (PlayerRenderer) mc.getEntityRenderDispatcher().getRenderer(pl);
        if (right) r.renderRightHand(ps, e.getMultiBufferSource(), e.getPackedLight(), pl); else r.renderLeftHand(ps, e.getMultiBufferSource(), e.getPackedLight(), pl);
        draw(ps, e.getMultiBufferSource(), e.getPackedLight(), right, true);
        ps.popPose();
    }
}
