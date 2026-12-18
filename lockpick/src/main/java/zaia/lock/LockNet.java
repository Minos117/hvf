package zaia.lock;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

public final class LockNet {
    private static final String V = "1";
    public static final SimpleChannel CH = NetworkRegistry.newSimpleChannel(new ResourceLocation("zaialock", "main"), () -> V, V::equals, V::equals);

    /** server -> client: open the minigame */
    public record Open(BlockPos pos, int level, float secret, int picks) { }
    /** client -> server: finished (success / gave up) and how many picks snapped */
    public record Result(BlockPos pos, boolean ok, int broken) { }

    public static void init() {
        CH.registerMessage(0, Open.class, (m, b) -> { b.writeBlockPos(m.pos()); b.writeVarInt(m.level()); b.writeFloat(m.secret()); b.writeVarInt(m.picks()); },
            b -> new Open(b.readBlockPos(), b.readVarInt(), b.readFloat(), b.readVarInt()),
            (m, c) -> { c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> LockClient.open(m))); c.get().setPacketHandled(true); },
            Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(1, Result.class, (m, b) -> { b.writeBlockPos(m.pos()); b.writeBoolean(m.ok()); b.writeVarInt(m.broken()); },
            b -> new Result(b.readBlockPos(), b.readBoolean(), b.readVarInt()),
            (m, c) -> { c.get().enqueueWork(() -> { ServerPlayer p = c.get().getSender(); if (p != null) LockEvents.result(p, m); }); c.get().setPacketHandled(true); },
            Optional.of(NetworkDirection.PLAY_TO_SERVER));
    }

    public static void toClient(ServerPlayer p, Object msg) { CH.send(PacketDistributor.PLAYER.with(() -> p), msg); }

    private LockNet() { }
}
