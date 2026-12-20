package zaia.gadgets;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** drone battery, tier 1 to 3 hold 1x / 4x / 16x the base capacity, tier 4 (Infinity) never runs out */
public class BatteryItem extends Item {
    public final int tier;
    public BatteryItem() { this(1); }
    public BatteryItem(int tier) { super(new Item.Properties().stacksTo(1).rarity(tier >= 4 ? Rarity.EPIC : tier == 3 ? Rarity.RARE : tier == 2 ? Rarity.UNCOMMON : Rarity.COMMON)); this.tier = tier; }

    public boolean infinite() { return tier >= 4; }
    public int mult() { return tier >= 4 ? 1 : tier == 3 ? 16 : tier == 2 ? 4 : 1; }

    @Override public boolean isFoil(ItemStack s) { return infinite(); }
    @Override public boolean isBarVisible(ItemStack s) { return !infinite(); }
    @Override public int getBarWidth(ItemStack s) { return Math.round(13f * Charge.get(s) / Math.max(1, Charge.cap(s))); }
    @Override public int getBarColor(ItemStack s) { return tier == 3 ? 0xC070FF : tier == 2 ? 0x55FF88 : 0x55CCFF; }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> tip, TooltipFlag f) {
        if (infinite()) tip.add(Component.translatable("tip.zaiagadgets.infinite"));
        else tip.add(Component.translatable("tip.zaiagadgets.charge", Charge.get(s), Charge.cap(s)));
    }
}
