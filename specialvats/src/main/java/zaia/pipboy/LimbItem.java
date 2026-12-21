package zaia.pipboy;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/** Bandage, splint, herbal poultice, stimpak, medkit: hold right click to treat the worst fitting limb (or use the Pip-Boy STAT page to pick one). */
public class LimbItem extends Item {
    final int kind;

    public LimbItem(int kind, int stack) { super(new Item.Properties().stacksTo(stack)); this.kind = kind; }

    @Override public int getUseDuration(ItemStack s) { return kind == Limb.STIMPAK ? 24 : kind == Limb.MEDKIT ? 40 : 28; }
    @Override public UseAnim getUseAnimation(ItemStack s) { return kind == Limb.STIMPAK ? UseAnim.BOW : UseAnim.BOW; }

    @Override
    public InteractionResultHolder<ItemStack> use(Level lv, Player p, InteractionHand h) {
        ItemStack s = p.getItemInHand(h);
        float[] a = lv.isClientSide ? Net.limbs : Limb.get(p);
        if (Limb.auto(kind, a) < 0 || p.getCooldowns().isOnCooldown(this)) {
            if (!lv.isClientSide) p.displayClientMessage(Component.translatable(kind == Limb.SPLINT ? "pipboy.limb.nosplint" : "pipboy.limb.nothing"), true);
            return InteractionResultHolder.fail(s);
        }
        p.startUsingItem(h);
        return InteractionResultHolder.consume(s);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack s, Level lv, LivingEntity e) {
        if (e instanceof ServerPlayer p) {
            int part = Limb.auto(kind, Limb.get(p));
            if (part >= 0) {
                Limb.apply(p, kind, part);
                if (!p.getAbilities().instabuild) s.shrink(1);
                p.getCooldowns().addCooldown(this, 20);
            }
        }
        return s;
    }
}
