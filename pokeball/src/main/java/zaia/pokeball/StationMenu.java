package zaia.pokeball;

import net.minecraft.core.BlockPos;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

public class StationMenu extends AbstractContainerMenu {
    final Kind kind;
    final ContainerData data;
    final StationBE be;
    final int machine;

    public static StationMenu client(int id, Inventory inv, FriendlyByteBuf buf) {
        BlockPos p = buf.readBlockPos();
        Kind k = inv.player.level().getBlockState(p).getBlock() instanceof StationBlock sb ? sb.kind : Kind.WOOD;
        return new StationMenu(id, inv, new SimpleContainer(StationBE.SIZE), new SimpleContainerData(5), k, null);
    }
    public StationMenu(int id, Inventory inv, StationBE be) { this(id, inv, be.inv, be.data, be.kind(), be); }

    private StationMenu(int id, Inventory inv, Container box, ContainerData data, Kind kind, StationBE be) {
        super(ZaiaPokeball.STATION_MENU.get(), id);
        this.kind = kind; this.data = data; this.be = be;
        addSlot(new Slot(box, StationBE.BALL, 8, 18) {
            @Override public boolean mayPlace(ItemStack s) { return StationBE.isFullBall(s); }
            @Override public int getMaxStackSize() { return 1; }
        });
        addSlot(new Slot(box, StationBE.FOOD, 8, 40) { @Override public boolean mayPlace(ItemStack s) { return s.isEdible(); } });
        for (int i = 0; i < 3; i++) addSlot(new Slot(box, StationBE.CHIP0 + i, 116 + i * 18, 18) {
            @Override public boolean mayPlace(ItemStack s) { return s.getItem() instanceof ChipItem c && c.isUpgrade(); }
            @Override public int getMaxStackSize() { return 3; }
            @Override public int getMaxStackSize(ItemStack s) { return 3; }
        });
        for (int i = 0; i < kind.cfgSlots(); i++) addSlot(new Slot(box, StationBE.CFG0 + i, 32 + i * 18, 18) {
            @Override public boolean mayPlace(ItemStack s) {
                return kind == Kind.ORE ? s.getItem() instanceof ChipItem c && c.type == ChipItem.Type.ORE : StationBE.grownCrop(s) != null;
            }
            @Override public int getMaxStackSize() { return 1; }
        });
        for (int r = 0; r < 3; r++) for (int c = 0; c < 3; c++) addSlot(new Slot(box, StationBE.OUT0 + r * 3 + c, 116 + c * 18, 40 + r * 18) {
            @Override public boolean mayPlace(ItemStack s) { return false; }
        });
        machine = slots.size();
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c + r * 9 + 9, 8 + c * 18, 104 + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, 8 + c * 18, 162));
        addDataSlots(data);
    }

    @Override public boolean clickMenuButton(Player p, int id) {
        if (be != null && id >= 0 && id < kind.choices().length) { be.setChoice(id); return true; }
        return false;
    }

    @Override public ItemStack quickMoveStack(Player pl, int index) {
        Slot slot = slots.get(index);
        if (slot == null || !slot.hasItem()) return ItemStack.EMPTY;
        ItemStack st = slot.getItem(), copy = st.copy();
        int end = slots.size(), hot = end - 9;
        if (index < machine) {
            if (!moveItemStackTo(st, machine, end, true)) return ItemStack.EMPTY;
        } else {
            boolean moved = false;
            for (int i = 0; i < machine && !st.isEmpty(); i++) {
                Slot s = slots.get(i);
                if (s.mayPlace(st) && moveItemStackTo(st, i, i + 1, false)) moved = true;
            }
            if (!moved && (index < hot ? !moveItemStackTo(st, hot, end, false) : !moveItemStackTo(st, machine, hot, false))) return ItemStack.EMPTY;
        }
        if (st.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
        if (st.getCount() == copy.getCount()) return ItemStack.EMPTY;
        slot.onTake(pl, st);
        return copy;
    }

    @Override public boolean stillValid(Player p) {
        if (be == null || be.getLevel() == null) return true;
        var c = be.getBlockPos();
        return be.getLevel().getBlockEntity(c) == be && p.distanceToSqr(c.getX() + .5, c.getY() + .5, c.getZ() + 1.5) <= 100;
    }
}
