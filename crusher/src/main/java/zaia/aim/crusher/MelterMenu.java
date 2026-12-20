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

public class MelterMenu extends AbstractContainerMenu {
    final ContainerData data;
    private final MelterBE be;
    private final int machine;

    public static MelterMenu client(int id, Inventory inv) { return new MelterMenu(id, inv, new SimpleContainer(MelterBE.SLOTS), new SimpleContainerData(9), null); }

    public MelterMenu(int id, Inventory inv, Container box, ContainerData data, MelterBE be) {
        super(ZaiaCrusher.MELTER_MENU.get(), id);
        this.data = data; this.be = be;
        addSlot(new Slot(box, 0, 26, 20) { @Override public boolean mayPlace(ItemStack s) { return MelterBE.isCobble(s); } });
        addSlot(new Slot(box, 1, 26, 50) { @Override public boolean mayPlace(ItemStack s) { return MelterBE.isCore(s); } @Override public int getMaxStackSize() { return 1; } });
        for (int i = 0; i < 5; i++) addSlot(new Slot(box, MelterBE.UP0 + i, 62 + i * 18, 20) {
            @Override public boolean mayPlace(ItemStack s) { return s.is(ZaiaCrusher.MELTER_UPGRADE.get()); }
            @Override public int getMaxStackSize() { return 1; }
        });
        machine = slots.size();
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c + r * 9 + 9, 8 + c * 18, 108 + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, 8 + c * 18, 166));
        addDataSlots(data);
    }

    @Override
    public ItemStack quickMoveStack(Player pl, int index) {
        Slot slot = slots.get(index);
        if (slot == null || !slot.hasItem()) return ItemStack.EMPTY;
        ItemStack st = slot.getItem(), copy = st.copy();
        int end = slots.size(), hot = end - 9;
        if (index < machine) {
            if (!moveItemStackTo(st, machine, end, true)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(st, 0, machine, false)) {
            if (index < hot ? !moveItemStackTo(st, hot, end, false) : !moveItemStackTo(st, machine, hot, false)) return ItemStack.EMPTY;
        }
        if (st.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
        if (st.getCount() == copy.getCount()) return ItemStack.EMPTY;
        slot.onTake(pl, st);
        return copy;
    }

    @Override
    public boolean stillValid(Player p) {
        if (be == null || be.getLevel() == null) return true;
        var c = be.getBlockPos();
        return be.getLevel().getBlockEntity(c) == be && p.distanceToSqr(c.getX() + .5, c.getY() + 4.5, c.getZ() + .5) <= 144;
    }
}
