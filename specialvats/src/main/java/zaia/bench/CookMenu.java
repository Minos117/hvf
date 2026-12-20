package zaia.bench;

import net.minecraft.core.BlockPos;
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
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraftforge.common.ForgeHooks;

/** slot 0 = fuel, 1..9 = blacklist ghost slots, 10.. = player inventory */
public class CookMenu extends AbstractContainerMenu {
    final CookBE be;
    final ContainerData data;
    final BlockPos pos;

    public CookMenu(int id, Inventory inv, BlockPos pos) {
        this(id, inv, inv.player.level().isClientSide ? null : inv.player.level().getBlockEntity(pos) instanceof CookBE c ? c : null, pos);
    }

    public CookMenu(int id, Inventory inv, CookBE be) { this(id, inv, be, be.getBlockPos()); }

    private CookMenu(int id, Inventory inv, CookBE be, BlockPos pos) {
        super(Bench.COOK_MENU.get(), id);
        this.be = be;
        this.pos = pos;
        Container fuel = be != null ? be.fuel : new SimpleContainer(1);
        Container black = be != null ? be.black : new SimpleContainer(9);
        data = be != null ? new ContainerData() {
            @Override public int get(int i) { return i == 0 ? Math.min(be.pool, 32767) : Math.min(be.poolMax, 32767); }
            @Override public void set(int i, int v) { }
            @Override public int getCount() { return 2; }
        } : new SimpleContainerData(2);
        addSlot(new Slot(fuel, 0, 26, 22) {
            @Override public boolean mayPlace(ItemStack s) { return ForgeHooks.getBurnTime(s, RecipeType.SMELTING) > 0; }
        });
        for (int i = 0; i < 9; i++) addSlot(new Slot(black, i, 8 + i * 18, 76) {
            @Override public boolean mayPlace(ItemStack s) { return false; }
            @Override public boolean mayPickup(Player p) { return false; }
        });
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inv, 9 + r * 9 + c, 8 + c * 18, 108 + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, 8 + c * 18, 166));
        addDataSlots(data);
    }

    @Override
    public void clicked(int id, int button, ClickType type, Player p) {
        if (id >= 1 && id <= 9) { // ghost slot: set to the carried item, or clear
            Slot s = slots.get(id);
            ItemStack c = getCarried();
            s.set(c.isEmpty() ? ItemStack.EMPTY : c.copyWithCount(1));
            return;
        }
        super.clicked(id, button, type, p);
    }

    @Override
    public ItemStack quickMoveStack(Player p, int idx) {
        Slot s = slots.get(idx);
        if (s == null || !s.hasItem() || (idx >= 1 && idx <= 9)) return ItemStack.EMPTY;
        ItemStack st = s.getItem(), copy = st.copy();
        if (idx == 0) { if (!moveItemStackTo(st, 10, 46, true)) return ItemStack.EMPTY; }
        else if (!moveItemStackTo(st, 0, 1, false)) return ItemStack.EMPTY;
        if (st.isEmpty()) s.set(ItemStack.EMPTY); else s.setChanged();
        return copy;
    }

    @Override
    public boolean stillValid(Player p) {
        return be == null ? true : !be.isRemoved() && p.distanceToSqr(be.getBlockPos().getX() + 1.0, be.getBlockPos().getY() + 0.5, be.getBlockPos().getZ() + 1.0) <= 64;
    }
}
