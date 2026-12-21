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
    public static volatile float curWeight, maxWeight, stashWeight;
    /** client copy of the six limb conditions (see Limb) */
    public static volatile float[] limbs = {100, 100, 100, 100, 100, 100};

    public static void init() {
        CH.registerMessage(0, Weight.class, Weight::enc, Weight::dec, Weight::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(1, Find.class, (m, b) -> { b.writeVarInt(m.kind()); b.writeUtf(m.id(), 256); },
            b -> new Find(b.readVarInt(), b.readUtf(256)),
            (m, c) -> { c.get().enqueueWork(() -> { ServerPlayer p = c.get().getSender(); if (p != null) Finder.search(p, m.kind(), m.id()); }); c.get().setPacketHandled(true); },
            Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(2, Result.class, (m, b) -> { b.writeVarInt(m.kind()); b.writeUtf(m.id(), 256); b.writeVarInt(m.code()); b.writeInt(m.x()); b.writeInt(m.z()); b.writeUtf(m.dim(), 256); },
            b -> new Result(b.readVarInt(), b.readUtf(256), b.readVarInt(), b.readInt(), b.readInt(), b.readUtf(256)),
            (m, c) -> { c.get().enqueueWork(() -> net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> FindClient.onResult(m.kind(), m.id(), m.code(), m.x(), m.z(), m.dim()))); c.get().setPacketHandled(true); },
            Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(3, Structs.class, (m, b) -> { b.writeVarInt(m.ids().size()); for (String i : m.ids()) b.writeUtf(i, 256); },
            b -> { int n = Math.min(b.readVarInt(), 4096); java.util.List<String> l = new java.util.ArrayList<>(); for (int i = 0; i < n; i++) l.add(b.readUtf(256)); return new Structs(l); },
            (m, c) -> { c.get().enqueueWork(() -> net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> FindClient.structs = m.ids())); c.get().setPacketHandled(true); },
            Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(4, Peek.Req.class, Peek::enc, Peek::decReq,
            (m, c) -> { c.get().enqueueWork(() -> { ServerPlayer p = c.get().getSender(); if (p != null) Peek.reply(p, m.pos()); }); c.get().setPacketHandled(true); },
            Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(5, Peek.Res.class, Peek::encRes, Peek::decRes,
            (m, c) -> { c.get().enqueueWork(() -> net.minecraftforge.fml.DistExecutor.unsafeRunWhenOn(net.minecraftforge.api.distmarker.Dist.CLIENT, () -> () -> Peek.onRes(m))); c.get().setPacketHandled(true); },
            Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(6, Peek.Take.class, Peek::encTake, Peek::decTake,
            (m, c) -> { c.get().enqueueWork(() -> { ServerPlayer p = c.get().getSender(); if (p != null) Peek.take(p, m.pos(), m.slot()); }); c.get().setPacketHandled(true); },
            Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(7, LimbSync.class, (m, b) -> { for (float f : m.v()) b.writeFloat(f); },
            b -> { float[] v = new float[Limb.N]; for (int i = 0; i < Limb.N; i++) v[i] = b.readFloat(); return new LimbSync(v); },
            (m, c) -> { c.get().enqueueWork(() -> limbs = m.v()); c.get().setPacketHandled(true); },
            Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(8, Treat.class, (m, b) -> b.writeVarInt(m.part()), b -> new Treat(b.readVarInt()),
            (m, c) -> { c.get().enqueueWork(() -> { ServerPlayer p = c.get().getSender(); if (p != null) Limb.treat(p, m.part()); }); c.get().setPacketHandled(true); },
            Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    public record LimbSync(float[] v) {}
    public record Treat(int part) {}
    public static void limbs(ServerPlayer p, float[] a) { CH.send(PacketDistributor.PLAYER.with(() -> p), new LimbSync(a.clone())); }

    public static void toClient(ServerPlayer p, Object msg) { CH.send(PacketDistributor.PLAYER.with(() -> p), msg); }

    public record Find(int kind, String id) {}
    public record Result(int kind, String id, int code, int x, int z, String dim) {}
    public record Structs(java.util.List<String> ids) {}

    public static void send(ServerPlayer p, float cur, float max, float stash) {
        CH.send(PacketDistributor.PLAYER.with(() -> p), new Weight(cur, max, stash));
    }

    /** cur = everything carried (inventory + stash); stash = the stash part of it */
    public record Weight(float cur, float max, float stash) {
        void enc(FriendlyByteBuf b) { b.writeFloat(cur); b.writeFloat(max); b.writeFloat(stash); }
        static Weight dec(FriendlyByteBuf b) { return new Weight(b.readFloat(), b.readFloat(), b.readFloat()); }
        void handle(Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> { curWeight = cur; maxWeight = max; stashWeight = stash; });
            c.get().setPacketHandled(true);
        }
    }
}
