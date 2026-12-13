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
    private static final String V = "2";
    public static final SimpleChannel CH = NetworkRegistry.newSimpleChannel(new ResourceLocation("specialvats", "main"), () -> V, V::equals, V::equals);

    public static void init() {
        CH.registerMessage(0, Sync.class, Sync::enc, Sync::dec, Sync::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(1, Confirm.class, Confirm::enc, Confirm::dec, Confirm::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(2, Ap.class, Ap::enc, Ap::dec, Ap::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(3, Buy.class, Buy::enc, Buy::dec, Buy::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(4, VatsSet.class, VatsSet::enc, VatsSet::dec, VatsSet::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(5, VatsAck.class, VatsAck::enc, VatsAck::dec, VatsAck::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    /** server -> client: whole state; open=true makes the client show the setup screen */
    public static void sync(ServerPlayer p, boolean open) {
        SpecialData d = SpecialData.of(p);
        if (d == null) return;
        d.sentAp = d.ap;
        CH.send(PacketDistributor.PLAYER.with(() -> p), new Sync(d.v.clone(), d.ranks.clone(), d.locked, open, d.level, d.xp, d.points, d.ap));
    }

    public static void sendAp(ServerPlayer p, SpecialData d) {
        d.sentAp = d.ap;
        CH.send(PacketDistributor.PLAYER.with(() -> p), new Ap(d.ap));
    }

    public static void vatsAck(ServerPlayer p, int target, int part) {
        CH.send(PacketDistributor.PLAYER.with(() -> p), new VatsAck(target, part));
    }

    private static void client(Supplier<NetworkEvent.Context> c, Runnable r) {
        c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> r));
        c.get().setPacketHandled(true);
    }

    public record Sync(int[] v, int[] ranks, boolean locked, boolean open, int level, int xp, int points, float ap) {
        static void enc(Sync m, FriendlyByteBuf b) {
            b.writeVarIntArray(m.v); b.writeVarIntArray(m.ranks); b.writeBoolean(m.locked); b.writeBoolean(m.open);
            b.writeVarInt(m.level); b.writeVarInt(m.xp); b.writeVarInt(m.points); b.writeFloat(m.ap);
        }
        static Sync dec(FriendlyByteBuf b) {
            return new Sync(b.readVarIntArray(), b.readVarIntArray(), b.readBoolean(), b.readBoolean(), b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readFloat());
        }
        static void handle(Sync m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.onSync(m)));
            c.get().setPacketHandled(true);
        }
    }

    public record Ap(float ap) {
        static void enc(Ap m, FriendlyByteBuf b) { b.writeFloat(m.ap); }
        static Ap dec(FriendlyByteBuf b) { return new Ap(b.readFloat()); }
        static void handle(Ap m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.data.ap = m.ap));
            c.get().setPacketHandled(true);
        }
    }

    public record VatsAck(int target, int part) {
        static void enc(VatsAck m, FriendlyByteBuf b) { b.writeVarInt(m.target + 1); b.writeVarInt(m.part); }
        static VatsAck dec(FriendlyByteBuf b) { return new VatsAck(b.readVarInt() - 1, b.readVarInt()); }
        static void handle(VatsAck m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.onVats(m.target, m.part)));
            c.get().setPacketHandled(true);
        }
    }

    /** client -> server: chosen SPECIAL values */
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
                Progress.apply(p);
                sync(p, false);
            });
            c.get().setPacketHandled(true);
        }
    }

    /** client -> server: spend one perk point */
    public record Buy(int perk) {
        static void enc(Buy m, FriendlyByteBuf b) { b.writeVarInt(m.perk); }
        static Buy dec(FriendlyByteBuf b) { return new Buy(b.readVarInt()); }
        static void handle(Buy m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> {
                ServerPlayer p = c.get().getSender();
                if (p != null) Progress.buy(p, m.perk);
            });
            c.get().setPacketHandled(true);
        }
    }

    /** client -> server: lock on (target >= 0) or clear (-1), with the chosen body part */
    public record VatsSet(int target, int part) {
        static void enc(VatsSet m, FriendlyByteBuf b) { b.writeVarInt(m.target + 1); b.writeVarInt(m.part); }
        static VatsSet dec(FriendlyByteBuf b) { return new VatsSet(b.readVarInt() - 1, b.readVarInt()); }
        static void handle(VatsSet m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> {
                ServerPlayer p = c.get().getSender();
                if (p != null) Vats.set(p, m.target, m.part);
            });
            c.get().setPacketHandled(true);
        }
    }
}
