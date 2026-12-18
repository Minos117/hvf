package zaia.gadgets;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class GeneratorBE extends BlockEntity {
    public ItemStack core = ItemStack.EMPTY;
    final EBuf buf = new EBuf(20000, 0, 20000);
    private final LazyOptional<IEnergyStorage> cap = LazyOptional.of(() -> buf);

    public GeneratorBE(BlockPos p, BlockState s) { super(Reg.GENERATOR_BE.get(), p, s); }

    public static void tick(Level l, BlockPos p, BlockState s, GeneratorBE be) {
        if (l.isClientSide) return;
        if (!be.core.isEmpty() && be.buf.e < be.buf.cap) {
            int want = Math.min(GConfig.GEN_OUT.get(), be.buf.cap - be.buf.e);
            int got = Charge.extract(be.core, want, false);
            if (got > 0) { be.buf.e += got; be.setChanged(); }
        }
        if (be.buf.e <= 0) return;
        for (Direction d : Direction.values()) {
            BlockEntity n = l.getBlockEntity(p.relative(d));
            if (n == null) continue;
            var c = n.getCapability(ForgeCapabilities.ENERGY, d.getOpposite()).resolve();
            if (c.isEmpty() || !c.get().canReceive()) continue;
            int sent = c.get().receiveEnergy(Math.min(be.buf.e, 2000), false);
            be.buf.e -= sent;
            if (be.buf.e <= 0) break;
        }
    }

    @Override protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.put("Core", core.save(new CompoundTag()));
        t.putInt("E", buf.e);
    }

    @Override public void load(CompoundTag t) {
        super.load(t);
        core = ItemStack.of(t.getCompound("Core"));
        buf.e = t.getInt("E");
    }

    @Override public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> c, @Nullable Direction side) {
        return c == ForgeCapabilities.ENERGY ? cap.cast() : super.getCapability(c, side);
    }

    @Override public void invalidateCaps() { super.invalidateCaps(); cap.invalidate(); }
}
