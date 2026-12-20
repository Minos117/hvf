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
    private static final String V = "5";
    public static final SimpleChannel CH = NetworkRegistry.newSimpleChannel(new ResourceLocation("specialvats", "main"), () -> V, V::equals, V::equals);

    public static void init() {
        CH.registerMessage(0, Sync.class, Sync::enc, Sync::dec, Sync::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(1, Confirm.class, Confirm::enc, Confirm::dec, Confirm::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(2, Ap.class, Ap::enc, Ap::dec, Ap::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(3, Buy.class, Buy::enc, Buy::dec, Buy::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(4, VatsEnter.class, VatsEnter::enc, VatsEnter::dec, VatsEnter::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(5, VatsExec.class, VatsExec::enc, VatsExec::dec, VatsExec::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(6, VatsStep.class, VatsStep::enc, VatsStep::dec, VatsStep::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(7, VatsEnd.class, VatsEnd::enc, VatsEnd::dec, VatsEnd::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(9, Rad.class, Rad::enc, Rad::dec, Rad::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(8, VatsShot.class, VatsShot::enc, VatsShot::dec, VatsShot::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(10, SleepOpen.class, SleepOpen::enc, SleepOpen::dec, SleepOpen::handle, Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(12, HolsterKey.class, HolsterKey::enc, HolsterKey::dec, HolsterKey::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(11, SleepDo.class, SleepDo::enc, SleepDo::dec, SleepDo::handle, Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    /** server -> client: open the "how many hours" screen */
    public record SleepOpen(net.minecraft.core.BlockPos pos) {
        static void enc(SleepOpen m, FriendlyByteBuf b) { b.writeBlockPos(m.pos); }
        static SleepOpen dec(FriendlyByteBuf b) { return new SleepOpen(b.readBlockPos()); }
        static void handle(SleepOpen m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> SleepClient::open));
            c.get().setPacketHandled(true);
        }
    }

    /** client -> server: C key, put both hands away / take them back */
    public record HolsterKey() {
        static void enc(HolsterKey m, FriendlyByteBuf b) { }
        static HolsterKey dec(FriendlyByteBuf b) { return new HolsterKey(); }
        static void handle(HolsterKey m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> { ServerPlayer p = c.get().getSender(); if (p != null) Holster.toggle(p); });
            c.get().setPacketHandled(true);
        }
    }
    public static void holster() { CH.sendToServer(new HolsterKey()); }

    /** client -> server: sleep this many hours */
    public record SleepDo(int hours) {
        static void enc(SleepDo m, FriendlyByteBuf b) { b.writeVarInt(m.hours); }
        static SleepDo dec(FriendlyByteBuf b) { return new SleepDo(b.readVarInt()); }
        static void handle(SleepDo m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> { ServerPlayer p = c.get().getSender(); if (p != null) Sleep.sleep(p, m.hours); });
            c.get().setPacketHandled(true);
        }
    }

    /** server -> client: whole state; open=true makes the client show the setup screen */
    public static void sync(ServerPlayer p, boolean open) {
        SpecialData d = SpecialData.of(p);
        if (d == null) return;
        d.sentAp = d.ap;
        CH.send(PacketDistributor.PLAYER.with(() -> p), new Sync(d.v.clone(), d.ranks.clone(), d.locked, open, d.level, d.xp, d.points, d.ap));
    }

    public static void sendRad(ServerPlayer p, int rad) { CH.send(PacketDistributor.PLAYER.with(() -> p), new Rad(rad)); }

    public static void sendAp(ServerPlayer p, SpecialData d) {
        d.sentAp = d.ap;
        CH.send(PacketDistributor.PLAYER.with(() -> p), new Ap(d.ap));
    }

    public static void vatsStep(ServerPlayer p, int target, int part, int index, int total) {
        CH.send(PacketDistributor.PLAYER.with(() -> p), new VatsStep(target, part, index, total));
    }

    public static void vatsShot(ServerPlayer p) {
        CH.send(PacketDistributor.PLAYER.with(() -> p), new VatsShot());
    }

    public static void vatsEnd(ServerPlayer p) {
        CH.send(PacketDistributor.PLAYER.with(() -> p), new VatsEnd());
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

    public record Rad(int rad) {
        static void enc(Rad m, FriendlyByteBuf b) { b.writeVarInt(m.rad); }
        static Rad dec(FriendlyByteBuf b) { return new Rad(b.readVarInt()); }
        static void handle(Rad m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.data.rad = m.rad));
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

    public record VatsStep(int target, int part, int index, int total) {
        static void enc(VatsStep m, FriendlyByteBuf b) { b.writeVarInt(m.target); b.writeVarInt(m.part); b.writeVarInt(m.index); b.writeVarInt(m.total); }
        static VatsStep dec(FriendlyByteBuf b) { return new VatsStep(b.readVarInt(), b.readVarInt(), b.readVarInt(), b.readVarInt()); }
        static void handle(VatsStep m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.onStep(m.target, m.part, m.index, m.total)));
            c.get().setPacketHandled(true);
        }
    }

    public record VatsShot() {
        static void enc(VatsShot m, FriendlyByteBuf b) { }
        static VatsShot dec(FriendlyByteBuf b) { return new VatsShot(); }
        static void handle(VatsShot m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ClientHooks::onShot));
            c.get().setPacketHandled(true);
        }
    }

    public record VatsEnd() {
        static void enc(VatsEnd m, FriendlyByteBuf b) { }
        static VatsEnd dec(FriendlyByteBuf b) { return new VatsEnd(); }
        static void handle(VatsEnd m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> ClientHooks::onEnd));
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

    /** client -> server: enter (true) or leave (false) VATS selection */
    public record VatsEnter(boolean enter) {
        static void enc(VatsEnter m, FriendlyByteBuf b) { b.writeBoolean(m.enter); }
        static VatsEnter dec(FriendlyByteBuf b) { return new VatsEnter(b.readBoolean()); }
        static void handle(VatsEnter m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> {
                ServerPlayer p = c.get().getSender();
                if (p == null) return;
                if (m.enter) Vats.enter(p); else Vats.exit(p);
            });
            c.get().setPacketHandled(true);
        }
    }

    /** client -> server: the queued shots (target entity id + body part), fired in order */
    public record VatsExec(int[] targets, int[] parts) {
        static void enc(VatsExec m, FriendlyByteBuf b) { b.writeVarIntArray(m.targets); b.writeVarIntArray(m.parts); }
        static VatsExec dec(FriendlyByteBuf b) { return new VatsExec(b.readVarIntArray(), b.readVarIntArray()); }
        static void handle(VatsExec m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> {
                ServerPlayer p = c.get().getSender();
                if (p != null) Vats.exec(p, m.targets, m.parts);
            });
            c.get().setPacketHandled(true);
        }
    }
}
