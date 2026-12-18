package zaia.lock;

import net.minecraft.client.Minecraft;

final class LockClient {
    static void open(LockNet.Open m) { Minecraft.getInstance().setScreen(new PickScreen(m)); }
    private LockClient() { }
}
