package zaia.pipboy;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Third person (F5): the Pip-Boy on the chosen forearm of your own character. */
public final class WristLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    public WristLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> p) { super(p); }

    @Override
    public void render(PoseStack ps, MultiBufferSource buf, int light, AbstractClientPlayer pl, float a, float b, float c, float d, float e, float f) {
        if (pl != Minecraft.getInstance().player || !PipConfig.WRIST.get()) return;
        HumanoidArm w = Wrist.arm();
        if (w == null) return;
        boolean right = w == HumanoidArm.RIGHT;
        ps.pushPose();
        (right ? getParentModel().rightArm : getParentModel().leftArm).translateAndRotate(ps);
        Wrist.draw(ps, buf, light, right, false);
        ps.popPose();
    }

    @Mod.EventBusSubscriber(modid = "pipboy", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.MOD)
    public static final class Reg {
        @SubscribeEvent
        @SuppressWarnings({"unchecked", "rawtypes"})
        public static void layers(EntityRenderersEvent.AddLayers e) {
            for (String s : new String[]{"default", "slim"}) {
                var r = e.getSkin(s);
                if (r instanceof net.minecraft.client.renderer.entity.player.PlayerRenderer pr) pr.addLayer(new WristLayer(pr));
            }
        }
    }
}
