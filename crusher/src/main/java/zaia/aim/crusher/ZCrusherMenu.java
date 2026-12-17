package zaia.aim.crusher;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/**
 * Slots: 0 input (56,17), 1 fuel (56,53), 2 Fortune book (26,35), 3 result (116,35),
 * 4-12 filter ghost slots, 13-39 inventory, 40-48 hotbar. data: 0 progress, 1 burn, 2 RF, 3 working, 4 whitelist.
 */
public class ZCrusherMenu extends AbstractContainerMenu {
    static final int FILTER = 4, INV = 13, HOT = 40, END = 49;
    final Container box;
    final ContainerData data;

    /** client side */
    public ZCrusherMenu(int id, Inventory inv) { this(id, inv, new SimpleContainer(4), new SimpleContainer(9), new SimpleContainerData(8)); }

    public ZCrusherMenu(int id, Inventory inv, Container box, Container filter, ContainerData data) {
        super(ZaiaCrusher.CRUSHER_MENU.get(), id);
        this.box = box;
        this.data = data;
        addSlot(new Slot(box, 0, 56, 17) { @Override public boolean mayPlace(ItemStack s) { return ZCrusherBE.canPlace(0, s) && ZCrusherBE.passes(filter, data.get(4) == 1, s); } });
        addSlot(new Slot(box, 1, 56, 53) { @Override public boolean mayPlace(ItemStack s) { return ZCrusherBE.canPlace(1, s); } });
        addSlot(new Slot(box, 2, 26, 35) { @Override public boolean mayPlace(ItemStack s) { return ZCrusherBE.canPlace(2, s); } @Override public int getMaxStackSize() { return 1; } });
        addSlot(new Slot(box, 3, 116, 35) { @Override public boolean mayPlace(ItemStack s) { return false; } });
        for (int c = 0; c < 9; c++) addSlot(new Slot(filter, c, 8 + c * 18, 83) {
            @Override public boolean mayPlace(ItemStack s) { return false; }
            @Override public boolean mayPickup(Player p) { return false; }
        });
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c + r * 9 + 9, 8 + c * 18, 118 + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, 8 + c * 18, 176));
        addDataSlots(data);
    }

    /** filter slots are ghosts: click with an item to copy it in, click empty-handed to clear */
    @Override
    public void clicked(int id, int button, ClickType type, Player pl) {
        if (id >= FILTER && id < INV) {
            if (type == ClickType.PICKUP) {
                ItemStack c = getCarried();
                if (c.isEmpty()) slots.get(id).set(ItemStack.EMPTY);
                else { ItemStack one = c.copy(); one.setCount(1); slots.get(id).set(one); }
            }
            return;
        }
        super.clicked(id, button, type, pl);
    }

    @Override
    public boolean clickMenuButton(Player pl, int id) {
        if (id == 0) { data.set(4, data.get(4) == 0 ? 1 : 0); return true; }
        return false;
    }

    @Override
    public ItemStack quickMoveStack(Player pl, int index) {
        if (index >= FILTER && index < INV) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (slot == null || !slot.hasItem()) return ItemStack.EMPTY;
        ItemStack st = slot.getItem(), copy = st.copy();
        if (index < FILTER) {
            if (!moveItemStackTo(st, INV, END, index == 3)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(st, 0, 3, false)) {
            if (index < HOT ? !moveItemStackTo(st, HOT, END, false) : !moveItemStackTo(st, INV, HOT, false)) return ItemStack.EMPTY;
        }
        if (st.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
        if (st.getCount() == copy.getCount()) return ItemStack.EMPTY;
        slot.onTake(pl, st);
        return copy;
    }

    @Override public boolean stillValid(Player p) { return box.stillValid(p); }
}
