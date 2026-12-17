package zaia.aim.crusher;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.templates.FluidTank;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class ZPumpBE extends BlockEntity {
    private final FluidTank tank = new FluidTank(4000) { @Override protected void onContentsChanged() { setChanged(); } };
    private final LazyOptional<IFluidHandler> cap = LazyOptional.of(() -> tank);

    public ZPumpBE(BlockPos p, BlockState s) { super(ZaiaCrusher.PUMP_BE.get(), p, s); }

    public static void tick(Level l, BlockPos p, BlockState s, ZPumpBE be) {
        if (l.getGameTime() % 10 != (p.asLong() & 7) % 10) return;
        int budget = Math.max(1, ZConfig.pumpMb() / 2);          // runs twice a second
        Direction face = s.getValue(ZPumpBlock.FACING);
        // 1) suck from the front
        BlockPos fp = p.relative(face);
        if (be.tank.getSpace() > 0) {
            var h = l.getBlockEntity(fp);
            IFluidHandler src = h == null ? null : h.getCapability(ForgeCapabilities.FLUID_HANDLER, face.getOpposite()).orElse(null);
            if (src != null) {
                FluidStack d = src.drain(Math.min(budget, be.tank.getSpace()), IFluidHandler.FluidAction.SIMULATE);
                if (!d.isEmpty()) {
                    int n = be.tank.fill(d, IFluidHandler.FluidAction.EXECUTE);
                    if (n > 0) src.drain(new FluidStack(d, n), IFluidHandler.FluidAction.EXECUTE);
                }
            } else if (be.tank.getSpace() >= 1000) {
                BlockState bs = l.getBlockState(fp);
                FluidState fs = bs.getFluidState();
                if (bs.getBlock() instanceof LiquidBlock && fs.isSource()) {
                    FluidStack st = new FluidStack(fs.getType(), 1000);
                    if (be.tank.fill(st, IFluidHandler.FluidAction.SIMULATE) == 1000) {
                        be.tank.fill(st, IFluidHandler.FluidAction.EXECUTE);
                        l.setBlock(fp, Blocks.AIR.defaultBlockState(), 3);
                    }
                }
            }
        }
        // 2) push out of every other side
        if (be.tank.isEmpty()) return;
        for (Direction d : Direction.values()) {
            if (d == face || be.tank.isEmpty()) continue;
            var t = l.getBlockEntity(p.relative(d));
            if (t == null) continue;
            IFluidHandler dst = t.getCapability(ForgeCapabilities.FLUID_HANDLER, d.getOpposite()).orElse(null);
            if (dst == null) continue;
            FluidStack out = be.tank.drain(budget, IFluidHandler.FluidAction.SIMULATE);
            if (out.isEmpty()) break;
            int n = dst.fill(out, IFluidHandler.FluidAction.EXECUTE);
            if (n > 0) be.tank.drain(n, IFluidHandler.FluidAction.EXECUTE);
        }
    }

    @Override protected void saveAdditional(CompoundTag t) { super.saveAdditional(t); t.put("Tank", tank.writeToNBT(new CompoundTag())); }
    @Override public void load(CompoundTag t) { super.load(t); tank.readFromNBT(t.getCompound("Tank")); }

    @Override
    public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> c, @Nullable Direction side) {
        if (!remove && c == ForgeCapabilities.FLUID_HANDLER && (side == null || side != getBlockState().getValue(ZPumpBlock.FACING))) return cap.cast();
        return super.getCapability(c, side);
    }

    @Override public void invalidateCaps() { super.invalidateCaps(); cap.invalidate(); }
}
