package zaia.cotton;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ShearsItem;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;
import org.jetbrains.annotations.NotNull;

/** breaking grass / tall grass / ferns (not with shears) has a chance to drop cotton seeds */
public class GrassSeeds extends LootModifier {
    public static final Codec<GrassSeeds> CODEC = RecordCodecBuilder.create(i -> codecStart(i).apply(i, GrassSeeds::new));
    private static final float CHANCE = 0.12f;

    public GrassSeeds(LootItemCondition[] c) { super(c); }

    @Override
    protected @NotNull ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext ctx) {
        BlockState st = ctx.getParamOrNull(LootContextParams.BLOCK_STATE);
        if (st == null || !(st.is(Blocks.GRASS) || st.is(Blocks.TALL_GRASS) || st.is(Blocks.FERN) || st.is(Blocks.LARGE_FERN))) return loot;
        ItemStack tool = ctx.getParamOrNull(LootContextParams.TOOL);
        if (tool != null && tool.getItem() instanceof ShearsItem) return loot;
        if (ctx.getRandom().nextFloat() < CHANCE) loot.add(new ItemStack(ZaiaCotton.SEEDS.get()));
        return loot;
    }

    @Override public Codec<? extends IGlobalLootModifier> codec() { return CODEC; }
}
