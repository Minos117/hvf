package zaia.bench;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import org.joml.Matrix3f;
import org.joml.Matrix4f;

/** Draws the 2x1 chest from plain boxes; the lid hinges at the back edge. Texture regions (64x64): wood (0,0) metal (32,0) brass (0,32), each 32x32. */
public class VaultRenderer implements BlockEntityRenderer<VaultBE> {
    static final ResourceLocation TEX = new ResourceLocation(Bench.ID, "textures/block/vault.png");
    private static final int WOOD = 0, METAL = 1, BRASS = 2;

    public VaultRenderer(BlockEntityRendererProvider.Context c) { }

    @Override
    public void render(VaultBE be, float pt, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        if (be.getLevel() == null || be.getBlockState().getValue(VaultBlock.PART) != 0) return;
        Direction f = be.getBlockState().getValue(VaultBlock.FACING);
        Direction right = f.getCounterClockWise();
        float o = be.lid.getOpenness(pt);
        o = 1.0f - o; o = 1.0f - o * o * o;
        ps.pushPose();
        ps.translate(0.5 + right.getStepX() * 0.5, 0, 0.5 + right.getStepZ() * 0.5);
        ps.mulPose(Axis.YP.rotationDegrees(-f.toYRot()));
        VertexConsumer vc = buf.getBuffer(RenderType.entityCutoutNoCull(TEX));
        // base (px, local frame: x -16..16, y 0..16, z -8..8, front = +z)
        box(ps, vc, -16, 0, -8, 16, 10, 8, WOOD, light, overlay);
        box(ps, vc, -12, 0, -8.2f, -9, 10, 8.2f, METAL, light, overlay);
        box(ps, vc, 9, 0, -8.2f, 12, 10, 8.2f, METAL, light, overlay);
        // lid
        ps.pushPose();
        ps.translate(0, 10 / 16f, -8 / 16f);
        ps.mulPose(Axis.XP.rotationDegrees(-o * 100f));
        ps.translate(0, -10 / 16f, 8 / 16f);
        box(ps, vc, -16, 10, -8, 16, 15, 8, WOOD, light, overlay);
        box(ps, vc, -12, 10, -8.2f, -9, 15.2f, 8.2f, METAL, light, overlay);
        box(ps, vc, 9, 10, -8.2f, 12, 15.2f, 8.2f, METAL, light, overlay);
        box(ps, vc, -2, 8, 8, 2, 12.5f, 9.2f, BRASS, light, overlay);
        ps.popPose();
        ps.popPose();
    }

    private static void box(PoseStack ps, VertexConsumer vc, float x0, float y0, float z0, float x1, float y1, float z1, int kind, int light, int ov) {
        Matrix4f m = ps.last().pose();
        Matrix3f n = ps.last().normal();
        x0 /= 16; x1 /= 16; y0 /= 16; y1 /= 16; z0 /= 16; z1 /= 16;
        float dx = (x1 - x0) * 16, dy = (y1 - y0) * 16, dz = (z1 - z0) * 16;
        float bu = kind == METAL ? 32 : 0, bv = kind == BRASS ? 32 : 0;
        // top / bottom: dx x dz ; front/back: dx x dy ; sides: dz x dy
        q(vc, m, n, x0, y1, z1, x1, y1, z1, x1, y1, z0, x0, y1, z0, 0, 1, 0, bu, bv, dx, dz, light, ov);
        q(vc, m, n, x0, y0, z0, x1, y0, z0, x1, y0, z1, x0, y0, z1, 0, -1, 0, bu, bv, dx, dz, light, ov);
        q(vc, m, n, x0, y0, z1, x1, y0, z1, x1, y1, z1, x0, y1, z1, 0, 0, 1, bu, bv, dx, dy, light, ov);
        q(vc, m, n, x1, y0, z0, x0, y0, z0, x0, y1, z0, x1, y1, z0, 0, 0, -1, bu, bv, dx, dy, light, ov);
        q(vc, m, n, x1, y0, z1, x1, y0, z0, x1, y1, z0, x1, y1, z1, 1, 0, 0, bu, bv, dz, dy, light, ov);
        q(vc, m, n, x0, y0, z0, x0, y0, z1, x0, y1, z1, x0, y1, z0, -1, 0, 0, bu, bv, dz, dy, light, ov);
    }

    private static void q(VertexConsumer vc, Matrix4f m, Matrix3f n,
                          float ax, float ay, float az, float bx, float by, float bz, float cx, float cy, float cz, float dx, float dy, float dz,
                          float nx, float ny, float nz, float bu, float bv, float w, float h, int light, int ov) {
        float u0 = bu / 64f, v0 = bv / 64f, u1 = (bu + Math.min(32f, w)) / 64f, v1 = (bv + Math.min(32f, h)) / 64f;
        v(vc, m, n, ax, ay, az, u0, v1, nx, ny, nz, light, ov);
        v(vc, m, n, bx, by, bz, u1, v1, nx, ny, nz, light, ov);
        v(vc, m, n, cx, cy, cz, u1, v0, nx, ny, nz, light, ov);
        v(vc, m, n, dx, dy, dz, u0, v0, nx, ny, nz, light, ov);
    }

    private static void v(VertexConsumer vc, Matrix4f m, Matrix3f n, float x, float y, float z, float u, float v, float nx, float ny, float nz, int light, int ov) {
        vc.vertex(m, x, y, z).color(255, 255, 255, 255).uv(u, v).overlayCoords(ov).uvLight(light).normal(n, nx, ny, nz).endVertex();
    }
}
