package zaia.pipboy;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Asked once when a world is entered: which wrist carries the Pip-Boy. Saved in the client config (wristHand). */
public class HandScreen extends Screen {
    public HandScreen() { super(Component.literal("Pip-Boy")); }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    protected void init() {
        addRenderableWidget(Button.builder(Component.literal("LEFT HAND"), b -> pick("LEFT")).bounds(width / 2 - 105, height / 2, 100, 20).build());
        addRenderableWidget(Button.builder(Component.literal("RIGHT HAND"), b -> pick("RIGHT")).bounds(width / 2 + 5, height / 2, 100, 20).build());
    }

    private void pick(String h) {
        PipConfig.HAND.set(h);
        PipConfig.SPEC.save();
        onClose();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        g.drawCenteredString(font, "Which wrist wears the Pip-Boy?", width / 2, height / 2 - 24, Ui.G);
        g.drawCenteredString(font, "(change later: config wristHand)", width / 2, height / 2 - 12, Ui.DIM);
        super.render(g, mx, my, pt);
    }
}
