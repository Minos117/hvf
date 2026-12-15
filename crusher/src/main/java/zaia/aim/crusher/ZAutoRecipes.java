package zaia.aim.crusher;

import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.Container;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.providers.number.NumberProvider;
import net.minecraftforge.registries.ForgeRegistries;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Reads Ex Deorum's hammer and sieve recipes without compiling against it: recipe types are looked up by id,
 * the recipe fields (result, resultAmount, mesh, byHandOnly) are read by reflection.
 */
public final class ZAutoRecipes {
    private static final Map<String, Field> FIELDS = new HashMap<>();
    private static final Map<Item, Boolean> HAMMERABLE = new HashMap<>(), SIEVABLE = new HashMap<>();

    private ZAutoRecipes() {}

    public static void clear() { HAMMERABLE.clear(); SIEVABLE.clear(); }

    @SuppressWarnings({"unchecked", "rawtypes"})
    private static List<Recipe<?>> all(Level l, String type) {
        RecipeType t = ForgeRegistries.RECIPE_TYPES.getValue(new ResourceLocation("exdeorum", type));
        if (t == null) return List.of();
        RecipeManager rm = l.getRecipeManager();
        return new ArrayList<>(rm.getAllRecipesFor(t));
    }

    private static Object field(Object o, String name) {
        try {
            Field f = FIELDS.computeIfAbsent(o.getClass().getName() + "#" + name, k -> {
                for (Class<?> c = o.getClass(); c != null; c = c.getSuperclass()) {
                    try { Field x = c.getDeclaredField(name); x.setAccessible(true); return x; } catch (NoSuchFieldException ignored) { }
                }
                return null;
            });
            return f == null ? null : f.get(o);
        } catch (Exception e) { return null; }
    }

    private static boolean matches(Recipe<?> r, ItemStack s) {
        // Ex Deorum's getIngredients() returns an empty list, so read the ingredient field directly
        Object ing = field(r, "ingredient");
        if (ing instanceof Ingredient i) return i.test(s);
        NonNullList<Ingredient> l = r.getIngredients();
        return !l.isEmpty() && l.get(0).test(s);
    }

    public static boolean isHammer(ItemStack s) { return s.is(ItemTags.create(new ResourceLocation("exdeorum", "hammers"))) || isCompressedHammer(s); }
    public static boolean isCompressedHammer(ItemStack s) { return s.is(ItemTags.create(new ResourceLocation("exdeorum", "compressed_hammers"))); }
    public static boolean isMesh(ItemStack s) { return s.is(ItemTags.create(new ResourceLocation("exdeorum", "sieve_meshes"))); }

    private static String hammerType(boolean compressed) { return compressed ? "compressed_hammer" : "hammer"; }

    public static boolean hammerable(Level l, ItemStack s, boolean compressed) {
        if (l == null) return !s.isEmpty();
        for (Recipe<?> r : all(l, hammerType(compressed))) if (matches(r, s)) return true;
        return false;
    }

    /** item has a hammer recipe of either kind (cached) */
    public static boolean anyHammerable(Level l, ItemStack s) {
        if (l == null) return true;
        return HAMMERABLE.computeIfAbsent(s.getItem(), k -> hammerable(l, s, false) || hammerable(l, s, true));
    }

    public static boolean anySievable(Level l, ItemStack s) {
        if (l == null) return true;
        return SIEVABLE.computeIfAbsent(s.getItem(), k -> {
            for (String t : new String[]{"sieve", "compressed_sieve"}) for (Recipe<?> r : all(l, t)) if (matches(r, s)) return true;
            return false;
        });
    }

    private static LootContext ctx(ServerLevel l) {
        return new LootContext.Builder(new LootParams.Builder(l).create(LootContextParamSets.EMPTY)).create(null);
    }

    private static void roll(ServerLevel l, Recipe<?> r, List<ItemStack> out, LootContext c, int fortune, boolean hammer) {
        Object res = field(r, "result"), amt = field(r, "resultAmount");
        if (!(res instanceof Item item) || !(amt instanceof NumberProvider np)) return;
        int n = np.getInt(c);
        // Fortune, same rules as Ex Deorum: hammer = +1 item with 6%/3% per level, sieve = 30% per level to roll again
        if (fortune > 0) {
            if (hammer) { if (l.random.nextFloat() < (n == 0 ? 0.06f : 0.03f) * fortune) n++; }
            else for (int i = 0; i < fortune; i++) if (l.random.nextFloat() < 0.3f) n += np.getInt(c);
        }
        if (n <= 0) return;
        CompoundTag tag = null;
        Object t = field(r, "resultNbt");
        if (t instanceof CompoundTag ct) tag = ct.copy();
        while (n > 0) {
            int k = Math.min(n, item.getMaxStackSize());
            ItemStack st = new ItemStack(item, k);
            if (tag != null) st.setTag(tag.copy());
            out.add(st);
            n -= k;
        }
    }

    /** what hammering one item gives (first matching recipe only, like Ex Deorum) */
    public static List<ItemStack> hammer(ServerLevel l, ItemStack in, boolean compressed, int fortune) {
        List<ItemStack> out = new ArrayList<>();
        for (Recipe<?> r : all(l, hammerType(compressed))) {
            if (matches(r, in)) { roll(l, r, out, ctx(l), fortune, true); break; }
        }
        return out;
    }

    /** one sift: every sieve recipe for this input and mesh rolls separately */
    public static List<ItemStack> sift(ServerLevel l, ItemStack in, ItemStack mesh) {
        int fortune = mesh.getEnchantmentLevel(net.minecraft.world.item.enchantment.Enchantments.BLOCK_FORTUNE);
        List<ItemStack> out = new ArrayList<>();
        LootContext c = ctx(l);
        for (String t : new String[]{"sieve", "compressed_sieve"}) {
            for (Recipe<?> r : all(l, t)) {
                if (!matches(r, in)) continue;
                Object m = field(r, "mesh");
                if (!(m instanceof Item mi) || !mesh.is(mi)) continue;
                if (Boolean.TRUE.equals(field(r, "byHandOnly"))) continue;
                roll(l, r, out, c, fortune, false);
            }
        }
        // "No Pebble" enchantment (nopebble mod, looked up by id): 20% per level to drop pebbles, level 5 always
        var ench = net.minecraftforge.registries.ForgeRegistries.ENCHANTMENTS.getValue(new net.minecraft.resources.ResourceLocation("nopebble", "no_pebble"));
        int np = ench == null ? 0 : mesh.getEnchantmentLevel(ench);
        if (np > 0 && (np >= 5 || Math.random() < np * 0.2)) {
            out.removeIf(st -> {
                var k = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(st.getItem());
                return k != null && k.getNamespace().equals("exdeorum") && k.getPath().endsWith("_pebble");
            });
        }
        return out;
    }
}
