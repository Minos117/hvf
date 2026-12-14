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
        initIdroid();
    }

    // ---- iDroid scanner
    public static void initIdroid() {
        CH.messageBuilder(Search.class, 1, NetworkDirection.PLAY_TO_SERVER)
                .encoder((m, b) -> { b.writeVarInt(m.kind()); b.writeUtf(m.id(), 256); })
                .decoder(b -> new Search(b.readVarInt(), b.readUtf(256)))
                .consumerMainThread((m, ctx) -> {
                    ServerPlayer p = ctx.get().getSender();
                    if (p != null) Locator.search(p, m.kind(), m.id());
                    ctx.get().setPacketHandled(true);
                }).add();
        CH.messageBuilder(Remove.class, 2, NetworkDirection.PLAY_TO_SERVER)
                .encoder((m, b) -> { b.writeVarInt(m.kind()); b.writeUtf(m.id(), 256); b.writeUtf(m.dim(), 256); })
                .decoder(b -> new Remove(b.readVarInt(), b.readUtf(256), b.readUtf(256)))
                .consumerMainThread((m, ctx) -> {
                    ServerPlayer p = ctx.get().getSender();
                    if (p != null) Locator.remove(p, m.kind(), m.id(), m.dim());
                    ctx.get().setPacketHandled(true);
                }).add();
        CH.messageBuilder(Marks.class, 3, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((m, b) -> { b.writeVarInt(m.list().size()); for (Mark k : m.list()) k.write(b); })
                .decoder(b -> { int n = Math.min(b.readVarInt(), 64); java.util.List<Mark> l = new java.util.ArrayList<>(); for (int i = 0; i < n; i++) l.add(Mark.read(b)); return new Marks(l); })
                .consumerMainThread((m, ctx) -> {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> IdroidClient.setMarks(m.list()));
                    ctx.get().setPacketHandled(true);
                }).add();
        CH.messageBuilder(Structs.class, 5, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((m, b) -> { b.writeVarInt(m.ids().size()); for (String i : m.ids()) b.writeUtf(i, 256); })
                .decoder(b -> { int n = Math.min(b.readVarInt(), 4096); java.util.List<String> l = new java.util.ArrayList<>(); for (int i = 0; i < n; i++) l.add(b.readUtf(256)); return new Structs(l); })
                .consumerMainThread((m, ctx) -> {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> IdroidClient.structs = m.ids());
                    ctx.get().setPacketHandled(true);
                }).add();
        CH.messageBuilder(Status.class, 4, NetworkDirection.PLAY_TO_CLIENT)
                .encoder((m, b) -> { b.writeUtf(m.id(), 256); b.writeVarInt(m.code()); })
                .decoder(b -> new Status(b.readUtf(256), b.readVarInt()))
                .consumerMainThread((m, ctx) -> {
                    DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> IdroidClient.setStatus(m.id(), m.code()));
                    ctx.get().setPacketHandled(true);
                }).add();
    }

    public record Search(int kind, String id) {}
    public record Remove(int kind, String id, String dim) {}
    public record Marks(java.util.List<Mark> list) {}
    public record Status(String id, int code) {}
    public record Structs(java.util.List<String> ids) {}

    public static void sendHit(ServerPlayer p) {
        CH.send(PacketDistributor.PLAYER.with(() -> p), new Hit());
    }

    public static final class Hit {}
}
