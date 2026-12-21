package zaia.bench;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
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
    private static final String V = "2";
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
        CH.registerMessage(20, StashOpen.class, (m, b) -> { }, b -> new StashOpen(),
            (m, c) -> { c.get().enqueueWork(() -> { ServerPlayer p = c.get().getSender(); if (p != null) net.minecraftforge.network.NetworkHooks.openScreen(p, new net.minecraft.world.SimpleMenuProvider((id, inv, pp) -> new VaultMenu(id, inv, PlayerStash.of(p)), net.minecraft.network.chat.Component.translatable("gui.zaiabench.stash")), b -> b.writeBlockPos(new net.minecraft.core.BlockPos(0, -99999, 0))); }); c.get().setPacketHandled(true); },
            Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(5, VClick.class, (m, b) -> { b.writeVarInt(m.slot()); b.writeVarInt(m.button()); b.writeBoolean(m.shift()); },
            b -> new VClick(b.readVarInt(), b.readVarInt(), b.readBoolean()),
            (m, c) -> { c.get().enqueueWork(() -> { ServerPlayer p = c.get().getSender(); if (p != null && p.containerMenu instanceof VaultMenu vm) vm.vclick(p, m.slot(), m.button(), m.shift()); }); c.get().setPacketHandled(true); },
            Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(6, VSync.class, (m, b) -> { for (int i = 0; i < Vault.SLOTS; i++) { b.writeItem(m.keys()[i]); b.writeVarInt(m.counts()[i]); } },
            b -> { ItemStack[] k = new ItemStack[Vault.SLOTS]; int[] c = new int[Vault.SLOTS]; for (int i = 0; i < Vault.SLOTS; i++) { k[i] = b.readItem(); c[i] = b.readVarInt(); } return new VSync(k, c); },
            (m, c) -> { c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> ClientHooks.vsync(m))); c.get().setPacketHandled(true); },
            Optional.of(NetworkDirection.PLAY_TO_CLIENT));
        CH.registerMessage(7, Tab.class, (m, b) -> { b.writeBlockPos(m.origin()); b.writeBoolean(m.cook()); },
            b -> new Tab(b.readBlockPos(), b.readBoolean()),
            (m, c) -> { c.get().enqueueWork(() -> {
                ServerPlayer p = c.get().getSender();
                if (p == null || !Service.valid(p, m.origin()) || !Service.cook(p, m.origin())) return;
                if (m.cook()) CookBlock.openMenu(p, m.origin()); else { p.closeContainer(); Service.open(p, m.origin()); }
            }); c.get().setPacketHandled(true); },
            Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(8, TzReq.class, (m, b) -> { }, b -> new TzReq(),
            (m, c) -> { c.get().enqueueWork(() -> { ServerPlayer p = c.get().getSender(); if (p != null) TaczPull.sendCounts(p); }); c.get().setPacketHandled(true); },
            Optional.of(NetworkDirection.PLAY_TO_SERVER));
        CH.registerMessage(9, TzCnt.class, (m, b) -> wl(b, m.items()), b -> new TzCnt(rl(b)),
            (m, c) -> { c.get().enqueueWork(() -> DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> () -> TaczUi.counts(m))); c.get().setPacketHandled(true); },
            Optional.of(NetworkDirection.PLAY_TO_CLIENT));
    }

    /** client -> server: how much of each item is in the chests around me (for the TACZ gun smith table screen) */
    public record TzReq() { }
    public record TzCnt(List<Cnt> items) { }
    public record PipOpen() { }
    /** client -> server: switch between the cooking station's two pages (cook = auto-cook menu, else the craft page) */
    public record Tab(BlockPos origin, boolean cook) { }
    /** client -> server: open my Pip-Boy stash */
    public record StashOpen() { }
    public record VClick(int slot, int button, boolean shift) { }
    public record VSync(ItemStack[] keys, int[] counts) { }

    static VSync sync(Vault v) {
        ItemStack[] k = new ItemStack[Vault.SLOTS];
        int[] c = new int[Vault.SLOTS];
        for (int i = 0; i < Vault.SLOTS; i++) { k[i] = v.keys[i]; c[i] = v.cnt[i]; }
        return new VSync(k, c);
    }

    public static void toClient(ServerPlayer p, Object msg) { CH.send(PacketDistributor.PLAYER.with(() -> p), msg); }

    private Net() { }
}
