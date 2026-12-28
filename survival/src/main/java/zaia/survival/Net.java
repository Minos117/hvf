package zaia.survival;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;
import java.util.function.Supplier;

public final class Net {
    private static final String V = "3";
    public static final SimpleChannel CH = NetworkRegistry.newSimpleChannel(new ResourceLocation("zaiasurvival", "main"), () -> V, V::equals, V::equals);

    public static void init() {
        CH.registerMessage(0, Sync.class, Sync::enc, Sync::dec, Sync::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(1, Drink.class, Drink::enc, Drink::dec, Drink::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    /** server -> client: body temperature, ambient temperature (both in C) and thirst 0..100 */
    public record Sync(float temp, float ambient, float thirst, String ill, int depth) {
        static void enc(Sync m, FriendlyByteBuf b) { b.writeFloat(m.temp); b.writeFloat(m.ambient); b.writeFloat(m.thirst); b.writeUtf(m.ill); b.writeVarInt(m.depth); }
        static Sync dec(FriendlyByteBuf b) { return new Sync(b.readFloat(), b.readFloat(), b.readFloat(), b.readUtf(96), b.readVarInt()); }
        static void handle(Sync m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> { ClientBody.temp = m.temp; ClientBody.ambient = m.ambient; ClientBody.thirst = m.thirst; ClientBody.ill = m.ill; ClientBody.depth = m.depth; ClientBody.seen = true; });
            c.get().setPacketHandled(true);
        }
    }

    /** client -> server: sneak + right-click with empty hands on water, drink from it */
    public record Drink(BlockPos pos) {
        static void enc(Drink m, FriendlyByteBuf b) { b.writeBlockPos(m.pos); }
        static Drink dec(FriendlyByteBuf b) { return new Drink(b.readBlockPos()); }
        static void handle(Drink m, Supplier<NetworkEvent.Context> c) {
            ServerPlayer p = c.get().getSender();
            c.get().enqueueWork(() -> { if (p != null) Body.drink(p, m.pos); });
            c.get().setPacketHandled(true);
        }
    }
}
