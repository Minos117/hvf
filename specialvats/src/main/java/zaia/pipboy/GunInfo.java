package zaia.pipboy;

import net.minecraft.world.item.ItemStack;
import net.minecraftforge.fml.ModList;

import java.util.ArrayList;
import java.util.List;

/** gun stat rows for the INV page; TACZ classes are touched only inside Impl */
final class GunInfo {
    static List<String[]> rows(ItemStack s) {
        if (s.isEmpty() || !ModList.get().isLoaded("tacz")) return List.of();
        try { return Impl.rows(s); } catch (Throwable t) { return List.of(); }
    }

    private static final class Impl {
        static List<String[]> rows(ItemStack s) {
            List<String[]> r = new ArrayList<>();
            com.tacz.guns.api.item.IGun g = com.tacz.guns.api.item.IGun.getIGunOrNull(s);
            if (g == null) return r;
            var id = g.getGunId(s);
            var gd = com.tacz.guns.api.TimelessAPI.getClientGunIndex(id).map(i -> i.getGunData()).orElse(null);
            if (gd == null) return r;
            var b = gd.getBulletData();
            float hit = b.getDamageAmount();
            int pellets = Math.max(1, b.getBulletAmount());
            int rpm = gd.getRoundsPerMinute();
            r.add(new String[]{"DMG", Ui.num(hit) + (pellets > 1 ? " x" + pellets : "")});
            r.add(new String[]{"DPS", Ui.num(hit * pellets * rpm / 60.0)});
            r.add(new String[]{"RPM", String.valueOf(rpm)});
            r.add(new String[]{"MODE", g.getFireMode(s).name()});
            r.add(new String[]{"MAG", g.getCurrentAmmoCount(s) + " / " + gd.getAmmoAmount()});
            r.add(new String[]{"AMMO", gd.getAmmoId().getPath().replace('_', ' ').toUpperCase()});
            r.add(new String[]{"GUN WG", Ui.num(gd.getWeight())});
            return r;
        }
    }

    private GunInfo() { }
}
