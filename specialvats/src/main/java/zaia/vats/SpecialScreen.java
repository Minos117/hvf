package zaia.vats;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.Arrays;

/** SPECIAL setup: 7 stats, 1-10 each, 28 points in total. Cannot be closed until confirmed. */
public class SpecialScreen extends Screen {
    private static final int ROW = 27;
    private final int[] v = new int[SpecialData.COUNT];
    private final Button[] minus = new Button[SpecialData.COUNT], plus = new Button[SpecialData.COUNT];
    private Button confirm;

    public SpecialScreen() {
        super(Component.translatable("specialvats.title"));
        Arrays.fill(v, SpecialData.MIN);
    }

    private int left() { return SpecialData.TOTAL - Arrays.stream(v).sum(); }

    @Override
    protected void init() {
        int x = width / 2 - 120, y = 56;
        for (int i = 0; i < SpecialData.COUNT; i++) {
            final int k = i;
            minus[i] = addRenderableWidget(Button.builder(Component.literal("-"), b -> { if (v[k] > SpecialData.MIN) v[k]--; })
                    .bounds(x + 140, y + i * ROW, 20, 20).build());
            plus[i] = addRenderableWidget(Button.builder(Component.literal("+"), b -> { if (v[k] < SpecialData.MAX && left() > 0) v[k]++; })
                    .bounds(x + 200, y + i * ROW, 20, 20).build());
        }
        confirm = addRenderableWidget(Button.builder(Component.translatable("specialvats.confirm"), b -> {
            if (left() == 0) {
                Net.CH.sendToServer(new Net.Confirm(v.clone()));
                onClose();
            }
        }).bounds(width / 2 - 60, y + SpecialData.COUNT * ROW + 28, 120, 20).build());
        refresh();
    }

    private void refresh() {
        for (int i = 0; i < SpecialData.COUNT; i++) {
            minus[i].active = v[i] > SpecialData.MIN;
            plus[i].active = v[i] < SpecialData.MAX && left() > 0;
        }
        confirm.active = left() == 0;
    }

    @Override public void tick() { refresh(); }
    @Override public boolean shouldCloseOnEsc() { return false; }
    @Override public boolean isPauseScreen() { return true; }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        int x = width / 2 - 120, y = 56;
        g.drawCenteredString(font, title, width / 2, 14, 0xFFFFFF);
        g.drawCenteredString(font, Component.translatable("specialvats.points", left()), width / 2, 28, left() == 0 ? 0x55FF55 : 0xFFD35A);
        g.drawCenteredString(font, Component.translatable("specialvats.help"), width / 2, 38 - 0, 0x9AA0A6);
        Special hover = null;
        for (int i = 0; i < SpecialData.COUNT; i++) {
            Special s = Special.values()[i];
            int ry = y + i * ROW;
            g.drawString(font, Component.literal(s.letter() + " ").append(Component.translatable(s.key())), x, ry + 6, 0xFFFFFF);
            g.drawCenteredString(font, String.valueOf(v[i]), x + 180, ry + 6, 0xFFFFFF);
            for (int b = 0; b < SpecialData.MAX; b++)                                  // 10-box bar
                g.fill(x + 8 + b * 12, ry + 18, x + 8 + b * 12 + 10, ry + 21, b < v[i] ? 0xFFE8B84A : 0xFF444444);
            if (my >= ry && my < ry + 20 && mx >= x && mx < x + 220) hover = s;
        }
        if (hover != null) g.drawCenteredString(font, Component.translatable(hover.descKey()), width / 2, y + SpecialData.COUNT * ROW + 8, 0xAAAAAA);
        super.render(g, mx, my, pt);
    }
}
