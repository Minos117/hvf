package zaia.pokeball;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.function.Supplier;

/** upgrade chips (speed / yield / life) and ore chips (tell the ore station what to dig) */
public class ChipItem extends Item {
    public enum Type { BLANK, SPEED, YIELD, LIFE, ORE }
    public final Type type;
    public final Supplier<Item> ore;
    public final int oreSlow;

    public ChipItem(Type t, Supplier<Item> ore, int oreSlow) { super(new Properties().stacksTo(t == Type.ORE || t == Type.BLANK ? 64 : 16)); type = t; this.ore = ore; this.oreSlow = oreSlow; }

    public boolean isUpgrade() { return type == Type.SPEED || type == Type.YIELD || type == Type.LIFE; }

    @Override public void appendHoverText(ItemStack s, Level l, List<Component> tip, TooltipFlag f) {
        if (type == Type.ORE) tip.add(Component.translatable("tip.zaiapokeball.ore_chip", ore.get().getDescription()));
        else tip.add(Component.translatable("tip.zaiapokeball.chip_" + type.name().toLowerCase()));
    }
}
