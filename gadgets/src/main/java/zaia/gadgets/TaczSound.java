package zaia.gadgets;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemStack;

/** client only, TACZ loaded: plays the gun's third-person shot sound at the drone */
final class TaczSound {
    static boolean shot(Entity e, ItemStack gun) {
        try {
            var disp = com.tacz.guns.api.TimelessAPI.getGunDisplay(gun).orElse(null);
            if (disp == null) return false;
            var snd = disp.getSounds(com.tacz.guns.sound.SoundManager.SHOOT_3P_SOUND);
            if (snd == null) snd = disp.getSounds(com.tacz.guns.sound.SoundManager.SHOOT_SOUND);
            if (snd == null) return false;
            com.tacz.guns.client.sound.SoundPlayManager.playClientSound(e, snd, 0.9f, 0.95f + e.level().random.nextFloat() * 0.1f, 64);
            return true;
        } catch (Throwable t) { return false; }
    }
    private TaczSound() { }
}
