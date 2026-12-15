package zaia.aim.crusher;

import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Nine ghost filter slots (click with an item to copy it in, empty hand to clear) and a whitelist/blacklist button. */
public class ZPipeMenu extends AbstractContainerMenu {
    final ContainerData data;
    private final ContainerLevelAccess access;

    public static ZPipeMenu client(MenuType<?> t, int id, Inventory inv) {
        return new ZPipeMenu(t, id, inv, new SimpleContainer(9), new SimpleContainerData(1), ContainerLevelAccess.NULL);
    }

    public ZPipeMenu(MenuType<?> t, int id, Inventory inv, Container filter, ContainerData data, ContainerLevelAccess access) {
        super(t, id);
        this.data = data; this.access = access;
        for (int c = 0; c < 9; c++) addSlot(new Slot(filter, c, 8 + c * 18, 24) {
            @Override public boolean mayPlace(ItemStack s) { return false; }
            @Override public boolean mayPickup(Player p) { return false; }
        });
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c + r * 9 + 9, 8 + c * 18, 68 + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, 8 + c * 18, 126));
        addDataSlots(data);
    }

    @Override
    public void clicked(int id, int button, ClickType type, Player pl) {
        if (id >= 0 && id < 9) {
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
        if (id == 0) { data.set(0, data.get(0) == 0 ? 1 : 0); return true; }
        return false;
    }

    @Override public ItemStack quickMoveStack(Player pl, int index) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player p) {
        return access == ContainerLevelAccess.NULL || access.evaluate((l, pos) -> p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0, true);
    }
}
