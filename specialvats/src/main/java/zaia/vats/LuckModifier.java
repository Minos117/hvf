package zaia.vats;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.Tags;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;
import org.jetbrains.annotations.NotNull;

/** Luck: each rare item in generated loot (chests, mob drops, fishing) has a chance to be doubled. Block drops are left alone. */
public class LuckModifier extends LootModifier {
    public static final Codec<LuckModifier> CODEC = RecordCodecBuilder.create(i -> codecStart(i).apply(i, LuckModifier::new));

    public LuckModifier(LootItemCondition[] conditions) { super(conditions); }

    private static ServerPlayer who(LootContext c) {
        Entity e = c.getParamOrNull(LootContextParams.LAST_DAMAGE_PLAYER);
        if (e == null) e = c.getParamOrNull(LootContextParams.KILLER_ENTITY);
        if (!(e instanceof ServerPlayer)) e = c.getParamOrNull(LootContextParams.THIS_ENTITY);
        if (e instanceof FishingHook h) e = h.getPlayerOwner();
        return e instanceof ServerPlayer sp ? sp : null;
    }

    private static boolean rare(ItemStack s) {
        Item i = s.getItem();
        return s.getRarity() != Rarity.COMMON || s.isEnchanted() || s.is(Tags.Items.GEMS) || s.is(Tags.Items.INGOTS_GOLD)
                || s.is(Tags.Items.INGOTS_NETHERITE) || i == Items.NETHER_STAR;
    }

    @Override
    protected @NotNull ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext ctx) {
        if (ctx.hasParam(LootContextParams.BLOCK_STATE)) return loot;
        ServerPlayer p = who(ctx);
        SpecialData d = p == null ? null : SpecialData.of(p);
        if (d == null || !d.locked || d.luckChance() <= 0) return loot;
        ObjectArrayList<ItemStack> extra = new ObjectArrayList<>();
        for (ItemStack s : loot) if (rare(s) && ctx.getRandom().nextFloat() < d.luckChance()) extra.add(s.copy());
        loot.addAll(extra);
        return loot;
    }

    @Override public Codec<? extends IGlobalLootModifier> codec() { return CODEC; }
}
