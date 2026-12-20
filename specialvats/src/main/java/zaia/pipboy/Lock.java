package zaia.pipboy;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Locked inventory slots (L key): a locked item is not moved into a container (Enter, click, Store all, shift-click) and not dropped from the lists.
 * A lock belongs to a slot AND the item that was in it: if another item ends up in that slot the lock no longer applies. Saved per world.
 */
final class Lock {
    private static final Map<Integer, ItemStack> LOCKED = new HashMap<>();
    private static String loadedKey;

    private Lock() { }

    private static Path file() { return WorldKey.file("locks", "txt"); }

    private static void load() {
        String k = WorldKey.key();
        if (k.equals(loadedKey)) return;
        loadedKey = k;
        LOCKED.clear();
        try {
            if (!Files.exists(file())) return;
            for (String l : Files.readAllLines(file())) {
                int bar = l.indexOf('|');
                if (bar < 1) continue;
                LOCKED.put(Integer.parseInt(l.substring(0, bar).trim()), ItemStack.of(TagParser.parseTag(l.substring(bar + 1))));
            }
        } catch (Exception ignored) { }
    }

    private static void save() {
        try {
            List<String> l = new ArrayList<>();
            for (Map.Entry<Integer, ItemStack> e : LOCKED.entrySet()) {
                ItemStack one = e.getValue().copy(); one.setCount(1);
                l.add(e.getKey() + "|" + one.save(new CompoundTag()));
            }
            Files.write(file(), l);
        } catch (Exception ignored) { }
    }

    /** is inventory index inv (0-8 hotbar, 9-35 backpack, 36-39 armor, 40 offhand) locked while it holds s? */
    static boolean is(int inv, ItemStack s) {
        load();
        ItemStack k = LOCKED.get(inv);
        return k != null && !s.isEmpty() && Fav.same(k, s);
    }

    /** a slot of an open container menu that belongs to the player's inventory and is locked */
    static boolean isMenuSlot(Slot sl) {
        return sl != null && sl.container instanceof Inventory && is(sl.getContainerSlot(), sl.getItem());
    }

    /** returns true when the slot is locked afterwards */
    static boolean toggle(int inv, ItemStack s) {
        load();
        if (s.isEmpty()) return false;
        boolean now = !is(inv, s);
        if (now) { ItemStack one = s.copy(); one.setCount(1); LOCKED.put(inv, one); }
        else LOCKED.remove(inv);
        save();
        return now;
    }
}
