package zaia.bench;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;

/** shows what is on the grill: the raw item first, the cooked one for the second half */
public class CookRenderer implements BlockEntityRenderer<CookBE> {
    public CookRenderer(BlockEntityRendererProvider.Context c) { }

    @Override
    public void render(CookBE be, float pt, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        if (be.cur.isEmpty() || be.getLevel() == null) return;
        float prog = be.total <= 0 ? 0f : Math.min(1f, Math.max(0f, (be.getLevel().getGameTime() + pt - be.clientStart) / be.total));
        ItemStack show = prog < 0.5f || be.out.isEmpty() ? be.cur : be.out;
        Direction right = be.getBlockState().getValue(BenchBlock.FACING).getCounterClockWise();
        int lt = LevelRenderer.getLightColor(be.getLevel(), be.getBlockPos().above(2));
        ps.pushPose();
        ps.translate(0.5 + right.getStepX() * 0.5, 1.5625 + 0.12, 0.5 + right.getStepZ() * 0.5);
        ps.mulPose(Axis.YP.rotationDegrees((be.getLevel().getGameTime() + pt) * 2f));
        ps.mulPose(Axis.XP.rotationDegrees(90f));
        ps.scale(0.55f, 0.55f, 0.55f);
        Minecraft.getInstance().getItemRenderer().renderStatic(show, ItemDisplayContext.FIXED, lt, OverlayTexture.NO_OVERLAY, ps, buf, be.getLevel(), (int) be.getBlockPos().asLong());
        ps.popPose();
    }
}
