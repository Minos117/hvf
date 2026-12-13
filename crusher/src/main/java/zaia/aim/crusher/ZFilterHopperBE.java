package zaia.aim.crusher;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** A vanilla hopper that only takes in (from containers above, from dropped items, from other hoppers) what is in its filter row. */
public class ZFilterHopperBE extends HopperBlockEntity {
    public final SimpleContainer filter = new SimpleContainer(5);

    public ZFilterHopperBE(BlockPos pos, BlockState state) { super(pos, state); }

    @Override public BlockEntityType<?> getType() { return ZaiaCrusher.FHOPPER_BE.get(); }

    /** empty filter = accepts everything, like a normal hopper */
    @Override
    public boolean canPlaceItem(int slot, ItemStack s) {
        boolean any = false;
        for (int i = 0; i < filter.getContainerSize(); i++) {
            ItemStack f = filter.getItem(i);
            if (f.isEmpty()) continue;
            any = true;
            if (ItemStack.isSameItem(f, s)) return super.canPlaceItem(slot, s);
        }
        return !any && super.canPlaceItem(slot, s);
    }

    @Override protected AbstractContainerMenu createMenu(int id, Inventory inv) { return new ZHopperMenu(id, inv, this, filter); }

    @Override
    protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.put("Filter", filter.createTag());
    }

    @Override
    public void load(CompoundTag t) {
        super.load(t);
        if (t.contains("Filter")) filter.fromTag(t.getList("Filter", 10));
    }
}
