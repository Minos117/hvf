package zaia.gadgets;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ComputeFovModifierEvent;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.client.event.RenderPlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

public final class MirageClient {
    /** Forge-bus events: orbiting swords around the player, bow-like zoom while charging. */
    @Mod.EventBusSubscriber(modid = "zaiagadgets", value = Dist.CLIENT)
    public static final class Events {
        @SubscribeEvent
        public static void onPlayer(RenderPlayerEvent.Post e) {
            Player p = e.getEntity();
            if (!MirageEvents.holding(p)) return;
            ItemStack st = new ItemStack(Reg.MIRAGE_MODEL.get());
            float time = p.tickCount + e.getPartialTick();
            PoseStack ps = e.getPoseStack();
            MultiBufferSource buf = e.getMultiBufferSource();
            for (int i = 0; i < MirageEvents.ORBIT; i++) {
                Vec3 o = MirageEvents.orbitPos(time, i);
                float a = time * 8f + i * (360f / MirageEvents.ORBIT);
                ps.pushPose();
                ps.translate(o.x, o.y, o.z);
                ps.mulPose(Axis.YP.rotationDegrees(-a));      // follow the circle
                ps.mulPose(Axis.ZP.rotationDegrees(-45f));    // blade points along the orbit direction
                ps.scale(0.8f, 0.8f, 0.8f);
                Minecraft.getInstance().getItemRenderer().renderStatic(st, ItemDisplayContext.NONE, 0xF000F0,
                        OverlayTexture.NO_OVERLAY, ps, buf, p.level(), p.getId());
                ps.popPose();
            }
        }

        @SubscribeEvent
        public static void onFov(ComputeFovModifierEvent e) {
            Player p = e.getPlayer();
            if (p.isUsingItem() && p.getUseItem().is(Reg.MIRAGE.get())) {
                float t = Math.min(p.getTicksUsingItem() / 20f, 1f);
                e.setNewFovModifier(e.getNewFovModifier() * (1f - t * t * 0.15f));
            }
        }
    }

    /** Mod-bus: renderer for the flying swords. */
    @Mod.EventBusSubscriber(modid = "zaiagadgets", bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
    public static final class Setup {
        @SubscribeEvent
        public static void renderers(EntityRenderersEvent.RegisterRenderers e) {
            e.registerEntityRenderer(Reg.SWORD.get(), SwordRenderer::new);
            e.registerEntityRenderer(Reg.DRONE.get(), DroneRenderer::new);
            e.registerEntityRenderer(Reg.FUSION_BOMB.get(), c -> new net.minecraft.client.renderer.entity.ThrownItemRenderer<>(c, 1.6f, true));
        }

        @SubscribeEvent
        public static void clientSetup(net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent e) {
            e.enqueueWork(() -> {
                net.minecraft.client.gui.screens.MenuScreens.register(Reg.DRONE_MENU.get(), DroneScreen::new);
                net.minecraft.client.gui.screens.MenuScreens.register(Reg.GENERATOR_MENU.get(), PowerScreen::new);
                net.minecraft.client.gui.screens.MenuScreens.register(Reg.CHARGER_MENU.get(), PowerScreen::new);
                net.minecraft.client.gui.screens.MenuScreens.register(Reg.ATOMIC_MENU.get(), AtomicScreen::new);
            });
        }

    }

    public static final class DroneRenderer extends EntityRenderer<DroneEntity> {
        public DroneRenderer(EntityRendererProvider.Context c) { super(c); }

        @Override
        public void render(DroneEntity en, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
            ps.pushPose();
            ps.translate(0, 0.05 + Math.sin((en.tickCount + pt) * 0.2) * 0.03, 0);
            ps.mulPose(Axis.YP.rotationDegrees(180f - Mth.lerp(pt, en.yRotO, en.getYRot())));
            ps.translate(-0.5, 0, -0.5);
            Minecraft.getInstance().getItemRenderer().renderStatic(new ItemStack(Reg.DRONE_MODEL.get()),
                    ItemDisplayContext.NONE, light, OverlayTexture.NO_OVERLAY, ps, buf, en.level(), en.getId());
            ps.popPose();
        }

        @Override
        public ResourceLocation getTextureLocation(DroneEntity en) { return TextureAtlas.LOCATION_BLOCKS; }
    }

    public static final class SwordRenderer extends EntityRenderer<SummonedSword> {
        public SwordRenderer(EntityRendererProvider.Context c) { super(c); }

        @Override
        public void render(SummonedSword en, float yaw, float pt, PoseStack ps, MultiBufferSource buf, int light) {
            ps.pushPose();
            ps.mulPose(Axis.YP.rotationDegrees(Mth.lerp(pt, en.yRotO, en.getYRot()) - 90f));
            ps.mulPose(Axis.ZP.rotationDegrees(Mth.lerp(pt, en.xRotO, en.getXRot())));
            ps.mulPose(Axis.ZP.rotationDegrees(-45f));
            ps.scale(0.9f, 0.9f, 0.9f);
            Minecraft.getInstance().getItemRenderer().renderStatic(new ItemStack(Reg.MIRAGE_MODEL.get()),
                    ItemDisplayContext.NONE, 0xF000F0, OverlayTexture.NO_OVERLAY, ps, buf, en.level(), en.getId());
            ps.popPose();
        }

        @Override
        public ResourceLocation getTextureLocation(SummonedSword en) { return TextureAtlas.LOCATION_BLOCKS; }
    }
}
