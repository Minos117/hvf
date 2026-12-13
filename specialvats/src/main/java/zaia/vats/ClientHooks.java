package zaia.vats;

import net.minecraft.client.Minecraft;

/** Client-only state mirror; reached through DistExecutor so a dedicated server never loads it. */
public final class ClientHooks {
    public static final SpecialData data = new SpecialData();
    public static int lockTarget = -1;
    public static VatsPart lockPart = VatsPart.TORSO;

    public static void onSync(Net.Sync m) {
        if (m.v().length == SpecialData.COUNT) System.arraycopy(m.v(), 0, data.v, 0, SpecialData.COUNT);
        System.arraycopy(m.ranks(), 0, data.ranks, 0, Math.min(m.ranks().length, data.ranks.length));
        data.locked = m.locked(); data.level = m.level(); data.xp = m.xp(); data.points = m.points(); data.ap = m.ap();
        Minecraft mc = Minecraft.getInstance();
        if (m.open() && !(mc.screen instanceof SpecialScreen)) mc.setScreen(new SpecialScreen());
    }

    public static void onVats(int target, int part) {
        lockTarget = target;
        lockPart = VatsPart.of(part);
    }
}
