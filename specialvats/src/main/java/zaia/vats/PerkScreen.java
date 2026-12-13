package zaia.vats;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

import java.util.List;

/** Left: perk list. Right: name, rank, cost, requirement, description and a Spend button. */
public class PerkScreen extends Screen {
    private static final int W = 330, H = 214, ROW = 17, VISIBLE = 8;
    private int sel, scroll, left, top;
    private Button buy;

    public PerkScreen() { super(Component.translatable("specialvats.perks")); }

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = (height - H) / 2;
        buy = addRenderableWidget(Button.builder(Component.translatable("specialvats.spend"),
                b -> Net.CH.sendToServer(new Net.Buy(sel))).bounds(left + 150, top + H - 30, 170, 20).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose()).bounds(left + 10, top + H - 30, 70, 20).build());
    }

    private Perk perk() { return Perk.values()[sel]; }

    private String why(Perk p, SpecialData d) {
        int r = d.rank(p);
        if (!d.locked) return "specialvats.why.locked";
        if (r >= Perk.MAX_RANK) return "specialvats.why.max";
        if (p.special != null && d.eff(p.special) >= SpecialData.MAX) return "specialvats.why.stat10";
        if (d.level < Perk.reqLevel(r + 1)) return "specialvats.why.level";
        if (d.points <= 0) return "specialvats.why.points";
        return null;
    }

    @Override
    public void tick() {
        buy.active = why(perk(), ClientHooks.data) == null;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        scroll = Math.max(0, Math.min(Perk.values().length - VISIBLE, scroll - (int) Math.signum(delta)));
        return true;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int btn) {
        if (mx >= left + 10 && mx < left + 136 && my >= top + 44 && my < top + 44 + VISIBLE * ROW) {
            int i = scroll + (int) ((my - top - 44) / ROW);
            if (i < Perk.values().length) sel = i;
            return true;
        }
        return super.mouseClicked(mx, my, btn);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        SpecialData d = ClientHooks.data;
        Ui.panel(g, left, top, W, H);
        g.drawString(font, title, left + 10, top + 8, 0x404040, false);
        g.drawString(font, Component.translatable("specialvats.lv", d.level, d.points), left + 10, top + 20, 0x202020, false);
        Ui.inset(g, left + 10, top + 32, W - 20, 7);
        int need = d.xpNeed();
        int fill = need == Integer.MAX_VALUE ? W - 22 : (int) ((W - 22) * (d.xp / (float) need));
        g.fill(left + 11, top + 33, left + 11 + fill, top + 38, 0xFF3FA83F);
        String xp = need == Integer.MAX_VALUE ? "MAX" : d.xp + " / " + need + " XP";
        g.drawString(font, xp, left + W - 12 - font.width(xp), top + 20, 0x404040, false);

        Ui.inset(g, left + 9, top + 43, 128, VISIBLE * ROW + 2);
        Perk[] all = Perk.values();
        for (int k = 0; k < VISIBLE && scroll + k < all.length; k++) {
            int i = scroll + k;
            Perk p = all[i];
            int y = top + 44 + k * ROW;
            if (i == sel) g.fill(left + 10, y, left + 136, y + ROW - 1, 0xFF5A5A5A);
            int r = d.rank(p);
            int col = r >= Perk.MAX_RANK ? 0x55FF55 : r > 0 ? 0xFFD35A : 0xDDDDDD;
            g.drawString(font, Component.translatable(p.key()), left + 14, y + 4, col, false);
            String rs = r + "/" + Perk.MAX_RANK;
            g.drawString(font, rs, left + 132 - font.width(rs), y + 4, col, false);
        }

        Perk p = perk();
        int r = d.rank(p), x = left + 148, y = top + 46;
        g.drawString(font, Component.translatable(p.key()), x, y, 0x202020, false);
        g.drawString(font, Component.translatable("specialvats.rank", r, Perk.MAX_RANK), x, y + 14, 0x404040, false);
        List<FormattedCharSequence> lines = font.split(Component.translatable(p.descKey()), 168);
        for (int i = 0; i < lines.size(); i++) g.drawString(font, lines.get(i), x, y + 32 + i * 10, 0x303030, false);
        int ny = y + 32 + lines.size() * 10 + 8;
        if (r < Perk.MAX_RANK) {
            g.drawString(font, Component.translatable("specialvats.cost", 1), x, ny, 0x404040, false);
            int req = Perk.reqLevel(r + 1);
            g.drawString(font, Component.translatable("specialvats.req", Math.max(req, 2)), x, ny + 10, d.level >= req ? 0x2E7D32 : 0xB71C1C, false);
        }
        String w = why(p, d);
        if (w != null) g.drawString(font, Component.translatable(w), x, top + H - 44, 0x7A2020, false);
        super.render(g, mx, my, pt);
    }
}
