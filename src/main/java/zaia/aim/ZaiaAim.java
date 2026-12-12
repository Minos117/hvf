package zaia.aim;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;

@Mod("zaiaaim")
public class ZaiaAim {
    public ZaiaAim() {
        Net.init();
        MinecraftForge.EVENT_BUS.register(new Homing());
    }
}
