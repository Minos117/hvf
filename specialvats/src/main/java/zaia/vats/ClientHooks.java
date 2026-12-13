package zaia.vats;

import net.minecraft.client.Minecraft;

/** Client-only; reached through DistExecutor so a dedicated server never loads it. */
public final class ClientHooks {
    public static final int[] values = new int[SpecialData.COUNT];
    public static boolean locked;

    public static void onSync(int[] v, boolean l, boolean open) {
        if (v.length == values.length) System.arraycopy(v, 0, values, 0, v.length);
        locked = l;
        Minecraft mc = Minecraft.getInstance();
        if (open && !(mc.screen instanceof SpecialScreen)) mc.setScreen(new SpecialScreen());
    }
}
