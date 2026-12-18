package zaia.lock;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;
import org.jetbrains.annotations.NotNull;

/** adds lockpicks to chest loot; the player's Luck (attribute / potion) raises the chance */
public class PickLoot extends LootModifier {
    public static final Codec<PickLoot> CODEC = RecordCodecBuilder.create(i -> codecStart(i).apply(i, PickLoot::new));

    public PickLoot(LootItemCondition[] c) { super(c); }

    @Override
    protected @NotNull ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext ctx) {
        var id = ctx.getQueriedLootTableId();
        if (id == null || !id.getPath().startsWith("chests/")) return loot;
        double chance = LockConfig.PICK_CHANCE.get() + 0.1 * ctx.getLuck();
        if (ctx.getRandom().nextDouble() < chance)
            loot.add(new ItemStack(ZaiaLock.PICK.get(), 1 + ctx.getRandom().nextInt(3)));
        return loot;
    }

    @Override public Codec<? extends IGlobalLootModifier> codec() { return CODEC; }
}
