package zaia.aim.crusher;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Hammer: input, hammer, coal, 1 result. Sieve: input, mesh, coal, 20 results. data: progress, total, burn, burnMax. */
public class ZAutoMenu extends AbstractContainerMenu {
    final Container box;
    final ContainerData data;
    final boolean sieve;
    final int machineSlots, invStart;

    public static ZAutoMenu client(MenuType<?> t, int id, Inventory inv, boolean sieve) {
        return new ZAutoMenu(t, id, inv, new SimpleContainer(sieve ? 23 : 4), new SimpleContainerData(7), sieve);
    }

    public ZAutoMenu(MenuType<?> t, int id, Inventory inv, Container box, ContainerData data, boolean sieve) {
        super(t, id);
        this.box = box; this.data = data; this.sieve = sieve;
        int[][] pos = sieve ? new int[][]{{34, 22}, {34, 46}, {34, 74}} : new int[][]{{44, 26}, {72, 26}, {58, 56}};
        for (int i = 0; i < 3; i++) {
            final int slot = i;
            addSlot(new Slot(box, i, pos[i][0], pos[i][1]) { @Override public boolean mayPlace(ItemStack s) { return box.canPlaceItem(slot, s); } });
        }
        if (sieve) {
            for (int r = 0; r < 4; r++) for (int c = 0; c < 5; c++) addSlot(outSlot(3 + r * 5 + c, 105 + c * 18, 18 + r * 18));
        } else addSlot(outSlot(3, 132, 26));
        machineSlots = slots.size();
        invStart = machineSlots;
        int ox = sieve ? 26 : 8, oy = sieve ? 102 : 84;
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c + r * 9 + 9, ox + c * 18, oy + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, ox + c * 18, oy + 58));
        addDataSlots(data);
    }

    private Slot outSlot(int i, int x, int y) { return new Slot(box, i, x, y) { @Override public boolean mayPlace(ItemStack s) { return false; } }; }

    @Override
    public ItemStack quickMoveStack(Player pl, int index) {
        Slot slot = slots.get(index);
        if (slot == null || !slot.hasItem()) return ItemStack.EMPTY;
        ItemStack st = slot.getItem(), copy = st.copy();
        int end = slots.size(), hot = end - 9;
        if (index < machineSlots) {
            if (!moveItemStackTo(st, invStart, end, true)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(st, 0, 3, false)) {
            if (index < hot ? !moveItemStackTo(st, hot, end, false) : !moveItemStackTo(st, invStart, hot, false)) return ItemStack.EMPTY;
        }
        if (st.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
        if (st.getCount() == copy.getCount()) return ItemStack.EMPTY;
        slot.onTake(pl, st);
        return copy;
    }

    @Override public boolean stillValid(Player p) { return box.stillValid(p); }
}
