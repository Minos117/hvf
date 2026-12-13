package zaia.aim.crusher;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Furnace-shaped layout: input (56,17), fuel (56,53), Fortune book (26,35), result (116,35). */
public class ZCrusherMenu extends AbstractContainerMenu {
    final Container box;
    final ContainerData data;

    /** client side */
    public ZCrusherMenu(int id, Inventory inv) { this(id, inv, new SimpleContainer(4), new SimpleContainerData(4)); }

    public ZCrusherMenu(int id, Inventory inv, Container box, ContainerData data) {
        super(ZaiaCrusher.CRUSHER_MENU.get(), id);
        this.box = box;
        this.data = data;
        addSlot(new Slot(box, 0, 56, 17) { @Override public boolean mayPlace(ItemStack s) { return ZCrusherBE.canPlace(0, s); } });
        addSlot(new Slot(box, 1, 56, 53) { @Override public boolean mayPlace(ItemStack s) { return ZCrusherBE.canPlace(1, s); } });
        addSlot(new Slot(box, 2, 26, 35) { @Override public boolean mayPlace(ItemStack s) { return ZCrusherBE.canPlace(2, s); } @Override public int getMaxStackSize() { return 1; } });
        addSlot(new Slot(box, 3, 116, 35) { @Override public boolean mayPlace(ItemStack s) { return false; } });
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c + r * 9 + 9, 8 + c * 18, 84 + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, 8 + c * 18, 142));
        addDataSlots(data);
    }

    @Override
    public ItemStack quickMoveStack(Player pl, int index) {
        Slot slot = slots.get(index);
        if (slot == null || !slot.hasItem()) return ItemStack.EMPTY;
        ItemStack st = slot.getItem(), copy = st.copy();
        if (index < 4) {
            if (!moveItemStackTo(st, 4, 40, index == 3)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(st, 0, 3, false)) {
            if (index < 31 ? !moveItemStackTo(st, 31, 40, false) : !moveItemStackTo(st, 4, 31, false)) return ItemStack.EMPTY;
        }
        if (st.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
        if (st.getCount() == copy.getCount()) return ItemStack.EMPTY;
        slot.onTake(pl, st);
        return copy;
    }

    @Override public boolean stillValid(Player p) { return box.stillValid(p); }
}
