package zaia.vats;

import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.api.item.IAmmoBox;
import com.tacz.guns.api.item.IGun;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/** TACZ bridge for the HUD ammo counter. Touched only when TACZ is installed. */
final class FalloutAmmo {
    private FalloutAmmo() { }

    /** {magazine, reserve} for the held gun, reserve -1 = unlimited, null when the hand holds no gun */
    static int[] count(Player p) {
        ItemStack gun = p.getMainHandItem();
        IGun ig = IGun.getIGunOrNull(gun);
        if (ig == null) return null;
        if (ig.useDummyAmmo(gun)) return new int[] {ig.getDummyAmmoAmount(gun), ig.hasMaxDummyAmmo(gun) ? ig.getMaxDummyAmmoAmount(gun) : -1};
        int mag = ig.getCurrentAmmoCount(gun) + (ig.hasBulletInBarrel(gun) ? 1 : 0);
        long res = 0;
        boolean inf = false;
        var inv = p.getInventory();
        for (var list : new java.util.List[] {inv.items, inv.offhand}) {
            for (Object o : list) {
                ItemStack s = (ItemStack) o;
                if (s.isEmpty()) continue;
                if (s.getItem() instanceof IAmmo a && a.isAmmoOfGun(gun, s)) res += s.getCount();
                else if (s.getItem() instanceof IAmmoBox b && b.isAmmoBoxOfGun(gun, s)) { if (b.isCreative(s)) inf = true; else res += b.getAmmoCount(s); }
            }
        }
        return new int[] {mag, inf ? -1 : (int) Math.min(res, 9999)};
    }
}
