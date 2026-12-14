package zaia.nopebble;

import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentCategory;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** Adds the "No Pebble" enchantment for Ex Deorum sieve meshes. The drop filtering lives in SieveLogicMixin. */
@Mod(NoPebble.ID)
public class NoPebble {
    public static final String ID = "nopebble";
    public static final int MAX = 5;
    public static final DeferredRegister<Enchantment> ENCHANTS = DeferredRegister.create(ForgeRegistries.ENCHANTMENTS, ID);
    public static final RegistryObject<Enchantment> NO_PEBBLE = ENCHANTS.register("no_pebble", Ench::new);

    public NoPebble() {
        IEventBus bus = FMLJavaModLoadingContext.get().getModEventBus();
        ENCHANTS.register(bus);
    }

    /** true for any Ex Deorum mesh (string_mesh, flint_mesh, ... including addon meshes in the exdeorum namespace) */
    public static boolean isMesh(ItemStack s) {
        var key = ForgeRegistries.ITEMS.getKey(s.getItem());
        return key != null && key.getNamespace().equals("exdeorum") && key.getPath().endsWith("_mesh");
    }

    public static final class Ench extends Enchantment {
        Ench() { super(Rarity.RARE, EnchantmentCategory.BREAKABLE, new EquipmentSlot[0]); }

        @Override public int getMaxLevel() { return MAX; }
        @Override public int getMinCost(int l) { return 5 + (l - 1) * 8; }
        @Override public int getMaxCost(int l) { return getMinCost(l) + 40; }
        @Override public boolean canEnchant(ItemStack s) { return isMesh(s); }
        @Override public boolean canApplyAtEnchantingTable(ItemStack s) { return isMesh(s); }
        @Override public boolean isAllowedOnBooks() { return true; }
    }
}
