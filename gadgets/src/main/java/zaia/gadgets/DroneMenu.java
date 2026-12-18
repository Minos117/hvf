package zaia.gadgets;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

import java.util.function.Predicate;

public class DroneMenu extends AbstractContainerMenu {
    public static final String[] MODES = {"hostile", "all"};
    private final Container box;
    private final ContainerData data;
    private final BlockPos pos;

    public DroneMenu(int id, Inventory inv, net.minecraft.network.FriendlyByteBuf buf) { this(id, inv, new SimpleContainer(DroneBE.SIZE), new SimpleContainerData(1), buf.readBlockPos()); }

    public DroneMenu(int id, Inventory inv, Container box, ContainerData data, BlockPos pos) {
        super(Reg.DRONE_MENU.get(), id);
        this.box = box;
        this.data = data;
        this.pos = pos;
        addDataSlots(data);
        addSlot(new Only(box, 0, 26, 36, TaczLink::isGun));
        addSlot(new Only(box, 1, 62, 36, s -> s.getItem() instanceof BatteryItem));
        for (int i = 2; i < 5; i++) addSlot(new Only(box, i, 62 + 18 * (i - 1) + 18, 36, s -> !s.isEmpty() && !(s.getItem() instanceof FusionCoreItem) && !(s.getItem() instanceof BatteryItem) && !TaczLink.isGun(s)));
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c + r * 9 + 9, 8 + c * 18, 85 + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, 8 + c * 18, 143));
    }

    static final class Only extends Slot {
        private final Predicate<ItemStack> ok;
        Only(Container c, int i, int x, int y, Predicate<ItemStack> ok) { super(c, i, x, y); this.ok = ok; }
        @Override public boolean mayPlace(ItemStack s) { return ok.test(s); }
    }

    public int mode() { return data.get(0); }
    public BlockPos pos() { return pos; }

    @Override
    public boolean clickMenuButton(Player p, int id) {
        if (id == 1) { data.set(0, (data.get(0) + 1) % MODES.length); return true; }
        if (id == 0 && p.level() instanceof ServerLevel sl && p.level().getBlockEntity(pos) instanceof DroneBE be) {
            if (!TaczLink.isGun(be.getItem(0)) || Charge.get(be.getItem(1)) <= 0 || !hasAmmo(be)) {
                p.displayClientMessage(Component.translatable("msg.zaiagadgets.drone_need"), true);
                return true;
            }
            DroneEntity.deploy(sl, pos, be, p);
            p.closeContainer();
            return true;
        }
        return false;
    }

    private static boolean hasAmmo(DroneBE be) { for (int i = 2; i < 5; i++) if (!be.getItem(i).isEmpty()) return true; return false; }

    @Override
    public ItemStack quickMoveStack(Player p, int index) {
        Slot s = slots.get(index);
        if (s == null || !s.hasItem()) return ItemStack.EMPTY;
        ItemStack st = s.getItem(), copy = st.copy();
        if (index < DroneBE.SIZE) {
            if (!moveItemStackTo(st, DroneBE.SIZE, slots.size(), true)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(st, 0, DroneBE.SIZE, false)) return ItemStack.EMPTY;
        if (st.isEmpty()) s.setByPlayer(ItemStack.EMPTY); else s.setChanged();
        return copy;
    }

    @Override public boolean stillValid(Player p) { return box.stillValid(p); }
}
