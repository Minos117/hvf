package zaia.pipboy;

import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.wrapper.InvWrapper;

import java.util.ArrayList;
import java.util.List;

/** Fallout 4 style container peek: the prompt lists up to 3 items inside the container you look at, E takes the selected stack, R / right click opens it. */
public final class Peek {
    public record Slot(int slot, ItemStack stack) { }
    public record Req(BlockPos pos) { }
    public record Res(BlockPos pos, List<Slot> items, boolean locked) { }
    public record Take(BlockPos pos, int slot) { }

    // ---------------- server ----------------
    private static IItemHandler at(ServerLevel l, BlockPos pos) {
        var s = l.getBlockState(pos);
        if (s.getBlock() instanceof ChestBlock cb) {
            Container c = ChestBlock.getContainer(cb, s, l, pos, true);
            return c == null ? null : new InvWrapper(c);
        }
        BlockEntity be = l.getBlockEntity(pos);
        if (be == null) return null;
        if (be instanceof Container c) return new InvWrapper(c);
        return be.getCapability(ForgeCapabilities.ITEM_HANDLER, null).orElse(null);
    }

    /** ZAIA Lockpick keeps its lock in the container's persistent data (no dependency needed to read it) */
    private static boolean locked(ServerLevel l, BlockPos pos) {
        BlockEntity be = l.getBlockEntity(pos);
        if (be == null) return false;
        var t = be.getPersistentData().getCompound("zaialock");
        return t.getInt("Lvl") > 0 && !t.getBoolean("Open");
    }

    static void reply(ServerPlayer p, BlockPos pos) {
        List<Slot> out = new ArrayList<>();
        boolean lk = p.distanceToSqr(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5) <= 64 && locked(p.serverLevel(), pos);
        IItemHandler h = lk || p.distanceToSqr(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5) > 64 ? null : at(p.serverLevel(), pos);
        if (h != null) for (int i = 0; i < h.getSlots() && out.size() < 3; i++) { ItemStack s = h.getStackInSlot(i); if (!s.isEmpty()) out.add(new Slot(i, s.copy())); }
        Net.toClient(p, new Res(pos, out, lk));
    }

    static void take(ServerPlayer p, BlockPos pos, int slot) {
        IItemHandler h = p.distanceToSqr(pos.getX() + .5, pos.getY() + .5, pos.getZ() + .5) > 64 || locked(p.serverLevel(), pos) ? null : at(p.serverLevel(), pos);
        if (h == null || slot < 0 || slot >= h.getSlots()) return;
        ItemStack s = h.getStackInSlot(slot);
        if (s.isEmpty()) return;
        ItemStack ex = h.extractItem(slot, s.getCount(), false);
        if (!ex.isEmpty()) ItemHandlerHelper.giveItemToPlayer(p, ex);
        reply(p, pos);
    }

    static void enc(Req m, FriendlyByteBuf b) { b.writeBlockPos(m.pos()); }
    static Req decReq(FriendlyByteBuf b) { return new Req(b.readBlockPos()); }
    static void encRes(Res m, FriendlyByteBuf b) { b.writeBlockPos(m.pos()); b.writeBoolean(m.locked()); b.writeVarInt(m.items().size()); for (Slot s : m.items()) { b.writeVarInt(s.slot()); b.writeItem(s.stack()); } }
    static Res decRes(FriendlyByteBuf b) { BlockPos p = b.readBlockPos(); boolean lk = b.readBoolean(); int n = Math.min(b.readVarInt(), 3); List<Slot> l = new ArrayList<>(); for (int i = 0; i < n; i++) l.add(new Slot(b.readVarInt(), b.readItem())); return new Res(p, l, lk); }
    static void encTake(Take m, FriendlyByteBuf b) { b.writeBlockPos(m.pos()); b.writeVarInt(m.slot()); }
    static Take decTake(FriendlyByteBuf b) { return new Take(b.readBlockPos(), b.readVarInt()); }

    // ---------------- client ----------------
    public static BlockPos pos;
    public static List<Slot> items = List.of();
    public static int sel;
    public static boolean locked;
    private static BlockPos looked;
    private static long lastReq;

    static void onRes(Res m) {
        if (!m.pos().equals(pos)) return;
        items = m.items();
        locked = m.locked();
        sel = Math.max(0, Math.min(sel, items.size() - 1));
    }

    /** block under the crosshair that may hold items, or null */
    static BlockPos target(Minecraft mc) {
        if (mc.level == null || mc.player == null || mc.screen != null || !(mc.hitResult instanceof BlockHitResult b) || b.getType() != HitResult.Type.BLOCK) return null;
        var st = mc.level.getBlockState(b.getBlockPos());
        boolean box = st.getBlock() instanceof ChestBlock || mc.level.getBlockEntity(b.getBlockPos()) instanceof Container
            || (mc.level.getBlockEntity(b.getBlockPos()) != null && st.getMenuProvider(mc.level, b.getBlockPos()) != null);
        return box ? b.getBlockPos() : null;
    }

    /** once per client tick: keep the list of the looked-at container fresh */
    static void tick(Minecraft mc) {
        BlockPos t = target(mc);
        if (t == null) { pos = null; items = List.of(); locked = false; looked = null; return; }
        long now = mc.level.getGameTime();
        if (!t.equals(pos)) { pos = t; items = List.of(); locked = false; sel = 0; lastReq = -100; }
        if (now - lastReq >= 10) { lastReq = now; Net.CH.sendToServer(new Req(t)); }
    }

    public static boolean active() { return pos != null && !items.isEmpty(); }

    public static void scroll(double d) { if (active()) sel = Math.floorMod(sel + (d > 0 ? -1 : 1), items.size()); }

    public static void takeSelected() {
        if (active()) { Net.CH.sendToServer(new Take(pos, items.get(Math.min(sel, items.size() - 1)).slot())); lastReq = -100; }
    }

    /** R: same as a right click on the block */
    public static void openLooked() {
        var mc = Minecraft.getInstance();
        if (mc.player != null && mc.gameMode != null && mc.hitResult instanceof BlockHitResult b && b.getType() == HitResult.Type.BLOCK) {
            mc.gameMode.useItemOn(mc.player, net.minecraft.world.InteractionHand.MAIN_HAND, b);
            mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
        }
    }

    private Peek() { }
}
