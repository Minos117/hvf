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
        return s instanceof PipInventoryScreen || s instanceof PipStatScreen || s instanceof PipMapScreen || s instanceof PipContainerScreen || s instanceof PipVaultScreen || s instanceof FindScreen;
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

    private static void knob(net.minecraft.client.gui.GuiGraphics g, int cx, int cy, int r) {
        g.fill(cx - r + 1, cy - r, cx + r - 1, cy + r, 0xFF1B1B17);
        g.fill(cx - r, cy - r + 1, cx + r, cy + r - 1, 0xFF1B1B17);
        int q = r - 2;
        g.fill(cx - q, cy - q + 1, cx + q, cy + q - 1, 0xFF55554A);
        g.fill(cx - q + 1, cy - q, cx + q - 1, cy + q, 0xFF55554A);
        g.fill(cx - 1, cy - q, cx + 1, cy, 0xFF9A9A86);
    }

    /** Fallout-4 style: the Pip-Boy device (metal body, knobs) with the forearm coming up from below, drawn behind the screen panel x,y,w,h. */
    static void frame(net.minecraft.client.gui.GuiGraphics g, int x, int y, int w, int h) {
        var mc = Minecraft.getInstance();
        var pl = mc.player;
        if (pl == null || !PipConfig.WRIST.get() || !isPip(mc.screen)) return;
        step();
        float lift = Mth.sin(p * Mth.HALF_PI);
        boolean right = arm() == HumanoidArm.RIGHT;
        int sh = mc.getWindow().getGuiScaledHeight();
        PoseStack ps = g.pose();
        // forearm (player's own skin) with two straps
        ps.pushPose();
        ps.translate(right ? x + w * 0.74f : x + w * 0.26f, y + h, 0);
        ps.mulPose(Axis.ZP.rotationDegrees(right ? -8f : 8f));
        int aw = Math.max(80, w / 3), alen = Math.max(60, sh - (y + h)) + 140;
        ps.translate(0, (1f - lift) * (alen + 40), 0);
        g.blit(pl.getSkinTextureLocation(), -aw / 2, -30, aw, alen, 44f, 22f, 4, 10, 64, 64);
        for (int k = 0; k < 2; k++) {
            int yy = 14 + k * 26;
            g.fill(-aw / 2 - 3, yy, aw / 2 + 3, yy + 10, 0xFF3B2A1C);
            g.fill(-aw / 2 - 3, yy, aw / 2 + 3, yy + 2, 0xFF5A4330);
        }
        ps.popPose();
        // device body
        int m = 9, e = 32;
        int bx = x - m, by = y - m, bw = w + 2 * m + e, bh = h + 2 * m;
        g.fill(bx + 3, by, bx + bw - 3, by + bh, 0xFF1B1B17);
        g.fill(bx, by + 3, bx + bw, by + bh - 3, 0xFF1B1B17);
        g.fill(bx + 3, by + 1, bx + bw - 3, by + bh - 1, 0xFF3A3A32);
        g.fill(bx + 1, by + 3, bx + bw - 1, by + bh - 3, 0xFF3A3A32);
        g.fill(bx + 3, by + 1, bx + bw - 3, by + 2, 0xFF5E5E52);
        g.fill(bx + 1, by + 3, bx + 2, by + bh - 3, 0xFF5E5E52);
        g.fill(x - 4, y - 4, x + w + 4, y + h + 4, 0xFF0B0B09);        // dark bezel around the glass
        g.renderOutline(x - 4, y - 4, w + 8, h + 8, 0xFF24241E);
        for (int[] b : new int[][]{{bx + 5, by + 3}, {bx + bw - 8, by + 3}, {bx + 5, by + bh - 6}, {bx + bw - 8, by + bh - 6}}) g.fill(b[0], b[1], b[0] + 3, b[1] + 3, 0xFF8A8A78);
        g.drawString(mc.font, "PIP-BOY 3000", x + 2, by + 1, 0xFF8A8A78, false);
        int kx = x + w + m + e / 2 - 3;
        knob(g, kx, y + 22, 9);
        knob(g, kx, y + 56, 7);
        knob(g, kx, y + 82, 7);
        knob(g, kx, y + h - 40, 11);
        g.fill(kx - 3, y + 110, kx + 3, y + h - 70, 0xFF1B1B17);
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
