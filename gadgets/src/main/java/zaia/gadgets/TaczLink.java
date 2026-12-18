package zaia.gadgets;

import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;

/** reads gun stats from TACZ; every TACZ class is touched only inside Impl, after TACZ is known to be loaded */
final class TaczLink {
    static boolean loaded() { return ModList.get().isLoaded("tacz"); }
    static boolean isGun(ItemStack s) { return !s.isEmpty() && loaded() && Impl.isGun(s); }
    /** damage of one trigger pull (all pellets) */
    static float damage(ItemStack s) { return loaded() ? Impl.damage(s) : 4f; }
    static int rpm(ItemStack s) { return loaded() ? Impl.rpm(s) : 300; }

    private static final class Impl {
        static boolean isGun(ItemStack s) { return com.tacz.guns.api.item.IGun.getIGunOrNull(s) != null; }

        static java.util.Optional<com.tacz.guns.resource.index.CommonGunIndex> idx(ItemStack s) {
            com.tacz.guns.api.item.IGun g = com.tacz.guns.api.item.IGun.getIGunOrNull(s);
            if (g == null) return java.util.Optional.empty();
            return com.tacz.guns.api.TimelessAPI.getCommonGunIndex(g.getGunId(s));
        }

        static float damage(ItemStack s) {
            return idx(s).map(i -> {
                var b = i.getBulletData();
                return b.getDamageAmount() * Math.max(1, b.getBulletAmount());
            }).orElse(4f);
        }

        static int rpm(ItemStack s) { return idx(s).map(i -> i.getGunData().getRoundsPerMinute()).orElse(300); }
    }

    private TaczLink() { }
}
