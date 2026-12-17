package zaia.aim.crusher;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Moves fluid through the pipe network: out of a tank / source at a PULL side, into a tank at a PUSH side anywhere on the same network. */
public class ZFluidPipeBE extends BlockEntity {
    public ZFluidPipeBE(BlockPos p, BlockState s) { super(ZaiaCrusher.FPIPE_BE.get(), p, s); }

    private static IFluidHandler fluids(Level l, BlockPos p, Direction towardPipe) {
        if (!l.isLoaded(p)) return null;
        BlockEntity be = l.getBlockEntity(p);
        return be == null || be instanceof ZFluidPipeBE ? null : be.getCapability(ForgeCapabilities.FLUID_HANDLER, towardPipe).orElse(null);
    }

    public static void tick(Level l, BlockPos pos, BlockState s) {
        if (l.getGameTime() % 10 != Math.floorMod(pos.asLong(), 10L)) return;
        for (Direction d : Direction.values())
            if (s.getValue(ZFluidPipeBlock.SIDE[d.get3DDataValue()]) == ZPipeMode.PULL && transfer(l, pos, d)) return;
    }

    private record Dest(BlockPos tank, Direction face) { }

    private static boolean transfer(Level l, BlockPos pos, Direction pull) {
        BlockPos src = pos.relative(pull);
        IFluidHandler sh = fluids(l, src, pull.getOpposite());
        FluidStack avail;
        boolean world = false;
        if (sh != null) avail = sh.drain(Math.max(100, ZConfig.pumpMb() / 2), IFluidHandler.FluidAction.SIMULATE);
        else if (ZFluidPipeBlock.isSource(l, src)) { avail = new FluidStack(l.getFluidState(src).getType(), 1000); world = true; }
        else return false;
        if (avail.isEmpty()) return false;
        // walk the network: pipes, and open valves, collect every PUSH side
        List<Dest> dests = new ArrayList<>();
        Set<BlockPos> seen = new HashSet<>();
        ArrayDeque<BlockPos> q = new ArrayDeque<>();
        q.add(pos); seen.add(pos);
        while (!q.isEmpty() && seen.size() < 600) {
            BlockPos cur = q.poll();
            BlockState cs = l.getBlockState(cur);
            if (cs.getBlock() instanceof ZFluidPipeBlock) {
                for (Direction d : Direction.values()) {
                    ZPipeMode m = cs.getValue(ZFluidPipeBlock.SIDE[d.get3DDataValue()]);
                    if (m == ZPipeMode.PUSH) {
                        if (!(cur.equals(pos) && d == pull)) dests.add(new Dest(cur.relative(d), d.getOpposite()));
                    } else if (m == ZPipeMode.CONN) visit(l, cur.relative(d), d, seen, q);
                }
            } else if (cs.getBlock() instanceof ZFluidValveBlock && cs.getValue(ZFluidValveBlock.OPEN)) {
                Direction.Axis ax = cs.getValue(ZFluidValveBlock.AXIS);
                for (Direction.AxisDirection ad : Direction.AxisDirection.values()) {
                    Direction d = Direction.fromAxisAndDirection(ax, ad);
                    visit(l, cur.relative(d), d, seen, q);
                }
            }
        }
        for (Dest d : dests) {
            if (d.tank().equals(src)) continue;
            IFluidHandler dh = fluids(l, d.tank(), d.face());
            if (dh == null) continue;
            int fit = dh.fill(avail, IFluidHandler.FluidAction.SIMULATE);
            if (fit <= 0 || (world && fit < 1000)) continue;
            int n = dh.fill(avail, IFluidHandler.FluidAction.EXECUTE);
            if (world) l.setBlock(src, Blocks.AIR.defaultBlockState(), 3);
            else if (n > 0) sh.drain(new FluidStack(avail, n), IFluidHandler.FluidAction.EXECUTE);
            return true;
        }
        return false;
    }

    private static void visit(Level l, BlockPos np, Direction d, Set<BlockPos> seen, ArrayDeque<BlockPos> q) {
        if (seen.contains(np) || !l.isLoaded(np)) return;
        BlockState ns = l.getBlockState(np);
        boolean ok = ns.getBlock() instanceof ZFluidPipeBlock
                || (ns.getBlock() instanceof ZFluidValveBlock && ns.getValue(ZFluidValveBlock.AXIS) == d.getAxis());
        if (ok) { seen.add(np); q.add(np); }
    }
}
