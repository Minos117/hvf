package zaia.aim.crusher;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** holds the controller position and forwards pipe capabilities to it (by layer: top items, middle sides power, bottom fluid) */
public class MelterPartBE extends BlockEntity {
    BlockPos ctrl;

    public MelterPartBE(BlockPos p, BlockState s) { super(ZaiaCrusher.MELTER_PART_BE.get(), p, s); }

    @Override protected void saveAdditional(CompoundTag t) { super.saveAdditional(t); if (ctrl != null) t.put("Ctrl", NbtUtils.writeBlockPos(ctrl)); }
    @Override public void load(CompoundTag t) { super.load(t); ctrl = t.contains("Ctrl") ? NbtUtils.readBlockPos(t.getCompound("Ctrl")) : null; }

    @NotNull
    @Override
    public <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (level != null && ctrl != null && level.getBlockEntity(ctrl) instanceof MelterBE m) {
            LazyOptional<T> r = m.capAt(cap, side, worldPosition.getY() - ctrl.getY());
            if (r.isPresent()) return r;
        }
        return super.getCapability(cap, side);
    }
}
