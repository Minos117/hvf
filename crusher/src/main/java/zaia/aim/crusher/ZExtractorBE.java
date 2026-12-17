package zaia.aim.crusher;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Filter Extractor Pipe: pulls items (matching the filter row) out of the inventories on its PULL sides,
 * finds the nearest connected inventory that accepts them and sends them there, taking 4 ticks per pipe.
 */
public class ZExtractorBE extends BlockEntity implements MenuProvider {
    static final int INTERVAL = 10, AMOUNT = 8, PER_PIPE = 4, MAX_PIPES = 160, FLUID_MB = 1000;

    final SimpleContainer filter = new SimpleContainer(9);
    boolean whitelist;
    private int cooldown;
    private final List<Flight> flights = new ArrayList<>();
    final ContainerData data = new ContainerData() {
        @Override public int get(int i) { return whitelist ? 1 : 0; }
        @Override public void set(int i, int v) { whitelist = v != 0; setChanged(); }
        @Override public int getCount() { return 1; }
    };
    { filter.addListener(c -> setChanged()); }

    private static final class Flight {
        ItemStack stack; BlockPos target; Direction side; BlockPos source; Direction srcSide; int left;
    }

    private record Dest(BlockPos pos, Direction side, int dist) { }

    public ZExtractorBE(BlockPos p, BlockState s) { super(ZaiaCrusher.EXTRACTOR_BE.get(), p, s); }

    /** empty filter = everything; blacklist rejects matches, whitelist accepts only matches */
    boolean passes(ItemStack s) {
        boolean m = false;
        for (int i = 0; i < filter.getContainerSize(); i++) {
            ItemStack f = filter.getItem(i);
            if (!f.isEmpty() && f.is(s.getItem())) { m = true; break; }
        }
        boolean any = false;
        for (int i = 0; i < filter.getContainerSize(); i++) if (!filter.getItem(i).isEmpty()) { any = true; break; }
        return !any || (whitelist == m);
    }

    private static IItemHandler handler(Level l, BlockPos p, Direction side) {
        if (!l.isLoaded(p)) return null;
        BlockEntity be = l.getBlockEntity(p);
        return be == null ? null : be.getCapability(ForgeCapabilities.ITEM_HANDLER, side).orElse(null);
    }

    public static void tick(Level l, BlockPos pos, BlockState s, ZExtractorBE be) {
        if (!(l instanceof ServerLevel sl)) return;
        for (var it = be.flights.iterator(); it.hasNext(); ) {
            Flight f = it.next();
            if (--f.left > 0) continue;
            it.remove();
            be.arrive(sl, f);
            be.setChanged();
        }
        if (--be.cooldown > 0) return;
        be.cooldown = INTERVAL;
        for (Direction d : Direction.values()) {
            if (s.getValue(ZPipeBlock.SIDE[d.get3DDataValue()]) != ZPipeMode.PULL) continue;
            be.pull(sl, pos, d);
            be.pullFluid(sl, pos, d);
        }
    }

    private void pull(ServerLevel l, BlockPos pos, Direction d) {
        BlockPos src = pos.relative(d);
        IItemHandler h = handler(l, src, d.getOpposite());
        if (h == null) return;
        for (int i = 0; i < h.getSlots(); i++) {
            ItemStack ex = h.extractItem(i, AMOUNT, true);
            if (ex.isEmpty() || !passes(ex)) continue;
            Dest dest = route(l, pos, src, ex);
            if (dest == null) continue;
            IItemHandler dh = handler(l, dest.pos(), dest.side());
            if (dh == null) continue;
            int fit = ex.getCount() - ItemHandlerHelper.insertItem(dh, ex, true).getCount();
            if (fit <= 0) continue;
            ItemStack taken = h.extractItem(i, fit, false);
            if (taken.isEmpty()) continue;
            Flight f = new Flight();
            f.stack = taken; f.target = dest.pos(); f.side = dest.side(); f.source = src; f.srcSide = d.getOpposite();
            f.left = Math.max(1, dest.dist() * PER_PIPE);
            flights.add(f);
            setChanged();
            return;                                           // one transfer per side per cycle
        }
    }

    private static IFluidHandler fluids(Level l, BlockPos p, Direction side) {
        if (!l.isLoaded(p)) return null;
        BlockEntity be = l.getBlockEntity(p);
        return be == null ? null : be.getCapability(ForgeCapabilities.FLUID_HANDLER, side).orElse(null);
    }

