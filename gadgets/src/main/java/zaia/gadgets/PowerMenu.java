package zaia.gadgets;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.function.Predicate;

/** generator (1 slot: Fusion Core) and charging station (slot 0: Fusion Core, slot 1: Drone Battery) */
public class PowerMenu extends AbstractContainerMenu {
    public final ContainerData data;
    private final Container box;

    public PowerMenu(MenuType<?> type, int id, Inventory inv, Container box, ContainerData data) {
        super(type, id);
        this.box = box;
        this.data = data;
        addDataSlots(data);
        if (box.getContainerSize() == 1) addSlot(new Only(box, 0, 80, 36, s -> s.getItem() instanceof FusionCoreItem));
        else {
            addSlot(new Only(box, 0, 44, 36, s -> s.getItem() instanceof FusionCoreItem));
            addSlot(new Only(box, 1, 114, 36, s -> s.getItem() instanceof BatteryItem));
        }
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c + r * 9 + 9, 8 + c * 18, 85 + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, 8 + c * 18, 143));
    }

    public int slots() { return box.getContainerSize(); }

    static final class Only extends Slot {
        private final Predicate<ItemStack> ok;
        Only(Container c, int i, int x, int y, Predicate<ItemStack> ok) { super(c, i, x, y); this.ok = ok; }
        @Override public boolean mayPlace(ItemStack s) { return ok.test(s); }
        @Override public int getMaxStackSize() { return 1; }
    }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        Slot s = slots.get(index);
        if (s == null || !s.hasItem()) return ItemStack.EMPTY;
        ItemStack st = s.getItem(), copy = st.copy();
        int n = box.getContainerSize();
        if (index < n) { if (!moveItemStackTo(st, n, slots.size(), true)) return ItemStack.EMPTY; }
        else if (!moveItemStackTo(st, 0, n, false)) return ItemStack.EMPTY;
        if (st.isEmpty()) s.setByPlayer(ItemStack.EMPTY); else s.setChanged();
        return copy;
    }

    @Override public boolean stillValid(Player p) { return box.stillValid(p); }
}
