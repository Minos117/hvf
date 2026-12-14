package zaia.aim;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

/** Tells the shooter's client that a ZAIA bullet hit something. */
public final class Net {
    private static final String V = "1";
    public static final SimpleChannel CH = NetworkRegistry.newSimpleChannel(
            new ResourceLocation("zaiaaim", "main"), () -> V, V::equals, V::equals);

    public static void init() {
        CH.messageBuilder(Hit.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((m, b) -> {})
                .decoder(b -> new Hit())
                .consumerMainThread((m, ctx) -> {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ClientHud::showHit);
                    ctx.get().setPacketHandled(true);
                })
                .add();
    }

    public static void sendHit(ServerPlayer p) {
        CH.send(PacketDistributor.PLAYER.with(() -> p), new Hit());
    }

    public static final class Hit {}
}
