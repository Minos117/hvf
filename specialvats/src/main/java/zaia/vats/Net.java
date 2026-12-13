package zaia.vats;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;
import java.util.function.Supplier;

public final class Net {
    private static final String V = "1";
    public static final SimpleChannel CH = NetworkRegistry.newSimpleChannel(new ResourceLocation("specialvats", "main"), () -> V, V::equals, V::equals);

    public static void init() {
        CH.registerMessage(0, Sync.class, Sync::enc, Sync::dec, Sync::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(1, Confirm.class, Confirm::enc, Confirm::dec, Confirm::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    /** server -> client: current values; open=true makes the client show the setup screen */
    public static void sync(ServerPlayer p, boolean open) {
        SpecialData d = SpecialData.of(p);
        if (d == null) return;
        CH.send(PacketDistributor.PLAYER.with(() -> p), new Sync(d.v.clone(), d.locked, open));
    }

    public record Sync(int[] v, boolean locked, boolean open) {
        static void enc(Sync m, FriendlyByteBuf b) { b.writeVarIntArray(m.v); b.writeBoolean(m.locked); b.writeBoolean(m.open); }
        static Sync dec(FriendlyByteBuf b) { return new Sync(b.readVarIntArray(), b.readBoolean(), b.readBoolean()); }
        static void handle(Sync m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.onSync(m.v, m.locked, m.open)));
            c.get().setPacketHandled(true);
        }
    }

    /** client -> server: the player's chosen values */
    public record Confirm(int[] v) {
        static void enc(Confirm m, FriendlyByteBuf b) { b.writeVarIntArray(m.v); }
        static Confirm dec(FriendlyByteBuf b) { return new Confirm(b.readVarIntArray()); }
        static void handle(Confirm m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> {
                ServerPlayer p = c.get().getSender();
                if (p == null) return;
                SpecialData d = SpecialData.of(p);
                if (d == null) return;
                if (d.locked || !SpecialData.valid(m.v)) { sync(p, !d.locked); return; }
                System.arraycopy(m.v, 0, d.v, 0, SpecialData.COUNT);
                d.locked = true;
                sync(p, false);
            });
            c.get().setPacketHandled(true);
        }
    }
}
