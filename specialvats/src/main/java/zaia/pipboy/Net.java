package zaia.pipboy;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;
import java.util.function.Supplier;

public final class Net {
    private static final String V = "1";
    public static final SimpleChannel CH = NetworkRegistry.newSimpleChannel(new ResourceLocation("pipboy", "main"), () -> V, V::equals, V::equals);
    /** client side copy of the last weight sent by the server (touched only on the client thread) */
    public static volatile float curWeight, maxWeight;

    public static void init() {
        CH.registerMessage(0, Weight.class, Weight::enc, Weight::dec, Weight::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    public static void send(ServerPlayer p, float cur, float max) {
        CH.send(PacketDistributor.PLAYER.with(() -> p), new Weight(cur, max));
    }

    public record Weight(float cur, float max) {
        void enc(FriendlyByteBuf b) { b.writeFloat(cur); b.writeFloat(max); }
        static Weight dec(FriendlyByteBuf b) { return new Weight(b.readFloat(), b.readFloat()); }
        void handle(Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> { curWeight = cur; maxWeight = max; });
            c.get().setPacketHandled(true);
        }
    }
}
