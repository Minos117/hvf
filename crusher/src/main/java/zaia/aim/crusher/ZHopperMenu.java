package zaia.aim.crusher;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** 0-4 hopper, 5-9 filter ghost slots, 10-36 inventory, 37-45 hotbar. */
public class ZHopperMenu extends AbstractContainerMenu {
    static final int FILTER = 5, INV = 10, HOT = 37, END = 46;
    final Container box;

    public ZHopperMenu(int id, Inventory inv) { this(id, inv, new SimpleContainer(5), new SimpleContainer(5)); }

    public ZHopperMenu(int id, Inventory inv, Container box, Container filter) {
        super(ZaiaCrusher.FHOPPER_MENU.get(), id);
        this.box = box;
        for (int c = 0; c < 5; c++) addSlot(new Slot(box, c, 44 + c * 18, 20));
        for (int c = 0; c < 5; c++) addSlot(new Slot(filter, c, 44 + c * 18, 44) {
            @Override public boolean mayPlace(ItemStack s) { return false; }
            @Override public boolean mayPickup(Player p) { return false; }
        });
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c + r * 9 + 9, 8 + c * 18, 77 + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, 8 + c * 18, 135));
    }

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
    public ItemStack quickMoveStack(Player pl, int index) {
        if (index >= FILTER && index < INV) return ItemStack.EMPTY;
        Slot slot = slots.get(index);
        if (slot == null || !slot.hasItem()) return ItemStack.EMPTY;
        ItemStack st = slot.getItem(), copy = st.copy();
        if (index < FILTER) {
            if (!moveItemStackTo(st, INV, END, true)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(st, 0, FILTER, false)) return ItemStack.EMPTY;
        if (st.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
        if (st.getCount() == copy.getCount()) return ItemStack.EMPTY;
        slot.onTake(pl, st);
        return copy;
    }

    @Override public boolean stillValid(Player p) { return box.stillValid(p); }
}
