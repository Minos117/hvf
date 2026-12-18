package zaia.gadgets;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.ForgeCapabilities;

public class GeneratorBE extends SlotBE {
    public GeneratorBE(BlockPos p, BlockState s) { super(Reg.GENERATOR_BE.get(), p, s, 1, new EBuf(20000, 0, 20000)); }

    public static void tick(Level l, BlockPos p, BlockState s, GeneratorBE be) {
        if (l.isClientSide) return;
        ItemStack core = be.items.get(0);
        if (!core.isEmpty() && be.buf.e < be.buf.cap) {
            int want = Math.min(GConfig.GEN_OUT.get(), be.buf.cap - be.buf.e);
            int got = Charge.extract(core, want, false);
            if (got > 0) { be.buf.e += got; be.setChanged(); }
        }
        if (be.buf.e <= 0) return;
        BlockPos q = p.relative(s.getValue(GeneratorBlock.FACING).getCounterClockWise());
        BlockPos[] bases = {p, q};
        for (BlockPos base : bases) for (Direction d : Direction.values()) {
            BlockPos np = base.relative(d);
            if (np.equals(p) || np.equals(q)) continue;
            BlockEntity n = l.getBlockEntity(np);
            if (n == null) continue;
            var c = n.getCapability(ForgeCapabilities.ENERGY, d.getOpposite()).resolve();
            if (c.isEmpty() || !c.get().canReceive()) continue;
            int sent = c.get().receiveEnergy(Math.min(be.buf.e, 2000), false);
            be.buf.e -= sent;
            if (be.buf.e <= 0) break;
        }
    }
}
