package zaia.godench;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.model.BookModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BeaconRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.blockentity.EnchantTableRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/**
 * Animated altar: five books orbit and bob around the block, the runes pulse (full-bright glow pass), a crystal spins above
 * the pedestal and a purple beam rises from it.
 */
public class GodEnchantedRenderer implements BlockEntityRenderer<GodEnchantedBE> {
    private static final ResourceLocation GLOW = new ResourceLocation(GodEnchanted.ID, "textures/block/glow.png");
    private static final ResourceLocation ORB = new ResourceLocation(GodEnchanted.ID, "textures/block/orb.png");
    private static final int BOOKS = 5;
    private static final net.minecraft.resources.ResourceLocation BOOK_TEX = new net.minecraft.resources.ResourceLocation("godench", "textures/entity/altar_book.png");
    private final BookModel book;

    public GodEnchantedRenderer(BlockEntityRendererProvider.Context ctx) {
        this.book = new BookModel(ctx.bakeLayer(ModelLayers.BOOK));
    }

    @Override
    public void render(GodEnchantedBE be, float pt, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        long gt = be.getLevel() == null ? 0 : be.getLevel().getGameTime();
        float t = gt + pt;
        float pulse = 0.65f + 0.35f * Mth.sin(t * 0.12f);

        renderRunes(ps, buf, pulse);
        renderBooks(ps, buf, t, pulse);
        renderOrb(ps, buf, t, pulse);

        ps.pushPose();
        ps.translate(0, 1.2, 0);   // renderBeaconBeam already shifts by (0.5, 0, 0.5)
        BeaconRenderer.renderBeaconBeam(ps, buf, BeaconRenderer.BEAM_LOCATION, pt, 1.0f, gt, 0, 3,
                new float[]{0.68f, 0.3f, 1.0f}, 0.07f, 0.13f);
        ps.popPose();
    }

    /** full-bright rune overlay on the four sides of the base (11/16 high), pulsing */
    private void renderRunes(PoseStack ps, MultiBufferSource buf, float pulse) {
        VertexConsumer vc = buf.getBuffer(RenderType.eyes(GLOW));
        PoseStack.Pose pose = ps.last();
        float e = 0.003f, h = 11f / 16f, a = pulse;
        // north (z=0), south (z=1), west (x=0), east (x=1); counter-clockwise seen from outside
        quad(vc, pose, 1, 0, -e, 0, 0, -e, 0, h, -e, 1, h, -e, 0, 0, -1, a);
        quad(vc, pose, 0, 0, 1 + e, 1, 0, 1 + e, 1, h, 1 + e, 0, h, 1 + e, 0, 0, 1, a);
        quad(vc, pose, -e, 0, 0, -e, 0, 1, -e, h, 1, -e, h, 0, -1, 0, 0, a);
        quad(vc, pose, 1 + e, 0, 1, 1 + e, 0, 0, 1 + e, h, 0, 1 + e, h, 1, 1, 0, 0, a);
    }

    private void renderBooks(PoseStack ps, MultiBufferSource buf, float t, float pulse) {
        VertexConsumer vc = buf.getBuffer(RenderType.entitySolid(BOOK_TEX));
        for (int i = 0; i < BOOKS; i++) {
            float a = t * 0.035f + i * Mth.TWO_PI / BOOKS;
            float r = 0.95f + 0.05f * Mth.sin(t * 0.05f + i);
            float y = 1.25f + 0.14f * Mth.sin(t * 0.07f + i * 1.7f) + 0.10f * (i % 2);
            ps.pushPose();
            ps.translate(0.5 + Mth.cos(a) * r, y + 0.1, 0.5 + Mth.sin(a) * r);
            ps.scale(0.6f, 0.6f, 0.6f);
            ps.mulPose(Axis.YP.rotation(-a - Mth.HALF_PI));
            ps.mulPose(Axis.ZP.rotationDegrees(78f));
            ps.mulPose(Axis.XP.rotationDegrees(8f * Mth.sin(t * 0.09f + i)));
            float flip = Mth.frac(t * 0.01f + i * 0.37f) * 1.4f;
            book.setupAnim(t * 0.1f + i * 3f, Mth.clamp(flip, 0f, 1f), Mth.clamp(flip - 0.2f, 0f, 1f), 1.15f);
            book.render(ps, vc, LightTexture.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, 0.82f + 0.18f * pulse, 0.82f + 0.18f * pulse, 0.9f + 0.1f * pulse, 1f);
            ps.popPose();
        }
    }

    private void renderOrb(PoseStack ps, MultiBufferSource buf, float t, float pulse) {
        VertexConsumer vc = buf.getBuffer(RenderType.eyes(ORB));
        ps.pushPose();
        ps.translate(0.5, 1.16 + 0.05 * Mth.sin(t * 0.08f), 0.5);
        ps.mulPose(Axis.YP.rotationDegrees(t * 3f));
        ps.mulPose(Axis.XP.rotationDegrees(45f));
        ps.mulPose(Axis.ZP.rotationDegrees(45f));
        float s = 0.11f + 0.015f * pulse;
        PoseStack.Pose p = ps.last();
        float a = 0.9f;
        quad(vc, p, -s, -s, -s, -s, s, -s, s, s, -s, s, -s, -s, 0, 0, -1, a);
        quad(vc, p, s, -s, s, s, s, s, -s, s, s, -s, -s, s, 0, 0, 1, a);
        quad(vc, p, -s, -s, s, -s, s, s, -s, s, -s, -s, -s, -s, -1, 0, 0, a);
        quad(vc, p, s, -s, -s, s, s, -s, s, s, s, s, -s, s, 1, 0, 0, a);
        quad(vc, p, -s, s, -s, -s, s, s, s, s, s, s, s, -s, 0, 1, 0, a);
        quad(vc, p, -s, -s, s, -s, -s, -s, s, -s, -s, s, -s, s, 0, -1, 0, a);
        ps.popPose();
    }

    private static void quad(VertexConsumer vc, PoseStack.Pose pose,
                             float x1, float y1, float z1, float x2, float y2, float z2,
                             float x3, float y3, float z3, float x4, float y4, float z4,
                             float nx, float ny, float nz, float alpha) {
        // corners 1,2 are the bottom edge and 3,4 the top edge; the side texture's rune area is rows 5..15
        float vt = 5f / 16f;
        vert(vc, pose, x1, y1, z1, 1, 1, nx, ny, nz, alpha);
        vert(vc, pose, x2, y2, z2, 0, 1, nx, ny, nz, alpha);
        vert(vc, pose, x3, y3, z3, 0, vt, nx, ny, nz, alpha);
        vert(vc, pose, x4, y4, z4, 1, vt, nx, ny, nz, alpha);
    }

    private static void vert(VertexConsumer vc, PoseStack.Pose pose, float x, float y, float z, float u, float v,
                             float nx, float ny, float nz, float a) {
        vc.vertex(pose.pose(), x, y, z).color(1f, 1f, 1f, a).uv(u, v).overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT).normal(pose.normal(), nx, ny, nz).endVertex();
    }
}
