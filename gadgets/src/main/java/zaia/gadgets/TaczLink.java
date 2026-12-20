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
    static Shot.Spec spec(ItemStack s) { return loaded() ? Impl.spec(s) : Shot.Spec.plain(4f); }

    /** takes one shot of ammo from a stack: TACZ creative / all-type creative ammo boxes never run out, other boxes use their stored count */
    static boolean boxShot(ItemStack s) { return loaded() && Impl.boxShot(s); }
    static boolean isBox(ItemStack s) { return loaded() && !s.isEmpty() && Impl.isBox(s); }

    private static final class Impl {
        static boolean isBox(ItemStack s) { return s.getItem() instanceof com.tacz.guns.api.item.IAmmoBox; }

        static boolean boxShot(ItemStack s) {
            if (!(s.getItem() instanceof com.tacz.guns.api.item.IAmmoBox b)) return false;
            if (b.isAllTypeCreative(s) || b.isCreative(s)) return true;
            int c = b.getAmmoCount(s);
            if (c <= 0) return false;
            b.setAmmoCount(s, c - 1);
            return true;
        }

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

        static Shot.Spec spec(ItemStack s) {
            return idx(s).map(i -> {
                var b = i.getBulletData();
                float spread = 2f;
                try { spread = i.getGunData().getInaccuracy(com.tacz.guns.resource.pojo.data.gun.InaccuracyType.STAND); } catch (Throwable ignored) { }
                var ig = b.getIgnite();
                var ex = b.getExplosionData();
                return new Shot.Spec(b.getDamageAmount(), Math.max(1, b.getBulletAmount()), spread, b.getKnockback(), Math.max(0, b.getPierce() - 1),
                        ex != null && ex.isExplode(), ex == null ? 0f : ex.getRadius(), ex != null && ex.isDestroyBlock(),
                        ig != null && ig.isIgniteEntity(), b.getIgniteEntityTime());
            }).orElse(Shot.Spec.plain(4f));
        }

        static Shot.Spec spec(ItemStack s) {
            return idx(s).map(i -> {
                var b = i.getBulletData();
                float spread = 2f;
                try { spread = i.getGunData().getInaccuracy(com.tacz.guns.resource.pojo.data.gun.InaccuracyType.STAND); } catch (Throwable ignored) { }
                var ig = b.getIgnite();
                var ex = b.getExplosionData();
                return new Shot.Spec(b.getDamageAmount(), Math.max(1, b.getBulletAmount()), spread, b.getKnockback(), Math.max(0, b.getPierce() - 1),
                        ex != null && ex.isExplode(), ex == null ? 0f : ex.getRadius(), ex != null && ex.isDestroyBlock(),
                        ig != null && ig.isIgniteEntity(), b.getIgniteEntityTime());
            }).orElse(Shot.Spec.plain(4f));
        }

        static int rpm(ItemStack s) { return idx(s).map(i -> i.getGunData().getRoundsPerMinute()).orElse(300); }
    }

    private TaczLink() { }
}
