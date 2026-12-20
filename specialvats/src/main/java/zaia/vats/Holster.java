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
                else { inv.items.set(s, main.copy()); p.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY); nd.putInt("Main", s); nd.put("MainItem", main.save(new CompoundTag())); }
            }
            if (!off.isEmpty()) {
                int s = free(inv, inv.selected);
                if (s < 0) full = true;
                else { inv.items.set(s, off.copy()); p.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY); nd.putInt("Off", s); nd.put("OffItem", off.save(new CompoundTag())); }
            }
            if (!nd.isEmpty()) p.getPersistentData().put(KEY, nd);
            if (full) p.displayClientMessage(Component.translatable("specialvats.holster.full"), true);
            else p.displayClientMessage(Component.translatable("specialvats.holster.away"), true);
        } else if (d.contains("Main") || d.contains("Off")) {
            if (d.contains("Main")) back(p, inv, d.getInt("Main"), d.getCompound("MainItem"), InteractionHand.MAIN_HAND);
            if (d.contains("Off")) back(p, inv, d.getInt("Off"), d.getCompound("OffItem"), InteractionHand.OFF_HAND);
            p.getPersistentData().remove(KEY);
        }
        inv.setChanged();
        p.containerMenu.broadcastChanges();
        p.inventoryMenu.broadcastChanges();
    }

    private static boolean match(ItemStack s, ItemStack want) {
        return !s.isEmpty() && (want.isEmpty() || ItemStack.isSameItemSameTags(s, want));
    }

    /** takes the remembered item back into the hand; if it was moved to another backpack slot meanwhile it is searched for there */
    private static void back(ServerPlayer p, Inventory inv, int slot, CompoundTag saved, InteractionHand h) {
        if (!p.getItemInHand(h).isEmpty()) return;
        ItemStack want = saved.isEmpty() ? ItemStack.EMPTY : ItemStack.of(saved);
        int at = -1;
        if (slot >= 0 && slot < inv.items.size() && match(inv.items.get(slot), want)) at = slot;
        else if (!want.isEmpty()) for (int i = 0; i < inv.items.size(); i++) if (match(inv.items.get(i), want)) { at = i; break; }
        if (at < 0 && !want.isEmpty() && slot >= 0 && slot < inv.items.size() && ItemStack.isSameItem(inv.items.get(slot), want)) at = slot;   // tags changed while it sat in the backpack
        if (at < 0) return;
        p.setItemInHand(h, inv.items.get(at).copy());
        inv.items.set(at, ItemStack.EMPTY);
    }

    private Holster() { }
}
