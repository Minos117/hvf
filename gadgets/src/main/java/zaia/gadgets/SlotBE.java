package zaia.gadgets;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.Container;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** block entity with a few item slots (shown in PowerMenu) and an energy buffer */
public abstract class SlotBE extends BlockEntity implements Container {
    public final NonNullList<ItemStack> items;
    final EBuf buf;
    private final LazyOptional<IEnergyStorage> cap;

    protected SlotBE(BlockEntityType<?> t, BlockPos p, BlockState s, int n, EBuf buf) {
        super(t, p, s);
        items = NonNullList.withSize(n, ItemStack.EMPTY);
        this.buf = buf;
        cap = LazyOptional.of(() -> buf);
    }

    public ContainerData data() {
        return new ContainerData() {
            @Override public int get(int i) { return i == 0 ? buf.e : i - 1 < items.size() && Charge.is(items.get(i - 1)) ? Charge.percent(items.get(i - 1)) : 0; }
            @Override public void set(int i, int v) { }
            @Override public int getCount() { return 3; }
        };
    }

    @Override protected void saveAdditional(CompoundTag t) { super.saveAdditional(t); ContainerHelper.saveAllItems(t, items); t.putInt("E", buf.e); }
    @Override public void load(CompoundTag t) { super.load(t); items.clear(); ContainerHelper.loadAllItems(t, items); buf.e = t.getInt("E"); }

    @Override public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> c, @Nullable Direction side) { return c == ForgeCapabilities.ENERGY ? cap.cast() : super.getCapability(c, side); }
    @Override public void invalidateCaps() { super.invalidateCaps(); cap.invalidate(); }

    @Override public int getContainerSize() { return items.size(); }
    @Override public boolean isEmpty() { for (ItemStack s : items) if (!s.isEmpty()) return false; return true; }
    @Override public ItemStack getItem(int i) { return items.get(i); }
    @Override public ItemStack removeItem(int i, int n) { ItemStack r = ContainerHelper.removeItem(items, i, n); if (!r.isEmpty()) setChanged(); return r; }
    @Override public ItemStack removeItemNoUpdate(int i) { return ContainerHelper.takeItem(items, i); }
    @Override public void setItem(int i, ItemStack s) { items.set(i, s); setChanged(); }
    @Override public boolean stillValid(Player p) { return level != null && level.getBlockEntity(worldPosition) == this && p.distanceToSqr(worldPosition.getX() + .5, worldPosition.getY() + .5, worldPosition.getZ() + .5) <= 64; }
    @Override public void clearContent() { items.clear(); setChanged(); }
}
