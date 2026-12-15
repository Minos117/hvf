package zaia.vats;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;

import java.util.ArrayList;
import java.util.List;

/** Client-only state mirror; reached through DistExecutor so a dedicated server never loads it. */
public final class ClientHooks {
    public static final SpecialData data = new SpecialData();
    public static int lockTarget = -1;
    public static VatsPart lockPart = VatsPart.TORSO;
    /** virtual mouse cursor in gui pixels (the real one stays captured by the game) */
    public static double curX = -1, curY = -1, lastMx = Double.NaN, lastMy = Double.NaN;
    public static boolean curMoved;
    /** in VATS selection (mobs slowed by the server) */
    public static boolean vats;
    /** the server is firing the queue */
    public static boolean firing;
    public static int stepIdx, stepTotal;
    /** queued shots: {target entity id, part ordinal} */
    public static final List<int[]> queue = new ArrayList<>();

    public static void onSync(Net.Sync m) {
        if (m.v().length == SpecialData.COUNT) System.arraycopy(m.v(), 0, data.v, 0, SpecialData.COUNT);
        System.arraycopy(m.ranks(), 0, data.ranks, 0, Math.min(m.ranks().length, data.ranks.length));
        data.locked = m.locked(); data.level = m.level(); data.xp = m.xp(); data.points = m.points(); data.ap = m.ap();
        Minecraft mc = Minecraft.getInstance();
        if (m.open() && !(mc.screen instanceof SpecialScreen)) mc.setScreen(new SpecialScreen());
    }

    public static void onStep(int target, int part, int index, int total) {
        firing = true; stepIdx = index; stepTotal = total;
        lockTarget = target; lockPart = VatsPart.of(part);
        sound(Snd.STEP.get(), 1.0f);
    }

    public static void onShot() {
        if (Vats.TACZ) TaczClient.shootSound();
    }

    public static void onEnd() {
        if (vats) sound(Snd.EXIT.get(), 1.0f);
        reset();
    }

    public static void reset() {
        var mc = Minecraft.getInstance();
        if (mc.player != null && mc.getCameraEntity() != mc.player) mc.setCameraEntity(mc.player);
        curX = -1; lastMx = Double.NaN;
        vats = false; firing = false; lockTarget = -1; queue.clear(); stepIdx = 0; stepTotal = 0;
    }

    public static void sound(SoundEvent s, float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(s, pitch, 0.8f));
    }

    public static int queuedCost() {
        int c = 0;
        for (int[] q : queue) c += data.vatsCost(VatsPart.of(q[1]));
        return c;
    }
}
