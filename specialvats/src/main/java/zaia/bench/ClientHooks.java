package zaia.bench;

import net.minecraft.client.Minecraft;

/** client-only entry points (only referenced through DistExecutor) */
final class ClientHooks {
    static void open(Net.Open m) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof BenchScreen s && s.origin.equals(m.origin())) s.setItems(m.ids(), m.others());
        else {
            boolean pip = mc.level == null || !(mc.level.getBlockState(m.origin()).getBlock() instanceof BenchBlock);
            boolean cook = mc.level != null && mc.level.getBlockState(m.origin()).getBlock() instanceof CookBlock;
            mc.setScreen(new BenchScreen(m.origin(), m.radius(), m.ids(), m.others(), pip, cook));
        }
    }

    static void detail(Net.Detail d) {
        if (Minecraft.getInstance().screen instanceof BenchScreen s) s.setDetail(d);
    }

    static void vsync(Net.VSync m) {
        var p = Minecraft.getInstance().player;
        if (p != null && p.containerMenu instanceof VaultMenu vm) vm.apply(m.keys(), m.counts());
    }

    private ClientHooks() { }
}
