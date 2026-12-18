package zaia.gadgets;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/** slot 0 = Fusion Core, slot 1 = Drone Battery */
public class ChargerBE extends SlotBE {
    public ChargerBE(BlockPos p, BlockState s) { super(Reg.CHARGER_BE.get(), p, s, 2, new EBuf(8000, 2000, 0)); }

    public static void tick(Level l, BlockPos p, BlockState s, ChargerBE be) {
        if (l.isClientSide || be.buf.e <= 0) return;
        for (int i = 0; i < 2; i++) {
            ItemStack it = be.items.get(i);
            if (it.isEmpty() || be.buf.e <= 0) continue;
            int give = Charge.receive(it, Math.min(be.buf.e, GConfig.CHARGE_RATE.get()), false);
            if (give > 0) { be.buf.e -= give; be.setChanged(); }
        }
    }
}
