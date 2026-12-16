package zaia.bench;

import net.minecraft.client.Minecraft;

/** client-only entry points (only referenced through DistExecutor) */
final class ClientHooks {
    static void open(Net.Open m) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof BenchScreen s && s.origin.equals(m.origin())) s.setItems(m.ids(), m.others());
        else mc.setScreen(new BenchScreen(m.origin(), m.radius(), m.ids(), m.others()));
    }

    static void detail(Net.Detail d) {
        if (Minecraft.getInstance().screen instanceof BenchScreen s) s.setDetail(d);
    }

    private ClientHooks() { }
}
