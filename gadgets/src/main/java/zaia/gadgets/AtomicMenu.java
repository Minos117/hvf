package zaia.gadgets;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Fusion Atomic X screen: buttons 0-5 choose the delay, 10 arms, 11 disarms (only while more than 3 s are left). No item slots, only your inventory. */
public class AtomicMenu extends AbstractContainerMenu {
    final ContainerData data;
    final BlockPos pos;

    public AtomicMenu(int id, Inventory inv, BlockPos pos) { this(id, inv, pos, new SimpleContainerData(3)); }

    public AtomicMenu(int id, Inventory inv, BlockPos pos, ContainerData d) {
        super(Reg.ATOMIC_MENU.get(), id);
        this.pos = pos;
        data = d;
        addDataSlots(d);
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c + r * 9 + 9, 8 + c * 18, 148 + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, 8 + c * 18, 206));
    }

    @Override
    public boolean clickMenuButton(Player p, int id) {
        if (!(p.level().getBlockEntity(pos) instanceof AtomicBomb.BE be)) return false;
        if (id >= 0 && id < AtomicBomb.DELAYS.length && be.left < 0) { be.idx = id; be.setChanged(); return true; }
        if ((id == 20 || id == 21) && be.left < 0) {
            be.radius = Math.max(32, Math.min(250, be.radius + (id == 21 ? 16 : -16)));
            be.setChanged();
            return true;
        }
        if (id == 10 && be.left < 0) { be.arm(); return true; }
        if (id == 11 && be.left > 60) { be.left = -1; be.setChanged(); return true; }
        return false;
    }

    @Override public ItemStack quickMoveStack(Player p, int i) { return ItemStack.EMPTY; }

    @Override
    public boolean stillValid(Player p) {
        return p.level().getBlockState(pos).is(Reg.ATOMIC.get()) && p.distanceToSqr(pos.getX() + 1, pos.getY() + 2, pos.getZ() + 1) <= 64;
    }
}
