package zaia.godench;

import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads and writes enchantments through the normal item data ("Enchantments" / "StoredEnchantments"), so everything stays
 * compatible with vanilla and other mods. Levels up to 255 are what Minecraft 1.20.1 can read back from an item.
 */
public final class EnchantStore {
    public static final int HARD_MAX = 255;

    private EnchantStore() { }

    public static boolean isBook(ItemStack s) { return s.is(Items.BOOK) || s.is(Items.ENCHANTED_BOOK); }

    public static Map<Enchantment, Integer> get(ItemStack s) {
        ListTag tag = s.is(Items.ENCHANTED_BOOK) ? EnchantedBookItem.getEnchantments(s) : s.getEnchantmentTags();
        return new LinkedHashMap<>(EnchantmentHelper.deserializeEnchantments(tag));
    }

    /** returns the stack carrying exactly these enchantments (a plain book becomes an enchanted book and back) */
    public static ItemStack set(ItemStack s, Map<Enchantment, Integer> map) {
        if (isBook(s)) {
            if (map.isEmpty()) return new ItemStack(Items.BOOK, s.getCount());
            ItemStack out = s.is(Items.ENCHANTED_BOOK) ? s.copy() : new ItemStack(Items.ENCHANTED_BOOK, s.getCount());
            out.removeTagKey("StoredEnchantments");
            for (Map.Entry<Enchantment, Integer> e : map.entrySet()) EnchantedBookItem.addEnchantment(out, new EnchantmentInstance(e.getKey(), e.getValue()));
            return out;
        }
        ItemStack out = s.copy();
        EnchantmentHelper.setEnchantments(map, out);
        return out;
    }

    /** anything that can carry at least one enchantment (or already has some) */
    public static boolean canHold(ItemStack s) {
        if (s.isEmpty()) return false;
        if (isBook(s) || s.isEnchanted()) return true;
        for (Enchantment e : ForgeRegistries.ENCHANTMENTS.getValues()) if (e.canEnchant(s)) return true;
        return false;
    }

    /** every registered enchantment (vanilla and modded) that fits the stack, plus those it already has */
    public static List<Enchantment> compatible(ItemStack s) {
        List<Enchantment> out = new ArrayList<>();
        boolean book = isBook(s);
        Map<Enchantment, Integer> has = get(s);
        for (Enchantment e : ForgeRegistries.ENCHANTMENTS.getValues()) {
            if (has.containsKey(e) || (book ? e.isAllowedOnBooks() : e.canEnchant(s))) out.add(e);
        }
        return out;
    }
}
