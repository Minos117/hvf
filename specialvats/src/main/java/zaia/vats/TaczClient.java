package zaia.vats;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.client.sound.SoundPlayManager;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;

/** Client-only TACZ calls; only touched when TACZ is loaded and we are on the client. */
final class TaczClient {
    /** the server fires the shot, so the shooter's own client has to play TACZ's fire sound itself */
    static void shootSound() {
        var p = Minecraft.getInstance().player;
        if (p == null) return;
        ItemStack st = p.getMainHandItem();
        IGun g = IGun.getIGunOrNull(st);
        if (g == null) return;
        TimelessAPI.getClientGunIndex(g.getGunId(st)).ifPresent(i -> SoundPlayManager.playShootSound(p, i.getDefaultDisplay(), i.getGunData()));
    }
}
