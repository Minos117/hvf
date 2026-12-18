package zaia.lock;

import com.mojang.math.Axis;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import org.lwjgl.glfw.GLFW;

/** Skyrim-style: move the mouse to angle the pick, hold left mouse / SPACE / D to turn the lock. Turning only goes far when the pick is near the hidden sweet spot. */
public class PickScreen extends Screen {
    private static final float[] SWEET = {0, 13f, 10f, 7f, 5f, 3f};
    private final LockNet.Open m;
    private float pick = 90f, turn = 0f, shake = 0f, snapFlash = 0f;
    private int picks, broken;
    private boolean turning, done;
    private long last = System.nanoTime();

    PickScreen(LockNet.Open m) { super(Component.translatable("gui.zaialock.title")); this.m = m; this.picks = m.picks(); }

    @Override public boolean isPauseScreen() { return false; }

    private float maxTurn() {
        float d = Math.abs(pick - m.secret());
        float sweet = SWEET[Mth.clamp(m.level(), 1, 5)];
        if (d <= sweet) return 1f;
        return Mth.clamp(0.8f * (1f - (d - sweet) / 70f), 0f, 0.8f);
    }

    private void finish(boolean ok) {
        if (done) return;
        done = true;
        LockNet.CH.sendToServer(new LockNet.Result(m.pos(), ok, broken));
        onClose();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - last) / 1e9f);
        last = now;
        renderBackground(g);
        int cx = width / 2, cy = height / 2;
        pick = Mth.clamp(90f + (mx - cx) / (width * 0.25f) * 90f, 0f, 180f);
        turning = GLFW.glfwGetMouseButton(minecraft.getWindow().getWindow(), GLFW.GLFW_MOUSE_BUTTON_LEFT) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(minecraft.getWindow().getWindow(), GLFW.GLFW_KEY_SPACE) == GLFW.GLFW_PRESS
                || GLFW.glfwGetKey(minecraft.getWindow().getWindow(), GLFW.GLFW_KEY_D) == GLFW.GLFW_PRESS;
        if (!done) {
            if (turning && picks > 0) {
                float mt = maxTurn();
                turn += dt * 0.9f;
                if (turn > mt) { turn = mt; shake += dt; } else shake = Math.max(0, shake - dt * 2);
                if (shake > 0.45f) {
                    picks--; broken++; shake = 0; turn = 0; snapFlash = 0.4f;
                    if (picks <= 0) finish(false);
                }
                if (turn >= 1f) finish(true);
            } else { turn = Math.max(0, turn - dt * 2.5f); shake = Math.max(0, shake - dt * 3); }
        }
        snapFlash = Math.max(0, snapFlash - dt);
        // lock face
        g.fill(cx - 90, cy - 80, cx + 90, cy + 80, 0xCC101010);
        g.drawCenteredString(font, Component.translatable("lock.zaialock.l" + m.level()), cx, cy - 74, 0xFFD060);
        var ps = g.pose();
        ps.pushPose();
        ps.translate(cx, cy - 8, 0);
        ps.mulPose(Axis.ZP.rotationDegrees(turn * 90f));
        g.fill(-34, -34, 34, 34, 0xFF5A5A62);
        g.fill(-30, -30, 30, 30, 0xFF3C3C44);
        g.fill(-5, -16, 5, 4, 0xFF000000);
        g.fill(-2, 4, 2, 20, 0xFF000000);
        ps.popPose();
        // pick
        ps.pushPose();
        ps.translate(cx + (float) (Math.random() - .5) * shake * 8f, cy + 60 + (float) (Math.random() - .5) * shake * 8f, 0);
        ps.mulPose(Axis.ZP.rotationDegrees(pick - 90f));
        g.fill(-1, -62, 2, 0, snapFlash > 0 ? 0xFFFF5050 : 0xFFD8D8E0);
        g.fill(-3, 0, 4, 10, 0xFF8A6A3A);
        ps.popPose();
        g.drawCenteredString(font, Component.translatable("gui.zaialock.picks", picks), cx, cy + 70, 0xFFFFFF);
        g.drawCenteredString(font, Component.translatable("gui.zaialock.help"), cx, cy + 84, 0xA0A0A0);
        super.render(g, mx, my, pt);
    }

    @Override
    public void onClose() {
        if (!done) { done = true; LockNet.CH.sendToServer(new LockNet.Result(m.pos(), false, broken)); }
        super.onClose();
    }
}
