package zaia.godench;

import com.google.common.base.Suppliers;
import com.mojang.serialization.Codec;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;
import org.jetbrains.annotations.NotNull;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/** Global loot modifier: enchanted books that drop as loot get higher levels (x multiplier, capped). */
public class BookBoost extends LootModifier {
    public static final Supplier<Codec<BookBoost>> CODEC = Suppliers.memoize(() -> com.mojang.serialization.codecs.RecordCodecBuilder.create(inst -> codecStart(inst).apply(inst, BookBoost::new)));

    public BookBoost(LootItemCondition[] conditions) { super(conditions); }

    @NotNull
    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext ctx) {
        double mult = GodConfig.BOOK_MULT.get();
        int cap = GodConfig.BOOK_CAP.get();
        if (mult <= 1.0) return loot;
        for (ItemStack s : loot) {
            if (!s.is(Items.ENCHANTED_BOOK)) continue;
            Map<Enchantment, Integer> m = EnchantmentHelper.getEnchantments(s), out = new LinkedHashMap<>();
            boolean changed = false;
            for (var e : m.entrySet()) {
                int lv = e.getValue(), max = e.getKey().getMaxLevel();
                int nl = lv;
                if (max > 1) nl = Math.max(lv, Math.min(cap, (int) Math.round(lv * mult)));
                if (nl != lv) changed = true;
                out.put(e.getKey(), nl);
            }
            if (changed) {
                s.removeTagKey("StoredEnchantments");
                for (var e : out.entrySet()) EnchantedBookItem.addEnchantment(s, new net.minecraft.world.item.enchantment.EnchantmentInstance(e.getKey(), e.getValue()));
            }
        }
        return loot;
    }

    @Override
    public Codec<? extends IGlobalLootModifier> codec() { return CODEC.get(); }
}
