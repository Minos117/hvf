package zaia.pokeball;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;

/** draws the captured mob standing on the plot, swinging its tool while the station works */
public class StationRenderer implements BlockEntityRenderer<StationBE> {
    public StationRenderer(BlockEntityRendererProvider.Context c) { }

    @Override public boolean shouldRenderOffScreen(StationBE be) { return true; }
    @Override public int getViewDistance() { return 48; }

    private static Entity mob(StationBE be) {
        CompoundTag tag = StationBE.mobTag(be.clientBall);
        if (tag == null) { be.clientMob = null; be.clientMobHash = 0; be.clientMobFailed = false; return null; }
        int h = tag.hashCode();
        if (h == be.clientMobHash) return be.clientMobFailed ? null : be.clientMob;
        be.clientMobHash = h; be.clientMobFailed = false;
        CompoundTag t = tag.copy();
        t.remove("Passengers");
        be.clientMob = EntityType.create(t, be.getLevel()).orElse(null);
        if (be.clientMob == null) { be.clientMobFailed = true; return null; }
        if (be.clientMob instanceof Mob m) {
            m.setNoAi(true);
            m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(be.kind().tool));
        }
        be.clientMob.setPos(be.getBlockPos().getX() + 0.5, be.getBlockPos().getY(), be.getBlockPos().getZ() + 0.5);
        return be.clientMob;
    }

    @Override
    public void render(StationBE be, float pt, PoseStack ps, MultiBufferSource buf, int light, int overlay) {
        Entity e = mob(be);
        if (e == null || be.getLevel() == null) return;
        Kind k = be.kind();
        int r = be.rot();
        double[] p = Kind.rot(r, k.mobX, k.mobZ), t = Kind.rot(r, k.lookX, k.lookZ);
        float yaw = (float) Math.toDegrees(Math.atan2(-(t[0] - p[0]), t[1] - p[1]));
        long gt = be.getLevel().getGameTime();
        e.tickCount = (int) gt;
        e.setYRot(yaw); e.yRotO = yaw; e.setXRot(be.clientWorking ? 25 : 0); e.xRotO = e.getXRot();
        if (e instanceof LivingEntity le) {
            le.yBodyRot = le.yBodyRotO = yaw;
            le.yHeadRot = le.yHeadRotO = yaw;
            float ph = be.clientWorking ? ((gt % 16) + pt) / 16f : 0f;
            le.attackAnim = le.oAttackAnim = ph;
            le.swinging = be.clientWorking;
        }
        float s = Math.min(1f, Math.min(1.15f / Math.max(0.1f, e.getBbHeight()), 1.0f / Math.max(0.1f, e.getBbWidth())));
        EntityRenderDispatcher d = Minecraft.getInstance().getEntityRenderDispatcher();
        ps.pushPose();
        ps.translate(p[0], 0.18, p[1]);
        ps.scale(s, s, s);
        try {
            d.setRenderShadow(false);
            d.render(e, 0, 0, 0, yaw, pt, ps, buf, light);
        } catch (Throwable x) {
            be.clientMobFailed = true;
        } finally {
            d.setRenderShadow(true);
            ps.popPose();
        }
    }
}
