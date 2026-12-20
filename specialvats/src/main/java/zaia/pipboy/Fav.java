package zaia.pipboy;

import net.minecraft.client.Minecraft;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.TagParser;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.*;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** 12 favourite items: 3 each on top, right, bottom and left of the quick menu (F). One list for every world, saved in config/pipboy-favorites/all.txt. */
final class Fav {
    static final ItemStack[] SLOT = new ItemStack[12];

    private Fav() { }

    private static boolean loaded;

    private static Path file() {
        Path dir = FMLPaths.CONFIGDIR.get().resolve("pipboy-favorites");
        try { Files.createDirectories(dir); } catch (Exception ignored) { }
        return dir.resolve("all.txt");
    }

    /** first start after the update: take over the list of the world that was played last */
    private static void migrate(Path to) {
        try (var st = Files.list(to.getParent())) {
            st.filter(p -> p.toString().endsWith(".txt") && !p.equals(to))
              .max(java.util.Comparator.<Path>comparingLong(p -> p.toFile().lastModified()))
              .ifPresent(p -> { try { Files.copy(p, to); } catch (Exception ignored) { } });
        } catch (Exception ignored) { }
    }

    static void load() {
        if (loaded) return;
        loaded = true;
        java.util.Arrays.fill(SLOT, ItemStack.EMPTY);
        try {
            if (!Files.exists(file())) migrate(file());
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

    /** a bucket of anything (water, lava, oil, milk) is the same favourite as an empty bucket; mob buckets are something else */
    private static boolean bucket(ItemStack s) {
        Item i = s.getItem();
        return (i instanceof BucketItem && !(i instanceof MobBucketItem)) || i == Items.MILK_BUCKET;
    }

    /** same favourite? Ammo in the magazine, durability etc. change all the time, so they are ignored; a TACZ gun is identified by its GunId */
    static boolean same(ItemStack a, ItemStack b) {
        if (a.isEmpty() || b.isEmpty()) return false;
        if (bucket(a) && bucket(b)) return true;
        if (a.getItem() != b.getItem()) return false;
        CompoundTag ta = a.getTag(), tb = b.getTag();
        if (ta == null && tb == null) return true;
        if ((ta != null && ta.contains("GunId")) || (tb != null && tb.contains("GunId")))
            return ta != null && tb != null && ta.getString("GunId").equals(tb.getString("GunId"));
        // tanks and other fluid containers: what is inside (water, oil, nothing) does not make it another item
        if (a.getCapability(ForgeCapabilities.FLUID_HANDLER_ITEM).isPresent()) return true;
        ta = ta == null ? new CompoundTag() : ta.copy();
        tb = tb == null ? new CompoundTag() : tb.copy();
        for (String k : VOLATILE) { ta.remove(k); tb.remove(k); }
        return ta.equals(tb);
    }

    /** true when the stack is one of the 12 favourites */
    static boolean is(ItemStack s) {
        load();
        if (s.isEmpty()) return false;
        for (ItemStack f : SLOT) if (!f.isEmpty() && f.getItem() == s.getItem() && same(f, s)) return true;      // exact item: a full bucket is not blocked just because an empty one is favourite
        return false;
    }

    static void clear(int i) { SLOT[i] = ItemStack.EMPTY; save(); }

    /** inventory index (0-35 main, 36-39 armor, 40 offhand) of the first stack matching the favourite, or -1 */
    static int find(Inventory inv, ItemStack fav) {
        if (fav.isEmpty()) return -1;
        int loose = -1;
        for (int i = 0; i < 41; i++) {
            ItemStack s = i < 36 ? inv.items.get(i) : i < 40 ? inv.armor.get(i - 36) : inv.offhand.get(0);
            if (s.isEmpty() || !same(s, fav)) continue;
            if (s.getItem() == fav.getItem()) return i;     // the very same item first (an empty bucket before a full one)
            if (loose < 0) loose = i;
        }
        return loose;
    }

    /** the stack in the inventory that stands for this favourite (real ammo, durability, contents), else the saved one */
    static ItemStack actual(Inventory inv, ItemStack fav) {
        int i = find(inv, fav);
        if (i < 0) return fav;
        return i < 36 ? inv.items.get(i) : i < 40 ? inv.armor.get(i - 36) : inv.offhand.get(0);
    }

    static int count(Inventory inv, ItemStack fav) {
        int n = 0;
        for (ItemStack s : inv.items) if (s.getItem() == fav.getItem() && same(s, fav)) n += s.getCount();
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
        if (i == 40) { ClientEvents.swapOff(mc); return true; }      // it is in the left hand: swap it into the main hand
        if (i >= 36) return true;
        if (SLOT[slot].getItem() instanceof ArmorItem) mc.gameMode.handleInventoryMouseClick(0, menuSlot(i), 0, ClickType.QUICK_MOVE, p);
        else if (i < 9) {
            p.getInventory().selected = i;
            mc.getConnection().send(new ServerboundSetCarriedItemPacket(i));
        } else mc.gameMode.handleInventoryMouseClick(0, menuSlot(i), p.getInventory().selected, ClickType.SWAP, p);
        return true;
    }
}
