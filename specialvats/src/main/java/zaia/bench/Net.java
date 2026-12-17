package zaia.bench;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class Net {
    private static final String V = "1";
    public static final SimpleChannel CH = NetworkRegistry.newSimpleChannel(new ResourceLocation(Bench.ID, "main"), () -> V, V::equals, V::equals);

    public record Cnt(ResourceLocation id, int n) { }
    public record Open(BlockPos origin, int radius, List<ResourceLocation> ids, List<ResourceLocation> others) { }
    public record Query(BlockPos origin, ResourceLocation id, int units) { }
    public record Craft(BlockPos origin, ResourceLocation id, int units) { }
    public record Detail(ResourceLocation id, int units, int max, List<Cnt> steps, List<Cnt> uses, List<Cnt> extra) { }

    static void wl(FriendlyByteBuf b, List<Cnt> l) { b.writeVarInt(l.size()); for (Cnt c : l) { b.writeResourceLocation(c.id()); b.writeVarInt(c.n()); } }
    static List<Cnt> rl(FriendlyByteBuf b) {
        int n = Math.min(b.readVarInt(), 512);
        List<Cnt> l = new ArrayList<>();
        for (int i = 0; i < n; i++) l.add(new Cnt(b.readResourceLocation(), b.readVarInt()));
        return l;
    }

    public static void init() {
        CH.registerMessage(0, Open.class, (m, b) -> { b.writeBlockPos(m.origin()); b.writeVarInt(m.radius()); b.writeVarInt(m.ids().size()); for (ResourceLocation r : m.ids()) b.writeResourceLocation(r); b.writeVarInt(m.others().size()); for (ResourceLocation r : m.others()) b.writeResourceLocation(r); },
            b -> { BlockPos o = b.readBlockPos(); int rad = b.readVarInt(); int n = Math.min(b.readVarInt(), 20000); List<ResourceLocation> l = new ArrayList<>(); for (int i = 0; i < n; i++) l.add(b.readResourceLocation()); int n2 = Math.min(b.readVarInt(), 20000); List<ResourceLocation> l2 = new ArrayList<>(); for (int i = 0; i < n2; i++) l2.add(b.readResourceLocation()); return new Open(o, rad, l, l2); },
            (m, c) -> { c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.open(m))); c.get().setPacketHandled(true); },
            Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(1, Query.class, (m, b) -> { b.writeBlockPos(m.origin()); b.writeResourceLocation(m.id()); b.writeInt(m.units()); },
            b -> new Query(b.readBlockPos(), b.readResourceLocation(), b.readInt()),
            (m, c) -> { c.get().enqueueWork(() -> { ServerPlayer p = c.get().getSender(); if (p != null && Service.valid(p, m.origin())) toClient(p, Service.detail(p, m.origin(), m.id(), m.units())); }); c.get().setPacketHandled(true); },
            Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(2, Craft.class, (m, b) -> { b.writeBlockPos(m.origin()); b.writeResourceLocation(m.id()); b.writeInt(m.units()); },
            b -> new Craft(b.readBlockPos(), b.readResourceLocation(), b.readInt()),
            (m, c) -> { c.get().enqueueWork(() -> { ServerPlayer p = c.get().getSender(); if (p != null && Service.valid(p, m.origin())) Service.craft(p, m.origin(), m.id(), m.units()); }); c.get().setPacketHandled(true); },
            Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(3, Detail.class, (m, b) -> { b.writeResourceLocation(m.id()); b.writeVarInt(m.units()); b.writeVarInt(m.max()); wl(b, m.steps()); wl(b, m.uses()); wl(b, m.extra()); },
            b -> new Detail(b.readResourceLocation(), b.readVarInt(), b.readVarInt(), rl(b), rl(b), rl(b)),
            (m, c) -> { c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.detail(m))); c.get().setPacketHandled(true); },
            Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(4, PipOpen.class, (m, b) -> { }, b -> new PipOpen(),
            (m, c) -> { c.get().enqueueWork(() -> { ServerPlayer p = c.get().getSender(); if (p != null) Service.open(p, p.blockPosition()); }); c.get().setPacketHandled(true); },
            Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    public record PipOpen() { }

    public static void toClient(ServerPlayer p, Object msg) { CH.send(PacketDistributor.PLAYER.with(() -> p), msg); }

    private Net() { }
}
