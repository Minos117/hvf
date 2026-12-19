package zaia.vats;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Client side of the sleep system: the "how many hours" screen and the clock text. */
public final class SleepClient {
    private SleepClient() { }

    public static void open() { Minecraft.getInstance().setScreen(new Scr()); }

    /** time of day as "HH:MM" (0 ticks = 06:00) */
    public static String clock(long dayTime) {
        long t = Math.floorMod(dayTime, 24000L);
        long h = (t / 1000 + 6) % 24, m = (t % 1000) * 60 / 1000;
        return String.format("%02d:%02d", h, m);
    }

    static final class Scr extends Screen {
        private int hours = 8;

        Scr() { super(Component.translatable("specialvats.sleep.title")); }

        @Override protected void init() {
            int cx = width / 2, cy = height / 2;
            addRenderableWidget(Button.builder(Component.literal("-"), b -> hours = Math.max(1, hours - 1)).bounds(cx - 80, cy - 8, 24, 20).build());
            addRenderableWidget(Button.builder(Component.literal("+"), b -> hours = Math.min(Sleep.MAX_HOURS, hours + 1)).bounds(cx + 56, cy - 8, 24, 20).build());
            addRenderableWidget(Button.builder(Component.translatable("specialvats.sleep.go"), b -> {
                Net.CH.sendToServer(new Net.SleepDo(hours));
                onClose();
            }).bounds(cx - 70, cy + 22, 68, 20).build());
            addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose()).bounds(cx + 2, cy + 22, 68, 20).build());
        }

        @Override public void render(GuiGraphics g, int mx, int my, float pt) {
            renderBackground(g);
            int cx = width / 2, cy = height / 2;
            g.fill(cx - 100, cy - 46, cx + 100, cy + 50, 0xE0050D06);
            g.renderOutline(cx - 100, cy - 46, 200, 96, 0xFF1D5A2A);
            long now = minecraft.level == null ? 0 : minecraft.level.getDayTime();
            g.drawCenteredString(font, title, cx, cy - 40, 0xFF3CF06A);
            g.drawCenteredString(font, Component.translatable("specialvats.sleep.now", clock(now)), cx, cy - 28, 0xFF1F9A40);
            g.drawCenteredString(font, hours + " h", cx, cy - 2, 0xFFFFFFFF);
            g.drawCenteredString(font, Component.translatable("specialvats.sleep.wake", clock(now + hours * 1000L)), cx, cy + 10, 0xFFFFD84A);
            super.render(g, mx, my, pt);
        }

        @Override public boolean isPauseScreen() { return false; }
    }
}
