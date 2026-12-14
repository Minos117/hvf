package zaia.gadgets;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** Vergil-style Mirage Edge: a sword (left click melee, enchantable) that also fires spectral swords. */
public class MirageEdge extends SwordItem {
    public MirageEdge() {
        super(Tiers.DIAMOND, 3, -2.4f, new Item.Properties().stacksTo(1).fireResistant());
    }

    @Override public UseAnim getUseAnimation(ItemStack s) { return UseAnim.BOW; }
    @Override public int getUseDuration(ItemStack s) { return 72000; }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand h) {
        ItemStack s = p.getItemInHand(h);
        p.startUsingItem(h);
        return InteractionResultHolder.consume(s);
    }

    /** Right click released: fire one sword along the view direction (range 20 blocks, see SummonedSword.RANGE). */
    @Override
    public void releaseUsing(ItemStack stack, Level level, LivingEntity entity, int timeLeft) {
        if (level.isClientSide() || !(entity instanceof Player p)) return;
        if (getUseDuration(stack) - timeLeft < 5) return;
        Vec3 look = p.getLookAngle();
        Vec3 pos = p.getEyePosition().add(look.scale(0.6));
        launch(level, p, stack, pos, look, 4.0f);
        p.getCooldowns().addCooldown(this, 10);
    }

    public static void launch(Level level, Player p, ItemStack stack, Vec3 pos, Vec3 dir, float speed) {
        SummonedSword sw = new SummonedSword(level, p);
        int sharp = EnchantmentHelper.getTagEnchantmentLevel(Enchantments.SHARPNESS, stack);
        sw.setBaseDamage(1.4 + 0.35 * sharp);
        if (EnchantmentHelper.getTagEnchantmentLevel(Enchantments.FIRE_ASPECT, stack) > 0) sw.setSecondsOnFire(100);
        sw.setPos(pos.x, pos.y, pos.z);
        sw.shoot(dir.x, dir.y, dir.z, speed, 0f);
        level.addFreshEntity(sw);
    }
}
