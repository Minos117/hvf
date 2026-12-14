package zaia.aim;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.attachment.AttachmentType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/** ZAIA Red Mark scope: while aiming with it, living things in direct line of sight get a red glow layer. No lock-on, no wall hack. */
@Mod.EventBusSubscriber(modid = "zaiaaim", value = Dist.CLIENT)
public final class RedMark {
    public static final ResourceLocation SCOPE = new ResourceLocation("zaia", "aim_redmark");
    public static final ResourceLocation HOT = new ResourceLocation("zaia", "aim_thermal_hot"), NIGHT = new ResourceLocation("zaia", "aim_thermal");
    private static final java.util.Map<Integer, float[]> MARKED = new ConcurrentHashMap<>();

    @SubscribeEvent
    public static void onTick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        MARKED.clear();
        if (mc.player == null || mc.level == null) return;
        IGun gun = IGun.getIGunOrNull(mc.player.getMainHandItem());
        if (gun == null) return;
        ResourceLocation sc = gun.getAttachmentId(mc.player.getMainHandItem(), AttachmentType.SCOPE);
        float[] col = SCOPE.equals(sc) ? new float[]{1f, 0.08f, 0.08f, 0.8f} : HOT.equals(sc) ? new float[]{1f, 1f, 1f, 0.75f} : NIGHT.equals(sc) ? new float[]{0.85f, 1f, 0.85f, 0.55f} : null;
        if (col == null) return;
        if (!IGunOperator.fromLivingEntity(mc.player).getSynIsAiming()) return;
        for (LivingEntity l : mc.level.getEntitiesOfClass(LivingEntity.class, mc.player.getBoundingBox().inflate(96),
                x -> x != mc.player && x.isAlive() && !x.isInvisible() && !(x instanceof ArmorStand))) {
            if (mc.player.hasLineOfSight(l)) MARKED.put(l.getId(), col);
        }
    }

    @Mod.EventBusSubscriber(modid = "zaiaaim", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class ModBus {
    @SuppressWarnings({"unchecked", "rawtypes"})
    @SubscribeEvent
    public static void onLayers(EntityRenderersEvent.AddLayers e) {
        for (String skin : e.getSkins()) {
            EntityRenderer<?> r = e.getSkin(skin);
            if (r instanceof LivingEntityRenderer lr) lr.addLayer(new Glow(lr));
        }
        for (EntityType<?> t : net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getValues()) {
            try {
                EntityRenderer<?> r = e.getRenderer((EntityType) t);
                if (r instanceof LivingEntityRenderer lr && !(r instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer)) lr.addLayer(new Glow(lr));
            } catch (Throwable ignored) { }
        }
    }
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    static final class Glow extends RenderLayer {
        private final LivingEntityRenderer parent;
        Glow(LivingEntityRenderer p) { super(p); parent = p; }

        @Override
        public void render(PoseStack ps, MultiBufferSource buf, int light, net.minecraft.world.entity.Entity ent, float a, float b, float pt, float c, float d, float f) {
            float[] mc4 = MARKED.get(ent.getId());
            if (mc4 == null || !(ent instanceof LivingEntity le)) return;
            try {
                EntityModel m = (EntityModel) parent.getModel();
                m.renderToBuffer(ps, buf.getBuffer(RenderType.eyes(parent.getTextureLocation(le))), 0xF000F0, OverlayTexture.NO_OVERLAY, mc4[0], mc4[1], mc4[2], mc4[3]);
            } catch (Throwable ignored) { }
        }
    }
}
