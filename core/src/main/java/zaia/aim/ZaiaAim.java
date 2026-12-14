package zaia.aim;

import com.tacz.guns.api.resource.ResourceManager;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;

@Mod("zaiaaim")
public class ZaiaAim {
    public ZaiaAim() {
        // Exports the bundled gunpack (assets/zaiaaim/custom/zaia_pack2) to .minecraft/tacz
        ResourceManager.registerExportResource(ZaiaAim.class, "/assets/zaiaaim/custom/zaia_pack2");
        Net.init();
        MinecraftForge.EVENT_BUS.register(new Homing());
    }
}
