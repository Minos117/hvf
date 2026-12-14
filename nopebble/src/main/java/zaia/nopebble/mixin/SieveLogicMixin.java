package zaia.nopebble.mixin;

import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.registries.ForgeRegistries;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import zaia.nopebble.NoPebble;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.List;

/**
 * Ex Deorum asks SieveLogic.getDropsFor() for the recipes of every sift (hand sieve, compressed sieve, mechanical sieve).
 * With the No Pebble enchantment on the mesh, the pebble recipes are removed from that list: 20% per level, level 5 always.
 * Ex Deorum is only reflected, never referenced, so this mod needs no Ex Deorum jar to build.
 */
@Mixin(targets = "thedarkcolour.exdeorum.blockentity.logic.SieveLogic", remap = false)
public abstract class SieveLogicMixin {
    private static Field resultField;
    private static boolean resultFieldTried;

    @Shadow(remap = false) public abstract ItemStack getMesh();

    @Inject(method = "getDropsFor", at = @At("RETURN"), cancellable = true, remap = false)
    private void nopebble$filter(ItemStack input, CallbackInfoReturnable<List<?>> cir) {
        List<?> drops = cir.getReturnValue();
        ItemStack mesh = getMesh();
        if (drops == null || mesh == null || mesh.isEmpty()) return;
        int lv = EnchantmentHelper.getItemEnchantmentLevel(NoPebble.NO_PEBBLE.get(), mesh);
        if (lv <= 0) return;
        if (lv < NoPebble.MAX && Math.random() >= lv * 0.2) return;
        List<Object> kept = new ArrayList<>(drops.size());
        for (Object r : drops) if (!isPebble(r)) kept.add(r);
        if (kept.size() != drops.size()) cir.setReturnValue(kept);
    }

    private static boolean isPebble(Object recipe) {
        try {
            if (!resultFieldTried) {
                resultFieldTried = true;
                for (Class<?> c = recipe.getClass(); c != null && resultField == null; c = c.getSuperclass()) {
                    try { resultField = c.getDeclaredField("result"); resultField.setAccessible(true); } catch (NoSuchFieldException ignored) { }
                }
            }
            if (resultField == null) return false;
            var key = ForgeRegistries.ITEMS.getKey((Item) resultField.get(recipe));
            return key != null && key.getPath().endsWith("_pebble");
        } catch (Throwable t) {
            return false;
        }
    }
}
