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

/** Moves fluid along the straight line: out of the tank / source at a PULL end, into the tank at the PUSH end on the other side. */
public class ZFluidPipeBE extends BlockEntity {
    public ZFluidPipeBE(BlockPos p, BlockState s) { super(ZaiaCrusher.FPIPE_BE.get(), p, s); }

    private static IFluidHandler fluids(Level l, BlockPos p, Direction towardPipe) {
        if (!l.isLoaded(p)) return null;
        BlockEntity be = l.getBlockEntity(p);
        return be == null ? null : be.getCapability(ForgeCapabilities.FLUID_HANDLER, towardPipe).orElse(null);
    }

    public static void tick(Level l, BlockPos pos, BlockState s) {
        if (l.getGameTime() % 10 != Math.floorMod(pos.asLong(), 10L)) return;
        Direction.Axis a = s.getValue(ZFluidPipeBlock.AXIS);
        for (Direction.AxisDirection ad : Direction.AxisDirection.values()) {
            Direction d = Direction.fromAxisAndDirection(a, ad);
            if (s.getValue(ZFluidPipeBlock.endProp(d)) == ZPipeMode.PULL) { transfer(l, pos, a, d); return; }
        }
    }

    private static void transfer(Level l, BlockPos pos, Direction.Axis a, Direction pull) {
        BlockPos src = pos.relative(pull);
        IFluidHandler sh = fluids(l, src, pull.getOpposite());
        FluidStack avail;
        boolean world = false;
        if (sh != null) avail = sh.drain(Math.max(100, ZConfig.pumpMb() / 2), IFluidHandler.FluidAction.SIMULATE);
        else if (ZFluidPipeBlock.isSource(l, src)) { avail = new FluidStack(l.getFluidState(src).getType(), 1000); world = true; }
        else return;
        if (avail.isEmpty()) return;
        // walk through the line to its far end
        Direction back = pull.getOpposite();
        BlockPos cur = pos;
        BlockState cs = l.getBlockState(cur);
        for (int i = 0; i < 256; i++) {
            BlockPos next = cur.relative(back);
            if (!l.isLoaded(next)) return;
            BlockState ns = l.getBlockState(next);
            if (!ZFluidPipeBlock.isLine(ns, a)) break;
            if (ns.getBlock() instanceof ZFluidValveBlock && !ns.getValue(ZFluidValveBlock.OPEN)) return;
            cur = next; cs = ns;
        }
        if (cs.getBlock() instanceof ZFluidPipeBlock && cs.getValue(ZFluidPipeBlock.endProp(back)) != ZPipeMode.PUSH) return;
        IFluidHandler dh = fluids(l, cur.relative(back), pull);
        if (dh == null) return;
        int fit = dh.fill(avail, IFluidHandler.FluidAction.SIMULATE);
        if (fit <= 0 || (world && fit < 1000)) return;
        int n = dh.fill(avail, IFluidHandler.FluidAction.EXECUTE);
        if (world) l.setBlock(src, Blocks.AIR.defaultBlockState(), 3);
        else if (n > 0) sh.drain(new FluidStack(avail, n), IFluidHandler.FluidAction.EXECUTE);
    }
}
