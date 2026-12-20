package zaia.vats;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

/**
 * C key, done on the server so nothing gets out of sync: puts whatever is in the right and left hand into free
 * backpack slots (hotbar only if the backpack is full) and remembers where; pressing C again with empty hands brings them back.
 */
public final class Holster {
    private static final String KEY = "zaiaHolster";

    static int free(Inventory inv, int skip) {
        for (int i = 9; i < 36; i++) if (inv.items.get(i).isEmpty()) return i;
        for (int i = 0; i < 9; i++) if (i != skip && inv.items.get(i).isEmpty()) return i;
        return -1;
    }

    public static void toggle(ServerPlayer p) {
        Inventory inv = p.getInventory();
        CompoundTag d = p.getPersistentData().getCompound(KEY);
        ItemStack main = p.getMainHandItem(), off = p.getOffhandItem();
        if (!main.isEmpty() || !off.isEmpty()) {
            CompoundTag nd = new CompoundTag();
            boolean full = false;
            if (!main.isEmpty()) {
                int s = free(inv, inv.selected);
                if (s < 0) full = true;
                else { inv.items.set(s, main.copy()); p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); nd.putInt("Main", s); }
            }
            if (!off.isEmpty()) {
                int s = free(inv, inv.selected);
                if (s < 0) full = true;
                else { inv.items.set(s, off.copy()); p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY); nd.putInt("Off", s); }
            }
            if (!nd.isEmpty()) p.getPersistentData().put(KEY, nd);
            if (full) p.displayClientMessage(Component.translatable("specialvats.holster.full"), true);
            else p.displayClientMessage(Component.translatable("specialvats.holster.away"), true);
        } else if (d.contains("Main") || d.contains("Off")) {
            if (d.contains("Main")) back(p, inv, d.getInt("Main"), InteractionHand.MAIN_HAND);
            if (d.contains("Off")) back(p, inv, d.getInt("Off"), InteractionHand.OFF_HAND);
            p.getPersistentData().remove(KEY);
        }
        inv.setChanged();
        p.containerMenu.broadcastChanges();
        p.inventoryMenu.broadcastChanges();
    }

    private static void back(ServerPlayer p, Inventory inv, int slot, InteractionHand h) {
        if (slot < 0 || slot >= inv.items.size()) return;
        ItemStack s = inv.items.get(slot);
        if (s.isEmpty() || !p.getItemInHand(h).isEmpty()) return;
        p.setItemInHand(h, s.copy());
        inv.items.set(slot, ItemStack.EMPTY);
    }

    private Holster() { }
}