    /** fluids move at once (no travel time): out of a tank, or a source block in the world, into the nearest tank that takes them */
    private void pullFluid(ServerLevel l, BlockPos pos, Direction d) {
        BlockPos src = pos.relative(d);
        IFluidHandler h = fluids(l, src, d.getOpposite());
        FluidStack avail = FluidStack.EMPTY;
        boolean world = false;
        if (h != null) avail = h.drain(FLUID_MB, IFluidHandler.FluidAction.SIMULATE);
        else {
            BlockState bs = l.getBlockState(src);
            var fs = bs.getFluidState();
            if (bs.getBlock() instanceof net.minecraft.world.level.block.LiquidBlock && fs.isSource()) { avail = new FluidStack(fs.getType(), 1000); world = true; }
        }
        if (avail.isEmpty()) return;
        Map<BlockPos, Integer> seen = new HashMap<>();
        ArrayDeque<BlockPos> q = new ArrayDeque<>();
        seen.put(pos, 0);
        q.add(pos);
        while (!q.isEmpty() && seen.size() < MAX_PIPES) {
            BlockPos p = q.poll();
            if (!l.isLoaded(p)) continue;
            BlockState bs = l.getBlockState(p);
            if (!(bs.getBlock() instanceof ZPipeBlock)) continue;
            for (Direction dd : Direction.values()) {
                ZPipeMode m = bs.getValue(ZPipeBlock.SIDE[dd.get3DDataValue()]);
                if (m != ZPipeMode.CONN && m != ZPipeMode.PUSH) continue;
                BlockPos n = p.relative(dd);
                if (l.getBlockState(n).getBlock() instanceof ZPipeBlock) {
                    if (!seen.containsKey(n)) { seen.put(n, seen.get(p) + 1); q.add(n); }
                } else if (!n.equals(src)) {
                    IFluidHandler dh = fluids(l, n, dd.getOpposite());
                    if (dh == null) continue;
                    int fit = dh.fill(avail, IFluidHandler.FluidAction.SIMULATE);
                    if (fit <= 0 || (world && fit < 1000)) continue;
                    int n2 = dh.fill(avail, IFluidHandler.FluidAction.EXECUTE);
                    if (world) l.setBlock(src, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
                    else if (n2 > 0) h.drain(new FluidStack(avail, n2), IFluidHandler.FluidAction.EXECUTE);
                    return;
                }
            }
        }
    }

    /** nearest inventory (breadth first through connected pipes) on a CONN side that takes at least part of the stack */
    private Dest route(ServerLevel l, BlockPos start, BlockPos source, ItemStack st) {
        Map<BlockPos, Integer> seen = new HashMap<>();
        ArrayDeque<BlockPos> q = new ArrayDeque<>();
        seen.put(start, 0);
        q.add(start);
        while (!q.isEmpty() && seen.size() < MAX_PIPES) {
            BlockPos p = q.poll();
            if (!l.isLoaded(p)) continue;
            BlockState bs = l.getBlockState(p);
            if (!(bs.getBlock() instanceof ZPipeBlock)) continue;
            int dist = seen.get(p);
            for (Direction d : Direction.values()) {
                ZPipeMode m = bs.getValue(ZPipeBlock.SIDE[d.get3DDataValue()]);
                if (m != ZPipeMode.CONN && m != ZPipeMode.PUSH) continue;
                BlockPos n = p.relative(d);
                if (l.getBlockState(n).getBlock() instanceof ZPipeBlock) {
                    if (!seen.containsKey(n)) { seen.put(n, dist + 1); q.add(n); }
                } else if (!n.equals(source)) {
                    IItemHandler dh = handler(l, n, d.getOpposite());
                    if (dh != null && ItemHandlerHelper.insertItem(dh, st, true).getCount() < st.getCount()) return new Dest(n, d.getOpposite(), dist + 1);
                }
            }
        }
        return null;
    }

    private void arrive(ServerLevel l, Flight f) {
        IItemHandler dh = handler(l, f.target, f.side);
        ItemStack rest = dh == null ? f.stack : ItemHandlerHelper.insertItem(dh, f.stack, false);
        if (rest.isEmpty()) return;
        IItemHandler back = handler(l, f.source, f.srcSide);
        if (back != null) rest = ItemHandlerHelper.insertItem(back, rest, false);
        if (!rest.isEmpty()) Block.popResource(l, worldPosition, rest);
    }

    void dropFlights() {
        if (level == null || level.isClientSide) return;
        for (Flight f : flights) Block.popResource(level, worldPosition, f.stack);
        flights.clear();
    }

    @Override public Component getDisplayName() { return Component.translatable("block.zaiacrusher.pipe_extractor"); }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inv, Player p) {
        return new ZPipeMenu(ZaiaCrusher.PIPE_MENU.get(), id, inv, filter, data, ContainerLevelAccess.create(level, worldPosition));
    }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.put("Filter", filter.createTag());
        t.putBoolean("White", whitelist);
        ListTag lt = new ListTag();
        for (Flight f : flights) {
            CompoundTag c = new CompoundTag();
            c.put("Item", f.stack.save(new CompoundTag()));
            c.putLong("Target", f.target.asLong()); c.putInt("Side", f.side.get3DDataValue());
            c.putLong("Source", f.source.asLong()); c.putInt("SrcSide", f.srcSide.get3DDataValue()); c.putInt("Left", f.left);
            lt.add(c);
        }
        t.put("Flights", lt);
    }

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        if (t.contains("Filter")) filter.fromTag(t.getList("Filter", 10));
        whitelist = t.getBoolean("White");
        flights.clear();
        for (var e : t.getList("Flights", 10)) {
            CompoundTag c = (CompoundTag) e;
            Flight f = new Flight();
            f.stack = ItemStack.of(c.getCompound("Item"));
            f.target = BlockPos.of(c.getLong("Target")); f.side = Direction.from3DDataValue(c.getInt("Side"));
            f.source = BlockPos.of(c.getLong("Source")); f.srcSide = Direction.from3DDataValue(c.getInt("SrcSide")); f.left = c.getInt("Left");
            if (!f.stack.isEmpty()) flights.add(f);
        }
    }
}
