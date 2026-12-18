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

public class ChargerBE extends BlockEntity {
    public ItemStack item = ItemStack.EMPTY;
    final EBuf buf = new EBuf(8000, 2000, 0);
    private final LazyOptional<IEnergyStorage> cap = LazyOptional.of(() -> buf);

    public ChargerBE(BlockPos p, BlockState s) { super(Reg.CHARGER_BE.get(), p, s); }

    public static void tick(Level l, BlockPos p, BlockState s, ChargerBE be) {
        if (l.isClientSide || be.item.isEmpty() || be.buf.e <= 0) return;
        int give = Charge.receive(be.item, Math.min(be.buf.e, GConfig.CHARGE_RATE.get()), false);
        if (give > 0) { be.buf.e -= give; be.setChanged(); }
    }

    @Override protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.put("Item", item.save(new CompoundTag()));
        t.putInt("E", buf.e);
    }

    @Override public void load(CompoundTag t) {
        super.load(t);
        item = ItemStack.of(t.getCompound("Item"));
        buf.e = t.getInt("E");
    }

    @Override public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> c, @Nullable Direction side) {
        return c == ForgeCapabilities.ENERGY ? cap.cast() : super.getCapability(c, side);
    }

    @Override public void invalidateCaps() { super.invalidateCaps(); cap.invalidate(); }
}
