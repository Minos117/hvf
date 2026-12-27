package zaia.survival;

import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;

/** Body temperature and thirst (ARK style). The Pip-Boy STAT page shows them when pipboy is installed. Config: config/zaiasurvival.txt */
@Mod("zaiasurvival")
public class ZaiaSurvival {
    public ZaiaSurvival() {
        Cfg.load();
        Net.init();
        MinecraftForge.EVENT_BUS.register(new Body());
    }
}
