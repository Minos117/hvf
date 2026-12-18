package zaia.gadgets;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class FusionCoreItem extends Item {
    public FusionCoreItem() { super(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)); }

    @Override public boolean isBarVisible(ItemStack s) { return true; }
    @Override public int getBarWidth(ItemStack s) { return Math.round(13f * Charge.get(s) / Math.max(1, Charge.cap(s))); }
    @Override public int getBarColor(ItemStack s) { return Charge.get(s) <= 0 ? 0x884444 : 0x66FF88; }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> tip, TooltipFlag f) {
        tip.add(Component.translatable("tip.zaiagadgets.charge", Charge.get(s), Charge.cap(s)));
        tip.add(Component.translatable("tip.zaiagadgets.maxcap", 100L * Charge.cap(s) / GConfig.CORE_CAP.get()));
    }
}
