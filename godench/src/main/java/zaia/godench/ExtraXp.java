package zaia.godench;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.TridentItem;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

/** Extra XP (levels I-V): mobs killed with the item drop more experience. */
public class ExtraXp extends Enchantment {
    public ExtraXp() { super(Rarity.RARE, EnchantmentCategory.BREAKABLE, new EquipmentSlot[]{EquipmentSlot.MAINHAND}); }

    @Override public int getMaxLevel() { return 5; }
    @Override public int getMinCost(int l) { return 5 + (l - 1) * 8; }
    @Override public int getMaxCost(int l) { return getMinCost(l) + 40; }

    @Override
    public boolean canEnchant(ItemStack s) {
        var k = ForgeRegistries.ITEMS.getKey(s.getItem());
        return s.getItem() instanceof SwordItem || s.getItem() instanceof AxeItem || s.getItem() instanceof ProjectileWeaponItem
            || s.getItem() instanceof TridentItem || (k != null && k.getNamespace().equals("tacz"));
    }

    public static class Handler {
        private int logged;
        @SubscribeEvent
        public void drop(LivingExperienceDropEvent e) {
            var p = e.getAttackingPlayer();
            if (logged < 60) { logged++; com.mojang.logging.LogUtils.getLogger().info("[godench] xp drop {} by {} main={} ench={} off={} offEnch={} xp={}", e.getEntity().getType(), p == null ? null : p.getName().getString(), p == null ? null : p.getMainHandItem(), p == null ? null : EnchantmentHelper.getEnchantments(p.getMainHandItem()), p == null ? null : p.getOffhandItem(), p == null ? null : EnchantmentHelper.getEnchantments(p.getOffhandItem()), e.getDroppedExperience()); }
            if (p == null) return;
            int lv = EnchantmentHelper.getItemEnchantmentLevel(GodEnchanted.EXTRA_XP.get(), p.getMainHandItem());
            if (lv <= 0) lv = EnchantmentHelper.getItemEnchantmentLevel(GodEnchanted.EXTRA_XP.get(), p.getOffhandItem());
            if (lv <= 0 || e.getDroppedExperience() <= 0) return;
            int old = e.getDroppedExperience(), now = (int) Math.ceil(old * (1 + GodConfig.EXTRA_XP_PER_LEVEL.get() * lv));
            e.setDroppedExperience(now);
            if (p instanceof net.minecraft.server.level.ServerPlayer sp) sp.displayClientMessage(net.minecraft.network.chat.Component.literal("Extra XP " + lv + ":  " + old + " -> " + now), true);
        }
    }
}
