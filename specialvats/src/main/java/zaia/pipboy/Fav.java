package zaia.pipboy;

import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** 12 favourite items: 3 each on top, right, bottom and left of the quick menu (F). Saved per world in config/pipboy-favorites/<world>.txt. */
final class Fav {
    static final ItemStack[] SLOT = new ItemStack[12];

    private Fav() { }

    private static String loadedKey;

    private static Path file() { return WorldKey.file("favorites", "txt"); }

    static void load() {
        String k = WorldKey.key();
        if (k.equals(loadedKey)) return;
        loadedKey = k;
        java.util.Arrays.fill(SLOT, ItemStack.EMPTY);
        try {
            List<String> l = Files.exists(file()) ? Files.readAllLines(file()) : List.of();
            for (int i = 0; i < 12 && i < l.size(); i++) {
                String s = l.get(i).trim();
                if (!s.isEmpty()) SLOT[i] = ItemStack.of(TagParser.parseTag(s));
            }
        } catch (Exception ignored) { }
    }

    static void save() {
        try {
            List<String> l = new ArrayList<>();
            for (ItemStack s : SLOT) {
                if (s.isEmpty()) { l.add(""); continue; }
                ItemStack one = s.copy(); one.setCount(1);
                l.add(one.save(new CompoundTag()).toString());
            }
            Files.write(file(), l);
        } catch (Exception ignored) { }
    }

    static void set(int i, ItemStack s) {
        ItemStack one = s.copy(); one.setCount(1);
        for (int k = 0; k < 12; k++) if (k != i && same(SLOT[k], one)) SLOT[k] = ItemStack.EMPTY;     // one place per item
        SLOT[i] = one;
        save();
    }

    private static final String[] VOLATILE = {"Damage", "RepairCost", "Enchantments", "GunCurrentAmmoCount", "GunFireMode", "HasBulletInBarrel", "DummyAmmoAmount", "MaxDummyAmmoAmount", "display"};

    /** same favourite? Ammo in the magazine, durability etc. change all the time, so they are ignored; a TACZ gun is identified by its GunId */
    static boolean same(ItemStack a, ItemStack b) {
        if (a.isEmpty() || b.isEmpty() || a.getItem() != b.getItem()) return false;
        CompoundTag ta = a.getTag(), tb = b.getTag();
        if (ta == null && tb == null) return true;
        if ((ta != null && ta.contains("GunId")) || (tb != null && tb.contains("GunId")))
            return ta != null && tb != null && ta.getString("GunId").equals(tb.getString("GunId"));
        ta = ta == null ? new CompoundTag() : ta.copy();
        tb = tb == null ? new CompoundTag() : tb.copy();
        for (String k : VOLATILE) { ta.remove(k); tb.remove(k); }
        return ta.equals(tb);
    }

    /** true when the stack is one of the 12 favourites */
    static boolean is(ItemStack s) {
        load();
        if (s.isEmpty()) return false;
        for (ItemStack f : SLOT) if (!f.isEmpty() && same(f, s)) return true;
        return false;
    }

    static void clear(int i) { SLOT[i] = ItemStack.EMPTY; save(); }

    /** inventory index (0-35 main, 36-39 armor, 40 offhand) of the first stack matching the favourite, or -1 */
    static int find(Inventory inv, ItemStack fav) {
        if (fav.isEmpty()) return -1;
        for (int i = 0; i < 41; i++) {
            ItemStack s = i < 36 ? inv.items.get(i) : i < 40 ? inv.armor.get(i - 36) : inv.offhand.get(0);
            if (!s.isEmpty() && same(s, fav)) return i;
        }
        return -1;
    }

    static int count(Inventory inv, ItemStack fav) {
        int n = 0;
        for (ItemStack s : inv.items) if (same(s, fav)) n += s.getCount();
        return n;
    }

    private static int menuSlot(int i) { return i < 9 ? 36 + i : i < 36 ? i : i < 40 ? 8 - (i - 36) : 45; }

    /** hold the favourite in hand (or wear it, for armor); false when the player does not have it */
    static boolean use(int slot) {
        var mc = Minecraft.getInstance();
        var p = mc.player;
        if (p == null || mc.gameMode == null) return false;
        int i = find(p.getInventory(), SLOT[slot]);
        if (i < 0) return false;
        if (i >= 36) return true;
        if (SLOT[slot].getItem() instanceof ArmorItem) mc.gameMode.handleInventoryMouseClick(0, menuSlot(i), 0, ClickType.QUICK_MOVE, p);
        else if (i < 9) {
            p.getInventory().selected = i;
            mc.getConnection().send(new ServerboundSetCarriedItemPacket(i));
        } else mc.gameMode.handleInventoryMouseClick(0, menuSlot(i), p.getInventory().selected, ClickType.SWAP, p);
        return true;
    }
}
