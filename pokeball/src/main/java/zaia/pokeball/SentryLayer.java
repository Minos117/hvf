package zaia.pokeball;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.CrossedArmsItemLayer;
import net.minecraft.client.renderer.entity.layers.ItemInHandLayer;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.util.ObfuscationReflectionHelper;

import java.util.List;

/** mobs without arms that hold a gun get a sentry mount on their back with the gun on top, aimed where they look */
public class SentryLayer<T extends LivingEntity, M extends EntityModel<T>> extends RenderLayer<T, M> {
    public SentryLayer(RenderLayerParent<T, M> p) { super(p); }

    @Override
    public void render(PoseStack ps, MultiBufferSource buf, int light, T e, float limb, float limbAmt, float pt, float age, float headYaw, float headPitch) {
        ItemStack gun = e.getMainHandItem();
        boolean test = System.getenv("ZAIA_AUTOTEST") != null && gun.is(net.minecraft.world.item.Items.CROSSBOW);
        if (gun.isEmpty() || !(test || Guns.isGun(gun))) return;
        // the renderer may have scaled the model (slime size, babies...): undo it so the mount and gun keep their real size
        var mat = ps.last().pose();
        float k = (float) Math.sqrt(mat.m00() * mat.m00() + mat.m01() * mat.m01() + mat.m02() * mat.m02());
        if (k < 0.01f) k = 1f;
        float top = 1.501f - e.getBbHeight() / k;
        var ir = Minecraft.getInstance().getItemRenderer();
        ps.pushPose();
        ps.translate(0, top, 0);
        ps.scale(1f / k, 1f / k, 1f / k);
        // mount (model is y-up, the entity model space is y-down)
        ps.pushPose();
        ps.scale(-1, -1, 1);
        ps.mulPose(Axis.YP.rotationDegrees(-headYaw));
        ps.translate(0, 0.5, 0);   // the item renderer moves the model by -0.5 on every axis
        ir.renderStatic(new ItemStack(ZaiaPokeball.SENTRY_MOUNT.get()), ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY, ps, buf, e.level(), 0);
        ps.popPose();
        // gun on the mount head, held the same way a hand holds it
        ps.translate(0, -0.42, 0);
        ps.mulPose(Axis.YP.rotationDegrees(headYaw));
        ps.mulPose(Axis.XP.rotationDegrees(headPitch));
        ps.mulPose(Axis.XP.rotationDegrees(-90f));   // like an arm raised to aim
        ps.mulPose(Axis.XP.rotationDegrees(-90f));   // then the usual hand-to-item turn
        ps.mulPose(Axis.YP.rotationDegrees(180f));
        ps.translate(0, 0.05, 0);
        ir.renderStatic(e, gun, ItemDisplayContext.THIRD_PERSON_RIGHT_HAND, false, ps, buf, e.level(), light, OverlayTexture.NO_OVERLAY, e.getId());
        ps.popPose();
    }

    @Mod.EventBusSubscriber(modid = ZaiaPokeball.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Reg {
        @SubscribeEvent
        @SuppressWarnings({"unchecked", "rawtypes"})
        public static void layers(EntityRenderersEvent.AddLayers e) {
            for (EntityType<?> t : net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getValues()) {
                EntityRenderer<?> r;
                try { r = e.getRenderer((EntityType) t); } catch (Throwable x) { continue; }
                if (!(r instanceof LivingEntityRenderer lr)) continue;
                boolean hands = false;
                try {
                    List<?> ls = ObfuscationReflectionHelper.getPrivateValue(LivingEntityRenderer.class, lr, "f_115291_");
                    if (ls != null) for (Object o : ls) if (o instanceof ItemInHandLayer || o instanceof CrossedArmsItemLayer) { hands = true; break; }
                } catch (Throwable x) { continue; }
                if (!hands) lr.addLayer(new SentryLayer(lr));
            }
        }
    }
}
