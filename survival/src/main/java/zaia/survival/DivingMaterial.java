package zaia.survival;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterial;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;

/** brass diving gear: texture textures/models/armor/diving_layer_1.png */
public enum DivingMaterial implements ArmorMaterial {
    DIVING;

    @Override public int getDurabilityForType(ArmorItem.Type t) { return t == ArmorItem.Type.HELMET ? 165 : 240; }
    @Override public int getDefenseForType(ArmorItem.Type t) { return t == ArmorItem.Type.HELMET ? 2 : 5; }
    @Override public int getEnchantmentValue() { return 9; }
    @Override public SoundEvent getEquipSound() { return SoundEvents.ARMOR_EQUIP_IRON; }
    @Override public Ingredient getRepairIngredient() { return Ingredient.of(Items.IRON_INGOT); }
    @Override public String getName() { return "zaiasurvival:diving"; }
    @Override public float getToughness() { return 0f; }
    @Override public float getKnockbackResistance() { return 0f; }
}
