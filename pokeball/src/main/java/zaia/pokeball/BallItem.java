package zaia.pokeball;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.List;

/** empty ball: throw to capture; full ball (keeps a whole mob): throw to let it out */
public class BallItem extends Item {
    private final boolean full;

    public BallItem(Properties p, boolean full) { super(p); this.full = full; }

    @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) {
        ItemStack s = p.getItemInHand(h);
        l.playSound(null, p.getX(), p.getY(), p.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS, 0.5f, 0.6f);
        p.getCooldowns().addCooldown(this, 10);
        if (!l.isClientSide) {
            PokeballEntity e = new PokeballEntity(l, p);
            ItemStack one = s.copy(); one.setCount(1);
            e.setItem(one);
            e.shootFromRotation(p, p.getXRot(), p.getYRot(), 0f, 1.6f, 1f);
            l.addFreshEntity(e);
        }
        p.awardStat(net.minecraft.stats.Stats.ITEM_USED.get(this));
        if (!p.getAbilities().instabuild) s.shrink(1);
        return InteractionResultHolder.sidedSuccess(s, l.isClientSide);
    }

    @Override public boolean isFoil(ItemStack s) { return full; }

    @Override public Component getName(ItemStack s) {
        CompoundTag t = s.getTag();
        if (full && t != null && t.contains("MobName")) return Component.translatable(getDescriptionId()).append(" - " + t.getString("MobName"));
        return super.getName(s);
    }

    @Override public void appendHoverText(ItemStack s, Level l, List<Component> tip, net.minecraft.world.item.TooltipFlag f) {
        CompoundTag t = s.getTag();
        if (full && t != null && t.contains("Hp")) {
            tip.add(Component.translatable("tip.zaiapokeball.hp", String.format("%.0f", t.getFloat("Hp")), String.format("%.0f", t.getFloat("MaxHp"))));
            if (t.contains("Mob")) {
                CompoundTag mob = t.getCompound("Mob");
                tip.add(Component.translatable("tip.zaiapokeball.level", Ally.level(Ally.forgeData(mob)), String.format("%.1f", Ally.life(mob) / (double) Ally.DAY)));
            }
            tip.add(Component.translatable("tip.zaiapokeball.throw"));
        }
    }
}
